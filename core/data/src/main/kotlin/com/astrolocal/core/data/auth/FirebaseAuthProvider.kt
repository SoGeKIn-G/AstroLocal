package com.astrolocal.core.data.auth

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Cloud accounts backed by Firebase Authentication.
 *
 * Reached entirely through reflection. That is deliberate: Firebase only initialises when a
 * `google-services.json` is present, and hard-linking the SDK would mean the project fails to
 * build for anyone who has not created a Firebase project yet. This way the app compiles and
 * runs with local accounts out of the box, and upgrades itself the moment the config file is
 * added — no code change, no rebuild of the auth layer.
 *
 * Note what does *not* go to Firebase: only the account identity. Birth data, charts and
 * readings stay on the device, because uploading them would undo the reason the model runs
 * locally in the first place.
 */
@Singleton
class FirebaseAuthProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : AuthProvider {

    override val backend = AuthBackend.FIREBASE

    private val auth: Any? by lazy {
        runCatching {
            val appClass = Class.forName("com.google.firebase.FirebaseApp")
            val apps = appClass.getMethod("getApps", Context::class.java).invoke(null, context)
            if ((apps as? List<*>).isNullOrEmpty()) return@runCatching null

            Class.forName("com.google.firebase.auth.FirebaseAuth")
                .getMethod("getInstance")
                .invoke(null)
        }.onFailure {
            Log.d(TAG, "Firebase not available: ${it.message}")
        }.getOrNull()
    }

    /** True when a google-services.json is present and Firebase initialised successfully. */
    fun isAvailable(): Boolean = auth != null

