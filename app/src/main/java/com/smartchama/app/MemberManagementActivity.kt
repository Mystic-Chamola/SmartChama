package com.smartchama.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smartchama.app.ui.chama.MemberManagementScreen
import com.smartchama.app.ui.theme.SmartChamaTheme
import com.smartchama.app.viewmodel.ChamaViewModelRefactored
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MemberManagementActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val chamaId = intent.getStringExtra("CHAMA_ID")

        setContent {
            SmartChamaTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val viewModel: ChamaViewModelRefactored = hiltViewModel()
                    MemberManagementScreen(
                        chamaId = chamaId,
                        viewModel = viewModel,
                        modifier = Modifier
                    )
                }
            }
        }
    }
}