package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiAgentEntity
import com.example.data.EventEntity
import com.example.data.GalleryAssetEntity
import com.example.data.PostEntity
import com.example.data.ProductEntity
import com.example.data.ReportAuditEntity
import com.example.data.ReportEntity
import com.example.data.ReportStatus
import com.example.data.ValidationResult
import com.example.data.formatTimestamp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.DangerPillButton
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceGlass
import kotlinx.coroutines.flow.Flow

private enum class AdminTab(val label: String) {
    STATS("Statistics"),
    MODERATION("Moderation"),
    REPORTS("Reports"),
    EVENTS("Events"),
    PRODUCTS("Products"),
    AGENTS("Agents"),
    ARCHIVE("Archive"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    posts: List<PostEntity>,
    events: List<EventEntity>,
    products: List<ProductEntity>,
    agents: List<AiAgentEntity>,
    galleryAssets: List<GalleryAssetEntity>,
    reports: List<ReportEntity>,
    observeAudit: (String) -> Flow<List<ReportAuditEntity>>,
    onTogglePin: (PostEntity) -> Unit,
    onDeletePost: (String) -> Unit,
    onUpdateReport: (String, ReportStatus, String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onSaveEvent: (String?, String, String, String, String, String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onToggleArchiveEvent: (EventEntity) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveProduct: (String?, String, String, String, String, String, Uri?, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onSaveAgent: (String?, String, String, String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteAgent: (AiAgentEntity) -> Unit,
    onUploadGallery: (String, String, String, String, Uri, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteGallery: (GalleryAssetEntity) -> Unit,
) {
    var activeTab by remember { mutableStateOf(AdminTab.STATS) }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Administrator dashboard",
                title = "Manage the community hub.",
                subtitle = "Moderate content, manage events, products, AI assistants, and archive uploads.",
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AdminTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Magenta,
                            selectedLabelColor = Cream,
                        ),
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}"),
                    )
                }
            }

            when (activeTab) {
                AdminTab.STATS -> AdminStatsTab(posts.size, events.size, products.size, reports.count { it.status == ReportStatus.OPEN.key })
                AdminTab.MODERATION -> AdminModerationTab(posts, onTogglePin, onDeletePost)
                AdminTab.REPORTS -> AdminReportsTab(reports, observeAudit, onUpdateReport)
                AdminTab.EVENTS -> AdminEventsTab(events, onSaveEvent, onToggleArchiveEvent, onDeleteEvent)
                AdminTab.PRODUCTS -> AdminProductsTab(products, onSaveProduct, onDeleteProduct)
                AdminTab.AGENTS -> AdminAgentsTab(agents, onSaveAgent, onDeleteAgent)
                AdminTab.ARCHIVE -> AdminArchiveTab(galleryAssets, onUploadGallery, onDeleteGallery)
            }
        }
    }
}

@Composable
private fun AdminStatsTab(postCount: Int, eventCount: Int, productCount: Int, openReportCount: Int) {
    FeaturedCard {
        Text("COMMUNITY STATISTICS", style = MaterialTheme.typography.headlineMedium)
        StatBox(postCount.toString(), "Bulletin posts")
        StatBox(eventCount.toString(), "Events")
        StatBox(productCount.toString(), "Store products")
        StatBox(openReportCount.toString(), "Open moderation reports")
    }
}

