package com.joybeat.companion.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.HourlyActivityPoint
import com.joybeat.companion.ui.theme.JoybeatColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Real-time 24-hour Activity & Volume Telemetry graph advancing on the 15s system clock tick
 * and ON_RESUME sync. Plots hourly connected activity bars and volume % line with axis labels.
 */
@Composable
fun ActivityTimelineGraph(
    points: List<HourlyActivityPoint>,
    lastTickEpochMs: Long,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors
    val now = LocalTime.now()
    val currentHour = now.hour
    val clockLabel = now.format(DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault()))
    val maxTicks = (points.maxOfOrNull { it.connectedTicks } ?: 0).coerceAtLeast(4)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "24-hour activity",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Synced $clockLabel",
                style = MaterialTheme.typography.labelSmall,
                color = palette.teal
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val w = size.width
            val h = size.height
            val bottomY = h - 8.dp.toPx()
            val usableH = bottomY - 10.dp.toPx()
            val colW = w / 24f
            val barW = (colW * 0.56f).coerceAtLeast(3.dp.toPx())

            // Midline guide
            drawLine(
                color = palette.glassBorder.copy(alpha = 0.6f),
                start = Offset(0f, bottomY - usableH * 0.5f),
                end = Offset(w, bottomY - usableH * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            // Activity bars per hour
            val volPath = Path()
            var hasVolPoint = false
            points.forEachIndexed { idx, p ->
                val xCenter = idx * colW + colW / 2f
                val ratio = (p.connectedTicks.toFloat() / maxTicks.toFloat()).coerceIn(0f, 1f)
                val barH = if (p.connectedTicks > 0) (ratio * usableH).coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                val color = when {
                    p.connectedTicks > 0 && p.primaryDeviceId != null -> Color(p.primaryDeviceId.accentHex).copy(alpha = 0.72f)
                    idx == currentHour -> palette.teal.copy(alpha = 0.45f)
                    else -> palette.glassBorder.copy(alpha = 0.5f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(xCenter - barW / 2f, bottomY - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )

                if (p.lastVolumePercent > 0) {
                    val vy = bottomY - (p.lastVolumePercent / 100f) * usableH
                    if (!hasVolPoint) {
                        volPath.moveTo(xCenter, vy)
                        hasVolPoint = true
                    } else {
                        volPath.lineTo(xCenter, vy)
                    }
                }
            }

            if (hasVolPoint) {
                drawPath(
                    path = volPath,
                    color = palette.amber,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Current-time vertical marker
            val nowX = (currentHour + now.minute / 60f) * colW
            drawLine(
                color = palette.teal,
                start = Offset(nowX, 2.dp.toPx()),
                end = Offset(nowX, bottomY),
                strokeWidth = 1.5.dp.toPx()
            )
            drawCircle(
                color = palette.teal,
                radius = 4.dp.toPx(),
                center = Offset(nowX, 6.dp.toPx())
            )
        }

        // Time-aligned 24h axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}
