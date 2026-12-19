package com.joybeat.companion.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.DeviceTelemetry
import com.joybeat.companion.ui.theme.JoybeatColors

/**
 * Floating Pop-Up Overlay featuring continuous vertical float (-10.dp to +10.dp),
 * subtle 3D tilt (rotationZ -3.2°..+3.2°, rotationY -6°..+6°), and a responsive
 * radial glow shadow beneath the product.
 */
@Composable
fun FloatingDevicePopupOverlay(
    telemetry: DeviceTelemetry?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors

    AnimatedVisibility(
        visible = telemetry != null,
        enter = fadeIn(tween(240)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 },
        modifier = modifier
    ) {
        if (telemetry == null) return@AnimatedVisibility
        val accent = Color(telemetry.id.accentHex)
        val density = LocalDensity.current
        val floatPx = with(density) { 10.dp.toPx() }

        val infinite = rememberInfiniteTransition(label = "popupFloat")
        val floatOffsetY by infinite.animateFloat(
            initialValue = -floatPx,
            targetValue = floatPx,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "popupTranslationY"
        )
        val tiltZ by infinite.animateFloat(
            initialValue = -3.2f,
            targetValue = 3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "popupRotationZ"
        )
        val tiltY by infinite.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "popupRotationY"
        )

        val entryScale = remember(telemetry.id) { Animatable(0.84f) }
        LaunchedEffect(telemetry.id) {
            entryScale.animateTo(1f, animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }

        val heightFactor = ((floatOffsetY + floatPx) / (floatPx * 2f)).coerceIn(0f, 1f)
        val shadowScale = 0.78f + (0.28f * heightFactor)
        val shadowAlpha = 0.22f + (0.26f * heightFactor)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(20.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = telemetry.connectionState.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = telemetry.id.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "${telemetry.id.subtitle} · ${telemetry.id.transportLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Spacer(Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(186.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(width = 180.dp, height = 44.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        val ovalW = size.width * shadowScale
                        val ovalH = size.height * shadowScale
                        val left = (size.width - ovalW) / 2f
                        val top = (size.height - ovalH) / 2f
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = shadowAlpha),
                                    Color.Black.copy(alpha = shadowAlpha * 0.65f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = ovalW / 2f
                            ),
                            topLeft = Offset(left, top),
                            size = Size(ovalW, ovalH)
                        )
                    }

                    DeviceArtwork(
                        deviceId = telemetry.id,
                        modifier = Modifier
                            .size(152.dp)
                            .graphicsLayer {
                                scaleX = entryScale.value
                                scaleY = entryScale.value
                                translationY = floatOffsetY
                                rotationZ = tiltZ
                                rotationY = tiltY
                                cameraDistance = 12f * density.density
                            }
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PopupMetric(label = "Volume", value = telemetry.volumeDisplayText)
                    PopupMetric(label = "Battery", value = telemetry.batteryDisplayText)
                    PopupMetric(label = "Signal", value = if (telemetry.id.isWired) "Wired / N/A" else telemetry.signalQualityLabel)
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF07191C)
                    )
                ) {
                    Text(text = "Done", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PopupMetric(label: String, value: String) {
    val palette = JoybeatColors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
    }
}
