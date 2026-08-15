package com.astrolocal.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.core.data.Profile
import com.astrolocal.core.data.ProfileRepository
import com.astrolocal.core.data.auth.AuthBackend
import com.astrolocal.core.data.auth.AuthProvider
import com.astrolocal.core.llm.ModelManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val profiles: List<Profile> = emptyList(),
    val accountEmail: String? = null,
    val backendLabel: String = "LOCAL",
    val backendExplanation: String = "",
    val modelInstalled: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val profiles: ProfileRepository,
    private val auth: AuthProvider,
    private val astroRepository: AstroRepository,
    private val modelManager: ModelManager,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            profiles.observeAll().collect { list ->
                _state.update { it.copy(profiles = list) }
            }
        }
        viewModelScope.launch {
            auth.currentAccount.collect { account ->
                _state.update {
                    it.copy(
                        accountEmail = account?.email,
                        backendLabel = if (auth.backend == AuthBackend.FIREBASE) "CLOUD" else "LOCAL",
                        backendExplanation = when (auth.backend) {
                            AuthBackend.FIREBASE ->
                                "Signed in with a cloud account. Charts stay on this device."
                            AuthBackend.LOCAL ->
                                "Stored on this device only. No sync, no password recovery."
                        },
                    )
                }
            }
        }
        _state.update { it.copy(modelInstalled = modelManager.isInstalled()) }
    }

    fun setPrimary(id: Long) = viewModelScope.launch { profiles.setPrimary(id) }

    fun delete(id: Long) = viewModelScope.launch {
        // Drop the cached analysis too, or a re-added profile could reuse stale positions.
        astroRepository.invalidate(id)
        profiles.delete(id)
    }

    fun signOut(onDone: () -> Unit) = viewModelScope.launch {
        auth.signOut()
        onDone()
    }
}
