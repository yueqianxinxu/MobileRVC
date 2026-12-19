package com.yueqianxinxu.mobilervc.domain

object HistoryRestorer {
    fun restore(
        history: List<HistoryItem>,
        fileExists: (String) -> Boolean = { java.io.File(it).isFile },
    ): List<HistoryItem> = history
        .asSequence()
        .filterNot { item ->
            item.status == ConversionStatus.COMPLETED &&
                (item.outputPath.isNullOrBlank() || !fileExists(item.outputPath))
        }
        .map { item ->
            val interrupted = item.status == ConversionStatus.CONVERTING
            item.copy(
                status = if (interrupted) ConversionStatus.CANCELLED else item.status,
                stage = if (interrupted) "已中断" else item.stage,
                isPlaying = false,
                playbackProgress = 0f,
            )
        }
        .take(100)
        .toList()
}