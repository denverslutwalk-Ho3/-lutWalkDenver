package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConstants
import com.example.data.ProductEntity
import com.example.data.formatPriceCents
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.openExternalUrl
import com.example.ui.components.sendEmailIntent
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopScreen(
    products: List<ProductEntity>,
    onNavigate: (AppRoute) -> Unit,
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("all") }
    var selectedProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val visible = remember(products, category) {
        products.filter { category == "all" || it.category == category }
    }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community store",
                title = "Support the work through education and merch.",
                subtitle = "Zine PDFs are available when you donate to Rouge Support Network, our non-profit partner. Every contribution supports survivor care.",
                actions = {
                    PrimaryPillButton("Open donation page", onClick = { onNavigate(AppRoute.Donate) })
                },
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (listOf("all") + AppConstants.PRODUCT_CATEGORIES).forEach { opt ->
                    FilterChip(
                        selected = category == opt,
                        onClick = { category = opt },
                        label = { Text(opt.replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Magenta,
                            selectedLabelColor = Cream,
                        ),
                    )
                }
            }

            FeaturedCard {
                Text("ITEMS", style = MaterialTheme.typography.headlineMedium)
                if (visible.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Storefront,
                        title = "No items in this category yet",
                        message = "Organizers add store items and zines from the admin dashboard.",
                    )
                } else {
                    visible.forEach { product ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = SurfaceGlass,
                            border = BorderStroke(1.dp, LineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedProduct = product },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!product.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = product.imageUri,
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(MaterialTheme.shapes.small),
                                    )
                                }
                                EyebrowText(product.category)
                                Text(product.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    formatPriceCents(product.priceCents),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Gold,
                                )
                                if (product.category == "zines") {
                                    PrimaryPillButton(
                                        text = "Donate to download PDF",
                                        icon = Icons.Filled.OpenInNew,
                                        onClick = { openExternalUrl(context, AppConstants.DONATE_URL) },
                                    )
                                } else {
                                    Text("Contact an organizer to order.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            FeaturedCard {
                Text("ZINES AND SUBMISSIONS", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Printed copies and zine submissions are coordinated by organizers. Email ${AppConstants.CONTACT_EMAIL} to submit work or request a print copy.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryPillButton("Browse the archive", onClick = { onNavigate(AppRoute.Archive) })
                    SecondaryPillButton(
                        "Email organizers",
                        onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL, "Zine inquiry") },
                    )
                }
            }
        }
    }

    selectedProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { selectedProduct = null },
            containerColor = SurfaceCard,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EyebrowText(product.category)
                    Text(product.name, style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!product.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = product.imageUri,
                            contentDescription = product.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                    }
                    Text(formatPriceCents(product.priceCents), style = MaterialTheme.typography.titleMedium, color = Gold)
                    if (product.description.isNotBlank()) Text(product.description, style = MaterialTheme.typography.bodyMedium)
                    if (product.category == "zines") {
                        PrimaryPillButton(
                            text = "Donate to download PDF",
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openExternalUrl(context, AppConstants.DONATE_URL) },
                        )
                    } else {
                        Text("Contact an organizer to order this item.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedProduct = null }) { Text("Close", color = Gold) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonateScreen(onNavigate: (AppRoute) -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Support and care",
                title = "Support practical care for people and communities.",
                subtitle = "Donations go to Rouge Support Network, our non-profit partner, and support survivor care and SlutWalk Denver organizing.",
                actions = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, androidx.compose.ui.Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryPillButton(
                            text = "Donate to Rouge Support Network",
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openExternalUrl(context, AppConstants.DONATE_URL) },
                            tag = "donate_external_button",
                        )
                        SecondaryPillButton("See the store", onClick = { onNavigate(AppRoute.Shop) })
                    }
                },
            )

            FeaturedCard {
                Text("OTHER WAYS TO HELP", style = MaterialTheme.typography.headlineMedium)
                SecondaryPillButton("Volunteer with the collective", onClick = { onNavigate(AppRoute.Care) })
                SecondaryPillButton("Offer mutual aid on the bulletin", onClick = { onNavigate(AppRoute.Bulletin) })
                SecondaryPillButton("Submit or request a zine", onClick = { onNavigate(AppRoute.Shop) })
                SecondaryPillButton(
                    "Email ${AppConstants.CONTACT_EMAIL}",
                    onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL) },
                )
            }
        }
    }
}
