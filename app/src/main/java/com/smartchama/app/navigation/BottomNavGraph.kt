package com.smartchama.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.smartchama.app.data.DarkModePrefs
import com.smartchama.app.ui.chama.ActivityScreen
import com.smartchama.app.ui.chama.DashboardScreen
import com.smartchama.app.ui.chama.InsightsScreen
import com.smartchama.app.ui.profile.ProfileScreen
import com.smartchama.app.viewmodel.ChamaViewModelRefactored

sealed class BottomNavItem(
    val route: String,
    val label: String,
    val icon: @Composable () -> Unit
) {
    object Dashboard : BottomNavItem(
        route = "dashboard",
        label = "Dashboard",
        icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") }
    )

    object Activity : BottomNavItem(
        route = "activity",
        label = "Activity",
        icon = { Icon(Icons.Default.List, contentDescription = "Activity") }
    )

    object Insights : BottomNavItem(
        route = "insights",
        label = "Insights",
        icon = { Icon(Icons.Default.Info, contentDescription = "Insights") }
    )

    object Profile : BottomNavItem(
        route = "profile",
        label = "Profile",
        icon = { Icon(Icons.Default.Person, contentDescription = "Profile") }
    )
}

@Composable
fun BottomNavGraph(
    chamaId: String?,
    viewModel: ChamaViewModelRefactored,
    darkModePrefs: DarkModePrefs,
    modifier: Modifier = Modifier,
    onCreateChama: () -> Unit,
    onJoinChama: () -> Unit,
    onChamaSelected: (String) -> Unit,
    onNavigateToMembers: () -> Unit,
    onBackToChamaList: () -> Unit
) {
    val navController = rememberNavController()
    val items = listOf(
        BottomNavItem.Dashboard,
        BottomNavItem.Activity,
        BottomNavItem.Insights,
        BottomNavItem.Profile
    )

    val chama by viewModel.chama.collectAsStateWithLifecycle()
    val currentUserId = viewModel.getCurrentUserId()
    val isAdmin = chama?.isUserAdmin(currentUserId) ?: false

    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { item.icon() },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomNavItem.Dashboard.route) {
                DashboardScreen(
                    chamaId = chamaId,
                    viewModel = viewModel,
                    onCreateChama = onCreateChama,
                    onJoinChama = onJoinChama,
                    onChamaSelected = onChamaSelected,
                    onNavigateToMembers = onNavigateToMembers,
                    onBackToChamaList = onBackToChamaList
                )
            }
            composable(BottomNavItem.Activity.route) {
                ActivityScreen(
                    chamaId = chamaId,
                    isAdmin = isAdmin,
                    viewModel = viewModel
                )
            }
            composable(BottomNavItem.Insights.route) {
                InsightsScreen(
                    chamaId = chamaId,
                    viewModel = viewModel
                )
            }
            composable(BottomNavItem.Profile.route) {
                ProfileScreen(
                    darkModePrefs = darkModePrefs
                )
            }
        }
    }
}