package com.astrolocal.core.llm

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Models known to work with this app's prompt format. */
object KnownModels {

    val GEMMA_3_1B = ModelSpec(
        id = "gemma3-1b-it-int4",
        displayName = "Gemma 3 1B (int4)",
        sizeBytes = 555L * 1024 * 1024,
        minimumRamBytes = 3L * 1024 * 1024 * 1024,
        contextTokens = 2048,
    )

    val GEMMA_3N_E2B = ModelSpec(
        id = "gemma-3n-e2b-it-int4",
        displayName = "Gemma 3n E2B (int4)",
        sizeBytes = 3100L * 1024 * 1024,
        minimumRamBytes = 6L * 1024 * 1024 * 1024,
        contextTokens = 4096,
    )

    /** A model fine-tuned on this app's own signal format — see the Kaggle notebook. */
    val NAKSHATRA_TUNED = ModelSpec(
        id = "nakshatra-jyotish-1b-int4",
        displayName = "Nakshatra Jyotish 1B (fine-tuned)",
        sizeBytes = 560L * 1024 * 1024,
        minimumRamBytes = 3L * 1024 * 1024 * 1024,
        contextTokens = 2048,
    )

    val ALL = listOf(GEMMA_3_1B, NAKSHATRA_TUNED, GEMMA_3N_E2B)
}

/**
 * Finds, imports and reports on the on-device model file.
 *
 * Weights live in app-internal storage rather than in the APK: even the smallest usable
 * quantised model is around half a gigabyte, which no app bundle can carry. The user either
 * imports a `.task` file they already have or downloads one, and until then the app runs on
 * the template narrator.
 */
@Singleton
class ModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val modelsDir: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    var activeSpec: ModelSpec = KnownModels.GEMMA_3_1B
        private set

    /** The first `.task` file present, if any. */
    fun modelFile(): File? =
        modelsDir.listFiles()?.firstOrNull { it.extension == "task" && it.length() > 0 }

    fun isInstalled(): Boolean = modelFile() != null

    fun installedSizeBytes(): Long = modelFile()?.length() ?: 0L

    /** Total RAM, used to warn before a model that cannot fit is installed. */
    fun deviceRamBytes(): Long {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        return info.totalMem
    }

    fun canRun(spec: ModelSpec): Boolean = deviceRamBytes() >= spec.minimumRamBytes

    /**
     * Copies a user-picked `.task` file into internal storage.
     *
     * Importing is offered alongside downloading because Gemma weights sit behind a licence
     * acceptance on Hugging Face — an unattended download would fail for most users, whereas
     * a file they have already obtained always works.
     */
    fun importFrom(uri: Uri, spec: ModelSpec = KnownModels.GEMMA_3_1B): Flow<Float> = flow {
        emit(0f)
        val target = File(modelsDir, "${spec.id}.task")
        val total = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            ?: -1L

        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(1 shl 20)
                var copied = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    if (total > 0) emit((copied.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        } ?: error("Could not open the selected file")

        activeSpec = spec
        emit(1f)
    }.flowOn(Dispatchers.IO)

    fun delete() {
        modelsDir.listFiles()?.forEach { it.delete() }
    }
}
