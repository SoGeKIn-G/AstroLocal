package com.astrolocal.core.data.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

data class Account(val name: String, val email: String, val uid: String? = null)

sealed interface AuthResult {
    data class Success(val account: Account) : AuthResult
    data class Failure(val message: String) : AuthResult
}

private val Context.authStore by preferencesDataStore("nakshatra_account")

/**
 * Device-local accounts.
 *
 * There is no server behind this, so "sign up" creates a credential on this phone and nothing
 * is transmitted anywhere — which matches the rest of the app, where birth data never leaves
 * the device. The trade-offs are real and the UI states them: no cross-device sync and no
 * password recovery.
 *
 * The password is salted and iterated rather than stored in the clear, so a device backup or
 * a shared phone does not leak a password the user has probably reused elsewhere.
 */
@Singleton
class AccountRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : AuthProvider {

    override val backend = AuthBackend.LOCAL

    private object Keys {
        val NAME = stringPreferencesKey("name")
        val EMAIL = stringPreferencesKey("email")
        val SALT = stringPreferencesKey("salt")
        val HASH = stringPreferencesKey("hash")

        /**
         * Separate from the credential on purpose: signing out clears the session but keeps
         * the account, so the user is not forced to re-register.
         */
        val SESSION_ACTIVE = booleanPreferencesKey("session_active")
    }

    /**
     * The signed-in account, or null.
     *
     * Reading this from disk is what makes the session survive app restarts — the user signs
     * in once, not every launch.
     */
    override val currentAccount: Flow<Account?> = context.authStore.data.map { prefs ->
        if (prefs[Keys.SESSION_ACTIVE] != true) return@map null
        val email = prefs[Keys.EMAIL] ?: return@map null
        Account(name = prefs[Keys.NAME].orEmpty(), email = email)
    }

    val isRegistered: Flow<Boolean> = context.authStore.data.map { it[Keys.HASH] != null }

    override suspend fun signUp(name: String, email: String, password: String): AuthResult {
        if (name.isBlank()) return AuthResult.Failure("Please enter your name")
        if (!email.contains('@') || !email.substringAfterLast('@').contains('.')) {
            return AuthResult.Failure("That email address doesn't look right")
        }
        if (password.length < 6) return AuthResult.Failure("Use at least 6 characters")

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()

        context.authStore.edit { prefs ->
            prefs[Keys.NAME] = name.trim()
            prefs[Keys.EMAIL] = email.trim().lowercase()
            prefs[Keys.SALT] = salt
            prefs[Keys.HASH] = hash(password, salt)
            prefs[Keys.SESSION_ACTIVE] = true
        }
        return AuthResult.Success(Account(name.trim(), email.trim().lowercase()))
    }

    override suspend fun signIn(email: String, password: String): AuthResult {
        val prefs = context.authStore.data.first()
        val storedEmail = prefs[Keys.EMAIL]
            ?: return AuthResult.Failure("No account on this device yet — sign up first")
        val salt = prefs[Keys.SALT] ?: return AuthResult.Failure("Account data is incomplete")
        val storedHash = prefs[Keys.HASH] ?: return AuthResult.Failure("Account data is incomplete")

        if (!storedEmail.equals(email.trim(), ignoreCase = true)) {
            return AuthResult.Failure("No account found for that email on this device")
        }
        if (hash(password, salt) != storedHash) {
            return AuthResult.Failure("Incorrect password")
        }

        context.authStore.edit { it[Keys.SESSION_ACTIVE] = true }
        return AuthResult.Success(Account(prefs[Keys.NAME].orEmpty(), storedEmail))
    }

    override suspend fun signOut() {
        context.authStore.edit { it[Keys.SESSION_ACTIVE] = false }
    }

    override suspend fun sendPasswordReset(email: String): AuthResult =
        AuthResult.Failure(
            "Password reset needs a cloud account. This device stores your login locally, " +
                "so there is no way to email you a reset link.",
        )

    /** Marks a guest session so "skip" is also remembered across launches. */
    suspend fun continueAsGuest() {
        context.authStore.edit { prefs ->
            prefs[Keys.SESSION_ACTIVE] = true
            if (prefs[Keys.EMAIL] == null) prefs[Keys.EMAIL] = GUEST_EMAIL
            if (prefs[Keys.NAME] == null) prefs[Keys.NAME] = "Guest"
        }
    }

    /**
     * Iterated SHA-256. The repetitions make offline guessing meaningfully slower than a
     * single hash without pulling in a KDF dependency. Firebase handles this properly when
     * the cloud backend is enabled.
     */
    private fun hash(password: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var value = (saltHex + password).toByteArray()
        repeat(10_000) { value = digest.digest(value) }
        return value.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    companion object {
        const val GUEST_EMAIL = "guest@local"
    }
}
