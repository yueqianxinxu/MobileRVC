package com.yueqianxinxu.mobilervc.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.yueqianxinxu.mobilervc.domain.pitchFromSliderFraction
import com.yueqianxinxu.mobilervc.ui.theme.Aqua
import com.yueqianxinxu.mobilervc.ui.theme.Danger
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.MintBright
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextMuted
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary
import com.yueqianxinxu.mobilervc.ui.theme.VioletGlow
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@Composable
fun <T> GlassDropdown(
    label: String,
    selected: T,
    options: List<T>,
    onSelect: (T) -> Unit,
    optionLabel: (T) -> String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    fieldSupportingText: String? = null,
    optionSupportingText: (T) -> String? = { null },
    leading: (@Composable (T) -> Unit)? = null,
    searchable: Boolean = false,
    searchPlaceholder: String = "搜索…",
    searchText: (T) -> String = optionLabel,
) {
    var expanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var fieldHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val maxMenuHeight = (screenHeight * 0.45f).dp.coerceAtLeast(200.dp)
    val listMaxHeight = (maxMenuHeight - 76.dp).coerceAtLeast(120.dp)
    val filtered = remember(options, query, searchable) {
        if (!searchable || query.isBlank()) {
            options
        } else {
            val keyword = query.trim()
            options.filter { option -> searchText(option).contains(keyword, ignoreCase = true) }
        }
    }
    LaunchedEffect(expanded) {
        if (!expanded) query = ""
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "dropdownChevron",
    )
    val fieldShape = RoundedCornerShape(22.dp)
    val menuWidth = if (fieldWidthPx > 0) {
        with(density) { fieldWidthPx.toDp() }
    } else {
        280.dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { fieldWidthPx = it.width }
            .onGloballyPositioned { coordinates ->
                fieldHeightPx = coordinates.size.height
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(
                    hazeState = hazeState,
                    shape = fieldShape,
                    blurRadius = 18.dp,
                    shadowElevation = 12.dp,
                )
                .clickable(
                    role = Role.DropdownList,
                    onClick = { expanded = true },
                )
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading(selected)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                SectionEyebrow(label, tint = TextMuted)
                Spacer(Modifier.height(5.dp))
                Text(
                    text = optionLabel(selected),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!fieldSupportingText.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = fieldSupportingText,
                        color = TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }

        val optionItem: @Composable (T) -> Unit = { option ->
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            text = optionLabel(option),
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        optionSupportingText(option)?.takeIf { it.isNotBlank() }?.let { subtitle ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                color = TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                onClick = {
                    onSelect(option)
                    expanded = false
                },
                leadingIcon = leading?.let { leadingContent ->
                    { leadingContent(option) }
                },
                trailingIcon = if (option == selected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Mint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
                colors = MenuDefaults.itemColors(
                    textColor = TextPrimary,
                    leadingIconColor = TextSecondary,
                    trailingIconColor = Mint,
                ),
            )
        }

        if (searchable && expanded) {
            // DropdownMenu performs intrinsic measurement and cannot host a
            // LazyColumn, so the searchable variant anchors its own Popup.
            val gapPx = with(density) { 8.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, fieldHeightPx + gapPx),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                Surface(
                    modifier = Modifier
                        .width(menuWidth)
                        .widthIn(min = 240.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xF20A1017),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.13f)),
                    shadowElevation = 26.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = searchPlaceholder,
                                    color = TextFaint,
                                    fontSize = 12.sp,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = Color.White.copy(alpha = 0.04f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
                                focusedBorderColor = Mint.copy(alpha = 0.55f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                cursorColor = Mint,
                            ),
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                        if (filtered.isEmpty()) {
                            Text(
                                text = "没有匹配的模型",
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = listMaxHeight),
                            ) {
                                items(filtered) { option -> optionItem(option) }
                            }
                        }
                    }
                }
            }
        } else if (!searchable) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .width(menuWidth)
                    .widthIn(min = 240.dp),
                offset = DpOffset(0.dp, 8.dp),
                shape = RoundedCornerShape(22.dp),
                containerColor = Color(0xF20A1017),
                tonalElevation = 0.dp,
                shadowElevation = 26.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.13f)),
            ) {
                options.forEach { option -> optionItem(option) }
            }
        }
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    icon: ImageVector = Icons.Rounded.GraphicEq,
) {
    val shape = RoundedCornerShape(26.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        label = "ctaScale",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "cta")
    val shimmer by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ctaShimmer",
    )
    val active = enabled || progress != null
    val percent = progress?.coerceIn(0f, 1f)?.times(100f)?.roundToInt()
    val mainText = if (percent != null) "转换中 · $percent%" else text
    val contentColor = if (enabled) StudioBlack else TextMuted
    val gradient = if (enabled) {
        Brush.horizontalGradient(listOf(MintBright, Mint, Aqua))
    } else {
        Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.07f)))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadowForCta(shape, active)
                .clip(shape)
                .background(gradient)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (enabled) 0.62f else 0.12f),
                            Color.White.copy(alpha = 0.06f),
                        ),
                    ),
                    shape = shape,
                )
                .clickable(
                    enabled = active,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        ) {
            if (enabled) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .drawBehind {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.22f),
                                        Color.Transparent,
                                    ),
                                    start = androidx.compose.ui.geometry.Offset(
                                        x = size.width * shimmer - size.width * 0.22f,
                                        y = 0f,
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        x = size.width * shimmer + size.width * 0.22f,
                                        y = size.height,
                                    ),
                                ),
                            )
                        },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(StudioBlack.copy(alpha = if (enabled) 0.14f else 0.06f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = mainText,
                        color = contentColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.1.sp,
                    )
                    if (progress != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "点击查看转换进度",
                            color = StudioBlack.copy(alpha = 0.58f),
                            fontSize = 10.sp,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = if (active) 0.9f else 0.45f),
                    modifier = Modifier.size(21.dp),
                )
            }

            if (progress != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(StudioBlack.copy(alpha = 0.12f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .background(StudioBlack.copy(alpha = 0.65f)),
                    )
                }
            }
        }
    }
}

