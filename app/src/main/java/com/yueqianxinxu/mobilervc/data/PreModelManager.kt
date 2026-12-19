package com.yueqianxinxu.mobilervc.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.yueqianxinxu.mobilervc.domain.PreModelState
import com.yueqianxinxu.mobilervc.logging.AppLogger
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class PreModelPaths(
    val hubertPath: String,
    val rmvpePath: String,
)

/**
 * Owns the two external feature-extraction models. They are intentionally not
 * bundled in the APK because their combined size is about 704 MB.
 */
class PreModelManager(context: Context) {
    private val appContext = context.applicationContext
    private val modelDir = File(appContext.filesDir, PREMODEL_DIR).apply { mkdirs() }
    private val hubertFile = File(modelDir, HUBERT_FILENAME)
    private val rmvpeFile = File(modelDir, RMVPE_FILENAME)

    fun currentState(downloading: Boolean = false, progress: Float = 0f, message: String? = null): PreModelState =
        PreModelState(
            hubertReady = isUsable(hubertFile),
            rmvpeReady = isUsable(rmvpeFile),
            downloading = downloading,
            progress = progress.coerceIn(0f, 1f),
            message = message,
        )

    fun existingPaths(): PreModelPaths? {
        if (!isUsable(hubertFile) || !isUsable(rmvpeFile)) return null
        return PreModelPaths(
            hubertPath = hubertFile.absolutePath,
            rmvpePath = rmvpeFile.absolutePath,
        )
    }

    suspend fun downloadAll(onProgress: (Float) -> Unit): PreModelPaths = withContext(Dispatchers.IO) {
        modelDir.mkdirs()
        var completed = 0

        if (!isUsable(hubertFile)) {
            downloadWithFallback(HUBERT_SOURCES, hubertFile) { progress ->
                onProgress((completed + progress) / 2f)
            }
            completed++
        } else {
            completed++
            onProgress(completed / 2f)
        }

        if (!isUsable(rmvpeFile)) {
            downloadWithFallback(RMVPE_SOURCES, rmvpeFile) { progress ->
                onProgress((completed + progress) / 2f)
            }
        }
        onProgress(1f)

        existingPaths() ?: throw IllegalStateException("前置模型下载完成后校验失败")
    }

    suspend fun importManual(uris: List<Uri>): PreModelImportReport = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) {
            return@withContext PreModelImportReport(emptyList(), emptyList(), emptyList())
        }
        modelDir.mkdirs()
        val imported = mutableListOf<PreModelKind>()
        val skipped = mutableListOf<String>()
        val failed = mutableListOf<String>()

        for (uri in uris) {
            val name = queryDisplayName(uri) ?: uri.lastPathSegment.orEmpty()
            val kind = classifyPreModel(name)
            if (kind == null) {
                skipped += name
                AppLogger.warning(
                    "PreModelManager",
                    "跳过无法识别的文件: $name（需为 .onnx，且文件名包含 hubert 或 rmvpe）",
                )
                continue
            }
            val target = when (kind) {
                PreModelKind.HUBERT -> hubertFile
                PreModelKind.RMVPE -> rmvpeFile
            }

            val temp = File(modelDir, "${target.name}.part")
            try {
                val input = appContext.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("无法读取 $name")
                input.use { source ->
                    temp.outputStream().use { destination ->
                        source.copyTo(destination)
                    }
                }
                val firstByte = temp.inputStream().use { it.read() }
                if (!hasOnnxHeader(firstByte, temp.length())) {
                    throw IllegalStateException(
                        "$name 不是有效的 ONNX（文件头不符或小于 50 MB）",
                    )
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                imported += kind
                AppLogger.info(
                    "PreModelManager",
                    "已导入 ${if (kind == PreModelKind.HUBERT) "HuBERT" else "RMVPE"}: $name " +
                        "(${target.length() / 1024 / 1024} MB)",
                )
            } catch (throwable: Throwable) {
                failed += name
                AppLogger.error("PreModelManager 手动导入失败: $name", throwable)
                temp.delete()
            }
        }

        if (imported.isEmpty()) {
            val detail = buildString {
                if (skipped.isNotEmpty()) {
                    append("无法识别文件名：${skipped.joinToString("、")}（需包含 hubert 或 rmvpe）")
                }
                if (failed.isNotEmpty()) {
                    if (isNotEmpty()) append("；")
                    append("文件无效：${failed.joinToString("、")}")
                }
            }
            throw IllegalStateException(detail.ifBlank { "未导入可识别的前置模型" })
        }
        PreModelImportReport(imported.distinct(), skipped, failed)
    }

    private suspend fun downloadWithFallback(
        sources: List<String>,
        target: File,
        onProgress: (Float) -> Unit,
    ) {
        var lastError: Throwable? = null
        for (source in sources) {
            coroutineContext.ensureActive()
            val temp = File(target.parentFile, "${target.name}.part")
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(source).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "MobileRVC/0.1 Android")
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")

                }
                val contentLength = connection.contentLengthLong
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        var downloaded = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (contentLength > 0L) {
                                onProgress((downloaded.toDouble() / contentLength).toFloat().coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                if (temp.length() < MIN_MODEL_BYTES) {
                    throw IllegalStateException("下载文件过小: ${temp.length()} bytes")
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                return
            } catch (throwable: Throwable) {
                lastError = throwable
                temp.delete()
                AppLogger.error("PreModelManager 下载失败: $source", throwable)
            } finally {
                connection?.disconnect()
            }
        }
        throw IllegalStateException(
            "所有下载源均失败: ${lastError?.localizedMessage ?: "unknown"}",
            lastError,
        )
    }

    private fun isUsable(file: File): Boolean = file.isFile && file.length() >= MIN_MODEL_BYTES

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        }
    }.getOrNull()

    private companion object {
        const val PREMODEL_DIR = "premodels"
        const val HUBERT_FILENAME = "hubert_base.onnx"
        const val RMVPE_FILENAME = "rmvpe.onnx"
        const val MIN_MODEL_BYTES = 50L * 1024L * 1024L

        val HUBERT_SOURCES = listOf(
            "https://hf-mirror.com/MidFord327/Hubert-Base-ONNX/resolve/main/hubert_base.onnx",
            "https://hf-mirror.com/skytnt/hubert-base-onnx/resolve/main/hubert_base.onnx",
            "https://huggingface.co/MidFord327/Hubert-Base-ONNX/resolve/main/hubert_base.onnx",
        )
        val RMVPE_SOURCES = listOf(
            "https://hf-mirror.com/lj1995/VoiceConversionWebUI/resolve/main/rmvpe.onnx",
            "https://hf-mirror.com/licyk/rvc-model/resolve/main/rmvpe/rmvpe.onnx",
            "https://huggingface.co/lj1995/VoiceConversionWebUI/resolve/main/rmvpe.onnx",
        )
    }
}