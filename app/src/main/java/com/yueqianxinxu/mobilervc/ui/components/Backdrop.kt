package com.yueqianxinxu.mobilervc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.StudioDeep
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun StudioBackdrop(
    imageUri: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var imageFailed by remember(imageUri) { mutableStateOf(false) }
    val showImage = !imageUri.isNullOrBlank() && !imageFailed

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(StudioBlack, StudioDeep, StudioBlack)),
        ),
    ) {
        if (!showImage) {
            StudioGradientCanvas(Modifier.fillMaxSize())
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context.applicationContext)
                    .data(imageUri)
                    .crossfade(450)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { imageFailed = false },
                onError = { imageFailed = true },
            )
        }

        if (showImage) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.35f to Color.Black.copy(alpha = 0.12f),
                            0.7f to Color.Black.copy(alpha = 0.28f),
                            1f to StudioBlack.copy(alpha = 0.92f),
                        ),
                    ),
            )
        }

        AtmosphereOverlay(Modifier.fillMaxSize(), intense = !showImage)
        GridOverlay(Modifier.fillMaxSize())
    }
}

@Composable
private fun StudioGradientCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF05070B), Color(0xFF091018), Color(0xFF05070B)),
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Mint.copy(alpha = 0.20f), Mint.copy(alpha = 0.04f), Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.12f),
                radius = size.width * 0.80f,
            ),
            radius = size.width * 0.80f,
            center = Offset(size.width * 0.86f, size.height * 0.12f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VioletGlow.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(size.width * 0.05f, size.height * 0.66f),
                radius = size.width * 0.70f,
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * 0.05f, size.height * 0.66f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Aqua.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.52f, size.height * 0.94f),
                radius = size.width * 0.66f,
            ),
            radius = size.width * 0.66f,
            center = Offset(size.width * 0.52f, size.height * 0.94f),
        )
    }
}

@Composable
private fun AtmosphereOverlay(modifier: Modifier = Modifier, intense: Boolean) {
    Canvas(modifier) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Mint.copy(alpha = if (intense) 0.08f else 0.05f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.76f, size.height * 0.08f),
                radius = size.width * 0.58f,
            ),
            radius = size.width * 0.58f,
            center = Offset(size.width * 0.76f, size.height * 0.08f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VioletGlow.copy(alpha = if (intense) 0.07f else 0.04f), Color.Transparent),
                center = Offset(size.width * 0.10f, size.height * 0.78f),
                radius = size.width * 0.52f,
            ),
            radius = size.width * 0.52f,
            center = Offset(size.width * 0.10f, size.height * 0.78f),
        )
    }
}

@Composable
private fun GridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val step = 56.dp.toPx()
        val lineColor = Color.White.copy(alpha = 0.022f)
        var x = 0f
        while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }

        val waveColor = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.28f to Mint.copy(alpha = 0.10f),
            0.62f to Aqua.copy(alpha = 0.08f),
            1f to Color.Transparent,
        )
        repeat(2) { layer ->
            val path = Path()
            val baseY = size.height * (0.86f + layer * 0.035f)
            val amplitude = 12.dp.toPx() * (1f + layer * 0.6f)
            val segments = 120
            for (index in 0..segments) {
                val progress = index / segments.toFloat()
                val wave = sin(progress * PI * 3.4 + layer * 1.2).toFloat()
                val point = Offset(
                    x = size.width * progress,
                    y = baseY + wave * amplitude,
                )
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            drawPath(
                path = path,
                brush = waveColor,
                style = Stroke(width = (1.2f + layer * 0.4f).dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}