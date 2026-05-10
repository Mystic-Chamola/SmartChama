package com.smartchama.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.smartchama.app.ui.auth.LoginScreen
import com.smartchama.app.ui.auth.SignupScreen
import com.smartchama.app.viewmodel.AuthViewModel

sealed class AuthScreen {
    object Login : AuthScreen()
    object Signup : AuthScreen()
}

private val AuthScreenSaver = Saver<AuthScreen, String>(
    save = {
        when (it) {
            is AuthScreen.Login -> "login"
            is AuthScreen.Signup -> "signup"
        }
    },
    restore = {
        when (it) {
            "login" -> AuthScreen.Login
            "signup" -> AuthScreen.Signup
            else -> AuthScreen.Login
        }
    }
)

@Composable
fun AuthNavigation(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
    onAuthSuccess: () -> Unit
) {
    var currentScreen by rememberSaveable(stateSaver = AuthScreenSaver) {
        mutableStateOf(AuthScreen.Login)
    }

    when (currentScreen) {
        AuthScreen.Login -> LoginScreen(
            viewModel = viewModel,
            modifier = modifier,
            onNavigateToSignup = {
                viewModel.clearErrors()
                currentScreen = AuthScreen.Signup
            },
            onLoginSuccess = onAuthSuccess
        )
        AuthScreen.Signup -> SignupScreen(
            viewModel = viewModel,
            modifier = modifier,
            onNavigateToLogin = {
                viewModel.clearErrors()
                currentScreen = AuthScreen.Login
            },
            onSignupSuccess = onAuthSuccess
        )
    }
}
