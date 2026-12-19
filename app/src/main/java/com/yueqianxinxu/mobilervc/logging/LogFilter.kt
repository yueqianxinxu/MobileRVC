package com.yueqianxinxu.mobilervc.logging

enum class LogFilter {
    ISSUES,
    DIAGNOSTICS,
    ALL,
}

fun filterEntries(entries: List<AppLogEntry>, filter: LogFilter): List<AppLogEntry> =
    when (filter) {
        LogFilter.ISSUES -> entries.filter {
            it.level == AppLogLevel.ERROR || it.level == AppLogLevel.WARNING
        }

        LogFilter.DIAGNOSTICS -> entries.filter { it.level == AppLogLevel.INFO }
        LogFilter.ALL -> entries
    }