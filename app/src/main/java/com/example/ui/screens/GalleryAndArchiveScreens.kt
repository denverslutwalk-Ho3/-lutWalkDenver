package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConstants
import com.example.data.BUNDLED_ARCHIVE_COLLECTION
import com.example.data.BUNDLED_ZINE_PDFS
import com.example.data.GalleryAssetEntity
import com.example.data.isPdfAsset
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.viewFileIntent
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.SurfaceGlass
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityGalleryScreen(
    assets: List<GalleryAssetEntity>,
    onNavigate: (AppRoute) -> Unit,
) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community",
                title = "Member space and collective care.",
                subtitle = "Share updates on the bulletin, coordinate on the calendar, and stay in conversation with the wider organizing circle.",
                actions = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryPillButton("Open the bulletin", onClick = { onNavigate(AppRoute.Bulletin) })
                        SecondaryPillButton("Open member chat", onClick = { onNavigate(AppRoute.Chat) })
                    }
                },
            )

            FeaturedCard {
                Text("SHARED GALLERY", style = MaterialTheme.typography.headlineMedium)
                if (assets.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Collections,
                        title = "No shared photos yet",
                        message = "Organizers can upload community gallery items from the admin Archive tab.",
                    )
                } else {
                    assets.forEach { asset ->
                        GalleryAssetCard(asset = asset, onOpenPdf = null)
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveScreen(
    uploadedAssets: List<GalleryAssetEntity>,
    getBundledZineUri: suspend (String) -> Uri,
    getLocalFileUri: (String) -> Uri?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val grouped = remember(uploadedAssets) {
        uploadedAssets.groupBy { it.category.lowercase() }
    }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Archive",
                title = "History in motion.",
                subtitle = "Posters, photographs, and zines that trace the growth of SlutWalk Denver over time.",
            )

            FeaturedCard {
                Text("FROM THE COLLECTION", style = MaterialTheme.typography.headlineMedium)
                BUNDLED_ARCHIVE_COLLECTION.forEach { item ->
                    val resId = remember(item.drawableName) {
                        context.resources.getIdentifier(item.drawableName, "drawable", context.packageName)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = SurfaceGlass,
                        border = BorderStroke(1.dp, LineSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            if (resId != 0) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = item.altText,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(260.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                )
                            }
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                EyebrowText(item.category)
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(item.caption, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            FeaturedCard {
                Text("ARCHIVED ZINE PDFS", style = MaterialTheme.typography.headlineMedium)
                BUNDLED_ZINE_PDFS.forEach { zine ->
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
                            Text(zine.title, style = MaterialTheme.typography.titleMedium, color = Gold)
                            Text(zine.description, style = MaterialTheme.typography.bodyMedium)
                            SecondaryPillButton(
                                text = "Open PDF",
                                icon = Icons.Filled.PictureAsPdf,
                                onClick = {
                                    scope.launch {
                                        val uri = getBundledZineUri(zine.assetFileName)
                                        viewFileIntent(context, uri, "application/pdf")
                                    }
                                },
                            )
                        }
                    }
                }
            }

            FeaturedCard {
                Text("UPLOADED ARCHIVE ITEMS", style = MaterialTheme.typography.headlineMedium)
                AppConstants.ARCHIVE_CATEGORIES.forEach { category ->
                    val items = grouped[category].orEmpty()
                    Text(
                        category.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleLarge,
                        color = Gold,
                    )
                    if (items.isEmpty()) {
                        Text(
                            "No uploaded items in this collection yet.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        items.forEach { asset ->
                            GalleryAssetCard(
                                asset = asset,
                                onOpenPdf = {
                                    getLocalFileUri(asset.fileUri)?.let { uri ->
                                        viewFileIntent(context, uri, "application/pdf")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryAssetCard(
    asset: GalleryAssetEntity,
    onOpenPdf: (() -> Unit)?,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = SurfaceGlass,
        border = BorderStroke(1.dp, LineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isPdfAsset(asset.contentType, asset.fileUri)) {
                SecondaryPillButton(
                    text = "Open PDF: ${asset.title}",
                    icon = Icons.Filled.PictureAsPdf,
                    onClick = { onOpenPdf?.invoke() },
                )
            } else {
                AsyncImage(
                    model = asset.fileUri,
                    contentDescription = asset.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(MaterialTheme.shapes.small),
                )
            }
            EyebrowText(asset.category)
            Text(asset.title, style = MaterialTheme.typography.titleMedium)
            if (asset.description.isNotBlank()) {
                Text(asset.description, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
