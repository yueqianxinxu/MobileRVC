package com.yueqianxinxu.mobilervc.domain

import kotlin.math.roundToInt

fun fractionToSeekPosition(durationMs: Int, fraction: Float): Int {
    if (durationMs <= 0) return 0
    val clamped = fraction.coerceIn(0f, 1f)
    return (durationMs.toDouble() * clamped).roundToInt().coerceIn(0, durationMs)
}