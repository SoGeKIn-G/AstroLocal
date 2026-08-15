package com.astrolocal.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.core.llm.KnownModels
import com.astrolocal.core.llm.MediaPipeLanguageModel
import com.astrolocal.core.llm.ModelManager
import com.astrolocal.core.llm.ModelSpec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModelUiState(
    val installed: Boolean = false,
    val installedBytes: Long = 0,
    val deviceRamBytes: Long = 0,
    val importing: Boolean = false,
    val importProgress: Float = 0f,
    val error: String? = null,
    val message: String? = null,
    val candidates: List<ModelSpec> = KnownModels.ALL,
    val testOutput: String = "",
    val testing: Boolean = false,
)

/**
 * Manages the on-device language model.
 *
 * Without a model file the app answers from templates — correct, but visibly mechanical. This
 * screen is how a real model gets in, and it exists because there is no way to bundle one: the
 * smallest usable quantised build is roughly half a gigabyte.
 */
@HiltViewModel
class ModelViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val languageModel: MediaPipeLanguageModel,
) : ViewModel() {

    private val _state = MutableStateFlow(ModelUiState())
    val state: StateFlow<ModelUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update {
            it.copy(
                installed = modelManager.isInstalled(),
                installedBytes = modelManager.installedSizeBytes(),
                deviceRamBytes = modelManager.deviceRamBytes(),
            )
        }
    }

    fun import(uri: Uri, spec: ModelSpec) {
        viewModelScope.launch {
            _state.update { it.copy(importing = true, error = null, message = null) }

            runCatching {
                modelManager.importFrom(uri, spec).collect { progress ->
                    _state.update { it.copy(importProgress = progress) }
                }
            }.onSuccess {
                // The model is loaded lazily on first use, so drop any previously loaded
                // engine to make sure the newly imported file is the one that gets used.
                languageModel.close()
                _state.update {
                    it.copy(
                        importing = false,
                        message = "${spec.displayName} installed. Readings will now be " +
                            "written by the model.",
                    )
                }
                refresh()
            }.onFailure { error ->
                _state.update {
                    it.copy(importing = false, error = error.message ?: "Import failed")
                }
            }
        }
    }

    fun delete() {
        languageModel.close()
        modelManager.delete()
        _state.update { it.copy(message = "Model removed. Back to template readings.") }
        refresh()
    }

    /** Runs one generation so the user can see whether the model actually works. */
    fun runTest() {
        viewModelScope.launch {
            _state.update { it.copy(testing = true, testOutput = "", error = null) }

            val prompt = buildString {
                appendLine("You are writing an astrology reading. Only discuss the factors listed.")
                appendLine()
                appendLine("Astrological factors for this period:")
                appendLine("- Jupiter Mahadasha is running until October 2036")
                appendLine("- Moon is in Rohini nakshatra, pada 2")
                appendLine()
                appendLine("Write two sentences.")
            }

            runCatching {
                languageModel.generate(prompt, maxTokens = 120).collect { partial ->
                    _state.update { it.copy(testOutput = it.testOutput + partial) }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(error = error.message ?: "Generation failed — the model may not fit in memory")
                }
            }

            _state.update { it.copy(testing = false) }
        }
    }
}
