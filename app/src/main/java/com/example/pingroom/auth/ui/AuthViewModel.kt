package com.example.pingroom.auth.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pingroom.auth.data.AuthRepository
import com.example.pingroom.auth.domain.AuthEvent
import com.example.pingroom.auth.domain.AuthState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository
) : ViewModel() {

    val authState: StateFlow<AuthState> = repository.authState

    private val _eventFlow = MutableSharedFlow<AuthEvent>()
    val eventFlow: SharedFlow<AuthEvent> = _eventFlow.asSharedFlow()

    fun login(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            emitToast("Please fill in email and password")
            return
        }
        viewModelScope.launch {
            val result = repository.login(email.trim(), pass)
            result.onSuccess {
                _eventFlow.emit(AuthEvent.NavigateToHome)
            }.onFailure { err ->
                if (err.message?.contains("Email not verified", ignoreCase = true) == true) {
                    _eventFlow.emit(AuthEvent.NavigateToVerifyEmail(email.trim()))
                } else {
                    emitToast(err.localizedMessage ?: "Login failed")
                }
            }
        }
    }

    fun register(name: String, email: String, pass: String, confirmPass: String) {
        if (name.isBlank() || email.isBlank() || pass.isBlank()) {
            emitToast("All fields are required")
            return
        }
        if (pass.length < 6) {
            emitToast("Password must be at least 6 characters")
            return
        }
        if (pass != confirmPass) {
            emitToast("Passwords do not match")
            return
        }

        viewModelScope.launch {
            val result = repository.register(name.trim(), email.trim(), pass)
            result.onSuccess {
                _eventFlow.emit(AuthEvent.NavigateToVerifyEmail(email.trim()))
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Registration error")
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            val result = repository.signInWithGoogle(context)
            result.onSuccess {
                _eventFlow.emit(AuthEvent.NavigateToHome)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Google sign in error")
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            emitToast("Please enter your registered email")
            return
        }
        viewModelScope.launch {
            val result = repository.sendPasswordReset(email.trim())
            result.onSuccess {
                emitToast("Password reset link sent to $email")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to send reset link")
            }
        }
    }

    fun checkEmailVerification() {
        viewModelScope.launch {
            val result = repository.checkEmailVerified()
            result.onSuccess { verified ->
                if (verified) {
                    emitToast("Email successfully verified! Welcome!")
                    _eventFlow.emit(AuthEvent.NavigateToHome)
                } else {
                    emitToast("Email not yet verified. Please click the link in your inbox.")
                }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Verification check error")
            }
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            val result = repository.sendEmailVerification()
            result.onSuccess {
                emitToast("Verification email resent. Check your spam/inbox.")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to resend email")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _eventFlow.emit(AuthEvent.NavigateToLogin)
        }
    }

    private fun emitToast(msg: String) {
        viewModelScope.launch {
            _eventFlow.emit(AuthEvent.ShowToast(msg))
        }
    }
}
