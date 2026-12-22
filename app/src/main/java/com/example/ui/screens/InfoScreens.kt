package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AppConstants
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.sendEmailIntent
import com.example.ui.navigation.AppRoute

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(onNavigate: (AppRoute) -> Unit) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "About",
                title = "Roots, purpose, and future direction.",
                subtitle = "SlutWalk Denver is a survivor-led collective organizing around sex worker rights, safety, visibility, solidarity, and public accountability.",
            )
            FeaturedCard {
                Text("WHAT THIS MOVEMENT STANDS FOR", style = MaterialTheme.typography.headlineMedium)
                Text("We build community through care, direct action, education, and media that reflects lived experience rather than shame or blame.", style = MaterialTheme.typography.bodyMedium)
                BulletItem("Bodily autonomy, ongoing consent, and freedom from coercion.")
                BulletItem("Safety and dignity for sex workers and survivors.")
                BulletItem("Mutual aid and shared resources over charity.")
                BulletItem("Public accountability for people and institutions that cause harm.")
            }
            FeaturedCard {
                Text("GET INVOLVED", style = MaterialTheme.typography.headlineMedium)
                Text("Member pages are private. Ask an organizer for the shared member password, then sign in to post on the bulletin, join the chat, and see the calendar.", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryPillButton("Member sign in", onClick = { onNavigate(AppRoute.Login) })
                    SecondaryPillButton("See ways to help", onClick = { onNavigate(AppRoute.Care) })
                    SecondaryPillButton("Support the work", onClick = { onNavigate(AppRoute.Donate) })
                }
            }
        }
    }
}

@Composable
fun PrivacyScreen() {
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Legal",
                title = "Privacy Policy",
                subtitle = "What this app stores, and what it does not.",
            )
            FeaturedCard {
                Text("WHAT WE COLLECT", style = MaterialTheme.typography.headlineMedium)
                BulletItem("Session state: stored locally in Android DataStore. Member sessions last 30 days and organizer sessions last 8 hours.")
                BulletItem("Local community data: bulletin posts, replies, chat messages, events, RSVPs, products, gallery metadata, and reports are stored locally on-device in Room SQLite in this standalone Android rewrite.")
                BulletItem("AI assistant messages: if you configure MISTRAL_API_KEY and use the AI assistant, submitted text is sent over HTTPS to Mistral AI to generate a reply. Those conversations stay in memory only and are not saved to Room.")
                BulletItem("Sign-in rate limiting: up to 10 attempts per role in a 15-minute window are tracked locally in DataStore.")
                BulletItem("No analytics, advertising, or tracking SDKs are included.")
                Text("WHAT IS NOT END-TO-END ENCRYPTED", style = MaterialTheme.typography.titleLarge)
                Text("Member chat messages are encrypted with AES-256-GCM using a shared room key. This protects stored message payloads from casual inspection, but it is not end-to-end encryption.", style = MaterialTheme.typography.bodyMedium)
                Text("CONTACT", style = MaterialTheme.typography.titleLarge)
                SecondaryPillButton("Email ${AppConstants.CONTACT_EMAIL}", onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL) })
            }
        }
    }
}

@Composable
fun TermsScreen() {
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Legal",
                title = "Terms of Service",
                subtitle = "Ground rules for using this community hub.",
            )
            FeaturedCard {
                Text("USING THIS HUB", style = MaterialTheme.typography.headlineMedium)
                Text("Member pages are for people who have been given the shared member password by an organizer. Do not share that password publicly, and do not post someone else's private information without their consent.", style = MaterialTheme.typography.bodyMedium)
                Text("COMMUNITY CONDUCT", style = MaterialTheme.typography.titleLarge)
                BulletItem("No harassment, threats, or targeted abuse.")
                BulletItem("No sharing another person's story, image, or location without consent.")
                BulletItem("No spam, advertising, or content that breaks the law.")
                BulletItem("Organizers may remove posts or entries that break these rules.")
                Text("NO WARRANTY", style = MaterialTheme.typography.titleLarge)
                Text("This hub is run by volunteers and is provided as-is. It is not a crisis or medical service. In an emergency, contact local emergency services.", style = MaterialTheme.typography.bodyMedium)
                SecondaryPillButton("Email ${AppConstants.CONTACT_EMAIL}", onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL) })
            }
        }
    }
}

@Composable
fun AccessibilityScreen() {
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Accessibility",
                title = "Accessibility Statement",
                subtitle = "Our commitment to inclusive access.",
            )
            FeaturedCard {
                Text("OUR COMMITMENT", style = MaterialTheme.typography.headlineMedium)
                Text("We aim to meet WCAG 2.1 Level AA and Android accessibility best practices. This is ongoing work, not a finished claim.", style = MaterialTheme.typography.bodyMedium)
                BulletItem("Minimum 48dp touch targets on all interactive controls.")
                BulletItem("Scalable typography using sp units.")
                BulletItem("Content descriptions on icons and images for TalkBack.")
                BulletItem("Adaptive layouts for phones, foldables, and tablets.")
                Text("KNOWN LIMITATIONS", style = MaterialTheme.typography.titleLarge)
                Text("Some archived PDFs were not created with accessibility tagging in mind. If you need an accessible version of a document, email us and we will provide one.", style = MaterialTheme.typography.bodyMedium)
                SecondaryPillButton("Report a barrier (${AppConstants.CONTACT_EMAIL})", onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL, "Accessibility feedback") })
            }
        }
    }
}
