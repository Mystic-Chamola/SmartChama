package com.smartchama.app.ui.chama

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartchama.app.model.Insights
import com.smartchama.app.ui.components.EmptyState
import com.smartchama.app.ui.components.ShimmerPlaceholder
import com.smartchama.app.util.CurrencyFormatter
import com.smartchama.app.viewmodel.ChamaViewModelRefactored

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    chamaId: String?,
    viewModel: ChamaViewModelRefactored,
    modifier: Modifier = Modifier
) {
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val totalSavings by viewModel.totalSavings.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Insights") },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title is now in the top bar – no need for a separate Text item.

            when {
                isLoading -> {
                    item { ShimmerPlaceholder(modifier = Modifier.height(200.dp).fillMaxWidth()) }
                    item { ShimmerPlaceholder(modifier = Modifier.height(100.dp).fillMaxWidth()) }
                }
                totalSavings == 0.0 && insights.totalContributions == 0.0 -> {
                    item {
                        EmptyState(
                            icon = Icons.Default.Analytics,
                            title = "No Data Yet",
                            subtitle = "Insights will appear once contributions are made",
                            actionText = null
                        )
                    }
                }
                else -> {
                    item {
                        InsightsCard(insights = insights)
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Total Group Savings",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = CurrencyFormatter.formatKES(totalSavings),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InsightsCard(
    insights: Insights,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = "Group Performance",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                InsightItem(
                    label = "Total Contributions",
                    value = CurrencyFormatter.formatKES(insights.totalContributions),
                    modifier = Modifier.weight(1f)
                )
                InsightItem(
                    label = "Average",
                    value = CurrencyFormatter.formatKES(insights.averageContribution),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                InsightItem(
                    label = "Your Rank",
                    value = if (insights.userRank > 0) "#${insights.userRank}" else "—",
                    modifier = Modifier.weight(1f)
                )
                InsightItem(
                    label = "My Total",
                    value = CurrencyFormatter.formatKES(insights.totalUserContribution),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun InsightItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
    }
}