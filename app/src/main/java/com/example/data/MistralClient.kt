package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class AiChatMessage(
    val role: String, // "user" or "assistant"
    val content: String,
)

@Serializable
private data class MistralMessage(val role: String, val content: String)

@Serializable
private data class MistralRequest(
    val model: String,
    val messages: List<MistralMessage>,
    val temperature: Double = 0.6,
)

@Serializable
private data class MistralChoice(val message: MistralMessage? = null)

@Serializable
private data class MistralResponse(val choices: List<MistralChoice> = emptyList())

sealed class AiChatResult {
    data class Reply(val text: String) : AiChatResult()
    data class Error(val message: String) : AiChatResult()
}

class MistralClient {
    private val json = Json { ignoreUnknownKeys = true }

    val isConfigured: Boolean
        get() = resolveSecret(BuildConfig.MISTRAL_API_KEY, "MISTRAL_API_KEY_UNSET").isNotEmpty()

    suspend fun sendConversation(
        history: List<AiChatMessage>,
        agentSystemPrompt: String,
    ): AiChatResult = withContext(Dispatchers.IO) {
        val apiKey = resolveSecret(BuildConfig.MISTRAL_API_KEY, "MISTRAL_API_KEY_UNSET")
        if (apiKey.isEmpty()) {
            return@withContext AiChatResult.Error(
                "The AI assistant is not configured yet. Add MISTRAL_API_KEY in the Secrets panel (.env) to enable live responses.",
            )
        }

        val cleaned = history
            .mapNotNull { msg ->
                val text = msg.content.trim()
                if (text.isEmpty() || (msg.role != "user" && msg.role != "assistant")) null
                else AiChatMessage(msg.role, text.take(AppConstants.MAX_AI_MESSAGE_LENGTH))
            }
            .takeLast(AppConstants.MAX_AI_HISTORY_MESSAGES)

        if (cleaned.isEmpty() || cleaned.last().role != "user") {
            return@withContext AiChatResult.Error("Enter a message before sending.")
        }

        val model = BuildConfig.MISTRAL_MODEL.trim().ifEmpty { AppConstants.DEFAULT_MISTRAL_MODEL }
        val payload = MistralRequest(
            model = model,
            messages = listOf(MistralMessage("system", buildAgentSystemPrompt(agentSystemPrompt))) +
                cleaned.map { MistralMessage(it.role, it.content) },
            temperature = 0.6,
        )

        var conn: HttpURLConnection? = null
        try {
            val url = URL(AppConstants.MISTRAL_API_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }

            conn.outputStream.use { out ->
                out.write(json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext AiChatResult.Error(
                    "The AI assistant is unavailable right now (HTTP $code). Try again in a moment.",
                )
            }

            val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use {
                it.readText()
            }
            val parsed = json.decodeFromString<MistralResponse>(body)
            val reply = parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
            if (reply.isEmpty()) {
                AiChatResult.Error("The AI assistant returned an empty response. Try again.")
            } else {
                AiChatResult.Reply(reply)
            }
        } catch (_: java.net.SocketTimeoutException) {
            AiChatResult.Error("The AI assistant took too long to respond. Try again.")
        } catch (_: Exception) {
            AiChatResult.Error("The AI assistant could not be reached. Check your connection and try again.")
        } finally {
            conn?.disconnect()
        }
    }
}
