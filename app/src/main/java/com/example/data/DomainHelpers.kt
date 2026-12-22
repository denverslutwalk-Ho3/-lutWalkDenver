package com.example.data

import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// ── Discussion search (port of lib/discussion-search.ts) ────────────────────

fun searchDiscussions(
    posts: List<PostEntity>,
    query: String,
    category: String = "all",
): List<PostEntity> {
    val terms = query.trim().lowercase(Locale.US).split(Regex("\\s+")).filter { it.isNotEmpty() }
    return posts.filter { post ->
        if (category != "all" && ForumCategory.normalize(post.category).key != category) {
            return@filter false
        }
        if (terms.isEmpty()) return@filter true
        val searchable = listOf(post.title, post.text, post.category)
            .joinToString(" ")
            .lowercase(Locale.US)
        terms.all { searchable.contains(it) }
    }.sortedWith(compareByDescending<PostEntity> { it.pinned }.thenByDescending { it.createdAt })
}

// ── Calendar ICS & Google Calendar URL (port of lib/calendar-ics.ts) ────────

fun escapeIcsText(value: String): String = value
    .replace("\\", "\\\\")
    .replace(";", "\\;")
    .replace(",", "\\,")
    .replace("\r\n", "\\n")
    .replace("\r", "\\n")
    .replace("\n", "\\n")

fun eventToIcs(event: EventEntity): String {
    val dateStr = event.date.replace("-", "")
    val details = buildString {
        append("All-day event (${AppConstants.SITE_TIME_ZONE}).")
        if (event.description.isNotBlank()) {
            append("\n")
            append(event.description)
        }
    }
    return listOf(
        "BEGIN:VCALENDAR",
        "VERSION:2.0",
        "PRODID:-//SlutWalk Denver//EN",
        "X-WR-TIMEZONE:${AppConstants.SITE_TIME_ZONE}",
        "BEGIN:VEVENT",
        "UID:${event.id.replace(Regex("[\\r\\n]"), "")}@slutwalkdenver",
        "DTSTART;VALUE=DATE:$dateStr",
        "SUMMARY:${escapeIcsText(event.title)}",
        "DESCRIPTION:${escapeIcsText(details)}",
        "LOCATION:${escapeIcsText(event.location)}",
        "END:VEVENT",
        "END:VCALENDAR",
    ).joinToString("\r\n")
}

fun eventToGoogleCalendarUrl(event: EventEntity): String {
    val date = event.date.replace("-", "")
    val details = buildString {
        append("All-day event (${AppConstants.SITE_TIME_ZONE}).")
        if (event.description.isNotBlank()) {
            append("\n")
            append(event.description)
        }
    }
    fun enc(s: String) = URLEncoder.encode(s, StandardCharsets.UTF_8.toString())
    return "https://calendar.google.com/calendar/render" +
        "?action=TEMPLATE" +
        "&text=${enc(event.title)}" +
        "&dates=${enc("$date/$date")}" +
        "&details=${enc(details)}" +
        "&location=${enc(event.location)}" +
        "&ctz=${enc(AppConstants.SITE_TIME_ZONE)}"
}

// ── Site date (port of lib/site-date.ts) ────────────────────────────────────

fun todayInDenver(): LocalDate = LocalDate.now(ZoneId.of(AppConstants.SITE_TIME_ZONE))

fun formatTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US)
        .withZone(ZoneId.of(AppConstants.SITE_TIME_ZONE))
    return formatter.format(Instant.ofEpochMilli(epochMillis))
}

fun formatPriceCents(cents: Long): String {
    val dollars = cents / 100.0
    return String.format(Locale.US, "$%.2f", dollars)
}

// ── Password verification (constant-time SHA-256 comparison) ────────────────

fun sha256Bytes(input: String): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))

fun constantTimePasswordEquals(candidate: String, expected: String): Boolean {
    if (expected.isEmpty()) return false
    return MessageDigest.isEqual(sha256Bytes(candidate), sha256Bytes(expected))
}

