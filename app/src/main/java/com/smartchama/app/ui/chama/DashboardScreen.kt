package com.smartchama.app.ui.chama

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.smartchama.app.viewmodel.ChamaViewModelRefactored

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    chamaId: String?,
    viewModel: ChamaViewModelRefactored,
    onCreateChama: () -> Unit,
    onJoinChama: () -> Unit,
    onChamaSelected: (String) -> Unit,
    onNavigateToMembers: () -> Unit,
    onBackToChamaList: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!chamaId.isNullOrBlank()) {
        // Ensure the correct chama is selected
        viewModel.selectChama(chamaId)
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(viewModel.chama.value?.name ?: "Chama") },
                    navigationIcon = {
                        IconButton(onClick = onBackToChamaList) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            ChamaDashboardScreen(
                chamaId = chamaId,
                viewModel = viewModel,
                onNavigateToMembers = onNavigateToMembers,
                modifier = modifier.padding(innerPadding)
            )
        }
    } else {
        ChamaDashboard(
            viewModel = viewModel,
            onCreateChama = onCreateChama,
            onJoinChama = onJoinChama,
            onChamaSelected = onChamaSelected,
            modifier = modifier
        )
    }
}