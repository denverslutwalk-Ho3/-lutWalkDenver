package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.SecondaryPillButton
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.Gold

@Composable
fun CareScreen(onNavigate: (AppRoute) -> Unit) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community care",
                title = "Organize, learn, and care.",
                subtitle = "Ways to get involved, learn together, preserve our history, and ask for or offer support.",
            )

            CareSectionCard(
                heading = "GET INVOLVED",
                items = listOf(
                    Triple("Announcements and requests", "Read updates, post a need, or offer support to another member.", "Open the bulletin" to AppRoute.Bulletin),
                    Triple("Events and volunteer shifts", "See what is coming up and RSVP so organizers can plan.", "Open the calendar" to AppRoute.Calendar),
                    Triple("Coordinate in real time", "Use member chat for logistics, safety, and planning.", "Open member chat" to AppRoute.Chat),
                ),
                onNavigate = onNavigate,
            )

            CareSectionCard(
                heading = "LEARN AND PRESERVE",
                items = listOf(
                    Triple("Zines", "Self-published work with stories, art, and analysis from the community.", "Browse zines" to AppRoute.Shop),
                    Triple("Archive", "Flyers, photographs, and posters from past actions and events.", "Explore the archive" to AppRoute.Archive),
                    Triple("Gallery", "Photos and materials shared by members.", "View the gallery" to AppRoute.Community),
                ),
                onNavigate = onNavigate,
            )

            CareSectionCard(
                heading = "WHERE TO START",
                items = listOf(
                    Triple("Ask for or offer mutual aid", "Post a request or an offer on the bulletin: rides, food, supplies, childcare, or a listening ear.", "Go to the bulletin" to AppRoute.Bulletin),
                    Triple("Talk with the AI assistant", "A one-on-one peer-support assistant separate from the member chat room.", "Open AI assistant" to AppRoute.AiChat),
                    Triple("Community agreement", "Read and accept the shared expectations that keep this member space safe.", "Read agreement" to AppRoute.Agreement),
                ),
                onNavigate = onNavigate,
            )

            FeaturedCard {
                Text("PRIVACY AND CONFIDENTIALITY", style = MaterialTheme.typography.headlineMedium)
                BulletItem("Member pages are only visible after sign-in.")
                BulletItem("Chat messages are encrypted with AES-256-GCM before storage, using a shared room key (not end-to-end encrypted).")
                BulletItem("Share someone else's story only with their consent.")
                BulletItem("Use the bulletin to ask for help without sharing more than you want to.")
                Text(
                    text = "In an emergency, contact local emergency services. This app is not a crisis service and cannot respond in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun CareSectionCard(
    heading: String,
    items: List<Triple<String, String, Pair<String, AppRoute>>>,
    onNavigate: (AppRoute) -> Unit,
) {
    FeaturedCard {
        Text(heading, style = MaterialTheme.typography.headlineMedium)
        items.forEach { (title, copy, action) ->
            FeaturedCard {
                Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Gold)
                Text(copy, style = MaterialTheme.typography.bodyMedium)
                SecondaryPillButton(text = action.first, onClick = { onNavigate(action.second) })
            }
        }
    }
}

@Composable
fun BulletItem(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("•  $text", style = MaterialTheme.typography.bodyMedium)
    }
}
