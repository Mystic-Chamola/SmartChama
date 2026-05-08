package com.smartchama.app.ui.chama

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.model.Member
import com.smartchama.app.ui.components.EmptyState
import com.smartchama.app.viewmodel.ChamaViewModelRefactored
import com.valentinilk.shimmer.shimmer

/**
 * Shimmer placeholder for loading state.
 */
@Composable
private fun ShimmerPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier = modifier.shimmer()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ) {}
    }
}

@Composable
fun MemberManagementScreen(
    chamaId: String?,
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier
) {
    val chama by viewModel.chama.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val isAdmin = viewModel.isCurrentUserAdmin()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Member Management",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        when {
            isLoading && chama == null -> {
                // Show shimmer while loading
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(3) {
                        ShimmerPlaceholder(modifier = Modifier.height(80.dp).fillMaxWidth())
                    }
                }
                return@Column
            }
            error != null -> {
                Text(
                    text = error!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                return@Column
            }
            chamaId == null || chama == null -> {
                Text(
                    text = "Chama not found",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp)
                )
                return@Column
            }
        }

        val members = chama?.members ?: emptyList()
        if (members.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Group,
                title = "No Members",
                subtitle = "This chama has no members yet. Invite others using the invite code!",
                actionText = null
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(members) { member ->
                    MemberItem(
                        member = member,
                        isAdmin = isAdmin,
                        onPromote = {
                            viewModel.promoteMember(chamaId, member.userId) { success, _ ->
                                if (!success) { /* snackbar handled by ViewModel */ }
                            }
                        },
                        onRemove = {
                            viewModel.removeMember(chamaId, member.userId) { success, _ ->
                                if (!success) { /* snackbar handled by ViewModel */ }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MemberItem(
    member: Member,
    isAdmin: Boolean,
    onPromote: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = member.name.ifEmpty { "Unknown Member" },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Role: ${member.role}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isAdmin && member.role != "admin") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPromote,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = "Promote to Admin",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Button(
                        onClick = onRemove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}