    override val currentAccount: Flow<Account?> = callbackFlow {
        val instance = auth
        if (instance == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        trySend(readCurrentUser(instance))

        // Firebase refreshes tokens in the background, so the listener is what keeps the
        // session alive across restarts without the user signing in again.
        val listenerClass = Class.forName("com.google.firebase.auth.FirebaseAuth\$AuthStateListener")
        val listener = java.lang.reflect.Proxy.newProxyInstance(
            listenerClass.classLoader,
            arrayOf(listenerClass),
        ) { _, method, _ ->
            if (method.name == "onAuthStateChanged") trySend(readCurrentUser(instance))
            null
        }

        instance.javaClass
            .getMethod("addAuthStateListener", listenerClass)
            .invoke(instance, listener)

        awaitClose {
            runCatching {
                instance.javaClass
                    .getMethod("removeAuthStateListener", listenerClass)
                    .invoke(instance, listener)
            }
        }
    }

    private fun readCurrentUser(instance: Any): Account? = runCatching {
        val user = instance.javaClass.getMethod("getCurrentUser").invoke(instance) ?: return null
        Account(
            name = user.javaClass.getMethod("getDisplayName").invoke(user) as? String ?: "",
            email = user.javaClass.getMethod("getEmail").invoke(user) as? String ?: "",
            uid = user.javaClass.getMethod("getUid").invoke(user) as? String,
        )
    }.getOrNull()

    override suspend fun signUp(name: String, email: String, password: String): AuthResult {
        val instance = auth ?: return unavailable()
        if (password.length < 6) return AuthResult.Failure("Use at least 6 characters")

        return await(
            instance.javaClass
                .getMethod(
                    "createUserWithEmailAndPassword",
                    String::class.java,
                    String::class.java,
                )
                .invoke(instance, email.trim(), password),
        ) { user ->
            runCatching { updateDisplayName(user, name.trim()) }
            Account(name.trim(), email.trim(), null)
        }
    }

    override suspend fun signIn(email: String, password: String): AuthResult {
        val instance = auth ?: return unavailable()
        return await(
            instance.javaClass
                .getMethod("signInWithEmailAndPassword", String::class.java, String::class.java)
                .invoke(instance, email.trim(), password),
        ) { Account("", email.trim(), null) }
    }

    override suspend fun signOut() {
        auth?.let { it.javaClass.getMethod("signOut").invoke(it) }
    }

    /**
     * Exchanges a Google ID token for a Firebase session.
     *
     * The token comes from Credential Manager, which handles the account picker. Firebase
     * verifies it server-side, so nothing here has to trust the client.
     */
    suspend fun signInWithGoogleIdToken(idToken: String): AuthResult {
        val instance = auth ?: return unavailable()

        val credential = runCatching {
            Class.forName("com.google.firebase.auth.GoogleAuthProvider")
                .getMethod("getCredential", String::class.java, String::class.java)
                .invoke(null, idToken, null)
        }.getOrElse {
            return AuthResult.Failure("Google sign-in is not available in this build")
        }

        val credentialClass = Class.forName("com.google.firebase.auth.AuthCredential")
        val task = runCatching {
            instance.javaClass
                .getMethod("signInWithCredential", credentialClass)
                .invoke(instance, credential)
        }.getOrElse {
            return AuthResult.Failure("Google sign-in failed to start")
        }

        return await(task) { user ->
            Account(
                name = runCatching {
                    user?.javaClass?.getMethod("getDisplayName")?.invoke(user) as? String
                }.getOrNull().orEmpty(),
                email = runCatching {
                    user?.javaClass?.getMethod("getEmail")?.invoke(user) as? String
                }.getOrNull().orEmpty(),
                uid = runCatching {
                    user?.javaClass?.getMethod("getUid")?.invoke(user) as? String
                }.getOrNull(),
            )
        }
    }

    override suspend fun sendPasswordReset(email: String): AuthResult {
        val instance = auth ?: return unavailable()
        return await(
            instance.javaClass
                .getMethod("sendPasswordResetEmail", String::class.java)
                .invoke(instance, email.trim()),
        ) { Account("", email.trim(), null) }
    }

    private fun updateDisplayName(user: Any?, name: String) {
        if (user == null) return
        val builderClass =
            Class.forName("com.google.firebase.auth.UserProfileChangeRequest\$Builder")
        val builder = builderClass.getConstructor().newInstance()
        builderClass.getMethod("setDisplayName", String::class.java).invoke(builder, name)
        val request = builderClass.getMethod("build").invoke(builder)
        user.javaClass.methods
            .firstOrNull { it.name == "updateProfile" }
            ?.invoke(user, request)
    }

    /** Bridges a Play Services Task to a coroutine without linking the SDK at compile time. */
    private suspend fun await(
        task: Any?,
        onSuccess: (Any?) -> Account,
    ): AuthResult = suspendCancellableCoroutine { continuation ->
        if (task == null) {
            continuation.resume(unavailable())
            return@suspendCancellableCoroutine
        }

        val listenerClass = Class.forName("com.google.android.gms.tasks.OnCompleteListener")
        val listener = java.lang.reflect.Proxy.newProxyInstance(
            listenerClass.classLoader,
            arrayOf(listenerClass),
        ) { _, method, args ->
            if (method.name == "onComplete" && continuation.isActive) {
                val completed = args?.firstOrNull()
                val successful = completed?.javaClass
                    ?.getMethod("isSuccessful")?.invoke(completed) as? Boolean ?: false

                if (successful) {
                    val result = completed?.javaClass?.getMethod("getResult")?.invoke(completed)
                    val user = runCatching {
                        result?.javaClass?.getMethod("getUser")?.invoke(result)
                    }.getOrNull()
                    continuation.resume(AuthResult.Success(onSuccess(user)))
                } else {
                    val exception = completed?.javaClass
                        ?.getMethod("getException")?.invoke(completed) as? Exception
                    continuation.resume(
                        AuthResult.Failure(friendlyMessage(exception)),
                    )
                }
            }
            null
        }

        task.javaClass
            .methods
            .first { it.name == "addOnCompleteListener" && it.parameterCount == 1 }
            .invoke(task, listener)
    }

    /** Firebase error text is developer-facing; users get something they can act on. */
    private fun friendlyMessage(error: Exception?): String {
        val raw = error?.message.orEmpty()
        return when {
            raw.contains("password is invalid", true) ||
                raw.contains("INVALID_LOGIN", true) -> "Incorrect email or password"
            raw.contains("no user record", true) -> "No account found for that email"
            raw.contains("already in use", true) -> "That email is already registered"
            raw.contains("network", true) -> "No connection — check your internet"
            raw.contains("badly formatted", true) -> "That email address doesn't look right"
            raw.isBlank() -> "Sign-in failed. Please try again."
            else -> raw
        }
    }

    private fun unavailable() = AuthResult.Failure(
        "Cloud accounts are not configured. Add google-services.json to enable them.",
    )

    private companion object {
        const val TAG = "FirebaseAuthProvider"
    }
}
