package com.yueqianxinxu.mobilervc.data

import com.yueqianxinxu.mobilervc.domain.ConversionStatus
import com.yueqianxinxu.mobilervc.domain.HistoryItem
import com.yueqianxinxu.mobilervc.domain.OutputFormat
import org.json.JSONArray
import org.json.JSONObject

object HistoryCodec {
    const val MAX_HISTORY = 100

    fun encode(history: List<HistoryItem>): String {
        val array = JSONArray()
        history.take(MAX_HISTORY).forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.fileName)
                    put("modelName", item.modelName)
                    put("format", item.format.name)
                    put("createdAtLabel", item.createdAtLabel)
                    put("status", item.status.name)
                    put("progress", item.progress.toDouble())
                    put("stage", item.stage)
                    put("isPlaying", item.isPlaying)
                    put("playbackProgress", item.playbackProgress.toDouble())
                    put("isSaved", item.isSaved)
                    put("outputPath", item.outputPath ?: JSONObject.NULL)
                },
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<HistoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val fileName = item.optString("fileName").trim()
                    if (id.isBlank() || fileName.isBlank()) continue
                    add(
                        HistoryItem(
                            id = id,
                            fileName = fileName,
                            modelName = item.optString("modelName", "模型"),
                            format = runCatching {
                                OutputFormat.valueOf(item.optString("format", OutputFormat.WAV.name))
                            }.getOrDefault(OutputFormat.WAV),
                            createdAtLabel = item.optString("createdAtLabel", "--:--"),
                            status = runCatching {
                                ConversionStatus.valueOf(
                                    item.optString("status", ConversionStatus.COMPLETED.name),
                                )
                            }.getOrDefault(ConversionStatus.FAILED),
                            progress = item.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                            stage = item.optString("stage", "已完成"),
                            isPlaying = item.optBoolean("isPlaying", false),
                            playbackProgress = item.optDouble("playbackProgress", 0.0)
                                .toFloat().coerceIn(0f, 1f),
                            isSaved = item.optBoolean("isSaved", false),
                            outputPath = if (item.has("outputPath") && !item.isNull("outputPath")) {
                                item.optString("outputPath").takeIf { it.isNotBlank() }
                            } else {
                                null
                            },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}