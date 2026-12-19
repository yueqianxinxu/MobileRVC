package com.yueqianxinxu.mobilervc.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Locale

object AudioDownloadSaver {
    const val PUBLIC_RELATIVE_DIRECTORY = "Download/MobileRVC"

    sealed interface SaveResult {
        data class Success(
            val displayName: String,
            val uri: Uri? = null,
            val file: File? = null,
        ) : SaveResult

        data class Failure(
            val message: String,
            val cause: Throwable? = null,
        ) : SaveResult

        data object PermissionRequired : SaveResult
    }

    fun saveToDownloads(context: Context, sourcePath: String): SaveResult {
        val source = File(sourcePath)
        if (!source.isFile) {
            return SaveResult.Failure("输出音频文件不存在: $sourcePath")
        }
        val displayName = displayNameFor(sourcePath)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, source, displayName)
        } else {
            saveDirect(context, source, displayName)
        }
    }

    fun displayNameFor(sourcePath: String): String {
        val name = File(sourcePath).name
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.lastIndex) {
            name
        } else {
            "MobileRVC_audio.wav"
        }
    }

    fun mimeTypeFor(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "wav" -> "audio/wav"
            "m4a", "mp4" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            else -> "audio/*"
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStore(
        context: Context,
        source: File,
        displayName: String,
    ): SaveResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeTypeFor(displayName))
            put(MediaStore.MediaColumns.RELATIVE_PATH, PUBLIC_RELATIVE_DIRECTORY)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return SaveResult.Failure("无法创建下载目录中的音频文件")

        return try {
            val output = resolver.openOutputStream(uri, "w")
                ?: error("无法打开目标文件")
            source.inputStream().use { input ->
                output.use { outputStream ->
                    input.copyTo(outputStream)
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            SaveResult.Success(displayName = displayName, uri = uri)
        } catch (throwable: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            SaveResult.Failure(
                message = throwable.localizedMessage ?: "保存到下载目录失败",
                cause = throwable,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun saveDirect(
        context: Context,
        source: File,
        displayName: String,
    ): SaveResult {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return SaveResult.PermissionRequired
        }

        var target: File? = null
        return try {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "MobileRVC",
            )
            if (!directory.exists() && !directory.mkdirs()) {
                return SaveResult.Failure("无法创建 Download/MobileRVC 目录")
            }
            target = uniqueFile(directory, displayName)
            source.inputStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            SaveResult.Success(
                displayName = target.name,
                file = target,
            )
        } catch (throwable: Throwable) {
            runCatching { target?.delete() }
            SaveResult.Failure(
                message = throwable.localizedMessage ?: "保存到下载目录失败",
                cause = throwable,
            )
        }
    }

    private fun uniqueFile(directory: File, displayName: String): File {
        val dot = displayName.lastIndexOf('.')
        val base = if (dot > 0) displayName.substring(0, dot) else displayName
        val extension = if (dot > 0) displayName.substring(dot) else ""
        var candidate = File(directory, displayName)
        var index = 1
        while (candidate.exists()) {
            candidate = File(directory, "$base ($index)$extension")
            index++
        }
        return candidate
    }
}