package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.data.AiAgentEntity
import com.example.data.AppConstants
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.SurfaceGlass
import com.example.ui.viewmodel.AiChatUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    uiState: AiChatUiState,
    agents: List<AiAgentEntity>,
    aiConfigured: Boolean,
    onSelectAgent: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onClear: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val selectedAgent = agents.firstOrNull { it.id == uiState.selectedAgentId } ?: agents.firstOrNull()

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Member AI assistant",
                title = "A supportive assistant, separate from member chat.",
                subtitle = "This is a one-on-one assistant. Nothing you write here is shared with other members or saved to the device database.",
            )

            FeaturedCard {
                Text("BEFORE YOU START", style = MaterialTheme.typography.headlineMedium)
                NoticeBanner(
                    "This is not private end-to-end encryption. Messages are sent over HTTPS to Mistral AI to generate a reply. Do not share sensitive personal info. The assistant is not a therapist and cannot replace professional care or organizing support.\n\nCrisis support (US): call or text 988 (Suicide & Crisis Lifeline), or call 911 in an emergency. Colorado Crisis Services: 1-844-493-8255 (text TALK to 38255).",
                )
                if (!aiConfigured) {
                    NoticeBanner(
                        "MISTRAL_API_KEY is not configured in this build. Add it via the Secrets panel (.env) to enable live replies.",
                        tone = NoticeTone.ERROR,
                    )
                }
                SecondaryPillButton(
                    text = "Clear conversation",
                    enabled = uiState.messages.isNotEmpty(),
                    onClick = onClear,
                    tag = "ai_clear_button",
                )
            }

            FeaturedCard {
                Text("CONVERSATION", style = MaterialTheme.typography.headlineMedium)
                if (agents.isNotEmpty()) {
                    Text("Assistant", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        agents.forEach { agent ->
                            FilterChip(
                                selected = agent.id == (selectedAgent?.id ?: AppConstants.DEFAULT_AGENT_ID),
                                onClick = { onSelectAgent(agent.id) },
                                label = { Text(agent.name) },
                                enabled = !uiState.sending,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Magenta,
                                    selectedLabelColor = Cream,
                                ),
                            )
                        }
                    }
                    selectedAgent?.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    if (agents.size > 1) {
                        Text("Switching assistants starts a fresh conversation.", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (uiState.error.isNotEmpty()) {
                    NoticeBanner(uiState.error, tone = NoticeTone.ERROR)
                }

                if (uiState.messages.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "No conversation yet",
                        message = "Ask about organizing, community resources, or whatever is on your mind.",
                    )
                } else {
                    uiState.messages.forEach { msg ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (msg.role == "user") Magenta.copy(alpha = 0.22f) else SurfaceGlass,
                            border = BorderStroke(1.dp, LineSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (msg.role == "user") "You" else selectedAgent?.name ?: "Assistant",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Gold,
                                )
                                Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= AppConstants.MAX_AI_MESSAGE_LENGTH) draft = it },
                    label = { Text("Message the assistant") },
                    enabled = !uiState.sending,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ai_chat_input"),
                )
                PrimaryPillButton(
                    text = if (uiState.sending) "Thinking…" else "Send message",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = !uiState.sending && draft.isNotBlank(),
                    onClick = {
                        val toSend = draft
                        draft = ""
                        onSendMessage(toSend)
                    },
                    tag = "ai_send_button",
                )
            }
        }
    }
}
