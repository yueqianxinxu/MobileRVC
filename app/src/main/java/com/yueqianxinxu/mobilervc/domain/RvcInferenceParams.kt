package com.yueqianxinxu.mobilervc.domain

data class RvcInferenceParams(
    val modelPath: String,
    val audioPath: String,
    val pitchShift: Int,
    val pitchAlgorithm: String,
    val indexRate: Float,
    val protect: Float,
    val outputFormat: String,
    val nativeSampleRate: Int,
    val modelSignature: ModelSignature,
    val hubertPath: String,
    val rmvpePath: String,
    val medianFilterRadius: Int,
    val envelopeRatio: Float,
    val postResampleRate: Int,
    /** Whole-chunk silence gate threshold in dBFS (e.g. -65). */
    val silenceThresholdDb: Int = -65,
    /** DEFAULT or experimental XNNPACK EP. */
    val cpuBackend: CpuBackend = CpuBackend.DEFAULT,
    /** 0 = ORT default; otherwise intra-op thread count. */
    val intraOpThreads: Int = 0,
    /** Experimental allocation-free index retrieval path. */
    val fastIndexRetrieval: Boolean = false,
    /** Experimental main-model session reuse across conversions. */
    val cacheMainSession: Boolean = false,
    /** Experimental 10 s context extraction with a middle 2 s inference window. */
    val longContext: Boolean = false,
    /** Absolute path to the bound FAISS .index file, or null. */
    val indexPath: String? = null,
    /** Persisted slice length for this model; null means "probe once". */
    val inferredT: Int? = null,
    /** Called once when T is resolved so the model config can be persisted. */
    val onInferredTResolved: ((Int) -> Unit)? = null,
)