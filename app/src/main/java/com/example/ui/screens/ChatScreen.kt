package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DecryptedChatMessage
import com.example.data.ValidationResult
import com.example.data.formatTimestamp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.SurfaceGlass

@Composable
fun ChatScreen(
    messages: List<DecryptedChatMessage>,
    onSendMessage: (String, (ValidationResult<Unit>) -> Unit) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Member chat",
                title = "Private conversations for the community.",
                subtitle = "Messages are encrypted with AES-256-GCM using a shared room key before storage. This is shared-room encryption, not end-to-end encryption — do not share highly confidential secrets here.",
            )

            FeaturedCard {
                Text("CHAT ROOM", style = MaterialTheme.typography.headlineMedium)
                if (messages.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "No messages yet",
                        message = "Say hello to start the conversation. Messages are encrypted on-device before being stored in Room.",
                    )
                } else {
                    messages.forEach { msg ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = SurfaceGlass,
                            border = BorderStroke(1.dp, LineSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(msg.sender, style = MaterialTheme.typography.titleSmall, color = Gold)
                                    Text(formatTimestamp(msg.createdAt), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = msg.text,
                                    style = if (msg.readable) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                if (status.isNotEmpty()) {
                    NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("New message") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_draft_input"),
                )
                PrimaryPillButton(
                    text = "Send message",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = draft.isNotBlank(),
                    onClick = {
                        onSendMessage(draft) { result ->
                            when (result) {
                                is ValidationResult.Ok -> {
                                    draft = ""
                                    isError = false
                                    status = "Message encrypted and sent."
                                }
                                is ValidationResult.Error -> {
                                    isError = true
                                    status = result.message
                                }
                            }
                        }
                    },
                    tag = "chat_send_button",
                )
            }
        }
    }
}
