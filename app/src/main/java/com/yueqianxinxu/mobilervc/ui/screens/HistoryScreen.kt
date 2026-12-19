package com.yueqianxinxu.mobilervc.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yueqianxinxu.mobilervc.domain.ConversionStatus
import com.yueqianxinxu.mobilervc.domain.HistoryItem
import com.yueqianxinxu.mobilervc.domain.Screen
import com.yueqianxinxu.mobilervc.domain.UiAction
import com.yueqianxinxu.mobilervc.domain.UiState
import com.yueqianxinxu.mobilervc.ui.components.EqualizerBars
import com.yueqianxinxu.mobilervc.ui.components.GlassCard
import com.yueqianxinxu.mobilervc.ui.components.GlassPageHeader
import com.yueqianxinxu.mobilervc.ui.components.GradientProgressBar
import com.yueqianxinxu.mobilervc.ui.components.GlassPill
import com.yueqianxinxu.mobilervc.ui.components.GlassTag
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Danger
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.Success
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextMuted
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    state: UiState,
    hazeState: HazeState,
    onAction: (UiAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        GlassPageHeader(
            title = "历史记录",
            subtitle = "${state.history.size} 个任务 · ${state.completedCount} 个作品",
            onBack = { onAction(UiAction.Navigate(Screen.HOME)) },
            hazeState = hazeState,
            trailing = { GlassPill("LOCAL") },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.history.isEmpty()) {
                item { EmptyHistoryCard(hazeState = hazeState, onGoHome = { onAction(UiAction.Navigate(Screen.HOME)) }) }
            } else {
                items(state.history, key = { it.id }) { item ->
                    HistoryCard(
                        item = item,
                        hazeState = hazeState,
                        onAction = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                    )
                }
            }
        }

        Text(
            text = "由 OnnxRvcEngine 离线推理 · 音频仅保存在本机",
            color = TextFaint,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun HistoryCard(
    item: HistoryItem,
    hazeState: HazeState,
    onAction: (UiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColor = when (item.status) {
        ConversionStatus.CONVERTING -> Mint
        ConversionStatus.COMPLETED -> Success
        ConversionStatus.FAILED -> Danger
        ConversionStatus.CANCELLED -> TextMuted
    }
    val statusText = when (item.status) {
        ConversionStatus.CONVERTING -> "转换中"
        ConversionStatus.COMPLETED -> "已完成"
        ConversionStatus.FAILED -> "失败"
        ConversionStatus.CANCELLED -> "已取消"
    }
    val accent = when (item.status) {
        ConversionStatus.CONVERTING -> Mint.copy(alpha = 0.55f)
        ConversionStatus.COMPLETED -> VioletGlow.copy(alpha = 0.22f)
        ConversionStatus.FAILED -> Danger.copy(alpha = 0.26f)
        ConversionStatus.CANCELLED -> Color.Transparent
    }

    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        accent = accent,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            HistoryArtwork(item)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${item.modelName} · ${item.format.label}",
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.createdAtLabel,
                    color = TextFaint,
                    fontSize = 9.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassTag(statusText, tint = statusColor)
        }

        if (item.status == ConversionStatus.CONVERTING) {
            Spacer(Modifier.height(15.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Mint),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item.stage,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(item.progress * 100f).roundToInt()}%",
                    color = Mint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(9.dp))
                CircleActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "删除记录",
                    onClick = { onAction(UiAction.DeleteHistory(item.id)) },
                )
            }
            Spacer(Modifier.height(8.dp))
            GradientProgressBar(progress = item.progress, height = 6.dp)
        } else if (item.status == ConversionStatus.FAILED || item.status == ConversionStatus.CANCELLED) {
            Spacer(Modifier.height(13.dp))
            Text(
                text = item.stage,
                color = if (item.status == ConversionStatus.FAILED) {
                    Danger.copy(alpha = 0.88f)
                } else {
                    TextMuted
                },
                fontSize = 10.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                CircleActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "删除记录",
                    onClick = { onAction(UiAction.DeleteHistory(item.id)) },
                )
            }
        } else {
            if (item.isPlaying || item.playbackProgress > 0.001f) {
                Spacer(Modifier.height(13.dp))
                PlaybackRow(
                    item = item,
                    onSeek = { fraction ->
                        onAction(UiAction.SeekPlayback(item.id, fraction))
                    },
                )
            }
            Spacer(Modifier.height(13.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryActionChip(
                    icon = if (item.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    label = if (item.isPlaying) "暂停" else "播放",
                    onClick = { onAction(UiAction.TogglePlay(item.id)) },
                    tint = if (item.isPlaying) Aqua else Mint,
                    emphasized = true,
                )
                HistoryActionChip(
                    icon = Icons.Rounded.Save,
                    label = if (item.isSaved) "已保存" else "保存到本地",
                    onClick = { onAction(UiAction.SaveHistory(item.id)) },
                    enabled = !item.isSaved,
                    tint = if (item.isSaved) TextMuted else TextSecondary,
                )
                Spacer(Modifier.weight(1f))
                CircleActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "删除记录",
                    onClick = { onAction(UiAction.DeleteHistory(item.id)) },
                )
            }
        }
    }
}

