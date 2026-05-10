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
fun JoinChamaScreen(
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier,
    onJoined: (String) -> Unit
) {
    var inviteCode by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf<String?>(null) }
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    // Real‑time validation
    fun validateInviteCode(): Boolean {
        val trimmed = inviteCode.trim().uppercase()
        codeError = when {
            trimmed.isBlank() -> "Invite code is required"
            trimmed.length != 6 -> "Invite code must be exactly 6 characters"
            !trimmed.matches(Regex("^[A-Z0-9]{6}$")) -> "Only letters A‑Z and numbers allowed"
            else -> null
        }
        return codeError == null
    }

    // Update invite code with uppercase, then validate
    fun onCodeChange(newCode: String) {
        inviteCode = newCode.uppercase()
        validateInviteCode()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Join Chama",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Enter the invite code shared by the chama admin",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = inviteCode,
            onValueChange = ::onCodeChange,
            label = { Text("Invite Code") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading,
            singleLine = true,
            placeholder = { Text("ABCD1234") },
            isError = codeError != null,
            supportingText = codeError?.let { { Text(it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                if (validateInviteCode()) {
                    viewModel.joinChama(inviteCode.trim()) { chamaId ->
                        onJoined(chamaId)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && codeError == null && inviteCode.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Join Chama")
            }
        }
    }
}