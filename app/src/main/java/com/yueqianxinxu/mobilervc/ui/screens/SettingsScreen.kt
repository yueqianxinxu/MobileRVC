package com.yueqianxinxu.mobilervc.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.yueqianxinxu.mobilervc.domain.AdvancedSettings
import com.yueqianxinxu.mobilervc.domain.ModelListPolicy
import com.yueqianxinxu.mobilervc.domain.CpuBackend
import com.yueqianxinxu.mobilervc.domain.FOOTER_COPY
import com.yueqianxinxu.mobilervc.domain.LICENSE_NOTICE
import com.yueqianxinxu.mobilervc.domain.REPO_URL
import com.yueqianxinxu.mobilervc.domain.PreModelState
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.Screen
import com.yueqianxinxu.mobilervc.domain.versionLabel
import com.yueqianxinxu.mobilervc.domain.UiAction
import com.yueqianxinxu.mobilervc.domain.UiState
import com.yueqianxinxu.mobilervc.ui.components.BrandMark
import com.yueqianxinxu.mobilervc.ui.components.GlassCard
import com.yueqianxinxu.mobilervc.ui.components.GlassDivider
import com.yueqianxinxu.mobilervc.ui.components.GlassDropdown
import com.yueqianxinxu.mobilervc.ui.components.GlassPageHeader
import com.yueqianxinxu.mobilervc.ui.components.GlassPill
import com.yueqianxinxu.mobilervc.ui.components.GlassTag
import com.yueqianxinxu.mobilervc.ui.components.GradientProgressBar
import com.yueqianxinxu.mobilervc.ui.components.ModelAvatar
import com.yueqianxinxu.mobilervc.ui.components.ParameterSlider
import com.yueqianxinxu.mobilervc.ui.components.SectionEyebrow
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Danger
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.StudioDeep
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextMuted
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: UiState,
    hazeState: HazeState,
    onAction: (UiAction) -> Unit,
    onPickBackground: () -> Unit,
    onImportModels: () -> Unit,
    onImportPreModels: () -> Unit,
    onBindIndex: (RvcModel) -> Unit = {},
    onUnbindIndex: (RvcModel) -> Unit = {},
) {
    var renameTarget by remember { mutableStateOf<RvcModel?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        GlassPageHeader(
            title = "设置",
            subtitle = "外观、模型、前置资源与推理参数",
            onBack = { onAction(UiAction.Navigate(Screen.HOME)) },
            hazeState = hazeState,
            trailing = { GlassPill("SETTINGS") },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                AppearanceCard(
                    backgroundUri = state.backgroundImageUri,
                    hazeState = hazeState,
                    onPickBackground = onPickBackground,
                    onClearBackground = { onAction(UiAction.ClearBackground) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                ModelManagementCard(
                    models = state.models,
                    hazeState = hazeState,
                    onImport = onImportModels,
                    onEdit = { renameTarget = it },
                    onDelete = { onAction(UiAction.DeleteModel(it.id)) },
                    onBindIndex = onBindIndex,
                    onUnbindIndex = onUnbindIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                PreModelCard(
                    preModelState = state.preModelState,
                    hazeState = hazeState,
                    onDownload = { onAction(UiAction.DownloadPreModels) },
                    onImport = onImportPreModels,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                AdvancedCard(
                    settings = state.settings,
                    hazeState = hazeState,
                    onAction = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                PerformanceCard(
                    cpuBackend = state.settings.cpuBackend,
                    intraOpThreads = state.settings.intraOpThreads,
                    onAction = onAction,
                    fastIndexRetrieval = state.settings.fastIndexRetrieval,
                    onFastIndexChange = { onAction(UiAction.SetFastIndexRetrieval(it)) },
                    cacheMainSession = state.settings.cacheMainSession,
                    onCacheMainSessionChange = { onAction(UiAction.SetCacheMainSession(it)) },
                    longContext = state.settings.longContext,
                    onLongContextChange = { onAction(UiAction.SetLongContext(it)) },
                    hazeState = hazeState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                LoggerEntryCard(
                    hazeState = hazeState,
                    onClick = { onAction(UiAction.Navigate(Screen.LOGS)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
            item {
                AboutFooter(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                )
            }
        }
    }

    val target = renameTarget
    if (target != null) {
        RenameModelDialog(
            model = target,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onAction(UiAction.RenameModel(target.id, name))
                renameTarget = null
            },
        )
    }
}

@Composable
private fun AppearanceCard(
    backgroundUri: String?,
    hazeState: HazeState,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(18.dp),
        accent = Aqua.copy(alpha = 0.35f),
    ) {
        SectionHeader(
            eyebrow = "APPEARANCE",
            title = "外观",
            trailing = { GlassTag("BACKGROUND", tint = Aqua) },
        )
        Spacer(Modifier.height(15.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackgroundPreview(backgroundUri)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (backgroundUri == null) "深色录音棚渐变" else "自定义图片背景",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (backgroundUri == null) {
                        "默认氛围光效，随界面自适应。"
                    } else {
                        "图片以 Crop 模式铺满全屏。"
                    },
                    color = TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                )
            }
        }
        Spacer(Modifier.height(15.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsActionButton(
                icon = Icons.Rounded.Image,
                text = "选择本地图片作为背景",
                onClick = onPickBackground,
                accent = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsActionButton(
                icon = Icons.Rounded.Refresh,
                text = "恢复默认渐变",
                onClick = onClearBackground,
                enabled = backgroundUri != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = "图片将裁切铺满全屏；选择后会保留读取权限，重启 App 仍然生效。",
            color = TextFaint,
            fontSize = 9.sp,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun BackgroundPreview(backgroundUri: String?) {
    val context = LocalContext.current
    var failed by remember(backgroundUri) { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(StudioDeep, Color(0xFF12202A)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!backgroundUri.isNullOrBlank() && !failed) {
            AsyncImage(
                model = ImageRequest.Builder(context.applicationContext)
                    .data(backgroundUri)
                    .crossfade(true)
                    .build(),
                contentDescription = "当前背景预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
                        ),
                    ),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Mint.copy(alpha = 0.15f), Color.Transparent),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Waves,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(25.dp),
                )
            }
        }
    }
}

@Composable
private fun ModelManagementCard(
    models: List<RvcModel>,
    hazeState: HazeState,
    onImport: () -> Unit,
    onEdit: (RvcModel) -> Unit,
    onDelete: (RvcModel) -> Unit,
    onBindIndex: (RvcModel) -> Unit,
    onUnbindIndex: (RvcModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(18.dp),
        accent = VioletGlow.copy(alpha = 0.30f),
    ) {
        SectionHeader(
            eyebrow = "VOICE MODELS",
            title = "模型管理",
            trailing = {
                GradientMiniButton(
                    icon = Icons.Rounded.UploadFile,
                    text = "导入模型",
                    onClick = onImport,
                )
            },
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "同时选择 .onnx 与同名 .index 会自动配对；也可在模型行手动绑定/更换/解绑。",
            color = TextMuted,
            fontSize = 9.sp,
            lineHeight = 14.sp,
        )
        Spacer(Modifier.height(8.dp))

        if (models.isEmpty()) {
            Text(
                text = "暂无模型，先导入一个 .onnx 文件。",
                color = TextFaint,
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 18.dp),
            )
        } else {
            val ordered = remember(models) { ModelListPolicy.ordered(models) }
            var expanded by remember { mutableStateOf(false) }
            val visible = ordered.take(ModelListPolicy.COLLAPSED_COUNT)

            Column(Modifier.animateContentSize()) {
                visible.forEachIndexed { index, model ->
                    if (index > 0) {
                        GlassDivider(Modifier.padding(vertical = 3.dp))
                    }
                    ModelRow(
                        model = model,
                        onEdit = { onEdit(model) },
                        onDelete = { onDelete(model) },
                        onBindIndex = { onBindIndex(model) },
                        onUnbindIndex = { onUnbindIndex(model) },
                    )
                }

                if (ordered.size > ModelListPolicy.COLLAPSED_COUNT) {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            ordered.drop(ModelListPolicy.COLLAPSED_COUNT).forEach { model ->
                                GlassDivider(Modifier.padding(vertical = 3.dp))
                                ModelRow(
                                    model = model,
                                    onEdit = { onEdit(model) },
                                    onDelete = { onDelete(model) },
                                    onBindIndex = { onBindIndex(model) },
                                    onUnbindIndex = { onUnbindIndex(model) },
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (expanded) {
                                "收起 ▲"
                            } else {
                                "展开全部模型 (共 ${ordered.size} 个) ▼"
                            },
                            color = Mint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelRow(
    model: RvcModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onBindIndex: () -> Unit,
    onUnbindIndex: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelAvatar(model, size = 42.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = model.name,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${model.version} · ${model.sampleRate} · " +
                    "${model.modelSignature?.nodeCount ?: 0} 节点",
                color = TextMuted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                GlassTag("ONNX", tint = Mint)
                if (model.indexUri != null) {
                    GlassTag("INDEX", tint = Aqua)
                } else {
                    GlassTag("无索引", tint = TextFaint)
                }
                Text(
                    text = model.sourceLabel,
                    color = TextFaint,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModelMiniAction(
                    text = if (model.indexUri == null) "绑定 .index" else "更换 .index",
                    onClick = onBindIndex,
                )
                if (model.indexUri != null) {
                    ModelMiniAction(
                        text = "解绑",
                        onClick = onUnbindIndex,
                        tint = Danger,
                    )
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        CircleIconAction(
            icon = Icons.Rounded.Edit,
            contentDescription = "重命名模型 ${model.name}",
            tint = TextSecondary,
            onClick = onEdit,
        )
        Spacer(Modifier.width(4.dp))
        CircleIconAction(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = "删除模型 ${model.name}",
            tint = Danger,
            onClick = onDelete,
        )
    }
}

@Composable
private fun AdvancedCard(
    settings: AdvancedSettings,
    hazeState: HazeState,
    onAction: (UiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(18.dp),
        accent = Mint.copy(alpha = 0.28f),
    ) {
        SectionHeader(
            eyebrow = "INFERENCE PARAMETERS",
            title = "高级参数",
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassTag("ADVANCED", tint = Mint)
                    ResetDefaultsChip(
                        onClick = { onAction(UiAction.ResetAdvancedSettings) },
                    )
                }
            },
        )
        Spacer(Modifier.height(15.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Mint.copy(alpha = 0.10f))
                    .border(1.dp, Mint.copy(alpha = 0.20f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                SectionEyebrow("PITCH ALGORITHM")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "当前算法：RMVPE (移动端最优已锁定)",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 17.sp,
                )
            }
            GlassTag("LOCKED", tint = Mint)
        }

        Spacer(Modifier.height(17.dp))
        GlassDivider()
        Spacer(Modifier.height(14.dp))

        ParameterSlider(
            label = "Index Rate (检索特征占比)",
            valueText = String.format(Locale.US, "%.2f", settings.indexRate),
            value = settings.indexRate,
            onValueChange = { onAction(UiAction.SetIndexRate(it)) },
            valueRange = 0f..1f,
            helper = "1.0 会完全使用检索特征，可能盖住原音色；推荐 0.6–0.8。",
        )

        Spacer(Modifier.height(16.dp))

        ParameterSlider(
            label = "Protect (保护清辅音)",
            valueText = String.format(Locale.US, "%.2f", settings.protect),
            value = settings.protect,
            onValueChange = { onAction(UiAction.SetProtect(it)) },
            valueRange = 0f..0.5f,
            helper = "0.5 表示关闭保护（RVC 约定）；推荐 0.33。",
        )

        Spacer(Modifier.height(16.dp))

        ParameterSlider(
            label = "Median Filter Radius (中值滤波半径)",
            valueText = settings.medianFilterRadius.toString(),
            value = settings.medianFilterRadius.toFloat(),
            onValueChange = { onAction(UiAction.SetMedianFilterRadius(it.roundToInt())) },
            valueRange = 0f..7f,
            steps = 6,
            helper = "RMVPE 下推荐 0–3；5–7 会明显抹平颤音/滑音。",
        )

        Spacer(Modifier.height(16.dp))

        ParameterSlider(
            label = "Envelope Ratio (音量包络融合比例)",
            valueText = String.format(Locale.US, "%.2f", settings.envelopeRatio),
            value = settings.envelopeRatio,
            onValueChange = { onAction(UiAction.SetEnvelopeRatio(it)) },
            valueRange = 0f..1f,
            helper = "控制输出音量包络与输入包络的融合比例。",
        )

        Spacer(Modifier.height(16.dp))

        ParameterSlider(
            label = "Silence Skip (静音跳过灵敏度)",
            valueText = "${settings.silenceThresholdDb} dB",
            value = settings.silenceThresholdDb.toFloat(),
            onValueChange = { onAction(UiAction.SetSilenceThreshold(it.roundToInt())) },
            valueRange = -80f..-30f,
            steps = 9,
            helper = "低于该电平的整块跳过推理。数值越高越激进；人声通常高于 -20 dB，" +
                "-60~-50 适合清唱，-80 只跳过近零。",
        )

        Spacer(Modifier.height(16.dp))
        PostResampleRateField(
            postResampleRate = settings.postResampleRate,
            onAction = onAction,
        )
    }
}

@Composable
private fun PostResampleRateField(
    postResampleRate: Int,
    onAction: (UiAction) -> Unit,
) {
    var text by remember { mutableStateOf(postResampleRate.toString()) }
    LaunchedEffect(postResampleRate) {
        if (text.toIntOrNull() != postResampleRate) {
            text = postResampleRate.toString()
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Post Resample Rate (后处理重采样)",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            GlassTag(postResampleRate.toString(), tint = Mint)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "输出音频的后处理重采样率，0 表示保持模型原生采样率。",
            color = TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                if (value.length <= 6 && value.all { it.isDigit() }) {
                    text = value
                    onAction(UiAction.SetPostResampleRate(value.toIntOrNull() ?: 0))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("采样率（Hz）", fontSize = 11.sp) },
            placeholder = { Text("0", fontSize = 13.sp) },
            supportingText = {
                Text(
                    text = "0为不重采样",
                    color = TextMuted,
                    fontSize = 9.sp,
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Mint.copy(alpha = 0.60f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                focusedLabelColor = Mint,
                unfocusedLabelColor = TextMuted,
                cursorColor = Mint,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedContainerColor = Color.White.copy(alpha = 0.035f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.025f),
            ),
        )
    }
}

@Composable
private fun PreModelCard(
    preModelState: PreModelState,
    hazeState: HazeState,
    onDownload: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(18.dp),
        accent = Aqua.copy(alpha = 0.30f),
    ) {
        SectionHeader(
            eyebrow = "REQUIRED MODELS",
            title = "前置模型",
            trailing = {
                GlassTag(
                    if (preModelState.ready) "READY" else "MISSING",
                    tint = if (preModelState.ready) Mint else Danger,
                )
            },
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "HuBERT + RMVPE 合计约 704 MB，首次使用需联网下载到 App 私有目录。",
            color = TextMuted,
            fontSize = 9.sp,
            lineHeight = 14.sp,
        )
        Text(
            text = "手动导入：文件名需包含 hubert 或 rmvpe 的 .onnx（≥50 MB），可一次多选。",
            color = TextFaint,
            fontSize = 9.sp,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 3.dp),
        )
        Spacer(Modifier.height(12.dp))

        PreModelStatusRow("HuBERT", preModelState.hubertReady)
        Spacer(Modifier.height(7.dp))
        PreModelStatusRow("RMVPE", preModelState.rmvpeReady)

        if (preModelState.downloading) {
            Spacer(Modifier.height(12.dp))
            GradientProgressBar(
                progress = preModelState.progress,
                height = 5.dp,
                colors = listOf(Aqua, Mint),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${(preModelState.progress * 100f).roundToInt()}%",
                color = Aqua,
                fontSize = 9.sp,
            )
        }

        if (!preModelState.message.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = preModelState.message,
                color = if (preModelState.ready) Mint else TextMuted,
                fontSize = 9.sp,
                lineHeight = 14.sp,
            )
        }

        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsActionButton(
                icon = Icons.Rounded.CloudDownload,
                text = if (preModelState.downloading) "正在下载前置模型…" else "下载前置模型",
                onClick = onDownload,
                enabled = !preModelState.downloading && !preModelState.ready,
                accent = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsActionButton(
                icon = Icons.Rounded.FolderOpen,
                text = "手动导入前置模型",
                onClick = onImport,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "下载失败会自动切换备用源；也可在设置中手动导入 hubert_base.onnx / rmvpe.onnx。",
            color = TextFaint,
            fontSize = 9.sp,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun PreModelStatusRow(label: String, ready: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (ready) Mint else Danger.copy(alpha = 0.8f)),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (ready) "已就绪" else "缺失",
            color = if (ready) Mint else Danger,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LoggerEntryCard(
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(18.dp),
        accent = Danger.copy(alpha = 0.18f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Danger.copy(alpha = 0.10f))
                    .border(1.dp, Danger.copy(alpha = 0.18f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = Danger.copy(alpha = 0.9f),
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "查看异常日志",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "只记录异常与降级事件",
                    color = TextMuted,
                    fontSize = 10.sp,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = TextFaint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PerformanceCard(
    cpuBackend: CpuBackend,
    intraOpThreads: Int,
    onAction: (UiAction) -> Unit,
    fastIndexRetrieval: Boolean,
    onFastIndexChange: (Boolean) -> Unit,
    cacheMainSession: Boolean,
    onCacheMainSessionChange: (Boolean) -> Unit,
    longContext: Boolean,
    onLongContextChange: (Boolean) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(18.dp),
        accent = VioletGlow.copy(alpha = 0.22f),
    ) {
        SectionHeader(
            eyebrow = "PERFORMANCE",
            title = "性能与实验开关",
            trailing = null,
        )
        Spacer(Modifier.height(13.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "CPU 后端（实验）",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            BackendChoice(
                label = "默认 CPU",
                selected = cpuBackend == CpuBackend.DEFAULT,
                onClick = { onAction(UiAction.SetCpuBackend(CpuBackend.DEFAULT)) },
            )
            Spacer(Modifier.width(6.dp))
            BackendChoice(
                label = "XNNPACK",
                selected = cpuBackend == CpuBackend.XNNPACK,
                onClick = { onAction(UiAction.SetCpuBackend(CpuBackend.XNNPACK)) },
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "当前：${if (cpuBackend == CpuBackend.XNNPACK) "XNNPACK" else "默认 CPU"}",
            color = if (cpuBackend == CpuBackend.XNNPACK) Aqua else Mint,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "8 Gen 2 实测 XNNPACK 比默认 CPU 慢约 12%；默认即可，除非你想自己对比。",
            color = TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
        Spacer(Modifier.height(10.dp))
        ParameterSlider(
            label = "CPU 线程数",
            valueText = if (intraOpThreads == 0) "自动" else intraOpThreads.toString(),
            value = intraOpThreads.toFloat(),
            onValueChange = { onAction(UiAction.SetIntraOpThreads(it.roundToInt())) },
            valueRange = 0f..8f,
            steps = 7,
            helper = "0=自动；8 Gen 2 实测 auto/4 最好，6/8 会降频更慢。",
        )
        Spacer(Modifier.height(10.dp))
        GlassDivider()
        Spacer(Modifier.height(10.dp))
        SettingsToggleRow(
            title = "索引检索优化（实验）",
            helper = "复用检索缓冲并预计算聚类模长，nprobe 不变；输出与默认路径一致。",
            checked = fastIndexRetrieval,
            onCheckedChange = onFastIndexChange,
        )
        Spacer(Modifier.height(10.dp))
        GlassDivider()
        Spacer(Modifier.height(10.dp))
        SettingsToggleRow(
            title = "主模型 Session 缓存（实验）",
            helper = "跨转换复用主模型，约省 1.5 秒/次；额外占用约 115 MB 内存。",
            checked = cacheMainSession,
            onCheckedChange = onCacheMainSessionChange,
        )
        Spacer(Modifier.height(10.dp))
        GlassDivider()
        Spacer(Modifier.height(10.dp))
        SettingsToggleRow(
            title = "长上下文模式",
            helper = "开启后音质改善极佳，但耗时增加约 50%，建议充电时使用。",
            checked = longContext,
            onCheckedChange = onLongContextChange,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    helper: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = helper,
                color = TextMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioBlack,
                checkedTrackColor = Mint,
                checkedBorderColor = Mint,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.15f),
            ),
        )
    }
}

@Composable
private fun AboutFooter(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val installedVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }
    Column(
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(size = 30.dp)
        Spacer(Modifier.height(9.dp))
        Text(
            text = "MobileRVC",
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = versionLabel(installedVersion),
            color = TextFaint,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
        )
        Spacer(Modifier.height(9.dp))
        val uriHandler = LocalUriHandler.current
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { runCatching { uriHandler.openUri(REPO_URL) } }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = Mint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "GitHub 源码与反馈",
                color = Mint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = LICENSE_NOTICE,
            color = TextSecondary.copy(alpha = 0.78f),
            fontSize = 9.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = FOOTER_COPY,
            color = TextFaint.copy(alpha = 0.68f),
            fontSize = 9.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BackendChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val tint = if (selected) Mint else TextMuted
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Mint.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Mint.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Mint,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = tint,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun ModelMiniAction(
    text: String,
    onClick: () -> Unit,
    tint: Color = Aqua,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.09f))
            .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = tint.copy(alpha = 0.95f),
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ResetDefaultsChip(onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Mint.copy(alpha = 0.12f))
            .border(1.dp, Mint.copy(alpha = 0.28f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = Mint,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = "恢复默认",
            color = Mint,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionHeader(
    eyebrow: String,
    title: String,
    trailing: (@Composable () -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SectionEyebrow(eyebrow)
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsActionButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    height: Dp = 44.dp,
) {
    val shape = RoundedCornerShape(14.dp)
    val tint = if (accent) Mint else TextSecondary
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(tint.copy(alpha = if (accent) 0.11f else 0.05f))
            .border(1.dp, tint.copy(alpha = if (accent) 0.22f else 0.11f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.34f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = if (enabled) tint else tint.copy(alpha = 0.34f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun GradientMiniButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Mint, Aqua)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioBlack,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            color = StudioBlack,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun algorithmDisplayName(value: String): String = when (value) {
    "harvest" -> "Harvest"
    "pm" -> "PM"
    "crepe" -> "CREPE"
    else -> "RMVPE"
}

private fun algorithmDescription(value: String): String = when (value) {
    "harvest" -> "兼容性更强 · 适合噪声较多的音频"
    "pm" -> "轻量经典算法 · 处理速度更快"
    "crepe" -> "神经网络音高 · 精度更高，算力消耗更大"
    else -> "高精度音高提取 · 推荐"
}

private fun algorithmMenuHint(value: String): String = when (value) {
    "harvest" -> "兼容性强 · 噪声鲁棒"
    "pm" -> "轻量快速 · 低算力"
    "crepe" -> "神经网络 · 高精度"
    else -> "高精度 · RVC 常用"
}

@Composable
private fun CircleIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.07f))
            .border(1.dp, tint.copy(alpha = 0.14f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = 0.82f),
            modifier = Modifier.size(15.dp),
        )
    }
}