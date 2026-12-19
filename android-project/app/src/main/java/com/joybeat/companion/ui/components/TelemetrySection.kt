package com.joybeat.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.DeviceTelemetry
import com.joybeat.companion.ui.theme.JoybeatColors

@Composable
fun TelemetrySection(
    telemetry: DeviceTelemetry,
    systemStreamVolumePercent: Int,
    systemStreamStepLabel: String,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors
    val accent = Color(telemetry.id.accentHex)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Real AudioManager.STREAM_MUSIC Volume Card
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Media volume",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = telemetry.volumeDisplayText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (telemetry.isConnected) palette.textPrimary else palette.textMuted
                )
                Text(
                    text = if (telemetry.isConnected) telemetry.volumeSteps else "Disconnected",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (telemetry.isConnected) palette.textSecondary else palette.textMuted,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            LinearProgressIndicator(
                progress = { if (telemetry.isConnected && telemetry.volumePercent != null) telemetry.volumePercent / 100f else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = accent,
                trackColor = palette.glassBorder.copy(alpha = 0.6f),
                strokeCap = StrokeCap.Round
            )

            Text(
                text = "Device stream: $systemStreamVolumePercent% ($systemStreamStepLabel)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }

        // Signal Strength / Link Quality Card
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Signal & link",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            if (telemetry.id.isWired) {
                Text(
                    text = "Wired / N/A",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.cyan
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (telemetry.isConnected) "Direct 3.5mm analog path" else "Unplugged · Zero RF noise",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            } else {
                Text(
                    text = telemetry.signalDisplayText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (telemetry.isConnected) palette.textPrimary else palette.textMuted
                )
                SignalBars(
                    filledBars = if (telemetry.isConnected) telemetry.signalBars else 0,
                    activeColor = accent
                )
                val sampleRateText = telemetry.sampleRateHz?.let { "${it / 1000} kHz" } ?: "--"
                Text(
                    text = "Sample rate: $sampleRateText",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun SignalBars(
    filledBars: Int,
    activeColor: Color
) {
    val palette = JoybeatColors
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp)
    ) {
        val heights = listOf(6.dp, 9.dp, 12.dp, 15.dp)
        heights.forEachIndexed { idx, h ->
            val filled = idx < filledBars
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(h)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (filled) activeColor else palette.glassBorder.copy(alpha = 0.6f))
            )
        }
    }
}
