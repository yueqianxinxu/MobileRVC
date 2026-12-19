package com.yueqianxinxu.mobilervc.data

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import android.annotation.SuppressLint

/**
 * Minimal, read-only FAISS IVF-Flat reader backed by memory-mapped chunks.
 *
 * Supports the two on-disk layouts produced by faiss for IndexIVFFlat:
 *  - header: d(i32), ntotal(i64), padding(i64), [extra i64], trained(u8), metric(i32)
 *  - quantizer: fourcc + same header + float centroids
 *  - direct map: type(u8) + optional id vectors
 *  - inverted lists: "ilar", nlist, code_size
 *      * new layout: "full", nlist, per-list sizes, then per-list codes+ids
 *      * legacy layout: per-list ids+count, codes+count
 *
 * Files larger than 2 GB are mapped in chunks so `MappedByteBuffer` limits and
 * heap usage are never exceeded.
 */
class FaissIvfIndex private constructor(
    private val mappings: MutableList<MappedByteBuffer>,
    private val chunkSize: Long,
    val dimension: Int,
    val totalVectors: Long,
    val nlist: Int,
    val metric: Int,
    val codeSize: Int,
    private val centroids: FloatArray,
    private val centroidNorms: FloatArray,
    private val listSizes: IntArray,
    private val codesOffsets: LongArray,
    private val idsOffsets: LongArray,
) : AutoCloseable {

    data class Neighbor(
        val id: Long,
        val distance: Float,
        val vector: FloatArray,
    )

    class SearchBuffers internal constructor(
        val capacity: Int,
        val dimension: Int,
        val nlist: Int,
    ) {
        val distances = FloatArray(capacity)
        val ids = LongArray(capacity)
        val vectors = FloatArray(capacity * dimension)
        internal val coarseDistances = FloatArray(nlist)
        internal val selected = IntArray(nlist)
        var count = 0
    }

    fun newSearchBuffers(k: Int): SearchBuffers =
        SearchBuffers(k.coerceAtLeast(0), dimension, nlist)

    fun searchInto(query: FloatArray, k: Int, nprobe: Int, buffers: SearchBuffers) {
        check(!closed) { "索引已关闭" }
        require(query.size == dimension) {
            "查询维度不匹配: ${query.size} != $dimension"
        }
        buffers.count = 0
        val capacity = minOf(k, buffers.capacity)
        if (capacity <= 0 || nlist <= 0) return
        val probe = nprobe.coerceIn(1, nlist)
        var queryNorm = 0.0
        if (metric == METRIC_L2) {
            for (value in query) queryNorm += value.toDouble() * value.toDouble()
        }
        for (list in 0 until nlist) {
            val offset = list * dimension
            if (metric == METRIC_L2) {
                var dot = 0.0
                for (dim in 0 until dimension) {
                    dot += query[dim].toDouble() * centroids[offset + dim]
                }
                buffers.coarseDistances[list] =
                    (queryNorm + centroidNorms[list] - 2.0 * dot).toFloat()
            } else {
                var dot = 0.0
                for (dim in 0 until dimension) {
                    dot += query[dim].toDouble() * centroids[offset + dim]
                }
                buffers.coarseDistances[list] = (-dot).toFloat()
            }
        }
        val selectedCount = selectNearestInto(
            values = buffers.coarseDistances,
            count = probe,
            output = buffers.selected,
        )

        val distances = buffers.distances
        val ids = buffers.ids
        val vectors = buffers.vectors
        for (slot in 0 until capacity) {
            distances[slot] = Float.MAX_VALUE
            ids[slot] = -1L
        }
        val codes = FloatArray(dimension)
        var found = 0
        for (selectedIndex in 0 until selectedCount) {
            val list = buffers.selected[selectedIndex]
            val count = listSizes[list]
            if (count <= 0) continue
            val codesOffset = codesOffsets[list]
            for (index in 0 until count) {
                readFloats(codesOffset + index.toLong() * codeSize, dimension, codes)
                val distance = distanceToCodes(query, codes)
                if (distance < distances[capacity - 1]) {
                    var slot = capacity - 1
                    while (slot > 0 && distance < distances[slot - 1]) slot--
                    for (move in capacity - 1 downTo slot + 1) {
                        distances[move] = distances[move - 1]
                        ids[move] = ids[move - 1]
                        System.arraycopy(
                            vectors,
                            (move - 1) * dimension,
                            vectors,
                            move * dimension,
                            dimension,
                        )
                    }
                    distances[slot] = distance
                    ids[slot] = readLong(idsOffsets[list] + index.toLong() * 8)
                    codes.copyInto(vectors, slot * dimension)
                    if (found < capacity) found++
                }
            }
        }
        buffers.count = found
    }

    private fun selectNearestInto(
        values: FloatArray,
        count: Int,
        output: IntArray,
    ): Int {
        if (count >= values.size) {
            for (index in values.indices) output[index] = index
            return values.size
        }
        val bestValues = FloatArray(count) { Float.MAX_VALUE }
        val bestIndices = IntArray(count) { -1 }
        for (index in values.indices) {
            val value = values[index]
            if (value < bestValues[count - 1]) {
                var slot = count - 1
                while (slot > 0 && value < bestValues[slot - 1]) slot--
                for (move in count - 1 downTo slot + 1) {
                    bestValues[move] = bestValues[move - 1]
                    bestIndices[move] = bestIndices[move - 1]
                }
                bestValues[slot] = value
                bestIndices[slot] = index
            }
        }
        var written = 0
        for (index in 0 until count) {
            if (bestIndices[index] >= 0) output[written++] = bestIndices[index]
        }
        return written
    }

    private var closed = false

    fun search(query: FloatArray, k: Int = 8, nprobe: Int = 10): List<Neighbor> {
        val buffers = newSearchBuffers(k)
        searchInto(query, k, nprobe, buffers)
        return buildList {
            for (slot in 0 until buffers.count) {
                val offset = slot * dimension
                add(
                    Neighbor(
                        id = buffers.ids[slot],
                        distance = buffers.distances[slot],
                        vector = buffers.vectors.copyOfRange(offset, offset + dimension),
                    ),
                )
            }
        }
    }

    private fun distanceToCodes(query: FloatArray, codes: FloatArray): Float {
        return if (metric == METRIC_INNER_PRODUCT) {
            var dot = 0f
            for (i in query.indices) dot += query[i] * codes[i]
            -dot
        } else {
            var sum = 0f
            for (i in query.indices) {
                val diff = query[i] - codes[i]
                sum += diff * diff
            }
            sum
        }
    }

    // ------------------------------------------------------------ mmap IO

    private fun readByte(position: Long): Int {
        val chunk = (position / chunkSize).toInt()
        val offset = (position % chunkSize).toInt()
        return mappings[chunk].get(offset).toInt() and 0xFF
    }

    private fun readInt(position: Long): Int {
        val chunk = (position / chunkSize).toInt()
        val offset = (position % chunkSize).toInt()
        val buffer = mappings[chunk]
        if (offset + 4 <= chunkSize) {
            return buffer.order(ByteOrder.LITTLE_ENDIAN).getInt(offset)
        }
        var value = 0
        for (i in 0 until 4) value = value or (readByte(position + i) shl (8 * i))
        return value
    }

    private fun readLong(position: Long): Long {
        val chunk = (position / chunkSize).toInt()
        val offset = (position % chunkSize).toInt()
        val buffer = mappings[chunk]
        if (offset + 8 <= chunkSize) {
            return buffer.order(ByteOrder.LITTLE_ENDIAN).getLong(offset)
        }
        var value = 0L
        for (i in 0 until 8) value = value or (readByte(position + i).toLong() shl (8 * i))
        return value
    }

    private fun readFloat(position: Long): Float {
        return Float.fromBits(readInt(position))
    }

    private fun readFloats(position: Long, count: Int, destination: FloatArray) {
        var current = position
        for (index in 0 until count) {
            val chunk = (current / chunkSize).toInt()
            val offset = (current % chunkSize).toInt()
            val buffer = mappings[chunk].order(ByteOrder.LITTLE_ENDIAN)
            destination[index] = if (offset + 4 <= buffer.capacity()) {
                buffer.getFloat(offset)
            } else {
                Float.fromBits(readInt(current))
            }
            current += 4
        }
    }

    private fun fourcc(position: Long): String {
        return buildString(4) {
            for (i in 0 until 4) append(readByte(position + i).toChar())
        }
    }

    private fun checkRange(position: Long, length: Long) {
        val limit = mappings.size.toLong() * chunkSize
        require(position >= 0 && length >= 0 && position + length <= limit) {
            "索引文件结构异常：越界读取 pos=$position len=$length"
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        val buffers = mappings.toList()
        mappings.clear()
        buffers.forEach { buffer -> unmap(buffer) }
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun unmap(buffer: MappedByteBuffer) {
        // MappedByteBuffer has no public unmap. Try the JDK/ART cleaner; if the
        // runtime blocks it, dropping the references is the only safe fallback.
        runCatching {
            val unsafeClass = Class.forName("sun.misc.Unsafe")
            val field = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }
            val unsafe = field.get(null)
            unsafeClass.getMethod("invokeCleaner", ByteBuffer::class.java)
                .invoke(unsafe, buffer)
        }
    }

    companion object {
        const val METRIC_INNER_PRODUCT = 0
        const val METRIC_L2 = 1

        data class IndexInfo(
            val dimension: Int,
            val totalVectors: Long,
            val nlist: Int,
            val metric: Int,
        )

        fun validate(path: String, expectedDimension: Int? = null): IndexInfo {
            val file = File(path)
            require(file.isFile) { "索引文件不存在: $path" }
            require(file.length() >= 64) { "索引文件过小" }
            RandomAccessFile(file, "r").use { raf ->
                fun byteAt(pos: Long): Int {
                    raf.seek(pos)
                    return raf.read() and 0xFF
                }

                fun intAt(pos: Long): Int {
                    raf.seek(pos)
                    return Integer.reverseBytes(raf.readInt())
                }

                fun longAt(pos: Long): Long {
                    raf.seek(pos)
                    return java.lang.Long.reverseBytes(raf.readLong())
                }

                fun fourccAt(pos: Long): String = buildString(4) {
                    repeat(4) { index -> append(byteAt(pos + index).toChar()) }
                }

                require(fourccAt(0) == "IwFl") {
                    "仅支持 FAISS IndexIVFFlat，实际为 ${fourccAt(0)}"
                }
                val dimension = intAt(4)
                require(dimension in 1..8192) { "索引维度异常: $dimension" }
                val total = longAt(8)
                require(longAt(16) == 1L shl 20) { "索引头校验失败" }

                fun validHeader(pos: Long): Boolean {
                    if (pos + 5 > raf.length()) return false
                    if (byteAt(pos) != 1) return false
                    val metric = intAt(pos + 1)
                    return metric == METRIC_L2 || metric == METRIC_INNER_PRODUCT
                }

                val headerPos = when {
                    validHeader(32) -> 32L
                    validHeader(24) -> 24L
                    else -> throw IllegalStateException("无法识别的 FAISS 索引头布局")
                }
                val metric = intAt(headerPos + 1)
                val nlist = longAt(headerPos + 5)
                val nprobe = longAt(headerPos + 13)
                require(nlist in 1..1_000_000L) { "nlist 异常: $nlist" }
                require(nprobe in 1..nlist) { "nprobe 异常: $nprobe" }
                require(fourccAt(headerPos + 21) in FLAT_FOURCC) {
                    "仅支持 Flat 量化器，实际为 ${fourccAt(headerPos + 21)}"
                }
                if (expectedDimension != null) {
                    require(dimension == expectedDimension) {
                        "索引维度不匹配: $dimension != $expectedDimension"
                    }
                }
                return IndexInfo(
                    dimension = dimension,
                    totalVectors = total,
                    nlist = nlist.toInt(),
                    metric = metric,
                )
            }
        }

        private const val CHUNK_SIZE = 512L * 1024 * 1024
        private val FLAT_FOURCC = setOf("IxF2", "IxFI", "IxFl")

        fun open(path: String, expectedDimension: Int? = null): FaissIvfIndex {
            val file = File(path)
            require(file.isFile) { "索引文件不存在: $path" }
            require(file.length() > 0) { "索引文件为空" }
            val mappings = mapFile(file)
            val reader = Reader(mappings, file.length())
            val index = reader.parse()
            if (expectedDimension != null) {
                require(index.dimension == expectedDimension) {
                    "索引维度不匹配: ${index.dimension} != $expectedDimension"
                }
            }
            return index
        }

        private fun mapFile(file: File): MutableList<MappedByteBuffer> {
            RandomAccessFile(file, "r").use { randomAccess ->
                val channel = randomAccess.channel
                val length = channel.size()
                val buffers = ArrayList<MappedByteBuffer>()
                var offset = 0L
                while (offset < length) {
                    val size = (length - offset).coerceAtMost(CHUNK_SIZE)
                    buffers += channel.map(FileChannel.MapMode.READ_ONLY, offset, size)
                    offset += size
                }
                return buffers
            }
        }

        private class Reader(
            private val mappings: MutableList<MappedByteBuffer>,
            private val fileLength: Long,
        ) {
            private var position = 0L
            private val chunkSize = CHUNK_SIZE

            private fun byteAt(pos: Long): Int {
                val chunk = (pos / chunkSize).toInt()
                val offset = (pos % chunkSize).toInt()
                return mappings[chunk].get(offset).toInt() and 0xFF
            }

            private fun intAt(pos: Long): Int {
                val chunk = (pos / chunkSize).toInt()
                val offset = (pos % chunkSize).toInt()
                if (offset + 4 <= chunkSize) {
                    return mappings[chunk].order(ByteOrder.LITTLE_ENDIAN).getInt(offset)
                }
                var value = 0
                for (i in 0 until 4) value = value or (byteAt(pos + i) shl (8 * i))
                return value
            }

            private fun longAt(pos: Long): Long {
                val chunk = (pos / chunkSize).toInt()
                val offset = (pos % chunkSize).toInt()
                if (offset + 8 <= chunkSize) {
                    return mappings[chunk].order(ByteOrder.LITTLE_ENDIAN).getLong(offset)
                }
                var value = 0L
                for (i in 0 until 8) value = value or (byteAt(pos + i).toLong() shl (8 * i))
                return value
            }

            private fun fourccAt(pos: Long): String = buildString(4) {
                for (i in 0 until 4) append(byteAt(pos + i).toChar())
            }

            private fun requireRange(pos: Long, length: Long) {
                require(pos >= 0 && length >= 0 && pos + length <= fileLength) {
                    "索引文件结构异常：越界读取 pos=$pos len=$length"
                }
            }

            fun parse(): FaissIvfIndex {
                require(fileLength >= 64) { "索引文件过小" }
                val outer = fourccAt(0)
                require(outer == "IwFl") {
                    "仅支持 FAISS IndexIVFFlat，实际为 $outer"
                }
                position = 4
                val header = readHeader(ivf = true)
                val dimension = header.dimension
                require(dimension in 1..8192) { "索引维度异常: $dimension" }
                val metric = header.metric
                require(metric == METRIC_L2 || metric == METRIC_INNER_PRODUCT) {
                    "不支持的 FAISS 距离类型: $metric"
                }
                val nlist = header.nlist
                val total = header.total

                val quantizerFourcc = fourccAt(position)
                require(quantizerFourcc in FLAT_FOURCC) {
                    "仅支持 Flat 量化器，实际为 $quantizerFourcc"
                }
                position += 4
                readHeader(ivf = false)
                val centroidCount = longAt(position)
                position += 8
                require(centroidCount == nlist.toLong() * dimension) {
                    "量化器大小异常: $centroidCount"
                }
                requireRange(position, centroidCount * 4)
                val centroids = FloatArray(centroidCount.toInt())
                readFloats(position, centroids)
                position += centroidCount * 4

                // DirectMap: type byte, then optional id vectors.
                val mapType = byteAt(position)
                position += 1
                val arrayCount = longAt(position)
                position += 8
                requireRange(position, arrayCount * 8)
                position += arrayCount * 8
                if (mapType == 2) {
                    val hashCount = longAt(position)
                    position += 8
                    requireRange(position, hashCount * 8)
                    position += hashCount * 8
                }

                require(fourccAt(position) == "ilar") {
                    "仅支持 ArrayInvertedLists，实际为 ${fourccAt(position)}"
                }
                position += 4
                val invNlist = longAt(position)
                position += 8
                val codeSize = longAt(position)
                position += 8
                require(invNlist.toInt() == nlist) {
                    "倒排列表数量异常: $invNlist != $nlist"
                }
                require(codeSize == dimension.toLong() * 4) {
                    "倒排编码大小异常: $codeSize"
                }

                val listSizes = IntArray(nlist)
                val codesOffsets = LongArray(nlist)
                val idsOffsets = LongArray(nlist)

                val tag = fourccAt(position)
                if (tag == "full") {
                    position += 4
                    val extra = longAt(position)
                    position += 8
                    require(extra.toInt() == nlist) { "倒排 full 标记异常" }
                    requireRange(position, nlist.toLong() * 8)
                    for (list in 0 until nlist) {
                        val size = longAt(position + list.toLong() * 8)
                        require(size in 0..Int.MAX_VALUE.toLong()) {
                            "倒排列表大小异常: $size"
                        }
                        listSizes[list] = size.toInt()
                    }
                    position += nlist.toLong() * 8
                    for (list in 0 until nlist) {
                        val size = listSizes[list]
                        requireRange(position, size.toLong() * codeSize)
                        codesOffsets[list] = position
                        position += size.toLong() * codeSize
                        requireRange(position, size.toLong() * 8)
                        idsOffsets[list] = position
                        position += size.toLong() * 8
                    }
                } else {
                    // Legacy layout: per list ids(+count) then codes(+count).
                    for (list in 0 until nlist) {
                        val idsCount = longAt(position)
                        position += 8
                        requireRange(position, idsCount * 8)
                        idsOffsets[list] = position
                        position += idsCount * 8
                        val codesCount = longAt(position)
                        position += 8
                        require(codesCount == idsCount * dimension) {
                            "倒排编码数量异常: $codesCount"
                        }
                        requireRange(position, codesCount * 4)
                        codesOffsets[list] = position
                        position += codesCount * 4
                        listSizes[list] = idsCount.toInt()
                    }
                }

                require(position <= fileLength) { "索引解析越界" }
                val centroidNorms = FloatArray(nlist) { list ->
                    var sum = 0.0
                    val offset = list * dimension
                    for (dim in 0 until dimension) {
                        val value = centroids[offset + dim].toDouble()
                        sum += value * value
                    }
                    sum.toFloat()
                }
                return FaissIvfIndex(
                    mappings = mappings,
                    chunkSize = chunkSize,
                    dimension = dimension,
                    totalVectors = total,
                    nlist = nlist,
                    metric = metric,
                    codeSize = codeSize.toInt(),
                    centroids = centroids,
                    centroidNorms = centroidNorms,
                    listSizes = listSizes,
                    codesOffsets = codesOffsets,
                    idsOffsets = idsOffsets,
                )
            }

            private data class Header(
                val dimension: Int,
                val total: Long,
                val nlist: Int,
                val metric: Int,
            )

            private fun readHeader(ivf: Boolean): Header {
                val dimension = intAt(position)
                position += 4
                val total = longAt(position)
                position += 8
                val dummy = longAt(position)
                position += 8
                require(dummy == 1L shl 20) { "索引头校验失败: $dummy" }

                // Some faiss builds write an extra int64 before the trained flag.
                // Detect it by validating the trained/metric fields that follow.
                val afterDummy = position
                val withExtra = afterDummy + 8
                val chosen = when {
                    isTrainedHeader(withExtra) -> withExtra
                    isTrainedHeader(afterDummy) -> afterDummy
                    else -> throw IllegalStateException("无法识别的 FAISS 索引头布局")
                }
                position = chosen
                val trained = byteAt(position)
                position += 1
                require(trained == 1) { "索引尚未训练" }
                val metric = intAt(position)
                position += 4
                require(metric == METRIC_L2 || metric == METRIC_INNER_PRODUCT) {
                    "不支持的 FAISS 距离类型: $metric"
                }

                if (!ivf) {
                    return Header(
                        dimension = dimension,
                        total = total,
                        nlist = 0,
                        metric = metric,
                    )
                }

                val nlist = longAt(position)
                position += 8
                val nprobe = longAt(position)
                position += 8
                require(nlist in 1..1_000_000L) { "nlist 异常: $nlist" }
                require(nprobe in 1..nlist) { "nprobe 异常: $nprobe" }
                require(total in 0..Int.MAX_VALUE.toLong()) { "向量总数异常: $total" }
                return Header(
                    dimension = dimension,
                    total = total,
                    nlist = nlist.toInt(),
                    metric = metric,
                )
            }

            private fun isTrainedHeader(pos: Long): Boolean {
                if (pos + 5 > fileLength) return false
                if (byteAt(pos) != 1) return false
                val metric = intAt(pos + 1)
                return metric == METRIC_L2 || metric == METRIC_INNER_PRODUCT
            }

            private fun readFloats(pos: Long, destination: FloatArray) {
                for (index in destination.indices) {
                    destination[index] = Float.fromBits(intAt(pos + index.toLong() * 4))
                }
            }
        }
    }
}