private fun Modifier.shadowForCta(shape: androidx.compose.ui.graphics.Shape, active: Boolean): Modifier =
    if (active) {
        this.then(
            Modifier.shadow(
                elevation = 22.dp,
                shape = shape,
                clip = false,
                ambientColor = Mint.copy(alpha = 0.42f),
                spotColor = Aqua.copy(alpha = 0.50f),
            ),
        )
    } else {
        this
    }

@Composable
fun PitchStepper(
    value: Int,
    onPitchChange: (Int) -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        accent = Mint.copy(alpha = 0.75f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = "变调",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            GlassTag("RANGE ±24", tint = Mint)
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PitchStepButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "降低变调",
                enabled = value > -24,
                onClick = onDecrease,
            )
            Spacer(Modifier.weight(1f))
            DraggablePitchValue(
                value = value,
                onValueChange = onPitchChange,
            )
            Spacer(Modifier.weight(1f))
            PitchStepButton(
                icon = Icons.Rounded.Add,
                contentDescription = "升高变调",
                enabled = value < 24,
                onClick = onIncrease,
                accent = true,
            )
        }

        Spacer(Modifier.height(6.dp))
        PitchSlider(
            value = value,
            onValueChange = onPitchChange,
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("-24", color = TextMuted, fontSize = 9.sp, letterSpacing = 0.5.sp)
            Text("-12", color = TextMuted, fontSize = 9.sp, letterSpacing = 0.5.sp)
            Text("0", color = TextSecondary, fontSize = 9.sp, letterSpacing = 0.5.sp)
            Text("+12", color = TextMuted, fontSize = 9.sp, letterSpacing = 0.5.sp)
            Text("+24", color = TextMuted, fontSize = 9.sp, letterSpacing = 0.5.sp)
        }
    }
}

@Composable
private fun DraggablePitchValue(
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .widthIn(min = 132.dp)
            .clip(RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                val stepPx = 6.dp.toPx()
                var dragStartValue = currentValue
                var accumulatedDrag = 0f
                var lastReportedValue = dragStartValue

                detectHorizontalDragGestures(
                    onDragStart = {
                        dragStartValue = currentValue
                        accumulatedDrag = 0f
                        lastReportedValue = dragStartValue
                    },
                ) { change, dragAmount ->
                    change.consume()
                    accumulatedDrag += dragAmount
                    val nextValue = (dragStartValue + (accumulatedDrag / stepPx).roundToInt())
                        .coerceIn(-24, 24)
                    if (nextValue != lastReportedValue) {
                        lastReportedValue = nextValue
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnValueChange(nextValue)
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (scaleIn(initialScale = 0.84f) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.84f) + fadeOut())
            },
            label = "pitchValue",
        ) { pitch ->
            Text(
                text = formatPitchValue(pitch),
                color = Mint,
                fontSize = 52.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.8).sp,
            )
        }
        Text(
            text = "半音 SEMITONE",
            color = TextMuted,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
        )
        Text(
            text = "按住数字左右拖动",
            color = TextMuted.copy(alpha = 0.52f),
            fontSize = 8.sp,
            letterSpacing = 0.3.sp,
        )
    }
}

