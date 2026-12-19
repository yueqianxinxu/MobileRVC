package com.yueqianxinxu.mobilervc.data

import android.content.Context

/**
 * Persists the resolved main-model slice length (T) per model file.
 *
 * The first conversion of a dynamic-shape model probes T once (a shape-only
 * run), then stores the result here. Later chunks, later conversions and app
 * restarts reuse it instead of retrying 500 -> error -> 200 every time.
 */
class ModelFrameCache(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(modelPath: String, fileLength: Long): Int? {
        val raw = prefs.getString(keyFor(modelPath), null) ?: return null
        return decodeEntry(raw, fileLength)
    }

    fun put(modelPath: String, fileLength: Long, frames: Int) {
        prefs.edit()
            .putString(keyFor(modelPath), encodeEntry(frames, fileLength))
            .apply()
    }

    fun remove(modelPath: String) {
        prefs.edit().remove(keyFor(modelPath)).apply()
    }

    companion object {
        const val PREFS_NAME = "mobilervc_frame_cache"

        fun keyFor(modelPath: String): String = "frame:$modelPath"

        fun encodeEntry(frames: Int, fileLength: Long): String = "$frames:$fileLength"

        /**
         * Returns the cached frame count only when the model file is unchanged
         * and the value is a sane positive even number.
         */
        fun decodeEntry(raw: String, expectedFileLength: Long): Int? {
            val parts = raw.split(':')
            if (parts.size != 2) return null
            val frames = parts[0].toIntOrNull() ?: return null
            val fileLength = parts[1].toLongOrNull() ?: return null
            if (fileLength != expectedFileLength) return null
            if (frames <= 0 || frames % 2 != 0) return null
            return frames
        }
    }
}