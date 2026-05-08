package com.smartchama.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartchama.app.navigation.AuthNavigation
import com.smartchama.app.ui.theme.SmartChamaTheme
import com.smartchama.app.viewmodel.AuthViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartChamaTheme {
                val authViewModel: AuthViewModel = viewModel()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val error = authViewModel.errorMessage

                LaunchedEffect(error) {
                    error?.let {
                        scope.launch {
                            snackbarHostState.showSnackbar(it)
                            authViewModel.clearErrors()
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    LaunchedEffect(authViewModel.isLoggedIn) {
                        if (authViewModel.isLoggedIn) {
                            val intent = Intent(this@MainActivity, ChamaDashboardActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                            finish()
                        }
                    }

                    if (!authViewModel.isLoggedIn) {
                        AuthNavigation(
                            viewModel = authViewModel,
                            onAuthSuccess = { /* handled by LaunchedEffect */ }
                        )
                    }
                }
            }
        }
    }
}