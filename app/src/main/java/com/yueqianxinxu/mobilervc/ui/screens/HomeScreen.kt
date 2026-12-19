package com.yueqianxinxu.mobilervc.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yueqianxinxu.mobilervc.domain.FOOTER_COPY
import com.yueqianxinxu.mobilervc.domain.InferenceStageText
import com.yueqianxinxu.mobilervc.domain.InferenceState
import com.yueqianxinxu.mobilervc.domain.OutputFormat
import com.yueqianxinxu.mobilervc.domain.PickedAudio
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.Screen
import com.yueqianxinxu.mobilervc.domain.UiAction
import com.yueqianxinxu.mobilervc.domain.UiState
import com.yueqianxinxu.mobilervc.domain.isRunning
import com.yueqianxinxu.mobilervc.domain.overallProgress
import com.yueqianxinxu.mobilervc.ui.components.BrandMark
import com.yueqianxinxu.mobilervc.ui.components.GlassCard
import com.yueqianxinxu.mobilervc.ui.components.GlassDropdown
import com.yueqianxinxu.mobilervc.ui.components.GlassIconButton
import com.yueqianxinxu.mobilervc.ui.components.GlassPill
import com.yueqianxinxu.mobilervc.ui.components.GlassTag
import com.yueqianxinxu.mobilervc.ui.components.GradientProgressBar
import com.yueqianxinxu.mobilervc.ui.components.ModelAvatar
import com.yueqianxinxu.mobilervc.ui.components.PitchStepper
import com.yueqianxinxu.mobilervc.ui.components.PrimaryActionButton
import com.yueqianxinxu.mobilervc.ui.components.SectionEyebrow
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Danger
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.Success
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextMuted
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: UiState,
    hazeState: HazeState,
    onAction: (UiAction) -> Unit,
    onPickAudio: () -> Unit,
) {
    val inferenceState = state.inferenceState
    val isInferencing = inferenceState?.isRunning == true
    val ctaText = when {
        inferenceState is InferenceState.Success -> "再次转换"
        inferenceState is InferenceState.Error -> "重新尝试"
        state.selectedModel == null -> "请先导入模型"
        state.pickedAudio == null -> "选择音频后开始"
        else -> "开始转换"
    }
    val ctaEnabled = isInferencing || state.canStartConversion
    val ctaProgress = if (isInferencing) inferenceState?.overallProgress else null

    Column(Modifier.fillMaxSize()) {
        HomeTopBar(
            hasActiveConversion = isInferencing,
            onHistory = { onAction(UiAction.Navigate(Screen.HISTORY)) },
            onSettings = { onAction(UiAction.Navigate(Screen.SETTINGS)) },
            hazeState = hazeState,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            item {
                var entered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { entered = true }

                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(tween(460)) + slideInVertically(tween(460)) { it / 18 },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp),
                    ) {
                        HeroSection()
                        Spacer(Modifier.height(22.dp))

                        ModelPicker(
                            models = state.models,
                            selectedModel = state.selectedModel,
                            hazeState = hazeState,
                            onSelect = { onAction(UiAction.SelectModel(it.id)) },
                            onOpenSettings = { onAction(UiAction.Navigate(Screen.SETTINGS)) },
                        )
                        Spacer(Modifier.height(11.dp))

                        AudioPickerCard(
                            audio = state.pickedAudio,
                            hazeState = hazeState,
                            onPick = onPickAudio,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "⚠️ 请务必选择已分离的纯人声/清唱音频！本软件不包含去伴奏功能。",
                            color = Danger,
                            fontSize = 10.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        )
                        Spacer(Modifier.height(11.dp))

                        PitchStepper(
                            value = state.pitchSemitones,
                            onPitchChange = { onAction(UiAction.SetPitch(it)) },
                            onDecrease = { onAction(UiAction.DecrementPitch) },
                            onIncrease = { onAction(UiAction.IncrementPitch) },
                            hazeState = hazeState,
                        )
                        Spacer(Modifier.height(11.dp))

                        FormatPicker(
                            format = state.outputFormat,
                            hazeState = hazeState,
                            onSelect = { onAction(UiAction.SetFormat(it)) },
                        )

                        AnimatedVisibility(
                            visible = inferenceState != null,
                            enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(220)),
                        ) {
                            Column {
                                Spacer(Modifier.height(11.dp))
                                inferenceState?.let {
                                    InferenceStatusCard(
                                        inferenceState = it,
                                        hazeState = hazeState,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        PrimaryActionButton(
                            text = ctaText,
                            enabled = ctaEnabled,
                            progress = ctaProgress,
                            onClick = {
                                if (isInferencing) {
                                    onAction(UiAction.Navigate(Screen.HISTORY))
                                } else {
                                    onAction(UiAction.StartConversion)
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Mint.copy(alpha = 0.8f)),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "本地处理 · 不上传 · 不联网",
                                color = TextFaint,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        HomeFooter()
    }
}

@Composable
private fun InferenceStatusCard(
    inferenceState: InferenceState,
    hazeState: HazeState,
) {
    val progress = inferenceState.overallProgress
    val tint = when (inferenceState) {
        is InferenceState.Error -> Danger
        is InferenceState.Success -> Success
        else -> Mint
    }
    val tag = when (inferenceState) {
        InferenceState.Preparing -> "PREP"
        is InferenceState.Analyzing -> "PROBE"
        is InferenceState.Extracting,
        is InferenceState.Inferencing,
        is InferenceState.Encoding,
        -> "${((progress ?: 0f) * 100f).roundToInt()}%"

        is InferenceState.Success -> "DONE"
        is InferenceState.Error -> "ERROR"
    }
    val title = InferenceStageText.title(inferenceState)
    val detail = InferenceStageText.detail(inferenceState)

    GlassCard(
        hazeState = hazeState,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        accent = tint.copy(alpha = 0.40f),
        blurRadius = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.10f))
                    .border(1.dp, tint.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                when (inferenceState) {
                    is InferenceState.Error -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Danger,
                        modifier = Modifier.size(21.dp),
                    )
                    is InferenceState.Success -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(21.dp),
                    )
                    InferenceState.Preparing -> CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Mint,
                        trackColor = Color.White.copy(alpha = 0.10f),
                        strokeWidth = 2.2.dp,
                    )
                    else -> CircularProgressIndicator(
                        progress = { progress ?: 0f },
                        modifier = Modifier.size(22.dp),
                        color = Mint,
                        trackColor = Color.White.copy(alpha = 0.10f),
                        strokeWidth = 2.2.dp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                SectionEyebrow("INFERENCE ENGINE")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = detail,
                    color = if (inferenceState is InferenceState.Error) {
                        Danger.copy(alpha = 0.88f)
                    } else {
                        TextMuted
                    },
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    maxLines = if (inferenceState is InferenceState.Success) 6 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassTag(tag, tint = tint)
        }

        if (progress != null) {
            Spacer(Modifier.height(11.dp))
            GradientProgressBar(
                progress = progress,
                height = 5.dp,
                colors = listOf(tint, Aqua),
            )
        }
    }
}

@Composable
private fun HomeTopBar(
    hasActiveConversion: Boolean,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    hazeState: HazeState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                text = "MobileRVC",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = "OFFLINE VOICE STUDIO",
                color = TextFaint,
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.55.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Box {
            GlassIconButton(
                icon = Icons.Rounded.History,
                contentDescription = "历史记录",
                onClick = onHistory,
                hazeState = hazeState,
            )
            if (hasActiveConversion) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Mint)
                        .border(2.dp, Color(0xFF0A1117), CircleShape),
                )
            }
        }
        Spacer(Modifier.width(9.dp))
        GlassIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "设置",
            onClick = onSettings,
            hazeState = hazeState,
        )
    }
}

