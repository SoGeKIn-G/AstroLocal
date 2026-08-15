package com.astrolocal.core.data.auth

import kotlinx.coroutines.flow.Flow

/** Which backend actually holds the credential. */
enum class AuthBackend(val displayName: String) {
    /** Credential lives in DataStore on this device. No sync, no password recovery. */
    LOCAL("On this device"),

    /** Credential lives in Firebase Authentication. Works across devices. */
    FIREBASE("Cloud account"),
}

/**
 * Sign-in, abstracted over where the account lives.
 *
 * The app ships working without any backend, and upgrades to Firebase the moment a
 * `google-services.json` is added — so this interface exists to keep the UI from caring
 * which one is active. See `FirebaseAuthProvider` for the switching rule.
 */
interface AuthProvider {

    val backend: AuthBackend

    /** Emits the signed-in account, or null. Survives process death. */
    val currentAccount: Flow<Account?>

    suspend fun signUp(name: String, email: String, password: String): AuthResult

    suspend fun signIn(email: String, password: String): AuthResult

    suspend fun signOut()

    /** Sends a reset email. Unsupported on the local backend, which has no way to deliver one. */
    suspend fun sendPasswordReset(email: String): AuthResult
}
