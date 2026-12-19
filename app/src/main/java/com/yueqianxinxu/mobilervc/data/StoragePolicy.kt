package com.yueqianxinxu.mobilervc.data

const val INDEX_SPACE_MARGIN_BYTES = 64L * 1024L * 1024L

/** Binding copies the index into private storage, so keep a safety margin. */
fun hasEnoughSpaceFor(availableBytes: Long, sourceBytes: Long): Boolean {
    if (sourceBytes <= 0L) return false
    return availableBytes >= sourceBytes + INDEX_SPACE_MARGIN_BYTES
}