// ── Chat AES-256-GCM crypto (port of lib/chat-crypto.ts) ────────────────────

@Serializable
data class EncryptedChatPayload(
    val type: String = "aes-gcm",
    val iv: String,
    val ciphertext: String,
    val authTag: String,
)

object ChatCrypto {
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = 16
    private const val IV_BYTES = 12
    private val json = Json { ignoreUnknownKeys = true }

    fun deriveRoomKey(secret: String): SecretKey {
        val seed = if (secret.isNotBlank()) "swd-chat:$secret" else "swd-chat-local-device-key"
        return SecretKeySpec(sha256Bytes(seed), "AES")
    }

    fun encrypt(plaintext: String, key: SecretKey): String {
        val iv = ByteArray(IV_BYTES)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val combined = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val body = combined.copyOfRange(0, combined.size - GCM_TAG_BYTES)
        val tag = combined.copyOfRange(combined.size - GCM_TAG_BYTES, combined.size)
        val payload = EncryptedChatPayload(
            type = "aes-gcm",
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertext = Base64.encodeToString(body, Base64.NO_WRAP),
            authTag = Base64.encodeToString(tag, Base64.NO_WRAP),
        )
        return json.encodeToString(payload)
    }

    fun decryptOrNull(serializedPayload: String, key: SecretKey): String? = runCatching {
        val payload = json.decodeFromString<EncryptedChatPayload>(serializedPayload)
        if (payload.type != "aes-gcm") return@runCatching null
        val iv = Base64.decode(payload.iv, Base64.NO_WRAP)
        val body = Base64.decode(payload.ciphertext, Base64.NO_WRAP)
        val tag = Base64.decode(payload.authTag, Base64.NO_WRAP)
        val combined = ByteArray(body.size + tag.size)
        System.arraycopy(body, 0, combined, 0, body.size)
        System.arraycopy(tag, 0, combined, body.size, tag.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(combined), StandardCharsets.UTF_8)
    }.getOrNull()
}

// ── AI agent prompt validation (port of lib/ai-agents.ts & lib/ai-chat.ts) ──

private val CONTROL_CHARS = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

sealed class ValidationResult<out T> {
    data class Ok<T>(val value: T) : ValidationResult<T>()
    data class Error(val message: String) : ValidationResult<Nothing>()
}

data class AgentInput(val name: String, val description: String, val systemPrompt: String)

fun sanitizeAgentInput(nameRaw: String, descRaw: String, promptRaw: String): ValidationResult<AgentInput> {
    val name = nameRaw.trim()
    val description = descRaw.trim()
    val prompt = promptRaw.trim()
    if (name.isEmpty()) return ValidationResult.Error("Name is required.")
    if (name.length > AppConstants.MAX_AGENT_NAME_LENGTH) {
        return ValidationResult.Error("Name must be ${AppConstants.MAX_AGENT_NAME_LENGTH} characters or fewer.")
    }
    if (description.isEmpty()) return ValidationResult.Error("Description is required.")
    if (description.length > AppConstants.MAX_AGENT_DESCRIPTION_LENGTH) {
        return ValidationResult.Error("Description must be ${AppConstants.MAX_AGENT_DESCRIPTION_LENGTH} characters or fewer.")
    }
    if (prompt.isEmpty()) return ValidationResult.Error("System prompt is required.")
    if (prompt.length > AppConstants.MAX_AGENT_PROMPT_LENGTH) {
        return ValidationResult.Error("System prompt must be ${AppConstants.MAX_AGENT_PROMPT_LENGTH} characters or fewer.")
    }
    if (CONTROL_CHARS.containsMatchIn(name) || CONTROL_CHARS.containsMatchIn(description) || CONTROL_CHARS.containsMatchIn(prompt)) {
        return ValidationResult.Error("Assistant text contains unsupported control characters.")
    }
    return ValidationResult.Ok(AgentInput(name, description, prompt))
}

