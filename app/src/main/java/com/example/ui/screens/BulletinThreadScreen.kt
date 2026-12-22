package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConstants
import com.example.data.ForumCategory
import com.example.data.PostEntity
import com.example.data.ReplyEntity
import com.example.data.ReportReason
import com.example.data.SessionState
import com.example.data.ValidationResult
import com.example.data.formatTimestamp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.DangerPillButton
import com.example.ui.components.FeaturedCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulletinThreadScreen(
    post: PostEntity?,
    replies: List<ReplyEntity>,
    session: SessionState,
    onBack: () -> Unit,
    onAddReply: (String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteReply: (String) -> Unit,
    onDeletePost: () -> Unit,
    onSubmitReport: (String, String, String?, ReportReason, String, (ValidationResult<Unit>) -> Unit) -> Unit,
) {
    var replyText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var reportReply by remember { mutableStateOf<ReplyEntity?>(null) }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            TextButton(onClick = onBack, modifier = Modifier.testTag("thread_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Gold)
                Text("  Back to community discussions", color = Gold)
            }

            if (post == null) {
                NoticeBanner("This discussion could not be found.", tone = NoticeTone.ERROR)
            } else {
                FeaturedCard {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (post.pinned) StatusBadge("Pinned", filledGold = true)
                        StatusBadge(ForumCategory.normalize(post.category).label)
                    }
                    Text(post.title, style = MaterialTheme.typography.headlineMedium)
                    Text(formatTimestamp(post.createdAt), style = MaterialTheme.typography.bodySmall)
                    if (!post.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = post.imageUri,
                            contentDescription = "Post attachment",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                    }
                    Text(post.text, style = MaterialTheme.typography.bodyLarge)
                    if (session.isAdmin) {
                        DangerPillButton(
                            text = "Delete post",
                            onClick = onDeletePost,
                            tag = "thread_delete_post_button",
                        )
                    }
                }

                FeaturedCard {
                    Text("REPLIES (${replies.size})", style = MaterialTheme.typography.headlineMedium)
                    if (replies.isEmpty()) {
                        Text("No replies yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        replies.forEachIndexed { idx, reply ->
                            if (idx > 0) HorizontalDivider(color = LineSubtle)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${reply.sender} · ${formatTimestamp(reply.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Gold,
                                    )
                                }
                                Text(reply.text, style = MaterialTheme.typography.bodyLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SecondaryPillButton(
                                        text = "Report reply",
                                        onClick = { reportReply = reply },
                                    )
                                    if (session.isAdmin) {
                                        DangerPillButton(
                                            text = "Delete reply",
                                            onClick = { onDeleteReply(reply.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = LineSubtle)
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { if (it.length <= AppConstants.MAX_REPLY_LENGTH) replyText = it },
                        label = { Text("Write a reply…") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("thread_reply_input"),
                    )
                    if (status.isNotEmpty()) {
                        NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
                    }
                    PrimaryPillButton(
                        text = "Post reply",
                        enabled = replyText.isNotBlank(),
                        onClick = {
                            onAddReply(replyText) { result ->
                                when (result) {
                                    is ValidationResult.Ok -> {
                                        replyText = ""
                                        isError = false
                                        status = "Reply posted."
                                    }
                                    is ValidationResult.Error -> {
                                        isError = true
                                        status = result.message
                                    }
                                }
                            }
                        },
                        tag = "thread_post_reply_button",
                    )
                }

                reportReply?.let { reply ->
                    ReportDialog(
                        targetLabel = "reply",
                        onDismiss = { reportReply = null },
                        onSubmit = { reason, details ->
                            onSubmitReport("reply", reply.id, post.id, reason, details) { result ->
                                isError = result is ValidationResult.Error
                                status = when (result) {
                                    is ValidationResult.Ok -> "Reply report submitted to organizers."
                                    is ValidationResult.Error -> result.message
                                }
                                reportReply = null
                            }
                        },
                    )
                }
            }
        }
    }
}
