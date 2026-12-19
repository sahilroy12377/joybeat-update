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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.SolarSnapshot
import com.joybeat.companion.ui.theme.JoybeatColors
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SunriseSunsetGraph(
    solar: SolarSnapshot,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors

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
                text = "Solar arc",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "${solar.currentLabel} · ${solar.locationLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
        ) {
            val w = size.width
            val h = size.height
            val padX = 16.dp.toPx()
            val horizonY = h * 0.78f
            val peakHeight = h * 0.62f
            val spanW = w - padX * 2f

            // Horizon baseline
            drawLine(
                color = palette.glassBorder,
                start = Offset(padX, horizonY),
                end = Offset(w - padX, horizonY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            // Noon tick mark
            val noonX = padX + spanW * 0.5f
            drawLine(
                color = palette.glassBorder.copy(alpha = 0.7f),
                start = Offset(noonX, horizonY - 4.dp.toPx()),
                end = Offset(noonX, horizonY + 5.dp.toPx()),
                strokeWidth = 1.2.dp.toPx()
            )

            val steps = 48
            val fullPath = Path()
            val filledPath = Path()
            val progressIndex = (solar.dayProgress * steps).toInt().coerceIn(0, steps)

            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val x = padX + spanW * t
                val y = horizonY - (sin(t * PI).toFloat() * peakHeight)
                if (i == 0) {
                    fullPath.moveTo(x, y)
                    filledPath.moveTo(x, horizonY)
                    filledPath.lineTo(x, y)
                } else {
                    fullPath.lineTo(x, y)
                    if (i <= progressIndex) {
                        filledPath.lineTo(x, y)
                    }
                }
            }

            val markerT = solar.dayProgress.coerceIn(0f, 1f)
            val markerX = padX + spanW * markerT
            val markerY = horizonY - (sin(markerT * PI).toFloat() * peakHeight)
            filledPath.lineTo(markerX, horizonY)
            filledPath.close()

            drawPath(
                path = filledPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.amber.copy(alpha = if (solar.isDaytime) 0.28f else 0.10f),
                        Color.Transparent
                    ),
                    startY = horizonY - peakHeight,
                    endY = horizonY
                )
            )

            drawPath(
                path = fullPath,
                color = palette.glassBorder,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            val activePath = Path()
            for (i in 0..progressIndex) {
                val t = i.toFloat() / steps.toFloat()
                val x = padX + spanW * t
                val y = horizonY - (sin(t * PI).toFloat() * peakHeight)
                if (i == 0) activePath.moveTo(x, y) else activePath.lineTo(x, y)
            }
            activePath.lineTo(markerX, markerY)
            drawPath(
                path = activePath,
                brush = Brush.horizontalGradient(listOf(palette.amber, Color(0xFFFBBF24))),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Current-time drop guide
            drawLine(
                color = (if (solar.isDaytime) palette.amber else palette.cyan).copy(alpha = 0.45f),
                start = Offset(markerX, markerY),
                end = Offset(markerX, horizonY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )

            val markerColor = if (solar.isDaytime) palette.amber else palette.cyan
            drawCircle(
                color = markerColor.copy(alpha = 0.24f),
                radius = 12.dp.toPx(),
                center = Offset(markerX, markerY)
            )
            drawCircle(
                color = markerColor,
                radius = 5.dp.toPx(),
                center = Offset(markerX, markerY)
            )
        }

        // Time-aligned labels: Sunrise / Solar Noon / Sunset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Sunrise", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                Text(solar.sunriseLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Solar noon", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                Text(solar.solarNoonLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.amber)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Sunset", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                Text(solar.sunsetLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
        }

        // Elapsed vs Remaining daylight bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceElevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Elapsed: ${solar.elapsedDaylightLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = "Remaining: ${solar.remainingDaylightLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.amber
            )
        }
    }
}
