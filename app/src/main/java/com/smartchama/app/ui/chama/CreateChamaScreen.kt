package com.smartchama.app.ui.chama

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.viewmodel.ChamaViewModelRefactored

@Composable
fun CreateChamaScreen(
    viewModel: ChamaViewModelRefactored,
    onChamaCreated: (String) -> Unit
) {
    var chamaName by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    // Real‑time validation
    fun validateName(): Boolean {
        nameError = when {
            chamaName.isBlank() -> "Chama name is required"
            chamaName.length > 50 -> "Name must be ≤ 50 characters"
            else -> null
        }
        return nameError == null
    }

    // Validate on each change
    LaunchedEffect(chamaName) {
        validateName()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Create New Chama",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = chamaName,
            onValueChange = { chamaName = it },
            label = { Text("Chama Name") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading,
            singleLine = true,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Display server-side error if any
        error?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(
            onClick = {
                if (validateName()) {
                    viewModel.createChama(chamaName) { chamaId ->
                        onChamaCreated(chamaId)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && nameError == null && chamaName.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("Create Chama")
            }
        }
    }
}
