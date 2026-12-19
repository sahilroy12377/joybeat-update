package com.joybeat.companion.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joybeat.companion.data.model.AudioDeviceId
import com.joybeat.companion.data.model.DeviceAnalytics
import com.joybeat.companion.data.model.DeviceTelemetry
import com.joybeat.companion.data.model.formatDurationShort
import com.joybeat.companion.ui.theme.JoybeatColors

/**
 * Devices section listing ALL 3 devices separately at once with independent
 * per-device analytics inside each card subset, plus the Primary Connected Hero.
 * STRICTLY NO "Test" button anywhere inside the device section.
 */
@Composable
fun DevicesOverviewSection(
    selectedDevice: AudioDeviceId,
    devices: Map<AudioDeviceId, DeviceTelemetry>,
    analytics: Map<AudioDeviceId, DeviceAnalytics>,
    nowMs: Long,
    onSelect: (AudioDeviceId) -> Unit,
    onInspectOverlay: (AudioDeviceId) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors
    val activeTelemetry = devices[selectedDevice] ?: DeviceTelemetry(selectedDevice)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Primary Connected / Active Hero Card
        HeroDeviceCard(
            deviceId = selectedDevice,
            telemetry = activeTelemetry,
            onExpandOverlay = { onInspectOverlay(selectedDevice) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "All registered devices",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "${AudioDeviceId.entries.size} total",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        // All 3 devices rendered separately at once with independent analytics subset
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AudioDeviceId.entries.forEach { deviceId ->
                val telemetry = devices[deviceId] ?: DeviceTelemetry(deviceId)
                val deviceAnalytics = analytics[deviceId] ?: DeviceAnalytics(deviceId)
                DeviceSubsetCard(
                    deviceId = deviceId,
                    telemetry = telemetry,
                    analytics = deviceAnalytics,
                    isSelected = deviceId == selectedDevice,
                    nowMs = nowMs,
                    onClick = { onSelect(deviceId) }
                )
            }
        }
    }
}

@Composable
private fun DeviceSubsetCard(
    deviceId: AudioDeviceId,
    telemetry: DeviceTelemetry,
    analytics: DeviceAnalytics,
    isSelected: Boolean,
    nowMs: Long,
    onClick: () -> Unit
) {
    val palette = JoybeatColors
    val accent = Color(deviceId.accentHex)
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> accent
            telemetry.isConnected -> accent.copy(alpha = 0.6f)
            else -> palette.glassBorder
        },
        animationSpec = tween(220),
        label = "subsetBorder"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) palette.surfaceElevated else palette.surface)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: Artwork + Styled Typography + Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (isSelected) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                DeviceArtwork(
                    deviceId = deviceId,
                    modifier = Modifier.size(44.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deviceId.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${deviceId.subtitle} · ${deviceId.transportLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        telemetry.isPrimaryOutput -> "Primary"
                        telemetry.isConnected -> "Connected"
                        else -> "Disconnected"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (telemetry.isConnected) accent else palette.textMuted
                )
                Text(
                    text = if (deviceId.isWired) "Wired / N/A" else telemetry.volumeDisplayText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        // Independent Per-Device Analytics Subset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.bg.copy(alpha = if (palette.isNight) 0.45f else 0.65f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AnalyticsMetric("Connects", "${analytics.connectCount}")
            AnalyticsMetric("Drops", "${analytics.disconnectCount}")
            AnalyticsMetric("Sessions", "${analytics.totalSessionsCount}")
            AnalyticsMetric("First today", formatDurationShort(analytics.effectiveFirstSessionMs(nowMs)))
            AnalyticsMetric("24h total", formatDurationShort(analytics.effective24hConnectedMs(nowMs)))
        }

        // Disconnect Reason Breakdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Weak signal: ${analytics.weakSignalDrops}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.amber,
                fontSize = 10.sp
            )
            Text(
                text = "Sudden drop: ${analytics.suddenDisconnects}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.coral,
                fontSize = 10.sp
            )
            Text(
                text = "Manual: ${analytics.manualDisconnects}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun AnalyticsMetric(label: String, value: String) {
    val palette = JoybeatColors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            fontSize = 9.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun HeroDeviceCard(
    deviceId: AudioDeviceId,
    telemetry: DeviceTelemetry,
    onExpandOverlay: () -> Unit
) {
    val palette = JoybeatColors
    val accent = Color(deviceId.accentHex)
    val density = LocalDensity.current
    val floatAmpPx = with(density) { 4.dp.toPx() }

    val infinite = rememberInfiniteTransition(label = "heroFloat")
    val floatOffset by infinite.animateFloat(
        initialValue = -floatAmpPx,
        targetValue = floatAmpPx,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroY"
    )
    val subtleTilt by infinite.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroTilt"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(listOf(palette.surfaceElevated, palette.surface))
            )
            .border(
                width = if (telemetry.isPrimaryOutput) 1.5.dp else 1.dp,
                color = if (telemetry.isPrimaryOutput) accent.copy(alpha = 0.72f) else palette.glassBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (deviceId.isWired) Icons.Rounded.Cable else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (telemetry.isConnected) accent else palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (telemetry.isPrimaryOutput) {
                            "Primary output · Connected"
                        } else {
                            telemetry.connectionState.label
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (telemetry.isConnected) accent else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = deviceId.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "${deviceId.subtitle} · ${deviceId.transportLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HeroQuickStat(
                        icon = Icons.Rounded.VolumeUp,
                        value = telemetry.volumeDisplayText,
                        tint = if (telemetry.isConnected) palette.textPrimary else palette.textMuted
                    )
                    if (!deviceId.isWired) {
                        HeroQuickStat(
                            icon = Icons.Rounded.BatteryChargingFull,
                            value = telemetry.batteryDisplayText,
                            tint = if (telemetry.batteryPercent != null) accent else palette.textMuted
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(118.dp)
                    .clickable(onClick = onExpandOverlay),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(98.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (telemetry.isConnected) 0.28f else 0.12f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                DeviceArtwork(
                    deviceId = deviceId,
                    modifier = Modifier
                        .size(106.dp)
                        .graphicsLayer {
                            translationY = floatOffset
                            rotationZ = subtleTilt
                        }
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(palette.surface.copy(alpha = 0.9f))
                        .border(1.dp, palette.glassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Open floating card",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroQuickStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}
