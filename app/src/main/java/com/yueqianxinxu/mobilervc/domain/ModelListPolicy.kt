package com.yueqianxinxu.mobilervc.domain

/**
 * Ordering / collapsing / filtering rules for the model picker and the
 * settings model list. Kept pure so both UI surfaces share one behaviour.
 */
object ModelListPolicy {
    const val COLLAPSED_COUNT = 3

    /** Most recently selected first; ties keep the caller's order (stable sort). */
    fun ordered(models: List<RvcModel>): List<RvcModel> =
        models.sortedByDescending { it.lastUsedAt }

    fun visible(models: List<RvcModel>, expanded: Boolean): List<RvcModel> {
        val ordered = ordered(models)
        return if (expanded) ordered else ordered.take(COLLAPSED_COUNT)
    }

    fun filter(models: List<RvcModel>, query: String): List<RvcModel> {
        val keyword = query.trim()
        if (keyword.isEmpty()) return models
        return models.filter { model -> model.name.contains(keyword, ignoreCase = true) }
    }
}