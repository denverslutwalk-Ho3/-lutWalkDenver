package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppConstants
import com.example.data.SessionState
import com.example.ui.components.CenteredPageColumn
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
import com.example.ui.theme.MutedCream
import com.example.ui.theme.SurfaceGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    session: SessionState,
    onNavigate: (AppRoute) -> Unit,
) {
    val context = LocalContext.current
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community hub",
                title = "\$lutWalk Denver is a living collective.",
                subtitle = "A survivor-led space for organizing, education, care, and mutual aid in Denver. Member pages are private. Public pages are open to everyone.",
                actions = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.slutwalk_logo),
                            contentDescription = "SlutWalk Denver logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (session.isAuthenticated) {
                                PrimaryPillButton(
                                    text = "Open community hub",
                                    onClick = { onNavigate(AppRoute.Community) },
                                    tag = "home_community_button",
                                )
                            } else {
                                PrimaryPillButton(
                                    text = "Member sign in",
                                    onClick = { onNavigate(AppRoute.Login) },
                                    tag = "home_login_button",
                                )
                            }
                            SecondaryPillButton(
                                text = "About the collective",
                                onClick = { onNavigate(AppRoute.About) },
                                tag = "home_about_button",
                            )
                        }
                    }
                },
            )

            FeaturedCard {
                Text(
                    text = "WHAT YOU WILL FIND HERE",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SurfaceGlass,
                    border = BorderStroke(1.dp, LineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_care_card")
                        .clickable { onNavigate(AppRoute.Care) },
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Filled.VolunteerActivism,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "CARE, ORGANIZING, AND EDUCATION",
                                style = MaterialTheme.typography.titleMedium,
                                color = Gold,
                            )
                            Text(
                                text = "Get involved, learn together, and ask for or offer support.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = SurfaceGlass,
                    border = BorderStroke(1.dp, LineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_calendar_card")
                        .clickable { onNavigate(AppRoute.Calendar) },
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "CALENDAR",
                                style = MaterialTheme.typography.titleMedium,
                                color = Gold,
                            )
                            Text(
                                text = "Meetings, workshops, rallies, and volunteer shifts.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            FeaturedCard {
                Text(
                    text = "HOW MEMBER ACCESS WORKS",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "There is one shared member password. Ask an organizer for it, then sign in once and your session stays active for 30 days. Organizers sign in separately to manage events, posts, and the archive.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryPillButton(
                        text = "Support the work",
                        onClick = { onNavigate(AppRoute.Donate) },
                        tag = "home_donate_button",
                    )
                    SecondaryPillButton(
                        text = "Visit the store",
                        onClick = { onNavigate(AppRoute.Shop) },
                        tag = "home_shop_button",
                    )
                    SecondaryPillButton(
                        text = "Explore archive",
                        onClick = { onNavigate(AppRoute.Archive) },
                        tag = "home_archive_button",
                    )
                }
            }

            // Footer mirroring app/components/Footer.tsx
            HorizontalDivider(color = LineSubtle)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CONTACT US", style = MaterialTheme.typography.labelSmall)
                TextButton(
                    onClick = { sendEmailIntent(context, AppConstants.CONTACT_EMAIL) },
                    modifier = Modifier.testTag("footer_email_button"),
                ) {
                    Text(AppConstants.CONTACT_EMAIL, color = Gold)
                }
                Text("FOLLOW US", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { openExternalUrl(context, AppConstants.SOCIAL_X) }) {
                        Text("X", color = MutedCream)
                    }
                    TextButton(onClick = { openExternalUrl(context, AppConstants.SOCIAL_INSTAGRAM) }) {
                        Text("Instagram", color = MutedCream)
                    }
                    TextButton(onClick = { openExternalUrl(context, AppConstants.SOCIAL_MASTODON) }) {
                        Text("Mastodon", color = MutedCream)
                    }
                }
                Text("LEGAL", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onNavigate(AppRoute.Privacy) }) {
                        Text("Privacy Policy", color = MutedCream)
                    }
                    TextButton(onClick = { onNavigate(AppRoute.Terms) }) {
                        Text("Terms of Service", color = MutedCream)
                    }
                    TextButton(onClick = { onNavigate(AppRoute.Accessibility) }) {
                        Text("Accessibility", color = MutedCream)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "© 2026 SlutWalk Denver. All rights reserved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cream.copy(alpha = 0.65f),
                )
            }
        }
    }
}
