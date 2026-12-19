package com.yueqianxinxu.mobilervc

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Writes a tiny FAISS IndexIVFFlat file in the layout faiss 1.7.2 produces.
 * Used to test the mmap parser without shipping a real multi-MB index.
 */
object FaissTestIndex {
    data class Spec(
        val dimension: Int,
        val centroids: List<FloatArray>,
        val lists: List<Pair<LongArray, List<FloatArray>>>,
        val metric: Int = 1,
        val nprobe: Int = 1,
    )

    fun write(file: File, spec: Spec) {
        val out = java.io.ByteArrayOutputStream()
        fun i32(value: Int) = out.write(
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array(),
        )
        fun u64(value: Long) = out.write(
            ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array(),
        )
        fun u8(value: Int) = out.write(value)
        fun ascii(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
        fun floats(values: FloatArray) {
            val bytes = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            values.forEach { bytes.putFloat(it) }
            out.write(bytes.array())
        }
        fun header(d: Int, total: Long, metric: Int) {
            i32(d)
            u64(total)
            u64(1L shl 20)
            u64(1L shl 20)
            u8(1)
            i32(metric)
        }

        val d = spec.dimension
        val nlist = spec.centroids.size
        val total = spec.lists.sumOf { it.first.size.toLong() }

        ascii("IwFl")
        header(d, total, spec.metric)
        u64(nlist.toLong())
        u64(spec.nprobe.toLong())

        ascii("IxF2")
        header(d, nlist.toLong(), spec.metric)
        u64((nlist * d).toLong())
        spec.centroids.forEach { floats(it) }

        u8(0)
        u64(0)

        ascii("ilar")
        u64(nlist.toLong())
        u64((d * 4).toLong())
        ascii("full")
        u64(nlist.toLong())
        spec.lists.forEach { u64(it.first.size.toLong()) }
        spec.lists.forEach { (ids, codes) ->
            codes.forEach { floats(it) }
            ids.forEach { u64(it) }
        }

        FileOutputStream(file).use { it.write(out.toByteArray()) }
    }
}