package com.yueqianxinxu.mobilervc.domain

const val FOOTER_COPY = "© 2026 跃迁信绪 | B站：跃迁信绪 | 基于 RVC & ONNX 开源构建。"
const val MIT_NOTICE = "本软件基于 RVC (MIT协议) 与 ONNX Runtime 构建，仅供学习交流。"
const val REPO_URL = "https://github.com/yueqianxinxu/MobileRVC"

/** Footer label derived from the installed package version (never hard-coded). */
fun versionLabel(versionName: String?): String =
    versionName?.trim()?.takeIf { it.isNotEmpty() }?.let { "v$it · Release" } ?: "Release"