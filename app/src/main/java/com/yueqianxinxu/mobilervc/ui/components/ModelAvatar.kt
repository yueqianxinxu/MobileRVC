package com.yueqianxinxu.mobilervc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow

private val AvatarGradients = listOf(
    listOf(Mint, Aqua),
    listOf(VioletGlow, Color(0xFF4D7CFF)),
    listOf(Color(0xFFFFC46B), Color(0xFFFF7E7E)),
    listOf(Aqua, Color(0xFF6D8DFF)),
    listOf(Color(0xFFB9FF8A), Color(0xFF5FF5C8)),
)

@Composable
fun ModelAvatar(
    model: RvcModel,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val colors = AvatarGradients[(model.id.hashCode() and Int.MAX_VALUE) % AvatarGradients.size]
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = model.shortName,
            color = StudioBlack,
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}