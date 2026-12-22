package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.data.ReportReason
import com.example.data.SessionState
import com.example.data.ValidationResult
import com.example.data.formatTimestamp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.DangerPillButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.Magenta
import com.example.ui.theme.SurfaceCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulletinScreen(
    session: SessionState,
    posts: List<PostEntity>,
    query: String,
    selectedCategory: String,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onOpenThread: (String) -> Unit,
    onCreatePost: (String, String, ForumCategory, Uri?, (ValidationResult<String>) -> Unit) -> Unit,
    onTogglePin: (PostEntity) -> Unit,
    onDeletePost: (String) -> Unit,
    onSubmitReport: (String, String, String?, ReportReason, String, (ValidationResult<Unit>) -> Unit) -> Unit,
) {
    var showComposer by remember { mutableStateOf(false) }
    var reportTargetPost by remember { mutableStateOf<PostEntity?>(null) }
    var statusBanner by remember { mutableStateOf("") }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community bulletin",
                title = "Discussions, mutual aid, and updates.",
                subtitle = "Post announcements, ask for or offer support, and organize together. Pinned posts stay at the top.",
                actions = {
                    PrimaryPillButton(
                        text = "New discussion",
                        icon = Icons.Filled.Add,
                        onClick = { showComposer = true },
                        tag = "bulletin_new_post_button",
                    )
                },
            )

            if (statusBanner.isNotEmpty()) {
                NoticeBanner(statusBanner)
            }

            FeaturedCard {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text("Search discussions") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulletin_search_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val filterOptions = listOf("all" to "All") +
                        ForumCategory.selectable.map { it.key to it.label } +
                        listOf(ForumCategory.GENERAL.key to ForumCategory.GENERAL.label)
                    filterOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedCategory == key,
                            onClick = { onCategoryChange(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Magenta,
                                selectedLabelColor = Cream,
                                labelColor = Cream,
                            ),
                            modifier = Modifier.testTag("bulletin_filter_$key"),
                        )
                    }
                }
            }

            if (posts.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Forum,
                    title = "No discussions yet",
                    message = if (query.isNotBlank() || selectedCategory != "all") {
                        "No posts match your current search or category filter."
                    } else {
                        "Start a conversation, share an announcement, or post a mutual aid request."
                    },
                )
            } else {
                posts.forEach { post ->
                    FeaturedCard(modifier = Modifier.testTag("bulletin_post_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (post.pinned) StatusBadge("Pinned", filledGold = true)
                                StatusBadge(ForumCategory.normalize(post.category).label)
                            }
                            Text(
                                text = formatTimestamp(post.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(post.title, style = MaterialTheme.typography.titleLarge)
                        if (!post.imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = post.imageUri,
                                contentDescription = "Post attachment for ${post.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(MaterialTheme.shapes.small),
                            )
                        }
                        Text(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrimaryPillButton(
                                text = "Open (${post.replyCount} ${if (post.replyCount == 1) "reply" else "replies"})",
                                onClick = { onOpenThread(post.id) },
                                tag = "bulletin_open_thread",
                            )
                            SecondaryPillButton(
                                text = "Report",
                                onClick = { reportTargetPost = post },
                                tag = "bulletin_report_post",
                            )
                            if (session.isAdmin) {
                                SecondaryPillButton(
                                    text = if (post.pinned) "Unpin" else "Pin",
                                    onClick = { onTogglePin(post) },
                                )
                                DangerPillButton(
                                    text = "Delete",
                                    onClick = {
                                        onDeletePost(post.id)
                                        statusBanner = "Post deleted."
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        NewPostDialog(
            onDismiss = { showComposer = false },
            onSubmit = { title, body, category, imageUri, onError ->
                onCreatePost(title, body, category, imageUri) { result ->
                    when (result) {
                        is ValidationResult.Ok -> {
                            showComposer = false
                            statusBanner = "Posted to the bulletin."
                        }
                        is ValidationResult.Error -> onError(result.message)
                    }
                }
            },
        )
    }

    reportTargetPost?.let { target ->
        ReportDialog(
            targetLabel = "post \"${target.title}\"",
            onDismiss = { reportTargetPost = null },
            onSubmit = { reason, details ->
                onSubmitReport("post", target.id, null, reason, details) { result ->
                    statusBanner = when (result) {
                        is ValidationResult.Ok -> "Report submitted to organizers."
                        is ValidationResult.Error -> result.message
                    }
                    reportTargetPost = null
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewPostDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, ForumCategory, Uri?, (String) -> Unit) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ForumCategory.ANNOUNCEMENTS) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> pickedUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        titleContentColor = Cream,
        title = { Text("New bulletin post", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= AppConstants.MAX_POST_TITLE_LENGTH) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_post_title_input"),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= AppConstants.MAX_POST_BODY_LENGTH) text = it },
                    label = { Text("Message") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("new_post_body_input"),
                )
                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ForumCategory.selectable.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Magenta,
                                selectedLabelColor = Cream,
                            ),
                        )
                    }
                }
                SecondaryPillButton(
                    text = if (pickedUri == null) "Attach image (optional)" else "Change attached image",
                    icon = Icons.Filled.Image,
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
                if (pickedUri != null) {
                    AsyncImage(
                        model = pickedUri,
                        contentDescription = "Selected post image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(MaterialTheme.shapes.small),
                    )
                }
                if (error.isNotEmpty()) NoticeBanner(error, tone = NoticeTone.ERROR)
            }
        },
        confirmButton = {
            PrimaryPillButton(
                text = "Post",
                onClick = { onSubmit(title, text, category, pickedUri) { error = it } },
                tag = "submit_new_post_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Gold) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportDialog(
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit,
) {
    var reason by remember { mutableStateOf(ReportReason.HARASSMENT) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        title = { Text("Report $targetLabel", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Reason", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReportReason.entries.forEach { option ->
                        FilterChip(
                            selected = reason == option,
                            onClick = { reason = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Magenta,
                                selectedLabelColor = Cream,
                            ),
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= AppConstants.MAX_REPORT_DETAILS_LENGTH) details = it },
                    label = { Text("Additional details (optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("report_details_input"),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Reports are visible only to organizers in the restricted report queue.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            PrimaryPillButton(
                text = "Submit report",
                onClick = { onSubmit(reason, details) },
                tag = "submit_report_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Gold) }
        },
    )
}
