package com.astrolocal.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.core.data.auth.AccountRepository
import com.astrolocal.core.data.auth.AuthBackend
import com.astrolocal.core.data.auth.AuthProvider
import com.astrolocal.core.data.auth.AuthResult
import com.astrolocal.core.data.auth.FirebaseAuthProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthState(
    val checkingSession: Boolean = true,
    val isSignUp: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val authenticated: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val backend: AuthBackend = AuthBackend.LOCAL,
    val googleAvailable: Boolean = false,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthProvider,
    private val localAccounts: AccountRepository,
    private val firebase: FirebaseAuthProvider,
    private val google: GoogleSignInHelper,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Restore the session before showing anything. Without this the user is asked to
            // sign in on every cold start, which is the single most annoying thing an app can
            // do — and the credential is already on the device.
            val existing = auth.currentAccount.first()
            if (existing != null) {
                _state.update {
                    it.copy(checkingSession = false, authenticated = true, backend = auth.backend)
                }
                return@launch
            }

            // No session: open on sign-up if this device has never registered, so a
            // first-run user is not asked to sign in to an account that does not exist.
            val registered = runCatching { localAccounts.isRegistered.first() }.getOrDefault(false)
            _state.update {
                it.copy(
                    checkingSession = false,
                    isSignUp = !registered && auth.backend == AuthBackend.LOCAL,
                    backend = auth.backend,
                    googleAvailable = google.isAvailable(),
                )
            }
        }
    }

    fun setSignUp(value: Boolean) =
        _state.update { it.copy(isSignUp = value, error = null, notice = null) }

    fun onNameChange(value: String) = _state.update { it.copy(name = value, error = null) }

    fun onEmailChange(value: String) = _state.update { it.copy(email = value, error = null) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, error = null) }

    fun submit() {
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, notice = null) }

            val result = if (current.isSignUp) {
                auth.signUp(current.name, current.email, current.password)
            } else {
                auth.signIn(current.email, current.password)
            }

            when (result) {
                is AuthResult.Success ->
                    _state.update { it.copy(loading = false, authenticated = true) }

                is AuthResult.Failure ->
                    _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    fun forgotPassword() {
        val email = _state.value.email
        viewModelScope.launch {
            when (val result = auth.sendPasswordReset(email)) {
                is AuthResult.Success ->
                    _state.update { it.copy(notice = "Reset link sent to $email") }

                is AuthResult.Failure ->
                    _state.update { it.copy(error = result.message) }
            }
        }
    }

    /**
     * Google sign-in. Needs an Activity context because Credential Manager shows UI.
     */
    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }

            when (val outcome = google.requestIdToken(activityContext)) {
                is GoogleSignInOutcome.Success ->
                    when (val result = firebase.signInWithGoogleIdToken(outcome.idToken)) {
                        is AuthResult.Success ->
                            _state.update { it.copy(loading = false, authenticated = true) }
                        is AuthResult.Failure ->
                            _state.update { it.copy(loading = false, error = result.message) }
                    }

                // A cancelled picker is a deliberate user action, not an error to shout about.
                GoogleSignInOutcome.Cancelled ->
                    _state.update { it.copy(loading = false) }

                is GoogleSignInOutcome.Failure ->
                    _state.update { it.copy(loading = false, error = outcome.message) }
            }
        }
    }

    /** Uses the app without an account. The guest session persists like any other. */
    fun continueWithoutAccount() {
        viewModelScope.launch {
            localAccounts.continueAsGuest()
            _state.update { it.copy(authenticated = true) }
        }
    }
}