@Composable
private fun StatBox(value: String, label: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = SurfaceGlass,
        border = BorderStroke(1.dp, LineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.displayLarge, color = Cream)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Gold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminModerationTab(
    posts: List<PostEntity>,
    onTogglePin: (PostEntity) -> Unit,
    onDeletePost: (String) -> Unit,
) {
    FeaturedCard {
        Text("CONTENT MODERATION CONTROLS", style = MaterialTheme.typography.headlineMedium)
        if (posts.isEmpty()) {
            Text("No posts yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
            posts.forEach { post ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SurfaceGlass,
                    border = BorderStroke(1.dp, LineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(post.title, style = MaterialTheme.typography.titleMedium)
                            if (post.pinned) StatusBadge("Pinned", filledGold = true)
                        }
                        Text("${post.replyCount} replies", style = MaterialTheme.typography.bodySmall)
                        Text(post.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryPillButton(if (post.pinned) "Unpin" else "Pin", onClick = { onTogglePin(post) })
                            DangerPillButton("Delete", onClick = { onDeletePost(post.id) })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminReportsTab(
    reports: List<ReportEntity>,
    observeAudit: (String) -> Flow<List<ReportAuditEntity>>,
    onUpdateReport: (String, ReportStatus, String, (ValidationResult<Unit>) -> Unit) -> Unit,
) {
    var statusMsg by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var pendingResolution by remember { mutableStateOf<Pair<ReportEntity, ReportStatus>?>(null) }

    FeaturedCard {
        Text("RESTRICTED REPORT QUEUE", style = MaterialTheme.typography.headlineMedium)
        Text("Visible to organizers only. Resolution notes are retained in the audit record.", style = MaterialTheme.typography.bodySmall)
        if (statusMsg.isNotEmpty()) NoticeBanner(statusMsg, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
        if (reports.isEmpty()) {
            Text("No reports yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
            reports.forEach { report ->
                val auditEntries by observeAudit(report.id).collectAsState(initial = emptyList())
                val status = ReportStatus.fromKey(report.status)
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SurfaceGlass,
                    border = BorderStroke(1.dp, LineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.reason.replace("-", " ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                            StatusBadge(status.label, filledGold = status == ReportStatus.OPEN)
                        }
                        Text(
                            "${report.targetType} · ${formatTimestamp(report.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "Target: ${report.parentPostId?.let { "$it / " } ?: ""}${report.targetId}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (report.details.isNotBlank()) Text(report.details, style = MaterialTheme.typography.bodyMedium)
                        if (report.resolutionNotes.isNotBlank()) {
                            Text("Resolution: ${report.resolutionNotes}", style = MaterialTheme.typography.bodyMedium, color = Gold)
                        }
                        if (auditEntries.isNotEmpty()) {
                            Text("Audit trail (${auditEntries.size}):", style = MaterialTheme.typography.labelSmall)
                            auditEntries.forEach { entry ->
                                Text(
                                    "• ${entry.fromStatus} → ${entry.toStatus} (${formatTimestamp(entry.createdAt)})",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (status == ReportStatus.OPEN) {
                                SecondaryPillButton("Mark reviewing") {
                                    onUpdateReport(report.id, ReportStatus.REVIEWING, report.resolutionNotes) { res ->
                                        isError = res is ValidationResult.Error
                                        statusMsg = if (res is ValidationResult.Error) res.message else "Report marked reviewing."
                                    }
                                }
                            }
                            if (status == ReportStatus.OPEN || status == ReportStatus.REVIEWING) {
                                PrimaryPillButton("Resolve", onClick = { pendingResolution = report to ReportStatus.RESOLVED })
                                DangerPillButton("Dismiss", onClick = { pendingResolution = report to ReportStatus.DISMISSED })
                            }
                        }
                    }
                }
            }
        }
    }

    pendingResolution?.let { (report, targetStatus) ->
        var notes by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingResolution = null },
            containerColor = SurfaceCard,
            title = { Text("${targetStatus.label} report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it; err = "" },
                        label = { Text("Required resolution notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (err.isNotEmpty()) NoticeBanner(err, tone = NoticeTone.ERROR)
                }
            },
            confirmButton = {
                PrimaryPillButton(targetStatus.label, onClick = {
                    if (notes.isBlank()) {
                        err = "Resolution notes are required."
                        return@PrimaryPillButton
                    }
                    onUpdateReport(report.id, targetStatus, notes) { res ->
                        if (res is ValidationResult.Error) {
                            err = res.message
                        } else {
                            isError = false
                            statusMsg = "Report ${targetStatus.label.lowercase()}."
                            pendingResolution = null
                        }
                    }
                })
            },
            dismissButton = {
                TextButton(onClick = { pendingResolution = null }) { Text("Cancel", color = Gold) }
            },
        )
    }
}
