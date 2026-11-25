package com.example.pingroom.auth.data

import android.content.Context
import com.example.pingroom.auth.domain.AuthState
import com.example.pingroom.data.model.User
import com.example.pingroom.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val currentUserFlow: Flow<User?>

    suspend fun register(name: String, email: String, pass: String): Result<Unit>
    suspend fun login(email: String, pass: String): Result<User>
    suspend fun signInWithGoogle(context: Context): Result<User>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun sendEmailVerification(): Result<Unit>
    suspend fun checkEmailVerified(): Result<Boolean>
    suspend fun logout(): Result<Unit>
    suspend fun deleteAccount(): Result<Unit>
    suspend fun updateUserPreferences(uid: String, preferences: UserPreferences): Result<Unit>
    suspend fun refreshCurrentUser(uid: String): Result<User>
}
