package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EventEntity
import com.example.data.SessionState
import com.example.data.eventToGoogleCalendarUrl
import com.example.data.todayInDenver
import com.example.ui.components.CenteredPageColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeaturedCard
import com.example.ui.components.HeroSection
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.openExternalUrl
import com.example.ui.components.shareFileIntent
import com.example.ui.theme.Cream
import com.example.ui.theme.Gold
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.MutedCream
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceGlass
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val DAY_LABELS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    events: List<EventEntity>,
    session: SessionState,
    onRsvp: (String, () -> Unit) -> Unit,
    getShareableIcsUri: suspend (EventEntity) -> Uri,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { todayInDenver() }
    var visibleMonth by remember { mutableStateOf(YearMonth.of(today.year, today.month)) }
    var selectedEvent by remember { mutableStateOf<EventEntity?>(null) }

    val monthEvents = remember(events, visibleMonth) {
        events.filter { event ->
            val parts = event.date.split("-")
            parts.size == 3 && parts[0].toIntOrNull() == visibleMonth.year &&
                parts[1].toIntOrNull() == visibleMonth.monthValue
        }
    }
    val eventsByDay = remember(monthEvents) {
        monthEvents.groupBy { it.date.split("-").getOrNull(2)?.toIntOrNull() ?: -1 }
    }
    val upcoming = remember(events, today) {
        val todayIso = today.toString()
        events.filter { it.date >= todayIso }.take(6)
    }

    val firstDayOfWeek = visibleMonth.atDay(1).dayOfWeek.value % 7 // Sun = 0
    val daysInMonth = visibleMonth.lengthOfMonth()
    val cells: List<Int?> = buildList {
        repeat(firstDayOfWeek) { add(null) }
        for (d in 1..daysInMonth) add(d)
        while (size % 7 != 0) add(null)
    }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        CenteredPageColumn {
            HeroSection(
                eyebrow = "Community calendar",
                title = "Meetings, workshops, rallies, and volunteer shifts.",
                subtitle = "Select a date to see details, RSVP, or add the event to your own calendar.",
            )

            FeaturedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                        modifier = Modifier.testTag("calendar_prev_month"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = Cream,
                        )
                    }
                    Text(
                        text = "${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${visibleMonth.year}".uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(
                        onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                        modifier = Modifier.testTag("calendar_next_month"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = Cream,
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    DAY_LABELS.forEach { day ->
                        Text(
                            text = day.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedCream,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        )
                    }
                }

                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        week.forEach { day ->
                            if (day == null) {
                                Box(modifier = Modifier.weight(1f).heightIn(min = 52.dp))
                            } else {
                                val isToday = visibleMonth.year == today.year &&
                                    visibleMonth.monthValue == today.monthValue &&
                                    day == today.dayOfMonth
                                val dayEvents = eventsByDay[day].orEmpty()
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SurfaceGlass)
                                        .border(
                                            1.dp,
                                            if (isToday) Gold else LineSubtle,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .clickable(enabled = dayEvents.isNotEmpty()) {
                                            selectedEvent = dayEvents.first()
                                        }
                                        .padding(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isToday) Gold else Cream,
                                    )
                                    dayEvents.take(2).forEach { ev ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Magenta)
                                                .padding(horizontal = 3.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = ev.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Cream,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FeaturedCard {
                Text("UPCOMING EVENTS", style = MaterialTheme.typography.headlineMedium)
                if (upcoming.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.CalendarMonth,
                        title = "No upcoming events yet",
                        message = "Organizers can add events from the admin dashboard.",
                    )
                } else {
                    upcoming.forEach { ev ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = SurfaceGlass,
                            border = BorderStroke(1.dp, LineSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedEvent = ev },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EyebrowText(ev.date)
                                    if (ev.archived) StatusBadge("Archived")
                                }
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = Gold)
                                Text(
                                    listOf(ev.time, ev.location).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedEvent?.let { event ->
        val alreadyAttending = if (session.isAdmin) event.adminRsvp else event.memberRsvp
        AlertDialog(
            onDismissRequest = { selectedEvent = null },
            containerColor = SurfaceCard,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EyebrowText(event.date)
                    Text(event.title, style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (event.time.isNotBlank()) Text("Time: ${event.time}", style = MaterialTheme.typography.bodyLarge)
                    if (event.location.isNotBlank()) Text("Location: ${event.location}", style = MaterialTheme.typography.bodyLarge)
                    if (event.description.isNotBlank()) Text(event.description, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Calendar exports use all-day dates in America/Denver.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrimaryPillButton(
                            text = if (alreadyAttending) "You're attending" else "RSVP",
                            enabled = !alreadyAttending,
                            onClick = {
                                onRsvp(event.id) {
                                    selectedEvent = if (session.isAdmin) event.copy(adminRsvp = true)
                                    else event.copy(memberRsvp = true)
                                }
                            },
                            tag = "event_rsvp_button",
                        )
                        SecondaryPillButton(
                            text = "Export .ics",
                            icon = Icons.Filled.Share,
                            onClick = {
                                scope.launch {
                                    val uri = getShareableIcsUri(event)
                                    shareFileIntent(context, uri, "text/calendar", "Share calendar event")
                                }
                            },
                        )
                        SecondaryPillButton(
                            text = "Google Calendar",
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openExternalUrl(context, eventToGoogleCalendarUrl(event)) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedEvent = null }) { Text("Close", color = Gold) }
            },
        )
    }
}
