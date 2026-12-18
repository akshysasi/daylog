package com.akshysasi.daylog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.akshysasi.daylog.ui.DataManagementScreen
import com.akshysasi.daylog.ui.DaylogTheme
import com.akshysasi.daylog.ui.DaylogThemeChoice
import com.akshysasi.daylog.ui.GoalCreateScreen
import com.akshysasi.daylog.ui.GoalDetailScreen
import com.akshysasi.daylog.ui.GoalsScreen
import com.akshysasi.daylog.ui.GuidedJournalScreen
import com.akshysasi.daylog.ui.HomeScreen
import com.akshysasi.daylog.ui.InsightsScreen
import com.akshysasi.daylog.ui.JournalDetailScreen
import com.akshysasi.daylog.ui.JournalScreen
import com.akshysasi.daylog.ui.JournalSearchScreen
import com.akshysasi.daylog.ui.LocalDaylogColors
import com.akshysasi.daylog.ui.SettingsScreen

private const val ROUTE_HOME = "home"
private const val ROUTE_JOURNAL = "journal"
private const val ROUTE_JOURNAL_DETAIL = "journal/{date}"
private const val ROUTE_JOURNAL_WRITE = "journal/{date}/write"
private const val ROUTE_INSIGHTS = "insights"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_DATA = "settings/data"
private const val ROUTE_GUIDED = "guided"
private const val ROUTE_GOALS = "goals"
private const val ROUTE_GOAL_NEW = "goals/new"
private const val ROUTE_GOAL_DETAIL = "goals/{id}"
private const val ARG_GOAL_ID = "id"
private const val ARG_DATE = "date"

private data class TopLevelDestination(val route: String, val label: String, val icon: ImageVector)

private val topLevelDestinations = listOf(
    TopLevelDestination(ROUTE_HOME, "Home", Icons.Filled.Home),
    TopLevelDestination(ROUTE_JOURNAL, "Journal", Icons.AutoMirrored.Filled.MenuBook),
    TopLevelDestination(ROUTE_INSIGHTS, "Insights", Icons.Filled.BarChart)
)

class MainActivity : ComponentActivity() {
    private val daylogViewModel: DaylogViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaylogApp(daylogViewModel) }
    }
}

@Composable
private fun DaylogApp(viewModel: DaylogViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelDestinations.map { it.route }
    val settings by viewModel.settings.collectAsState()
    val themeChoice = DaylogThemeChoice.fromName(settings.themeName)

    DaylogTheme(themeChoice) {
        val colors = LocalDaylogColors.current
        Scaffold(
            containerColor = colors.background,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = colors.surface) {
                        topLevelDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route ||
                                (destination.route == ROUTE_JOURNAL && currentRoute == ROUTE_JOURNAL_DETAIL)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navController.navigateToTopLevel(destination.route) },
                                icon = { Icon(destination.icon, contentDescription = destination.label) },
                                label = { Text(destination.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.background,
                                    selectedTextColor = Color.White,
                                    indicatorColor = colors.accent,
                                    unselectedIconColor = colors.muted,
                                    unselectedTextColor = colors.muted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_HOME,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(ROUTE_HOME) {
                    HomeScreen(
                        viewModel,
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                        onOpenGuided = { navController.navigate(ROUTE_GUIDED) },
                        onOpenGoals = { navController.navigate(ROUTE_GOALS) }
                    )
                }
                composable(ROUTE_GUIDED) {
                    GuidedJournalScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_GOALS) {
                    GoalsScreen(
                        viewModel = viewModel,
                        onOpenGoal = { id -> navController.navigate("goals/$id") },
                        onCreateGoal = { navController.navigate(ROUTE_GOAL_NEW) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_GOAL_NEW) {
                    GoalCreateScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(
                    ROUTE_GOAL_DETAIL,
                    arguments = listOf(navArgument(ARG_GOAL_ID) { type = NavType.LongType })
                ) { backStackEntry: NavBackStackEntry ->
                    val goalId = backStackEntry.arguments?.getLong(ARG_GOAL_ID)
                    if (goalId != null) {
                        GoalDetailScreen(
                            viewModel = viewModel,
                            goalId = goalId,
                            onBack = { navController.popBackStack() },
                            onDeleted = { navController.popBackStack() }
                        )
                    }
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(viewModel, onOpenDataManagement = { navController.navigate(ROUTE_DATA) })
                }
                composable(ROUTE_DATA) {
                    DataManagementScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_SEARCH) {
                    JournalSearchScreen(
                        viewModel = viewModel,
                        onOpenEntry = { date -> navController.navigate("$ROUTE_JOURNAL/$date") },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_JOURNAL) {
                    JournalScreen(
                        viewModel = viewModel,
                        onOpenEntry = { date -> navController.navigate("$ROUTE_JOURNAL/$date") },
                        onWriteFirstEntry = { navController.navigateToTopLevel(ROUTE_HOME) },
                        onWriteEntryForDate = { date -> navController.navigate("$ROUTE_JOURNAL/$date/write") },
                        onOpenSearch = { navController.navigate(ROUTE_SEARCH) }
                    )
                }
                composable(
                    ROUTE_JOURNAL_DETAIL,
                    arguments = listOf(navArgument(ARG_DATE) { type = NavType.StringType })
                ) { backStackEntry: NavBackStackEntry ->
                    val date = backStackEntry.arguments?.getString(ARG_DATE)
                    if (date != null) {
                        JournalDetailScreen(viewModel = viewModel, date = date, onBack = { navController.popBackStack() })
                    }
                }
                composable(
                    ROUTE_JOURNAL_WRITE,
                    arguments = listOf(navArgument(ARG_DATE) { type = NavType.StringType })
                ) { backStackEntry: NavBackStackEntry ->
                    val date = backStackEntry.arguments?.getString(ARG_DATE)
                    if (date != null) {
                        JournalDetailScreen(
                            viewModel = viewModel,
                            date = date,
                            onBack = { navController.popBackStack() },
                            createIfMissing = true
                        )
                    }
                }
                composable(ROUTE_INSIGHTS) { InsightsScreen(viewModel) }
            }
        }
    }
}

private fun NavController.navigateToTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
