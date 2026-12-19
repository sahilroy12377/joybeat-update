package com.joybeat.companion.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.UnknownDeviceAlertState
import com.joybeat.companion.ui.theme.JoybeatColors

/**
 * Sleek radar/pulse overlay triggered for any Bluetooth or audio device outside
 * Zebronics Zeb-Thunder, OnePlus Nord Buds 3r, and Makpower.
 * Displays the exact required message: "Srikn, this is not your device".
 */
@Composable
fun UnknownDeviceAlertOverlay(
    alert: UnknownDeviceAlertState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors

    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn(tween(240)) + scaleIn(tween(300, easing = FastOutSlowInEasing), initialScale = 0.9f),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (alert == null) return@AnimatedVisibility

        val infinite = rememberInfiniteTransition(label = "unknownRadar")
        val wave1 by infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "uWave1"
        )
        val wave2 by infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, delayMillis = 500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "uWave2"
        )
        val wave3 by infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, delayMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "uWave3"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(palette.surfaceElevated)
                    .border(1.5.dp, palette.coral.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val maxR = size.minDimension / 2f
                        listOf(wave1, wave2, wave3).forEach { w ->
                            drawCircle(
                                color = palette.coral.copy(alpha = (1f - w) * 0.65f),
                                radius = maxR * w,
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                        }
                        drawCircle(
                            color = palette.coral.copy(alpha = 0.16f),
                            radius = maxR * 0.38f
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = "Unknown device detected",
                        tint = palette.coral,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "Unrecognized audio device",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.coral
                )

                Text(
                    text = "Srikn, this is not your device",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                val detail = buildString {
                    append(alert.detectedName)
                    alert.rssiDbm?.let { append(" · $it dBm") }
                    alert.address?.let { append(" · $it") }
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.coral,
                        contentColor = Color.White
                    )
                ) {
                    Text("Dismiss alert", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
