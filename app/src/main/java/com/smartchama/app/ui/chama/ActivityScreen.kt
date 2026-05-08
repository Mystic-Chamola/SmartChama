package com.smartchama.app.ui.chama

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.ui.components.EmptyState
import com.smartchama.app.ui.components.ShimmerPlaceholder
import com.smartchama.app.viewmodel.ChamaViewModelRefactored

@Composable
fun ActivityScreen(
    chamaId: String?,
    isAdmin: Boolean,
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier
) {
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Activity",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        when {
            isLoading -> {
                // Show shimmer while loading
                items(5) {
                    ShimmerPlaceholder(modifier = Modifier.height(80.dp).fillMaxWidth())
                }
            }
            activities.isEmpty() -> {
                item {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.List,
                        title = "No Activity",
                        subtitle = "Contributions and transactions will appear here",
                        actionText = null
                    )
                }
            }
            else -> {
                items(
                    items = activities,
                    key = { "activity_${it.id}" }
                ) { activity ->
                    if (chamaId != null) {
                        ActivityItemRow(
                            activity = activity,
                            chamaId = chamaId,
                            isAdmin = isAdmin,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}