fun buildAgentSystemPrompt(agentPrompt: String): String {
    val trimmed = agentPrompt.trim()
    if (trimmed.isEmpty()) return AppConstants.AGENT_GUARDRAILS
    if (trimmed.contains(AppConstants.AGENT_GUARDRAILS)) return trimmed
    return "${AppConstants.AGENT_GUARDRAILS}\n\nAdditional guidance for this assistant:\n$trimmed"
}

// ── Gallery PDF helper (port of lib/gallery-assets.ts) ──────────────────────

fun isPdfAsset(contentType: String?, storagePath: String?): Boolean =
    contentType == "application/pdf" ||
        (storagePath?.lowercase(Locale.US)?.endsWith(".pdf") == true)

// ── Report transition guard (port of app/api/reports/[id]/route.ts) ─────────

fun isReportTransitionAllowed(current: ReportStatus, next: ReportStatus): Boolean = when (current) {
    ReportStatus.OPEN -> next == ReportStatus.REVIEWING || next == ReportStatus.RESOLVED || next == ReportStatus.DISMISSED
    ReportStatus.REVIEWING -> next == ReportStatus.RESOLVED || next == ReportStatus.DISMISSED
    ReportStatus.RESOLVED, ReportStatus.DISMISSED -> false
}

// ── Bundled historical archive items & zines ────────────────────────────────

data class BundledArchiveItem(
    val id: String,
    val title: String,
    val caption: String,
    val category: String,
    val drawableName: String,
    val altText: String,
)

data class BundledZinePdf(
    val id: String,
    val title: String,
    val description: String,
    val assetFileName: String,
)

val BUNDLED_ARCHIVE_COLLECTION = listOf(
    BundledArchiveItem("arc-1", "SlutWalk Denver, 2021", "Gathering, page one", "photo", "archive_slutwalk_2021_1", "SlutWalk Denver 2021 gathering, page one"),
    BundledArchiveItem("arc-2", "SlutWalk Denver, 2021", "Gathering, page two", "photo", "archive_slutwalk_2021_2", "SlutWalk Denver 2021 gathering, page two"),
    BundledArchiveItem("arc-3", "Call for zines", "Community zine call flyer", "flyer", "archive_call_for_zines", "Call for zines flyer"),
    BundledArchiveItem("arc-4", "How to submit", "Zine submission guide flyer", "flyer", "archive_how_to_submit", "How to submit a zine flyer"),
    BundledArchiveItem("arc-5", "Who wants to submit?", "Open call flyer", "flyer", "archive_who_wants_to_submit", "Who wants to submit flyer"),
    BundledArchiveItem("arc-6", "Never Again", "Poster artwork", "poster", "archive_never_again_poster", "Never Again poster artwork"),
    BundledArchiveItem("arc-7", "Pocket zine", "Pocket zine cover", "zine", "archive_pocket_zine", "Pocket zine cover"),
)

val BUNDLED_ZINE_PDFS = listOf(
    BundledZinePdf(
        id = "zine-pocket",
        title = "Pocket Zine (Dec 2017–2021)",
        description = "Self-published pocket zine archive edition.",
        assetFileName = "pocket-zine-dec17-21.pdf",
    ),
    BundledZinePdf(
        id = "zine-single-rule",
        title = "What is the Single Rule?",
        description = "Community education handout from the archive.",
        assetFileName = "what-is-single-rule.pdf",
    ),
    BundledZinePdf(
        id = "zine-digital-blackface",
        title = "OMG Digital Blackface",
        description = "Educational zine on digital media and accountability.",
        assetFileName = "omg-digital-blackface.pdf",
    ),
    BundledZinePdf(
        id = "zine-recruitment",
        title = "Online Safety & Recruitment Flyer",
        description = "Archived awareness flyer.",
        assetFileName = "onlinedating-recruitment-flyer.pdf",
    ),
)
