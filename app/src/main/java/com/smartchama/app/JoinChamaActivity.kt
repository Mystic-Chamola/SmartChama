package com.smartchama.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.ui.chama.JoinChamaScreen
import com.smartchama.app.ui.theme.SmartChamaTheme
import com.smartchama.app.viewmodel.ChamaViewModelRefactored
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class JoinChamaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartChamaTheme {
                val viewModel: ChamaViewModelRefactored = hiltViewModel()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val error by viewModel.error.collectAsStateWithLifecycle()

                LaunchedEffect(error) {
                    error?.let {
                        scope.launch {
                            snackbarHostState.showSnackbar(it)
                            viewModel.clearError()
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        JoinChamaScreen(
                            viewModel = viewModel,
                            onJoined = { chamaId ->
                                val intent = Intent(this@JoinChamaActivity, ChamaDashboardActivity::class.java)
                                intent.putExtra("CHAMA_ID", chamaId)
                                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                startActivity(intent)
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }
}
