package com.example.pingroom.auth

import android.content.Context
import com.example.pingroom.auth.data.AuthRepository
import com.example.pingroom.auth.data.AuthRepositoryImpl
import com.example.pingroom.auth.domain.AuthEvent
import com.example.pingroom.auth.domain.AuthState
import com.example.pingroom.auth.ui.AuthViewModel
import com.example.pingroom.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeAuthRepository
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeAuthRepository()
        viewModel = AuthViewModel(fakeRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun login_withBlankFields_emitsToastEvent() = runTest {
        viewModel.login("", "")
        val event = viewModel.eventFlow.first()
        assertTrue(event is AuthEvent.ShowToast)
        assertEquals("Please fill in email and password", (event as AuthEvent.ShowToast).message)
    }

    @Test
    fun register_withShortPassword_emitsPasswordLengthError() = runTest {
        viewModel.register("John Doe", "john@example.com", "123", "123")
        val event = viewModel.eventFlow.first()
        assertTrue(event is AuthEvent.ShowToast)
        assertEquals("Password must be at least 6 characters", (event as AuthEvent.ShowToast).message)
    }

    @Test
    fun register_withMismatchedPasswords_emitsMismatchError() = runTest {
        viewModel.register("John Doe", "john@example.com", "password123", "different123")
        val event = viewModel.eventFlow.first()
        assertTrue(event is AuthEvent.ShowToast)
        assertEquals("Passwords do not match", (event as AuthEvent.ShowToast).message)
    }

    @Test
    fun sendPasswordReset_withEmptyEmail_emitsError() = runTest {
        viewModel.sendPasswordReset("")
        val event = viewModel.eventFlow.first()
        assertTrue(event is AuthEvent.ShowToast)
        assertEquals("Please enter your registered email", (event as AuthEvent.ShowToast).message)
    }

    @Test
    fun isValidWebClientId_rejectsPlaceholderAndBlankValues() {
        assertFalse(AuthRepositoryImpl.isValidWebClientId(null))
        assertFalse(AuthRepositoryImpl.isValidWebClientId(""))
        assertFalse(AuthRepositoryImpl.isValidWebClientId("   "))
        assertFalse(AuthRepositoryImpl.isValidWebClientId("YOUR_SERVER_WEB_CLIENT_ID.apps.googleusercontent.com"))
        assertFalse(AuthRepositoryImpl.isValidWebClientId("your_client_id.apps.googleusercontent.com"))
        assertFalse(AuthRepositoryImpl.isValidWebClientId("586513573188-invalid.example.com"))
    }

    @Test
    fun isValidWebClientId_acceptsValidGoogleWebClientId() {
        assertTrue(AuthRepositoryImpl.isValidWebClientId("586513573188-testclient123.apps.googleusercontent.com"))
        assertTrue(AuthRepositoryImpl.isValidWebClientId("  586513573188-testclient123.apps.googleusercontent.com  "))
    }

    private class FakeAuthRepository : AuthRepository {
        private val _state = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        override val authState: StateFlow<AuthState> = _state
        override val currentUserFlow: Flow<User?> = MutableStateFlow(null)

        override suspend fun register(name: String, email: String, pass: String): Result<Unit> = Result.success(Unit)
        override suspend fun login(email: String, pass: String): Result<User> = Result.success(User(uid = "u1", name = "Test", email = email))
        override suspend fun signInWithGoogle(context: Context): Result<User> = Result.success(User(uid = "g1", name = "Google User"))
        override suspend fun sendPasswordReset(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun sendEmailVerification(): Result<Unit> = Result.success(Unit)
        override suspend fun checkEmailVerified(): Result<Boolean> = Result.success(true)
        override suspend fun logout(): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(): Result<Unit> = Result.success(Unit)
        override suspend fun updateUserPreferences(uid: String, preferences: com.example.pingroom.data.model.UserPreferences): Result<Unit> = Result.success(Unit)
        override suspend fun refreshCurrentUser(uid: String): Result<User> = Result.success(User(uid = uid))
    }
}