@Composable
private fun PitchStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    accent: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        label = "pitchButtonScale",
    )
    Box(
        modifier = Modifier
            .size(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.32f
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        if (accent) Mint.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.02f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = if (accent) Mint.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.16f),
                shape = CircleShape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (accent) Mint else TextPrimary,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun PitchSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    var widthPx by remember { mutableIntStateOf(0) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val haptic = LocalHapticFeedback.current
    val fraction = ((value + 24) / 48f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { widthPx = it.width }
            .semantics {
                contentDescription = "变调滑块，范围负24到正24半音"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value.toFloat(),
                    range = -24f..24f,
                    steps = 47,
                )
                setProgress { targetValue ->
                    currentOnValueChange(targetValue.roundToInt().coerceIn(-24, 24))
                    true
                }
            }
            .pointerInput(widthPx) {
                if (widthPx <= 0) return@pointerInput
                val inset = 14.dp.toPx()
                val usable = (widthPx - inset * 2f).coerceAtLeast(1f)

                fun valueAt(x: Float): Int =
                    pitchFromSliderFraction((x - inset) / usable)

                var lastReportedValue = value
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val nextValue = valueAt(offset.x)
                        lastReportedValue = nextValue
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnValueChange(nextValue)
                    },
                ) { change, _ ->
                    change.consume()
                    val nextValue = valueAt(change.position.x)
                    if (nextValue != lastReportedValue) {
                        lastReportedValue = nextValue
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnValueChange(nextValue)
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 14.dp.toPx()
            val usable = (size.width - inset * 2f).coerceAtLeast(1f)
            val trackY = size.height * 0.34f
            val tickTop = size.height * 0.64f
            val zeroX = inset + usable * 0.5f
            val thumbX = inset + usable * fraction
            val zeroIndex = 24
            val selectedIndex = (value + 24).coerceIn(0, 48)

            drawLine(
                color = Color.White.copy(alpha = 0.10f),
                start = Offset(inset, trackY),
                end = Offset(inset + usable, trackY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )

            if (value != 0) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Mint.copy(alpha = 0.45f), Aqua.copy(alpha = 0.9f)),
                        startX = minOf(zeroX, thumbX),
                        endX = maxOf(zeroX, thumbX),
                    ),
                    start = Offset(zeroX, trackY),
                    end = Offset(thumbX, trackY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            drawLine(
                color = Color.White.copy(alpha = 0.32f),
                start = Offset(zeroX, trackY - 7.dp.toPx()),
                end = Offset(zeroX, trackY + 7.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )

            for (index in 0..48) {
                val x = inset + usable * index / 48f
                val isMajor = index % 12 == 0
                val isMid = index % 6 == 0
                val isActive = index in minOf(zeroIndex, selectedIndex)..maxOf(zeroIndex, selectedIndex)
                val tickHeight = when {
                    isMajor -> 9.dp.toPx()
                    isMid -> 6.dp.toPx()
                    else -> 4.dp.toPx()
                }
                drawLine(
                    color = if (isActive) {
                        Mint.copy(alpha = 0.46f)
                    } else {
                        Color.White.copy(alpha = if (isMajor) 0.24f else 0.11f)
                    },
                    start = Offset(x, tickTop),
                    end = Offset(x, tickTop + tickHeight),
                    strokeWidth = if (isMajor) 1.2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            drawCircle(
                color = Mint.copy(alpha = 0.18f),
                radius = 13.dp.toPx(),
                center = Offset(thumbX, trackY),
            )
            drawCircle(
                color = Color(0xFF09110F),
                radius = 9.dp.toPx(),
                center = Offset(thumbX, trackY),
            )
            drawCircle(
                color = Mint,
                radius = 6.dp.toPx(),
                center = Offset(thumbX, trackY),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.82f),
                radius = 8.5.dp.toPx(),
                center = Offset(thumbX, trackY),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
    }
}

private fun formatPitchValue(value: Int): String = when {
    value > 0 -> "+$value"
    value < 0 -> "$value"
    else -> "+0"
}

@Composable
fun ParameterSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    helper: String? = null,
    steps: Int = 0,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            GlassTag(valueText, tint = Mint)
        }
        if (!helper.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = helper,
                color = TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            colors = SliderDefaults.colors(
                thumbColor = Mint,
                activeTrackColor = Mint,
                inactiveTrackColor = Color.White.copy(alpha = 0.12f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun MetricValue(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = Mint,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = tint,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
        )
        Text(
            text = label,
            color = TextMuted,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
fun DangerTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = Danger,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
fun VioletAccentDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(VioletGlow.copy(alpha = 0.9f)),
    )
}