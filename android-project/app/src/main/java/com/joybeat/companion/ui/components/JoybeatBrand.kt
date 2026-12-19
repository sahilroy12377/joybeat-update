package com.joybeat.companion.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joybeat.companion.ui.theme.JoybeatColors

@Composable
fun JoybeatLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val palette = JoybeatColors
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val radius = w * 0.46f
        val center = Offset(w / 2f, h / 2f)

        drawCircle(color = palette.surfaceElevated, radius = radius, center = center)
        drawCircle(
            brush = Brush.linearGradient(listOf(palette.teal, palette.cyan)),
            radius = radius - 1.5f,
            center = center,
            style = Stroke(width = w * 0.045f)
        )

        val wave = Path().apply {
            moveTo(w * 0.24f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.42f, h * 0.29f)
            lineTo(w * 0.50f, h * 0.72f)
            lineTo(w * 0.58f, h * 0.39f)
            lineTo(w * 0.66f, h * 0.57f)
            lineTo(w * 0.76f, h * 0.50f)
        }
        drawPath(
            path = wave,
            color = palette.teal,
            style = Stroke(
                width = w * 0.075f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawCircle(
            color = palette.amber,
            radius = w * 0.052f,
            center = Offset(w * 0.42f, h * 0.195f)
        )
    }
}

@Composable
fun JoybeatWordmark(modifier: Modifier = Modifier) {
    val palette = JoybeatColors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        JoybeatLogoMark(size = 32.dp)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = palette.textPrimary, fontWeight = FontWeight.Bold)) {
                    append("Joy")
                }
                withStyle(SpanStyle(color = palette.teal, fontWeight = FontWeight.SemiBold)) {
                    append("beat")
                }
            },
            fontSize = 20.sp,
            letterSpacing = (-0.5).sp
        )
    }
}
