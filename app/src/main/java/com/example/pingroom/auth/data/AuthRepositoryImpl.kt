package com.example.pingroom.auth.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.pingroom.auth.domain.AuthState
import com.example.pingroom.data.model.User
import com.example.pingroom.data.model.UserPreferences
import com.example.pingroom.notification.PingFirebaseMessagingService
import com.example.pingroom.presence.data.FirebasePresenceManager
import com.example.pingroom.presence.data.PresenceManager
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class AuthRepositoryImpl(
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() },
    private val firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() },
    private val presenceManager: PresenceManager = FirebasePresenceManager()
) : AuthRepository {

    private val auth by lazy { authProvider() }
    private val firestore by lazy { firestoreProvider() }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUserFlow: Flow<User?> = _currentUser

    private val repositoryScope = CoroutineScope(Dispatchers.IO)
    private val random = SecureRandom()
    private val codeChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    init {
        checkCurrentSession()
    }

    private fun checkCurrentSession() {
        try {
            val firebaseUser = auth.currentUser
            if (firebaseUser != null) {
                if (!firebaseUser.isEmailVerified) {
                    _authState.value = AuthState.EmailNotVerified(firebaseUser.email.orEmpty())
                } else {
                    repositoryScope.launch {
                        val user = fetchOrCreateUserProfile(
                            firebaseUser.uid,
                            firebaseUser.displayName.orEmpty().ifBlank { firebaseUser.email?.substringBefore("@") ?: "User" },
                            firebaseUser.email.orEmpty(),
                            firebaseUser.photoUrl?.toString().orEmpty()
                        )
                        _currentUser.value = user
                        _authState.value = AuthState.Authenticated(user)
                        presenceManager.trackUserPresence(firebaseUser.uid)
                        PingFirebaseMessagingService.syncFcmToken(firebaseUser.uid)
                    }
                }
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        } catch (_: Exception) {
            _authState.value = AuthState.Unauthenticated
        }
    }

    override suspend fun register(name: String, email: String, pass: String): Result<Unit> {
        return try {
            _authState.value = AuthState.Loading
            val authResult = auth.createUserWithEmailAndPassword(email, pass).await()
            val user = authResult.user ?: throw Exception("Registration failed to create user")

            // Built-in Firebase sendEmailVerification - Free on Spark
            user.sendEmailVerification().await()

            // Pre-create user profile document in Firestore
            fetchOrCreateUserProfile(user.uid, name, email, "")

            _authState.value = AuthState.EmailNotVerified(email)
            Result.success(Unit)
        } catch (e: Exception) {
            _authState.value = AuthState.Error(e.localizedMessage ?: "Registration error")
            Result.failure(e)
        }
    }

    override suspend fun login(email: String, pass: String): Result<User> {
        return try {
            _authState.value = AuthState.Loading
            val result = auth.signInWithEmailAndPassword(email, pass).await()
            val firebaseUser = result.user ?: throw Exception("User not found")

            // Strict check: Block access if email is not verified
            if (!firebaseUser.isEmailVerified) {
                _authState.value = AuthState.EmailNotVerified(email)
                return Result.failure(Exception("Email not verified. Please verify your email first."))
            }

            val user = fetchOrCreateUserProfile(
                firebaseUser.uid,
                firebaseUser.displayName.orEmpty().ifBlank { email.substringBefore("@") },
                email,
                firebaseUser.photoUrl?.toString().orEmpty()
            )
            _currentUser.value = user
            _authState.value = AuthState.Authenticated(user)
            presenceManager.trackUserPresence(user.uid)
            PingFirebaseMessagingService.syncFcmToken(user.uid)
            Result.success(user)
        } catch (e: Exception) {
            _authState.value = AuthState.Error(e.localizedMessage ?: "Invalid email or password")
            Result.failure(e)
        }
    }

    override suspend fun signInWithGoogle(context: Context): Result<User> {
        return try {
            _authState.value = AuthState.Loading
            val webClientId = resolveWebClientId(context)
            if (webClientId == null) {
                val msg = "Google Sign-In is not configured: missing default_web_client_id. Enable Google Sign-In in Firebase Console, add your app SHA-1, and update app/google-services.json."
                Log.e(TAG, msg)
                _authState.value = AuthState.Error(msg)
                return Result.failure(IllegalStateException(msg))
            }

            val activityContext = context.findActivity() ?: context
            val credentialManager = CredentialManager.create(activityContext)
            val credential = requestGoogleCredential(credentialManager, activityContext, webClientId)

            val isGoogleIdToken = credential is CustomCredential && (
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
                )
            if (!isGoogleIdToken) {
                throw IllegalStateException("Unexpected credential type: ${credential.type}")
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val authCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = auth.signInWithCredential(authCredential).await()
            val firebaseUser = authResult.user ?: throw IllegalStateException("Google Sign-In failed")

            val user = fetchOrCreateUserProfile(
                firebaseUser.uid,
                firebaseUser.displayName.orEmpty().ifBlank { "Google User" },
                firebaseUser.email.orEmpty(),
                firebaseUser.photoUrl?.toString().orEmpty()
            )
            _currentUser.value = user
            _authState.value = AuthState.Authenticated(user)
            presenceManager.trackUserPresence(user.uid)
            PingFirebaseMessagingService.syncFcmToken(user.uid)
            Result.success(user)
        } catch (e: GetCredentialCancellationException) {
            _authState.value = AuthState.Unauthenticated
            Result.failure(Exception("Sign in cancelled"))
        } catch (e: NoCredentialException) {
            Log.e(TAG, "NoCredentialException during Google Sign-In", e)
            val msg = "No Google account found on this device. Add a Google account in Settings and verify Firebase OAuth SHA-1 configuration."
            _authState.value = AuthState.Error(msg)
            Result.failure(Exception(msg, e))
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Credential provider configuration error", e)
            val msg = "Google Play Services Credential Manager is unavailable or outdated on this device."
            _authState.value = AuthState.Error(msg)
            Result.failure(Exception(msg, e))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException [${e.type}]: ${e.errorMessage}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.localizedMessage
            val msg = if (!detail.isNullOrBlank()) "Google Sign-In failed: $detail" else "Google Sign-In failed"
            _authState.value = AuthState.Error(msg)
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In error", e)
            val msg = e.localizedMessage ?: "Google sign in error"
            _authState.value = AuthState.Error(msg)
            Result.failure(e)
        }
    }

    /** Requests a Google ID credential via One Tap, falling back to the explicit Sign-In sheet. */
    private suspend fun requestGoogleCredential(
        credentialManager: CredentialManager,
        activityContext: Context,
        webClientId: String
    ): Credential {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val oneTapRequest = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            credentialManager.getCredential(activityContext, oneTapRequest).credential
        } catch (e: NoCredentialException) {
            Log.w(TAG, "One Tap returned NoCredentialException; retrying with GetSignInWithGoogleOption", e)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val explicitRequest = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            credentialManager.getCredential(activityContext, explicitRequest).credential
        }
    }

    companion object {
        private const val TAG = "AuthRepositoryImpl"

        internal fun isValidWebClientId(value: String?): Boolean {
            if (value.isNullOrBlank()) return false
            val trimmed = value.trim()
            if (trimmed.startsWith("YOUR_", ignoreCase = true)) return false
            return trimmed.endsWith(".apps.googleusercontent.com")
        }

        internal fun resolveWebClientId(context: Context): String? {
            val candidateNames = listOf("default_web_client_id", "google_web_client_id")
            for (resName in candidateNames) {
                val resId = context.resources.getIdentifier(resName, "string", context.packageName)
                if (resId != 0) {
                    val value = context.getString(resId).trim()
                    if (isValidWebClientId(value)) return value
                }
            }
            return null
        }

        internal tailrec fun Context.findActivity(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        return try {
            auth.currentUser?.sendEmailVerification()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun checkEmailVerified(): Result<Boolean> {
        return try {
            val user = auth.currentUser ?: throw Exception("No active user")
            user.reload().await()
            val verified = user.isEmailVerified
            if (verified) {
                val profile = fetchOrCreateUserProfile(
                    user.uid,
                    user.displayName.orEmpty().ifBlank { user.email?.substringBefore("@") ?: "User" },
                    user.email.orEmpty(),
                    user.photoUrl?.toString().orEmpty()
                )
                _currentUser.value = profile
                _authState.value = AuthState.Authenticated(profile)
                presenceManager.trackUserPresence(profile.uid)
                PingFirebaseMessagingService.syncFcmToken(profile.uid)
            }
            Result.success(verified)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid != null) {
                presenceManager.goOffline(uid)
                runCatching {
                    firestore.collection("users").document(uid)
                        .set(mapOf("fcmToken" to ""), SetOptions.merge())
                        .await()
                }
            }
            auth.signOut()
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(): Result<Unit> {
        return try {
            val firebaseUser = auth.currentUser ?: throw Exception("No signed in user")
            val uid = firebaseUser.uid
            presenceManager.goOffline(uid)
            firestore.collection("users").document(uid).delete().await()
            firebaseUser.delete().await()
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUserPreferences(uid: String, preferences: UserPreferences): Result<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .set(mapOf("preferences" to preferences), SetOptions.merge())
                .await()
            _currentUser.value = _currentUser.value?.copy(preferences = preferences)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun refreshCurrentUser(uid: String): Result<User> {
        return try {
            val snapshot = firestore.collection("users").document(uid).get().await()
            val user = snapshot.toObject(User::class.java) ?: throw Exception("User document not found")
            _currentUser.value = user
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchOrCreateUserProfile(
        uid: String,
        name: String,
        email: String,
        photoUrl: String
    ): User {
        val userDoc = firestore.collection("users").document(uid)
        val snapshot = userDoc.get().await()

        return if (snapshot.exists()) {
            var existing = snapshot.toObject(User::class.java) ?: User(uid = uid, name = name, email = email)
            if (existing.friendCode.isBlank()) {
                val newCode = generateFriendCodeInternal(uid)
                existing = existing.copy(friendCode = newCode, qrToken = "pingroom://invite/$newCode")
            }
            existing
        } else {
            val code = generateFriendCodeInternal(uid)
            val newUser = User(
                uid = uid,
                name = name,
                email = email,
                photoUrl = photoUrl,
                about = "Hey there! I am using PingRoom.",
                friendCode = code,
                qrToken = "pingroom://invite/$code",
                preferences = UserPreferences()
            )
            userDoc.set(newUser).await()
            newUser
        }
    }

    private suspend fun generateFriendCodeInternal(uid: String): String {
        var assigned = ""
        var attempts = 0
        while (assigned.isBlank() && attempts < 5) {
            attempts++
            val suffix = (1..6).map { codeChars[random.nextInt(codeChars.length)] }.joinToString("")
            val code = "PR-$suffix"
            val codeDoc = firestore.collection("friend_codes").document(code)
            val userDoc = firestore.collection("users").document(uid)

            val success = try {
                firestore.runTransaction { tx ->
                    if (tx.get(codeDoc).exists()) {
                        false
                    } else {
                        tx.set(codeDoc, mapOf("code" to code, "uid" to uid, "createdAt" to System.currentTimeMillis()))
                        tx.set(userDoc, mapOf("friendCode" to code, "qrToken" to "pingroom://invite/$code"), SetOptions.merge())
                        true
                    }
                }.await()
            } catch (_: Exception) {
                false
            }
            if (success) {
                assigned = code
            }
        }
        return assigned.ifBlank { "PR-${uid.take(6).uppercase()}" }
    }
}
