package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.AgreementAcceptanceEntity
import com.example.data.AppConstants
import com.example.data.formatTimestamp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PrimaryPillButton
import com.example.ui.theme.Gold

@Composable
fun CommunityAgreementScreen(
    latestAcceptance: AgreementAcceptanceEntity?,
    onAccept: (() -> Unit) -> Unit,
) {
    var justAccepted by remember { mutableStateOf(false) }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Shared expectations",
                title = "Community agreement.",
                subtitle = "Read and accept the expectations that help keep this member space safe.",
            )

            FeaturedCard {
                Text("OUR AGREEMENT", style = MaterialTheme.typography.headlineMedium)
                AppConstants.COMMUNITY_AGREEMENT_ITEMS.forEachIndexed { index, item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "${index + 1}.",
                            style = MaterialTheme.typography.titleSmall,
                            color = Gold,
                        )
                        Text(item, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(
                    "This agreement records only the member/admin role, version (${AppConstants.AGREEMENT_VERSION}), and acceptance time. It does not create a public profile.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (latestAcceptance != null || justAccepted) {
                    NoticeBanner(
                        "Community agreement accepted" +
                            (latestAcceptance?.let { " (${it.role} · ${formatTimestamp(it.acceptedAt)})." } ?: "."),
                    )
                }
                PrimaryPillButton(
                    text = if (latestAcceptance != null || justAccepted) "Agreement accepted" else "Accept community agreement",
                    icon = if (latestAcceptance != null || justAccepted) Icons.Filled.CheckCircle else null,
                    enabled = latestAcceptance == null && !justAccepted,
                    onClick = { onAccept { justAccepted = true } },
                    tag = "accept_agreement_button",
                )
            }
        }
    }
}
