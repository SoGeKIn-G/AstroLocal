package com.astrolocal.core.llm

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device text generation through MediaPipe's LLM Inference API.
 *
 * Everything runs locally: the prompt contains the user's birth chart, and sending that to a
 * hosted model would break the promise the rest of the app is built on.
 *
 * Loading is lazy and failure is non-fatal. A 1–4B model needs hundreds of megabytes of RAM,
 * and on a device that cannot spare it the right behaviour is to fall back to the template
 * narrator rather than to crash — so every failure path here degrades instead of throwing.
 */
@Singleton
class MediaPipeLanguageModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelManager: ModelManager,
) : LanguageModel {

    private val _status = MutableStateFlow<ModelStatus>(ModelStatus.NotDownloaded)
    override val status = _status.asStateFlow()

    override val spec: ModelSpec
        get() = modelManager.activeSpec

    private var inference: LlmInference? = null

    /** True when a model file exists and inference can be attempted. */
    fun isAvailable(): Boolean = modelManager.modelFile()?.exists() == true

    private fun ensureLoaded(): LlmInference? {
        inference?.let { return it }

        val file: File = modelManager.modelFile()?.takeIf { it.exists() } ?: run {
            _status.value = ModelStatus.NotDownloaded
            return null
        }

        return runCatching {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTopK(40)
                .build()
            LlmInference.createFromOptions(context, options)
        }.onSuccess {
            inference = it
            _status.value = ModelStatus.Ready
        }.onFailure { error ->
            Log.w(TAG, "Could not load on-device model", error)
            _status.value = ModelStatus.Failed(error.message ?: "Model failed to load")
        }.getOrNull()
    }

    override fun generate(prompt: String, maxTokens: Int): Flow<String> = callbackFlow {
        val engine = ensureLoaded()
        if (engine == null) {
            close(IllegalStateException("No on-device model is loaded"))
            return@callbackFlow
        }

        val session = runCatching {
            LlmInferenceSession.createFromOptions(
                engine,
                LlmInferenceSession.LlmInferenceSessionOptions.builder()
                    // Low temperature: this model's job is to phrase computed facts, not to
                    // be creative with them. Creativity here reads as invention.
                    .setTemperature(0.4f)
                    .setTopK(40)
                    .build(),
            )
        }.getOrElse { error ->
            close(error)
            return@callbackFlow
        }

        val formatted = formatForChat(prompt)
        // Logged so the prompt the model actually receives can be inspected on-device.
        // Without this it is impossible to tell whether repetitive answers come from
        // repetitive prompts or from the model ignoring them.
        Log.d(TAG, "PROMPT >>>\n$formatted\n<<< END PROMPT")

        val reply = StringBuilder()

        runCatching {
            session.addQueryChunk(formatted)
            session.generateResponseAsync { partial, done ->
                reply.append(partial)
                trySend(partial)
                if (done) {
                    Log.d(TAG, "REPLY >>>\n$reply\n<<< END REPLY")
                    close()
                }
            }
        }.onFailure { error ->
            close(error)
        }

        awaitClose {
            runCatching { session.close() }
        }
    }

    /**
     * Wraps the prompt in the model's turn markers.
     *
     * MediaPipe does **not** apply a chat template — whatever is passed to `addQueryChunk`
     * reaches the model verbatim. An instruction-tuned model given bare text never enters
     * instruction-following mode; it just continues the text, which is why an ungrounded
     * build produced the same generic horoscope for every question regardless of the chart
     * facts in the prompt.
     *
     * Gemma's format is used by default because it is what the recommended builds expect.
     * Models that ignore these markers treat them as ordinary tokens, so a mismatch degrades
     * rather than breaks.
     */
    private fun formatForChat(prompt: String): String {
        val id = spec.id.lowercase()
        return when {
            id.contains("gemma") || id.contains("nakshatra") ->
                "<start_of_turn>user\n$prompt<end_of_turn>\n<start_of_turn>model\n"

            id.contains("qwen") || id.contains("llama") ->
                "<|im_start|>user\n$prompt<|im_end|>\n<|im_start|>assistant\n"

            else -> prompt
        }
    }

    override fun close() {
        runCatching { inference?.close() }
        inference = null
        _status.value = ModelStatus.NotDownloaded
    }

    private companion object {
        const val TAG = "MediaPipeLanguageModel"
    }
}
