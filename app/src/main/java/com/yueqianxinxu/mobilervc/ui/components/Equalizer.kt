package com.yueqianxinxu.mobilervc.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun EqualizerBars(
    active: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Mint,
    barCount: Int = 5,
) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "equalizerPhase",
    )

    Canvas(modifier) {
        if (barCount <= 0 || size.width <= 0f || size.height <= 0f) return@Canvas
        val gap = size.width * 0.075f
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (index in 0 until barCount) {
            val normalized = if (active) {
                val wave = sin((phase * 2f * PI + index * 1.15f).toDouble()).toFloat()
                (wave + 1f) / 2f
            } else {
                0.18f + index * 0.08f
            }
            val barHeight = (size.height * (0.24f + 0.72f * normalized)).coerceAtLeast(barWidth)
            val x = index * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            drawRoundRect(
                color = color.copy(alpha = if (active) 0.88f else 0.34f),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}