package com.joybeat.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.LogEntry
import com.joybeat.companion.data.model.LogFilter
import com.joybeat.companion.data.model.LogSeverity
import com.joybeat.companion.data.model.formatDurationShort
import com.joybeat.companion.ui.theme.JoybeatColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogSection(
    logs: List<LogEntry>,
    activeFilter: LogFilter,
    lastPurgedCount: Int,
    onFilterSelected: (LogFilter) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors
    val formatter = remember { SimpleDateFormat("dd MMM · HH:mm:ss", Locale.getDefault()) }
    val filtered = remember(logs, activeFilter) {
        when (activeFilter) {
            LogFilter.ALL -> logs
            LogFilter.CONNECTION -> logs.filter {
                it.severity == LogSeverity.CONNECTED || it.severity == LogSeverity.DISCONNECTED
            }
            LogFilter.SCAN -> logs.filter { it.severity == LogSeverity.SCAN }
            LogFilter.UNKNOWN -> logs.filter { it.severity == LogSeverity.UNKNOWN }
            LogFilter.SYSTEM -> logs.filter {
                it.severity == LogSeverity.INFO || it.severity == LogSeverity.PERMISSION
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Synced activity log",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "48-hour auto-delete active · ${logs.size} kept" +
                        if (lastPurgedCount > 0) " · $lastPurgedCount purged" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium,
                color = if (logs.isNotEmpty()) palette.teal else palette.textMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = logs.isNotEmpty(), onClick = onClearLogs)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) palette.onTeal else palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.teal else palette.surface)
                        .border(1.dp, if (selected) palette.teal else palette.glassBorder, RoundedCornerShape(10.dp))
                        .clickable { onFilterSelected(filter) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No events in this filter yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.take(30).forEach { entry ->
                    LogCard(entry = entry, timeLabel = formatter.format(Date(entry.timestampMs)))
                }
            }
        }
    }
}

@Composable
private fun LogCard(
    entry: LogEntry,
    timeLabel: String
) {
    val palette = JoybeatColors
    val badgeColor = when (entry.severity) {
        LogSeverity.CONNECTED -> palette.green
        LogSeverity.DISCONNECTED -> palette.coral
        LogSeverity.SCAN -> palette.cyan
        LogSeverity.PERMISSION -> palette.amber
        LogSeverity.UNKNOWN -> palette.coral
        LogSeverity.INFO -> palette.textSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.severity.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
                Text(
                    text = entry.deviceName,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
            }

            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        Text(
            text = entry.detail,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        if (entry.sessionDurationMs != null || entry.disconnectReason != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                entry.sessionDurationMs?.let {
                    Text(
                        text = "Duration: ${formatDurationShort(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.teal
                    )
                }
                entry.disconnectReason?.let {
                    Text(
                        text = "Reason: ${it.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.amber
                    )
                }
            }
        }
    }
}
