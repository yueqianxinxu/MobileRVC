package com.yueqianxinxu.mobilervc.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MelSpectrogramData(
    val values: FloatArray,
    val melBins: Int,
    val frames: Int,
)

/**
 * RMVPE's log-mel frontend (16 kHz, n_fft=1024, hop=160, 128 HTK mel bins,
 * fmin=30, fmax=8000, Slaney normalisation, periodic Hann window).
 */
class RmvpeMelSpectrogram {
    private val sampleRate = 16_000
    private val nFft = 1024
    private val hopLength = 160
    private val nMel = 128
    private val fftSize = nFft
    private val bins = nFft / 2 + 1
    private val window = FloatArray(nFft) { index ->
        (0.5 - 0.5 * cos(2.0 * PI * index / nFft)).toFloat()
    }
    private val fft = RealFft(nFft)
    private val melBasis: Array<FloatArray> = buildMelBasis()

    fun compute(audio16k: FloatArray): MelSpectrogramData {
        if (audio16k.isEmpty()) return MelSpectrogramData(FloatArray(0), nMel, 0)
        val pad = nFft / 2
        val padded = reflectPad(audio16k, pad)
        val frames = 1 + (padded.size - nFft) / hopLength
        val mel = FloatArray(nMel * frames)
        val real = FloatArray(nFft)
        val imag = FloatArray(nFft)
        val magnitude = FloatArray(bins)

        for (frame in 0 until frames) {
            val start = frame * hopLength
            for (index in 0 until nFft) {
                real[index] = padded[start + index] * window[index]
                imag[index] = 0f
            }
            fft.transform(real, imag)
            for (bin in 0 until bins) {
                magnitude[bin] = sqrt(real[bin] * real[bin] + imag[bin] * imag[bin])
            }
            for (melBin in 0 until nMel) {
                val weights = melBasis[melBin]
                var sum = 0f
                for (bin in 0 until bins) {
                    sum += weights[bin] * magnitude[bin]
                }
                mel[melBin * frames + frame] = ln(max(sum, 1e-5f))
            }
        }

        return MelSpectrogramData(values = mel, melBins = nMel, frames = frames)
    }

    private fun buildMelBasis(): Array<FloatArray> {
        val fMin = 30.0
        val fMax = 8_000.0
        val melMin = hzToMel(fMin)
        val melMax = hzToMel(fMax)
        val melPoints = DoubleArray(nMel + 2) { index ->
            melMin + (melMax - melMin) * index / (nMel + 1)
        }
        val hzPoints = DoubleArray(nMel + 2) { melToHz(melPoints[it]) }
        val fftFrequencies = DoubleArray(bins) { index ->
            index.toDouble() * sampleRate / nFft
        }
        return Array(nMel) { melIndex ->
            val lower = hzPoints[melIndex]
            val center = hzPoints[melIndex + 1]
            val upper = hzPoints[melIndex + 2]
            val scale = 2.0 / (upper - lower)
            FloatArray(bins) { bin ->
                val frequency = fftFrequencies[bin]
                val rising = (frequency - lower) / (center - lower)
                val falling = (upper - frequency) / (upper - center)
                (max(0.0, min(rising, falling)) * scale).toFloat()
            }
        }
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)

    private fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

    private fun reflectPad(input: FloatArray, pad: Int): FloatArray {
        if (input.isEmpty()) return input
        val output = FloatArray(input.size + pad * 2)
        val last = input.size - 1
        for (index in output.indices) {
            val source = index - pad
            val reflected = when {
                source < 0 -> -source
                source > last -> 2 * last - source
                else -> source
            }
            output[index] = input[reflected.coerceIn(0, last)]
        }
        return output
    }
}

private class RealFft(private val n: Int) {
    private val levels = Integer.numberOfTrailingZeros(n)
    private val cosTable = FloatArray(n / 2) { index ->
        cos(2.0 * PI * index / n).toFloat()
    }
    private val sinTable = FloatArray(n / 2) { index ->
        sin(2.0 * PI * index / n).toFloat()
    }

    init {
        require(n > 1 && n and (n - 1) == 0) { "FFT size must be a power of two" }
    }

    fun transform(real: FloatArray, imag: FloatArray) {
        require(real.size == n && imag.size == n)
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tempReal = real[i]
                real[i] = real[j]
                real[j] = tempReal
                val tempImag = imag[i]
                imag[i] = imag[j]
                imag[j] = tempImag
            }
        }

        var length = 2
        while (length <= n) {
            val half = length / 2
            val tableStep = n / length
            var start = 0
            while (start < n) {
                var offset = 0
                for (index in start until start + half) {
                    val cosValue = cosTable[offset]
                    val sinValue = -sinTable[offset]
                    val next = index + half
                    val nextReal = real[next] * cosValue - imag[next] * sinValue
                    val nextImag = real[next] * sinValue + imag[next] * cosValue
                    val currentReal = real[index]
                    val currentImag = imag[index]
                    real[index] = currentReal + nextReal
                    imag[index] = currentImag + nextImag
                    real[next] = currentReal - nextReal
                    imag[next] = currentImag - nextImag
                    offset += tableStep
                }
                start += length
            }
            length = length shl 1
        }
    }
}