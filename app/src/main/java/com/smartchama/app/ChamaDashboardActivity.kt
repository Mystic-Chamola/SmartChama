package com.smartchama.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.data.DarkModePrefs
import com.smartchama.app.navigation.BottomNavGraph
import com.smartchama.app.ui.theme.SmartChamaTheme
import com.smartchama.app.viewmodel.ChamaViewModelRefactored
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ChamaDashboardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var currentChamaId by rememberSaveable { mutableStateOf(intent.getStringExtra("CHAMA_ID")) }

            // Collect saved dark mode preference
            val darkModePrefs = DarkModePrefs(applicationContext)
            val isDarkTheme by darkModePrefs.isDarkMode.collectAsStateWithLifecycle(initialValue = false)

            // Apply theme with user preference
            SmartChamaTheme(darkTheme = isDarkTheme) {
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

                // Handle system back press – go back to chama list if a chama is selected
                androidx.activity.compose.BackHandler(enabled = currentChamaId != null) {
                    currentChamaId = null
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    BottomNavGraph(
                        chamaId = currentChamaId,
                        viewModel = viewModel,
                        darkModePrefs = darkModePrefs,
                        modifier = Modifier.padding(innerPadding),
                        onCreateChama = {
                            startActivity(Intent(this@ChamaDashboardActivity, CreateChamaActivity::class.java))
                        },
                        onJoinChama = {
                            startActivity(Intent(this@ChamaDashboardActivity, JoinChamaActivity::class.java))
                        },
                        onChamaSelected = { selectedChamaId ->
                            currentChamaId = selectedChamaId
                        },
                        onNavigateToMembers = {
                            val intent = Intent(this@ChamaDashboardActivity, MemberManagementActivity::class.java)
                            intent.putExtra("CHAMA_ID", currentChamaId)
                            startActivity(intent)
                        },
                        onBackToChamaList = {
                            currentChamaId = null
                        }
                    )
                }
            }
        }
    }
}