@Composable
private fun HeroSection() {
    Column(Modifier.fillMaxWidth()) {
        GlassPill(
            text = "OFFLINE · LOCAL ENGINE",
            tint = Mint.copy(alpha = 0.90f),
            leading = {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Mint),
                )
            },
        )
        Spacer(Modifier.height(13.dp))
        Text(
            text = buildAnnotatedString {
                append("让声音，")
                withStyle(SpanStyle(color = Mint)) { append("跃迁。") }
            },
            color = TextPrimary,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 36.sp,
                lineHeight = 42.sp,
            ),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "把一段普通的声音，变成你想要的声线。",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
    }
}

@Composable
private fun ModelPicker(
    models: List<RvcModel>,
    selectedModel: RvcModel?,
    hazeState: HazeState,
    onSelect: (RvcModel) -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (selectedModel == null) {
        GlassCard(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            accent = VioletGlow.copy(alpha = 0.7f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VioletGlow.copy(alpha = 0.13f))
                        .border(1.dp, VioletGlow.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = VioletGlow,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SectionEyebrow("声线模型")
                    Spacer(Modifier.height(4.dp))
                    Text("还没有可用模型", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("前往设置导入 .onnx 模型", color = TextMuted, fontSize = 10.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = TextMuted, modifier = Modifier.size(19.dp))
            }
        }
        return
    }

    GlassDropdown(
        label = "声线模型",
        selected = selectedModel,
        options = models,
        onSelect = onSelect,
        optionLabel = { it.name },
        optionSupportingText = { "${it.version} · ${it.sampleRate}" },
        hazeState = hazeState,
        fieldSupportingText = "${selectedModel.version} · ${selectedModel.sampleRate}",
        leading = { model -> ModelAvatar(model, size = 42.dp) },
        searchable = true,
        searchPlaceholder = "搜索模型名称…",
        searchText = { it.name },
    )
}

@Composable
private fun AudioPickerCard(
    audio: PickedAudio?,
    hazeState: HazeState,
    onPick: () -> Unit,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        accent = Aqua.copy(alpha = 0.45f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onPick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Aqua.copy(alpha = 0.18f), Mint.copy(alpha = 0.07f)),
                        ),
                    )
                    .border(1.dp, Aqua.copy(alpha = 0.20f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Aqua,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                SectionEyebrow("音频素材")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = audio?.displayName ?: "选择本地音频",
                    color = if (audio == null) TextPrimary else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = audio?.sizeLabel ?: "WAV · MP3 · M4A · FLAC",
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (audio == null) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Aqua.copy(alpha = 0.12f))
                        .border(1.dp, Aqua.copy(alpha = 0.20f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Aqua,
                        modifier = Modifier.size(17.dp),
                    )
                }
            } else {
                GlassTag("更换", tint = Aqua)
            }
        }
    }
}

@Composable
private fun FormatPicker(
    format: OutputFormat,
    hazeState: HazeState,
    onSelect: (OutputFormat) -> Unit,
) {
    GlassDropdown(
        label = "输出格式",
        selected = format,
        options = OutputFormat.entries,
        onSelect = onSelect,
        optionLabel = { it.label },
        optionSupportingText = { it.hint },
        hazeState = hazeState,
        fieldSupportingText = format.hint,
        leading = { item -> FormatBadge(item) },
    )
}

@Composable
private fun FormatBadge(format: OutputFormat) {
    val tint = when (format) {
        OutputFormat.M4A -> Mint
        OutputFormat.MP3 -> Aqua
        OutputFormat.WAV -> Color(0xFFFFC46B)
        OutputFormat.FLAC -> VioletGlow
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.24f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = format.label,
            color = tint,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
private fun HomeFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 26.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = FOOTER_COPY,
            color = TextFaint,
            fontSize = 9.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.15.sp,
            textAlign = TextAlign.Center,
        )
    }
}