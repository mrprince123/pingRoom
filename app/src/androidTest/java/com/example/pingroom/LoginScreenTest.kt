package com.example.pingroom

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pingroom.auth.data.AuthRepositoryImpl
import com.example.pingroom.auth.ui.AuthViewModel
import com.example.pingroom.auth.ui.LoginScreen
import com.example.pingroom.ui.theme.PingRoomTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun loginScreen_displaysKeyFieldsAndActions() {
        val authRepository = AuthRepositoryImpl()
        val authViewModel = AuthViewModel(authRepository)

        composeTestRule.setContent {
            PingRoomTheme {
                LoginScreen(
                    viewModel = authViewModel,
                    onNavigateToRegister = {},
                    onNavigateToForgotPassword = {}
                )
            }
        }

        // Verify branding and text fields
        composeTestRule.onNodeWithText("💬 WhatsApp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Email Address").assertIsDisplayed()
        composeTestRule.onNodeWithText("Password").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sign In").assertIsDisplayed()
        composeTestRule.onNodeWithText("🌐 Continue with Google").assertIsDisplayed()
        composeTestRule.onNodeWithText("Register").assertIsDisplayed()
    }
}
