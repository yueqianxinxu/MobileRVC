package com.yueqianxinxu.mobilervc.audio

data class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val durationSeconds: Double,
)

internal class FloatArrayBuilder(initialCapacity: Int = 16_384) {
    private var data = FloatArray(initialCapacity.coerceAtLeast(16))
    private var size = 0

    fun add(value: Float) {
        ensureCapacity(size + 1)
        data[size++] = value
    }

    fun addAll(values: FloatArray, count: Int = values.size) {
        ensureCapacity(size + count)
        values.copyInto(data, destinationOffset = size, endIndex = count)
        size += count
    }

    private fun ensureCapacity(required: Int) {
        if (required <= data.size) return
        var next = data.size
        while (next < required) next *= 2
        data = data.copyOf(next)
    }

    fun toFloatArray(): FloatArray = data.copyOf(size)
}