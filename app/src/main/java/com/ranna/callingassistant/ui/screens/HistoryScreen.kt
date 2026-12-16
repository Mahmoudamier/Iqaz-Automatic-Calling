package com.ranna.callingassistant.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.localizeHistoryText
import com.ranna.callingassistant.i18n.localized
import com.ranna.callingassistant.ui.components.ContactAvatar
import com.ranna.callingassistant.ui.components.EmptyState
import com.ranna.callingassistant.ui.components.OutcomeChip
import com.ranna.callingassistant.ui.components.SectionHeader
import com.ranna.callingassistant.util.TimeFormat
import java.time.LocalDate

@Composable
fun HistoryScreen(
    history: List<CallHistoryEntry>,
    onClearHistory: () -> Unit,
    contentPadding: PaddingValues,
) {
    val s = LocalStrings.current
    val hs = s.history
    var showClearDialog by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val todayEntries = remember(history, today) {
        history.filter { TimeFormat.dateOf(it.startedAt) == today }
    }
    val groups = remember(history) {
        history.groupBy { TimeFormat.dateOf(it.startedAt) }.toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "history_header") {
            SectionHeader(
                title = hs.title,
                subtitle = hs.subtitle,
                trailing = if (history.isNotEmpty()) {
                    {
                        TextButton(onClick = { showClearDialog = true }) {
                            Text(hs.clear, color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    null
                },
            )
        }

        item(key = "today_summary") {
            TodaySummaryCard(entries = todayEntries)
        }

        if (history.isEmpty()) {
            item(key = "history_empty") {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = hs.emptyTitle,
                    message = hs.emptyMessage,
                )
            }
        } else {
            groups.forEach { (date, entries) ->
                item(key = "day_header_$date") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 2.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = TimeFormat.dayLabel(
                                date = date,
                                today = today,
                                todayLabel = s.time.today,
                                yesterdayLabel = s.time.yesterday,
                                locale = s.language.toLocale(),
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (entries.size == 1) hs.attemptOne else fmt(hs.attemptMany, entries.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(entries, key = { it.id }) { entry ->
                    HistoryRow(entry = entry)
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(hs.clearDialogTitle) },
            text = { Text(hs.clearDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                ) {
                    Text(hs.clearConfirm, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(s.common.cancel) }
            },
        )
    }
}

@Composable
private fun TodaySummaryCard(entries: List<CallHistoryEntry>) {
    val hs = LocalStrings.current.history
    val answered = entries.count { it.outcome == CallOutcome.ANSWERED }
    val noAnswer = entries.count { it.outcome == CallOutcome.NO_ANSWER }
    val failed = entries.count { it.outcome == CallOutcome.FAILED }
    val talkSeconds = entries.sumOf { it.talkDurationSeconds }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hs.todayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (entries.isEmpty()) {
                            hs.todayEmpty
                        } else {
                            fmt(hs.totalTalk, TimeFormat.formatDuration(talkSeconds))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = "${entries.size}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.PhoneInTalk,
                    label = hs.statAttempts,
                    value = entries.size.toString(),
                    tint = MaterialTheme.colorScheme.primary,
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.CheckCircle,
                    label = hs.statAnswered,
                    value = answered.toString(),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Schedule,
                    label = hs.statNoAnswer,
                    value = noAnswer.toString(),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                StatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ErrorOutline,
                    label = hs.statFailed,
                    value = failed.toString(),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRow(entry: CallHistoryEntry) {
    val s = LocalStrings.current
    val hs = s.history
    val detail = when (entry.outcome) {
        CallOutcome.ANSWERED -> fmt(hs.detailTalk, TimeFormat.formatDuration(entry.talkDurationSeconds))
        CallOutcome.NO_ANSWER -> if (entry.ringDurationSeconds > 0) {
            fmt(hs.detailRang, entry.ringDurationSeconds)
        } else {
            ""
        }
        CallOutcome.FAILED -> hs.detailNotCompleted
        CallOutcome.CANCELLED -> if (entry.ringDurationSeconds > 0) {
            fmt(hs.detailEndedAfter, entry.ringDurationSeconds)
        } else {
            hs.detailEndedBefore
        }
    }
    val detailLine = when (entry.outcome) {
        CallOutcome.ANSWERED -> localizeHistoryText(entry.note, s)
        else -> localizeHistoryText(entry.reason, s) ?: localizeHistoryText(entry.note, s)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ContactAvatar(name = entry.contactName, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.contactName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = TimeFormat.formatTimeOfDay(
                            epochMillis = entry.startedAt,
                            locale = s.language.toLocale(),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = entry.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutcomeChip(outcome = entry.outcome)
                    Surface(
                        shape = CircleShape,
                        color = if (entry.mode == CallingMode.FULL) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (entry.mode == CallingMode.FULL) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Text(
                            text = entry.mode.localized(s),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    if (detail.isNotEmpty()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (!detailLine.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
