package com.astrolocal.core.llm

import kotlinx.coroutines.flow.Flow

/** Where the on-device model weights currently stand. */
sealed interface ModelStatus {
    data object NotDownloaded : ModelStatus
    data class Downloading(val fractionComplete: Float) : ModelStatus
    data object Ready : ModelStatus
    data class Failed(val reason: String) : ModelStatus
}

/**
 * Metadata for an on-device model the app can run.
 *
 * @param sizeBytes download size — a 1B int4 model is ~0.5GB and a 4B one ~2.5GB, which is
 *   why weights are downloaded on first run rather than shipped inside the APK
 * @param minimumRamBytes below this the model will OOM or thrash on the device
 */
data class ModelSpec(
    val id: String,
    val displayName: String,
    val sizeBytes: Long,
    val minimumRamBytes: Long,
    val contextTokens: Int,
)

/**
 * Text generation backed by a locally running model.
 *
 * Implementations run entirely on-device: no birth data ever leaves the phone, which is the
 * app's core privacy guarantee and the reason for the local-model constraint in the first place.
 */
interface LanguageModel {

    val spec: ModelSpec

    val status: Flow<ModelStatus>

    /**
     * Streams generated tokens.
     *
     * Streaming rather than a single suspend call because generation on a mid-range phone
     * takes seconds; showing text as it arrives is the difference between the app feeling
     * responsive and feeling broken.
     */
    fun generate(prompt: String, maxTokens: Int = 512): Flow<String>

    /** Frees native resources; the model holds hundreds of megabytes while loaded. */
    fun close()
}
