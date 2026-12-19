package com.yueqianxinxu.mobilervc.engine

/**
 * Seam policy shared by the engine and the tests.
 *
 * The desktop A/B showed that a 10 ms overlap leaves a measurable pitch step at
 * the seam (0.53 semitone residual) and a level dip, while 50–200 ms brings the
 * residual down to 0.25–0.35 semitone. 100 ms is the best cost/benefit point:
 * it covers the decoder's ~60–80 ms "re-attack" at roughly +3–5% chunk count.
 */
object SeamConfig {
    const val FADE_MILLIS = 100

    fun fadeSamples(sampleRate: Int): Int {
        require(sampleRate > 0) { "采样率必须大于 0" }
        return (sampleRate.toLong() * FADE_MILLIS / 1000L).toInt().coerceAtLeast(1)
    }
}