package com.joybeat.companion.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.joybeat.companion.ui.theme.JoybeatColors

@Composable
fun ScanRadarButton(
    isScanning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors
    val infinite = rememberInfiniteTransition(label = "radarScan")
    val ring1 by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val ring2 by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, delayMillis = 450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isScanning) palette.teal.copy(alpha = 0.16f) else palette.surfaceElevated)
            .border(1.dp, if (isScanning) palette.teal else palette.glassBorder, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (isScanning) "Scanning audio devices" else "Refresh and scan devices" },
        contentAlignment = Alignment.Center
    ) {
        if (isScanning) {
            Canvas(modifier = Modifier.size(40.dp)) {
                val maxR = size.minDimension / 2f
                drawCircle(
                    color = palette.teal.copy(alpha = (1f - ring1) * 0.6f),
                    radius = maxR * ring1,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = palette.teal.copy(alpha = (1f - ring2) * 0.45f),
                    radius = maxR * ring2,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = if (isScanning) palette.teal else palette.textPrimary,
            modifier = Modifier
                .size(19.dp)
                .graphicsLayer {
                    rotationZ = if (isScanning) spin else 0f
                }
        )
    }
}