@Composable
private fun HistoryArtwork(item: HistoryItem) {
    val shape = RoundedCornerShape(16.dp)
    val tint = when (item.format.label) {
        "M4A" -> Mint
        "MP3" -> Aqua
        "WAV" -> Color(0xFFFFC46B)
        else -> VioletGlow
    }
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.19f), tint.copy(alpha = 0.04f)),
                ),
            )
            .border(1.dp, tint.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.isPlaying -> EqualizerBars(
                active = true,
                color = Aqua,
                modifier = Modifier
                    .width(24.dp)
                    .height(21.dp),
            )
            item.status == ConversionStatus.CONVERTING -> CircularProgressIndicator(
                progress = { item.progress },
                modifier = Modifier.size(24.dp),
                color = Mint,
                trackColor = Color.White.copy(alpha = 0.10f),
                strokeWidth = 2.2.dp,
            )
            item.status == ConversionStatus.FAILED -> Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = Danger,
                modifier = Modifier.size(22.dp),
            )
            else -> Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PlaybackRow(
    item: HistoryItem,
    onSeek: (Float) -> Unit,
) {
    var dragFraction by remember(item.id) { mutableStateOf<Float?>(null) }
    val shownProgress = dragFraction ?: item.playbackProgress
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EqualizerBars(
            active = item.isPlaying,
            color = Aqua,
            modifier = Modifier
                .width(30.dp)
                .height(18.dp),
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .pointerInput(item.id) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onSeek((offset.x / size.width).coerceIn(0f, 1f))
                        }
                    }
                }
                .pointerInput(item.id) {
                    var dragStart = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width > 0) {
                                dragStart = (offset.x / size.width).coerceIn(0f, 1f)
                                dragFraction = dragStart
                            }
                        },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            if (size.width > 0) {
                                dragStart = (dragStart + delta / size.width).coerceIn(0f, 1f)
                                dragFraction = dragStart
                            }
                        },
                        onDragEnd = {
                            dragFraction?.let(onSeek)
                            dragFraction = null
                        },
                        onDragCancel = { dragFraction = null },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            GradientProgressBar(
                progress = shownProgress,
                modifier = Modifier.fillMaxWidth(),
                height = 3.dp,
                colors = listOf(Aqua, VioletGlow),
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = when {
                dragFraction != null -> "拖动中"
                item.isPlaying -> "试听中"
                else -> "已暂停"
            },
            color = TextMuted,
            fontSize = 9.sp,
            letterSpacing = 0.3.sp,
        )
    }
}

@Composable
private fun HistoryActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = TextPrimary,
    enabled: Boolean = true,
    emphasized: Boolean = false,
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = Modifier
            .height(35.dp)
            .clip(shape)
            .background(tint.copy(alpha = if (emphasized) 0.12f else 0.055f))
            .border(1.dp, tint.copy(alpha = if (emphasized) 0.22f else 0.10f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = if (enabled) tint else tint.copy(alpha = 0.45f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun CircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(35.dp)
            .clip(CircleShape)
            .background(Danger.copy(alpha = 0.075f))
            .border(1.dp, Danger.copy(alpha = 0.16f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Danger.copy(alpha = 0.82f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun EmptyHistoryCard(
    hazeState: HazeState,
    onGoHome: () -> Unit,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 36.dp),
        accent = Mint.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Mint.copy(alpha = 0.18f), Mint.copy(alpha = 0.035f)),
                        ),
                    )
                    .border(1.dp, Mint.copy(alpha = 0.20f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "还没有转换记录",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "选一段音频，让声音开始第一次跃迁。",
                color = TextMuted,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Mint, Aqua)))
                    .clickable(role = Role.Button, onClick = onGoHome)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "去做第一次转换",
                    color = StudioBlack,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}