package com.example.pingroom.auth.domain

import com.example.pingroom.data.model.User

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Authenticated(val user: User) : AuthState()
    data class EmailNotVerified(val email: String) : AuthState()
    object Unauthenticated : AuthState()
    data class Error(val message: String) : AuthState()
}

sealed class AuthEvent {
    data class ShowToast(val message: String) : AuthEvent()
    object NavigateToHome : AuthEvent()
    data class NavigateToVerifyEmail(val email: String) : AuthEvent()
    object NavigateToLogin : AuthEvent()
}
