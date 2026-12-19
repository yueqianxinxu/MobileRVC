package com.yueqianxinxu.mobilervc.data

import com.yueqianxinxu.mobilervc.domain.ModelSignature
import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature
import com.yueqianxinxu.mobilervc.domain.RvcModel
import com.yueqianxinxu.mobilervc.domain.RvcModelSource
import org.json.JSONArray
import org.json.JSONObject

object ModelCodec {
    fun encode(models: List<RvcModel>): String {
        val array = JSONArray()
        models.forEach { model ->
            array.put(
                JSONObject().apply {
                    put("id", model.id)
                    put("name", model.name)
                    put("version", model.version)
                    put("sampleRate", model.sampleRate)
                    put("algorithm", model.algorithm)
                    put("source", model.source.name)
                    put("onnxUri", model.onnxUri ?: JSONObject.NULL)
                    put("indexUri", model.indexUri ?: JSONObject.NULL)
                    put("modelSignature", model.modelSignature?.let(::encodeSignature) ?: JSONObject.NULL)
                    put("inferredT", model.inferredT ?: JSONObject.NULL)
                    put("lastUsedAt", model.lastUsedAt)
                },
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<RvcModel> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val name = item.optString("name").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        RvcModel(
                            id = id,
                            name = name,
                            version = item.optString("version", "v2"),
                            sampleRate = item.optString("sampleRate", "48kHz"),
                            algorithm = item.optString("algorithm", "RMVPE"),
                            source = runCatching {
                                RvcModelSource.valueOf(
                                    item.optString("source", RvcModelSource.BUILT_IN.name),
                                )
                            }.getOrDefault(RvcModelSource.BUILT_IN),
                            onnxUri = item.optionalString("onnxUri"),
                            indexUri = item.optionalString("indexUri"),
                            modelSignature = item.optJSONObject("modelSignature")?.let(::decodeSignature),
                            inferredT = if (item.has("inferredT") && !item.isNull("inferredT")) {
                                item.optInt("inferredT").takeIf { it > 0 && it % 2 == 0 }
                            } else {
                                null
                            },
                            lastUsedAt = item.optLong("lastUsedAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeSignature(signature: ModelSignature): JSONObject =
        JSONObject().apply {
            put("version", signature.version)
            put(
                "inputs",
                JSONArray().apply {
                    signature.inputs.forEach { input ->
                        put(
                            JSONObject().apply {
                                put("name", input.name)
                                put("type", input.type)
                                put(
                                    "shape",
                                    JSONArray().apply {
                                        input.shape.forEach { dimension -> put(dimension) }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }

    private fun decodeSignature(json: JSONObject): ModelSignature? = runCatching {
        val inputsJson = json.optJSONArray("inputs") ?: return@runCatching null
        val inputs = buildList {
            for (index in 0 until inputsJson.length()) {
                val item = inputsJson.optJSONObject(index) ?: continue
                val name = item.optString("name").trim()
                if (name.isBlank()) continue
                val shapeJson = item.optJSONArray("shape")
                val shape = buildList {
                    if (shapeJson != null) {
                        for (dimension in 0 until shapeJson.length()) {
                            add(shapeJson.optLong(dimension))
                        }
                    }
                }
                add(
                    ModelTensorSignature(
                        name = name,
                        shape = shape,
                        type = item.optString("type", "UNKNOWN"),
                    ),
                )
            }
        }
        ModelSignature(
            version = json.optString("version", "v2"),
            inputs = inputs,
        )
    }.getOrNull()

    private fun JSONObject.optionalString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }
}