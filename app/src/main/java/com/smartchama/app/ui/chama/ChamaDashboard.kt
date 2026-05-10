package com.smartchama.app.ui.chama

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.google.accompanist.swiperefresh.SwipeRefresh
import com.google.accompanist.swiperefresh.rememberSwipeRefreshState
import com.smartchama.app.model.ActivityItem
import com.smartchama.app.model.Chama
import com.smartchama.app.model.Contribution
import com.smartchama.app.ui.components.InitialsAvatar
import com.smartchama.app.util.CurrencyFormatter
import com.smartchama.app.viewmodel.ChamaViewModelRefactored
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/**
 * Reusable shimmer placeholder for loading states.
 */
@Composable
private fun ShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp)
) {
    Box(modifier = modifier.shimmer()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ) {}
    }
}

/**
 * Reusable empty state component for consistent UX.
 */
@Composable
private fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        actionText?.let {
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(it)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardTab(
    chamaId: String,
    viewModel: ChamaViewModelRefactored,
    contributions: List<Contribution>,
    totalSavings: Double,
    chamaDetailsState: ChamaViewModelRefactored.ChamaDetailsState,
    leaderboard: List<ChamaViewModelRefactored.LeaderboardEntry>,
    onNavigateToMembers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var contributionAmount by remember { mutableStateOf("") }
    var showSuccessMessage by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(Contribution.DEFAULT_CATEGORY) }
    var showCategoryDropdown by remember { mutableStateOf(false) }

    var showEditContributionDialog by remember { mutableStateOf(false) }
    var editContributionAmount by remember { mutableStateOf("") }
    var editContributionAmountError by remember { mutableStateOf<String?>(null) }
    var contributionToEdit by remember { mutableStateOf<Contribution?>(null) }

    // Pagination state from ViewModel
    val pagedContributions by viewModel.pagedContributions.collectAsStateWithLifecycle()
    val hasMoreData by viewModel.hasMoreData.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()

    // Fallback: use full contributions list if pagination is empty
    val displayContributions = if (pagedContributions.isNotEmpty()) pagedContributions else contributions

    // Auto-refresh first page when contributions are loaded (prevent empty state)
    LaunchedEffect(contributions.size) {
        if (contributions.isNotEmpty() && pagedContributions.isEmpty()) {
            viewModel.refreshPagedContributions()
        }
    }

    // Amount validation state
    var amountError by remember { mutableStateOf<String?>(null) }

    fun validateAmount(): Boolean {
        val amount = contributionAmount.toDoubleOrNull()
        amountError = when {
            contributionAmount.isBlank() -> null
            amount == null -> "Please enter a valid number"
            amount <= 0 -> "Amount must be greater than 0"
            amount > 10_000_000 -> "Amount cannot exceed 10,000,000 KES"
            else -> null
        }
        return amountError == null
    }

    LaunchedEffect(contributionAmount) { validateAmount() }

    LaunchedEffect(showSuccessMessage) {
        if (showSuccessMessage) delay(3000)
        showSuccessMessage = false
    }

    if (showEditContributionDialog) {
        AlertDialog(
            onDismissRequest = { showEditContributionDialog = false },
            title = { Text("Update Contribution") },
            text = {
                Column {
                    Text("Enter your contribution amount (KES)", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = editContributionAmount,
                        onValueChange = { editContributionAmount = it; editContributionAmountError = null },
                        label = { Text("Amount (KES)") },
                        isError = editContributionAmountError != null,
                        supportingText = editContributionAmountError?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newAmount = editContributionAmount.toDoubleOrNull()
                        when {
                            newAmount == null -> editContributionAmountError = "Please enter a valid number"
                            newAmount <= 0 -> editContributionAmountError = "Amount must be greater than 0"
                            else -> {
                                if (contributionToEdit != null) {
                                    viewModel.updateContribution(chamaId, contributionToEdit!!.id, newAmount) { success, _ ->
                                        if (success) showEditContributionDialog = false
                                    }
                                } else {
                                    viewModel.addContribution(newAmount, Contribution.DEFAULT_CATEGORY) { success, _ ->
                                        if (success) showEditContributionDialog = false
                                    }
                                }
                            }
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditContributionDialog = false }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        when (val state = chamaDetailsState) {
            is ChamaViewModelRefactored.ChamaDetailsState.Loading -> {
                item { ShimmerPlaceholder(modifier = Modifier.height(60.dp).fillMaxWidth()) }
                item { ShimmerPlaceholder(modifier = Modifier.height(120.dp).fillMaxWidth()) }
                item { ShimmerPlaceholder(modifier = Modifier.height(200.dp).fillMaxWidth()) }
                item { ShimmerPlaceholder(modifier = Modifier.height(300.dp).fillMaxWidth()) }
            }
            is ChamaViewModelRefactored.ChamaDetailsState.Error -> {
                item { Text(text = state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
            }
            is ChamaViewModelRefactored.ChamaDetailsState.Data -> {
                val chama = state.chama

                // Chama header with avatar
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        InitialsAvatar(
                            name = chama.name,
                            modifier = Modifier.size(80.dp),
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = chama.name,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Active Savings Group",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Enhanced ChamaDetailsCard
                item {
                    ChamaDetailsCard(
                        chama = chama,
                        totalSavings = totalSavings,
                        onNavigateToMembers = onNavigateToMembers,
                        onEditContribution = {
                            val userId = viewModel.getCurrentUserId()
                            val userContributions = contributions.filter { it.userId == userId }
                            if (userContributions.isNotEmpty()) {
                                contributionToEdit = userContributions.maxByOrNull { it.timestamp }
                                editContributionAmount = contributionToEdit?.amount?.toString() ?: ""
                            } else editContributionAmount = ""
                            editContributionAmountError = null
                            showEditContributionDialog = true
                        }
                    )
                }

                // Chart card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(2.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Savings Over Time", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(12.dp))
                            CumulativeSavingsChart(contributions = contributions)
                        }
                    }
                }

                // Polished contribution form
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(2.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Make a Contribution", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(12.dp))

                            ExposedDropdownMenuBox(
                                expanded = showCategoryDropdown,
                                onExpandedChange = { showCategoryDropdown = !showCategoryDropdown }
                            ) {
                                OutlinedTextField(
                                    value = selectedCategory,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Category") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showCategoryDropdown) },
                                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = showCategoryDropdown,
                                    onDismissRequest = { showCategoryDropdown = false }
                                ) {
                                    Contribution.CATEGORIES.forEach { category ->
                                        DropdownMenuItem(
                                            text = { Text(category) },
                                            onClick = { selectedCategory = category; showCategoryDropdown = false }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = contributionAmount,
                                onValueChange = { contributionAmount = it },
                                label = { Text("Amount (KES)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                isError = amountError != null,
                                supportingText = amountError?.let { { Text(it) } },
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (errorMessage != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            if (showSuccessMessage) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(text = "Contribution saved successfully!", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            FilledTonalButton(
                                onClick = {
                                    if (validateAmount()) {
                                        val amount = contributionAmount.toDouble()
                                        isSubmitting = true
                                        errorMessage = null
                                        viewModel.addContribution(
                                            amount = amount,
                                            category = selectedCategory,
                                            onComplete = { success, error ->
                                                isSubmitting = false
                                                if (success) {
                                                    contributionAmount = ""
                                                    selectedCategory = Contribution.DEFAULT_CATEGORY
                                                    showSuccessMessage = true
                                                } else errorMessage = error
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !isSubmitting && amountError == null && contributionAmount.isNotBlank()
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Add Contribution")
                                }
                            }
                        }
                    }
                }

                // Leaderboard section
                item {
                    Text(
                        text = "Top Contributors",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (leaderboard.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            Text("No contributions yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(leaderboard, key = { "leaderboard_${it.userId}" }) { entry ->
                        val position = leaderboard.indexOf(entry) + 1
                        LeaderboardItem(position = position, entry = entry, modifier = Modifier.animateItem())
                    }
                }

                // Contributions list – use fallback if paginated is empty
                if (displayContributions.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.AccountBalanceWallet,
                            title = "No Contributions Yet",
                            subtitle = "Be the first to contribute to this chama!",
                            actionText = null
                        )
                    }
                } else {
                    items(displayContributions) { contribution ->
                        ContributionItem(
                            contribution = contribution,
                            userName = viewModel.userNames.value[contribution.userId] ?: "Unknown",
                            isAdmin = viewModel.isCurrentUserAdmin(),
                            onEdit = {
                                viewModel.updateContribution(chamaId, contribution.id, contribution.amount) { success, _ ->
                                    // optional snackbar
                                }
                            },
                            onDelete = {
                                viewModel.deleteContribution(chamaId, contribution.id) { success, _ ->
                                    // optional snackbar
                                }
                            }
                        )
                    }
                    if (hasMoreData && pagedContributions.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { viewModel.loadMoreContributions() },
                                enabled = !isLoadingMore,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isLoadingMore) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                else Text("Load More")
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
            is ChamaViewModelRefactored.ChamaDetailsState.NotFound -> {
                item { Text("Chama not found") }
            }
        }
    }
}

@Composable
fun ActivityTab(
    chamaId: String,
    isAdmin: Boolean,
    viewModel: ChamaViewModelRefactored,
    activities: List<ActivityItem>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item { Text("Live Activity Feed", style = MaterialTheme.typography.titleMedium) }
        if (activities.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.List,
                    title = "No Activity",
                    subtitle = "Contributions and transactions will appear here",
                    actionText = null
                )
            }
        } else {
            items(activities, key = { "activity_${it.id}" }) { activity ->
                ActivityItemRow(activity = activity, chamaId = chamaId, isAdmin = isAdmin, viewModel = viewModel, modifier = Modifier.animateItem())
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun ActivityFeed(
    chamaId: String,
    isAdmin: Boolean,
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier
) {
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Live Activity Feed", style = MaterialTheme.typography.titleMedium) }
        if (activities.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.List,
                    title = "No Activity",
                    subtitle = "Contributions and transactions will appear here",
                    actionText = null
                )
            }
        } else {
            items(activities, key = { "activity_${it.id}" }) { activity ->
                ActivityItemRow(activity = activity, chamaId = chamaId, isAdmin = isAdmin, viewModel = viewModel, modifier = Modifier.animateItem())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityItemRow(
    activity: ActivityItem,
    chamaId: String,
    isAdmin: Boolean,
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editAmount by remember { mutableStateOf(if (activity is ActivityItem.ContributionActivity) activity.amount.toString() else "") }
    var editAmountError by remember { mutableStateOf<String?>(null) }

    // Delete confirmation dialog
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Contribution") },
            text = { Text("Are you sure you want to delete this contribution?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        if (activity is ActivityItem.ContributionActivity) {
                            viewModel.deleteContribution(chamaId, activity.id) { success, error ->
                                if (!success) android.util.Log.e("ActivityItemRow", "Failed to delete contribution: $error")
                            }
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    // Edit dialog
    if (showEditDialog && activity is ActivityItem.ContributionActivity) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Contribution") },
            text = {
                OutlinedTextField(
                    value = editAmount,
                    onValueChange = { editAmount = it; editAmountError = null },
                    label = { Text("Amount (KES)") },
                    isError = editAmountError != null,
                    supportingText = editAmountError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newAmount = editAmount.toDoubleOrNull()
                        when {
                            newAmount == null -> editAmountError = "Please enter a valid number"
                            newAmount <= 0 -> editAmountError = "Amount must be greater than 0"
                            else -> {
                                showEditDialog = false
                                viewModel.updateContribution(chamaId, activity.id, newAmount) { success, error ->
                                    if (!success) android.util.Log.e("ActivityItemRow", "Failed to update contribution: $error")
                                }
                            }
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            InitialsAvatar(
                name = activity.userName,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))

            // Details column (takes most space)
            Column(
                modifier = Modifier.weight(1f)
            ) {
                // Row with activity type (weighted) and category chip (fixed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activity.displayType,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)   // Prevents truncation of "Contribution"
                    )
                    if (activity is ActivityItem.ContributionActivity) {
                        SuggestionChip(
                            onClick = { },
                            label = {
                                Text(
                                    activity.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.height(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                // Row with user name, timestamp, admin badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${activity.userName} • ${activity.formattedTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (activity.role == "admin") {
                        SuggestionChip(
                            onClick = { },
                            label = { Text("ADMIN", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(20.dp)
                        )
                    }
                }
            }

            // Amount and action buttons
            Text(
                text = CurrencyFormatter.formatKES(activity.amount),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            if (isAdmin && activity is ActivityItem.ContributionActivity) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        editAmount = activity.amount.toString()
                        editAmountError = null
                        showEditDialog = true
                    }) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Edit contribution",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete contribution",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ContributionItem(
    contribution: Contribution,
    userName: String = "",
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(
                    name = if (userName.isNotEmpty()) userName else "User: ${contribution.userId.take(8)}...",
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (userName.isNotEmpty()) userName else "User: ${contribution.userId.take(8)}...",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dateFormat.format(Date(contribution.timestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = CurrencyFormatter.formatKES(contribution.amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            if (isAdmin && (onEdit != null || onDelete != null)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    onEdit?.let {
                        IconButton(onClick = it, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit contribution", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    onDelete?.let {
                        IconButton(onClick = it, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete contribution", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChamaDetailsCard(
    chama: Chama,
    totalSavings: Double,
    onNavigateToMembers: () -> Unit,
    onEditContribution: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Total Savings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.formatKES(totalSavings),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onEditContribution) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit my last contribution", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onNavigateToMembers() }
                ) {
                    Icon(
                        Icons.Default.Group,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Members", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${chama.members.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Invite Code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = chama.inviteCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CumulativeSavingsChart(contributions: List<Contribution>, modifier: Modifier = Modifier) {
    val sorted = contributions.sortedBy { it.timestamp }
    var cumulative = 0.0
    val entries = sorted.mapIndexed { idx, c -> cumulative += c.amount; Entry(idx.toFloat(), cumulative.toFloat()) }
    if (entries.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            Text("No contributions yet to chart", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    AndroidView(
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                setPinchZoom(true)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                axisRight.isEnabled = false
                legend.isEnabled = false
                setNoDataText("Loading chart...")
            }
        },
        update = { chart ->
            val dataSet = LineDataSet(entries, "Cumulative Savings").apply {
                color = android.graphics.Color.BLUE
                setCircleColor(android.graphics.Color.BLUE)
                lineWidth = 2f
                circleRadius = 3f
                setDrawCircleHole(false)
                valueTextSize = 9f
                setDrawFilled(true)
                fillAlpha = 50
            }
            chart.data = LineData(dataSet)
            chart.invalidate()
        },
        modifier = modifier.fillMaxWidth().height(200.dp)
    )
}

@Composable
fun LeaderboardItem(position: Int, entry: ChamaViewModelRefactored.LeaderboardEntry, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(1.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position display with medal emoji for top 3
            when (position) {
                1 -> Text("🥇", style = MaterialTheme.typography.titleLarge)
                2 -> Text("🥈", style = MaterialTheme.typography.titleLarge)
                3 -> Text("🥉", style = MaterialTheme.typography.titleLarge)
                else -> Text("#$position", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(12.dp))
            InitialsAvatar(name = entry.userName, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(entry.userName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (entry.role == "admin") {
                    Spacer(modifier = Modifier.width(8.dp))
                    Badge(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Text("ADMIN", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                text = CurrencyFormatter.formatKES(entry.totalAmount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun ChamaDashboardScreen(
    chamaId: String,
    viewModel: ChamaViewModelRefactored,
    onNavigateToMembers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contributions by viewModel.contributions.collectAsStateWithLifecycle()
    val totalSavings by viewModel.totalSavings.collectAsStateWithLifecycle()
    val chamaDetailsState by viewModel.chamaDetailsState.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    DashboardTab(
        chamaId = chamaId,
        viewModel = viewModel,
        contributions = contributions,
        totalSavings = totalSavings,
        chamaDetailsState = chamaDetailsState,
        leaderboard = leaderboard,
        onNavigateToMembers = onNavigateToMembers,
        modifier = modifier
    )
}

@Composable
fun ChamaDashboard(
    viewModel: ChamaViewModelRefactored,
    onCreateChama: () -> Unit,
    onJoinChama: () -> Unit,
    onChamaSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val userChamasState by viewModel.userChamasState.collectAsStateWithLifecycle()
    Column(modifier = modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Your Chamas", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 24.dp))
        when (val state = userChamasState) {
            is ChamaViewModelRefactored.UserChamasState.Loading -> {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(3) {
                        ShimmerPlaceholder(modifier = Modifier.height(80.dp).fillMaxWidth())
                    }
                }
            }
            is ChamaViewModelRefactored.UserChamasState.Empty -> {
                EmptyState(
                    icon = Icons.Default.GroupAdd,
                    title = "No Chamas",
                    subtitle = "You are not part of any chama yet",
                    actionText = "Create Chama",
                    onAction = onCreateChama
                )
            }
            is ChamaViewModelRefactored.UserChamasState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            is ChamaViewModelRefactored.UserChamasState.Data -> {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.chamas) { chama ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onChamaSelected(chama.id) },
                            elevation = CardDefaults.cardElevation(2.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialsAvatar(name = chama.name, modifier = Modifier.size(40.dp))
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(chama.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${chama.members.size} members", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = onCreateChama, modifier = Modifier.weight(1f)) { Text("Create Chama") }
            OutlinedButton(onClick = onJoinChama, modifier = Modifier.weight(1f)) { Text("Join Chama") }
        }
    }
}