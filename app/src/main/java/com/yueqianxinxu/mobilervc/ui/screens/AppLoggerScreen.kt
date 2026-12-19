package com.yueqianxinxu.mobilervc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yueqianxinxu.mobilervc.logging.AppLogEntry
import com.yueqianxinxu.mobilervc.logging.AppLogLevel
import com.yueqianxinxu.mobilervc.logging.AppLogger
import com.yueqianxinxu.mobilervc.logging.LogFilter
import com.yueqianxinxu.mobilervc.logging.filterEntries
import com.yueqianxinxu.mobilervc.ui.components.GlassCard
import com.yueqianxinxu.mobilervc.ui.components.GlassPageHeader
import com.yueqianxinxu.mobilervc.ui.components.GlassPill
import com.yueqianxinxu.mobilervc.ui.components.GlassTag
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Danger
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextMuted
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary
import dev.chrisbanes.haze.HazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppLoggerScreen(
    hazeState: HazeState,
    onBack: () -> Unit,
) {
    val allLogs by AppLogger.entries.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(LogFilter.ISSUES) }
    val logs = filterEntries(allLogs, filter)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        GlassPageHeader(
            title = "日志",
            subtitle = "异常与诊断 · 可在真机上直接查看",
            onBack = onBack,
            hazeState = hazeState,
            trailing = { GlassPill("${logs.size}/${allLogs.size}") },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogFilter.entries.forEach { option ->
                LogFilterChip(
                    label = when (option) {
                        LogFilter.ISSUES -> "异常"
                        LogFilter.DIAGNOSTICS -> "诊断"
                        LogFilter.ALL -> "全部"
                    },
                    selected = option == filter,
                    onClick = { filter = option },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LoggerActionButton(
                icon = Icons.Rounded.ContentCopy,
                text = "复制当前分类",
                onClick = {
                    val text = AppLogger.formatForCopy(logs)
                    if (text.isBlank()) {
                        Toast.makeText(context, "当前分类暂无日志", Toast.LENGTH_SHORT).show()
                    } else {
                        clipboard.setText(AnnotatedString(text))
                        Toast.makeText(context, "日志已复制", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            LoggerActionButton(
                icon = Icons.Rounded.DeleteOutline,
                text = "清空日志",
                onClick = {
                    AppLogger.clear()
                    Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                tint = Danger,
            )
        }

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(
                    hazeState = hazeState,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = PaddingValues(28.dp),
                    accent = Mint.copy(alpha = 0.25f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Mint.copy(alpha = 0.10f))
                                .border(1.dp, Mint.copy(alpha = 0.20f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(27.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (allLogs.isEmpty()) "暂无日志" else "当前分类暂无记录",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (filter == LogFilter.DIAGNOSTICS) {
                                "转换时会记录参数透传、索引检索与音高统计。"
                            } else {
                                "异常与降级会记录在这里；诊断信息请切换上方分类。"
                            },
                            color = TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(logs.asReversed(), key = { it.id }) { entry ->
                    LogEntryCard(
                        entry = entry,
                        hazeState = hazeState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LogFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) Mint else TextMuted
    val shape = RoundedCornerShape(999.dp)
    Text(
        text = label,
        color = tint,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(shape)
            .background(tint.copy(alpha = if (selected) 0.16f else 0.06f))
            .border(1.dp, tint.copy(alpha = if (selected) 0.35f else 0.12f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

@Composable
private fun LogEntryCard(
    entry: AppLogEntry,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val tint = when (entry.level) {
        AppLogLevel.ERROR -> Danger
        AppLogLevel.WARNING -> Aqua
        AppLogLevel.INFO -> Mint
    }
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp),
        accent = tint.copy(alpha = 0.22f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(entry.timestamp)),
                color = TextFaint,
                fontSize = 9.sp,
            )
            Spacer(Modifier.width(8.dp))
            GlassTag(entry.level.name, tint = tint)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = entry.message,
            color = TextSecondary,
            fontSize = 11.sp,
            lineHeight = 17.sp,
        )
        if (!entry.stackTrace.isNullOrBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = entry.stackTrace,
                color = TextFaint,
                fontSize = 9.sp,
                lineHeight = 13.sp,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LoggerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Mint,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.20f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}