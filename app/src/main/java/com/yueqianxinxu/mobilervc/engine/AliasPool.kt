package com.yueqianxinxu.mobilervc.engine

import com.yueqianxinxu.mobilervc.domain.ModelTensorSignature

enum class ModelInputRole {
    PHONE,
    PITCH,
    PITCHF,
    RND,
    DS,
    PHONE_LENGTHS,
}

data class AliasMatch(
    val role: ModelInputRole,
    val keyword: String,
    val exact: Boolean,
)

/**
 * Alias-based resolver for RVC exports with inconsistent input naming.
 *
 * Matching order:
 * 1. exact, case-insensitive match;
 * 2. longest contained alias (so phone_lengths beats phone and pitchf beats pitch).
 */
object AliasPool {
    val aliases: Map<ModelInputRole, List<String>> = linkedMapOf(
        ModelInputRole.PHONE to listOf("phone", "hubert", "features", "content", "feat"),
        ModelInputRole.PITCH to listOf("pitch", "f0", "pitch_coarse", "midi"),
        ModelInputRole.PITCHF to listOf("pitchf", "f0_continuous", "f0_float", "pitch_continuous"),
        ModelInputRole.RND to listOf("rnd", "noise", "noise_input", "z"),
        ModelInputRole.DS to listOf("ds", "spk", "speaker", "sid", "speaker_id"),
        ModelInputRole.PHONE_LENGTHS to listOf("phone_lengths", "lengths", "input_lengths"),
    )

    fun matchByName(nodeName: String): AliasMatch? {
        val lower = nodeName.lowercase()
        aliases.forEach { (role, keywords) ->
            val exact = keywords.firstOrNull { it.equals(lower, ignoreCase = true) }
            if (exact != null) return AliasMatch(role, exact, true)
        }

        val contained = aliases.asSequence()
            .flatMap { (role, keywords) ->
                keywords.asSequence()
                    .filter { keyword -> keyword.isNotBlank() && lower.contains(keyword.lowercase()) }
                    .map { keyword -> AliasMatch(role, keyword, false) }
            }
            .maxByOrNull { it.keyword.length }

        return contained
    }

    /**
     * Conservative blind guess when the node name is unknown.
     * Only unambiguous shapes are guessed; anything else falls back to zeros.
     */
    fun guessByShape(
        signature: ModelTensorSignature,
        phoneFrames: Int,
        assignedRoles: Set<ModelInputRole>,
    ): ModelInputRole? {
        val type = signature.type.uppercase()
        val elements = signature.shape.fold(1L) { total, dimension ->
            total * (if (dimension > 0L) dimension else 1L)
        }
        val lastDimension = signature.shape.lastOrNull()

        if (ModelInputRole.PHONE !in assignedRoles && type == "FLOAT" && lastDimension == 768L) {
            return ModelInputRole.PHONE
        }
        if (ModelInputRole.PITCH !in assignedRoles && type == "INT64" &&
            phoneFrames > 0 && elements == phoneFrames.toLong()
        ) {
            return ModelInputRole.PITCH
        }
        if (ModelInputRole.PITCHF !in assignedRoles && type == "FLOAT" &&
            phoneFrames > 0 && elements == phoneFrames.toLong()
        ) {
            return ModelInputRole.PITCHF
        }
        return null
    }
}