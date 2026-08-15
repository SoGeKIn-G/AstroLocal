package com.astrolocal.app.ui.kundli

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.app.domain.ProfileAnalysis
import com.astrolocal.core.data.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KundliState(
    val loading: Boolean = true,
    val analysis: ProfileAnalysis? = null,
    val error: String? = null,
)

@HiltViewModel
class KundliViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val astroRepository: AstroRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(KundliState())
    val state: StateFlow<KundliState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            profileRepository.observePrimary().collect { profile ->
                if (profile == null) {
                    _state.update { it.copy(loading = false, analysis = null) }
                    return@collect
                }
                runCatching { astroRepository.analyze(profile) }
                    .onSuccess { analysis ->
                        _state.update { it.copy(loading = false, analysis = analysis) }
                    }
                    .onFailure { error ->
                        _state.update { it.copy(loading = false, error = error.message) }
                    }
            }
        }
    }
}
