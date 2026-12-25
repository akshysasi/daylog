package com.akshysasi.daylog

import android.content.Intent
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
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
import com.akshysasi.daylog.ui.DashboardScreen
import com.akshysasi.daylog.ui.DataManagementScreen
import com.akshysasi.daylog.ui.DaylogTheme
import com.akshysasi.daylog.ui.DaylogThemeChoice
import com.akshysasi.daylog.ui.GoalCreateScreen
import com.akshysasi.daylog.ui.GoalDetailScreen
import com.akshysasi.daylog.ui.GoalsScreen
import com.akshysasi.daylog.ui.GuidedJournalScreen
import com.akshysasi.daylog.ui.DreamsScreen
import com.akshysasi.daylog.ui.GratitudePastEntryScreen
import com.akshysasi.daylog.ui.GratitudeScreen
import com.akshysasi.daylog.ui.HabitTrackerScreen
import com.akshysasi.daylog.ui.HomeScreen
import com.akshysasi.daylog.ui.InsightsScreen
import com.akshysasi.daylog.ui.JournalDetailScreen
import com.akshysasi.daylog.ui.JournalScreen
import com.akshysasi.daylog.ui.JournalSearchScreen
import com.akshysasi.daylog.ui.LocalDaylogColors
import com.akshysasi.daylog.ui.MusicScreen
import com.akshysasi.daylog.ui.PersonScreen
import com.akshysasi.daylog.ui.ReflectionDetailScreen
import com.akshysasi.daylog.ui.ReflectionEditorScreen
import com.akshysasi.daylog.ui.ReflectionsScreen
import com.akshysasi.daylog.ui.SettingsScreen
import com.akshysasi.daylog.ui.VocabularyScreen
import com.akshysasi.daylog.ui.WisdomScreen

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
private const val ROUTE_DIARY = "diary"
private const val ROUTE_GRATITUDE = "gratitude"
private const val ROUTE_HABITS = "habits"
private const val ROUTE_WISDOM = "wisdom"
private const val ROUTE_PERSON = "person"
private const val ROUTE_MUSIC = "music"
private const val ROUTE_DREAMS = "dreams"
private const val ROUTE_VOCABULARY = "vocabulary"
private const val ROUTE_REFLECTIONS = "reflections"
private const val ROUTE_REFLECTION_NEW = "reflections/new"
private const val ROUTE_REFLECTION_DETAIL = "reflections/{id}"
private const val ROUTE_REFLECTION_EDIT = "reflections/{id}/edit"
private const val ARG_REFLECTION_ID = "id"
private const val ROUTE_GRATITUDE_PAST = "gratitude/{date}/write"
private const val ARG_GRATITUDE_DATE = "date"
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
    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedText = extractSharedText(intent)
        setContent {
            DaylogApp(
                viewModel = daylogViewModel,
                sharedText = sharedText,
                onSharedConsumed = { sharedText = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText = extractSharedText(intent)
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            return intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
        }
        return null
    }
}

@Composable
private fun DaylogApp(viewModel: DaylogViewModel, sharedText: String? = null, onSharedConsumed: () -> Unit = {}) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelDestinations.map { it.route }
    val settings by viewModel.settings.collectAsState()

    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank() && currentRoute != ROUTE_MUSIC) {
            navController.navigate(ROUTE_MUSIC) { launchSingleTop = true }
        }
    }
    val themeChoice = DaylogThemeChoice.fromName(settings.themeName)
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { feedback ->
            snackbarHostState.showSnackbar(feedback.message)
        }
    }

    DaylogTheme(themeChoice) {
        val colors = LocalDaylogColors.current
        Scaffold(
            containerColor = colors.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.surface,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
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
                    DashboardScreen(
                        viewModel = viewModel,
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                        onOpenDiary = { navController.navigate(ROUTE_DIARY) },
                        onOpenReflections = { navController.navigate(ROUTE_REFLECTIONS) },
                        onOpenGratitude = { navController.navigate(ROUTE_GRATITUDE) },
                        onOpenHabits = { navController.navigate(ROUTE_HABITS) },
                        onOpenWisdom = { navController.navigate(ROUTE_WISDOM) },
                        onOpenPerson = { navController.navigate(ROUTE_PERSON) },
                        onOpenMusic = { navController.navigate(ROUTE_MUSIC) },
                        onOpenDreams = { navController.navigate(ROUTE_DREAMS) },
                        onOpenVocabulary = { navController.navigate(ROUTE_VOCABULARY) },
                        onOpenGoals = { navController.navigate(ROUTE_GOALS) }
                    )
                }
                composable(ROUTE_DIARY) {
                    HomeScreen(
                        viewModel,
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                        onOpenGuided = { navController.navigate(ROUTE_GUIDED) },
                        onOpenGoals = { navController.navigate(ROUTE_GOALS) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ROUTE_GRATITUDE) {
                    GratitudeScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onAddPastGratitude = { date -> navController.navigate("gratitude/$date/write") },
                        onOpenExistingGratitude = { _ -> navController.popBackStack() }
                    )
                }
                composable(
                    ROUTE_GRATITUDE_PAST,
                    arguments = listOf(navArgument(ARG_GRATITUDE_DATE) { type = NavType.StringType })
                ) { backStackEntry: NavBackStackEntry ->
                    val date = backStackEntry.arguments?.getString(ARG_GRATITUDE_DATE)
                    if (date != null) {
                        GratitudePastEntryScreen(
                            viewModel = viewModel,
                            dateIso = date,
                            onBack = { navController.popBackStack() },
                            onOpenExisting = { navController.popBackStack() }
                        )
                    }
                }
                composable(ROUTE_HABITS) {
                    HabitTrackerScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_WISDOM) {
                    WisdomScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_PERSON) {
                    PersonScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_MUSIC) {
                    MusicScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        sharedText = sharedText,
                        onSharedConsumed = onSharedConsumed
                    )
                }
                composable(ROUTE_DREAMS) {
                    DreamsScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_VOCABULARY) {
                    VocabularyScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(ROUTE_REFLECTIONS) {
                    ReflectionsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenReflection = { id -> navController.navigate("reflections/$id") },
                        onNewReflection = { navController.navigate(ROUTE_REFLECTION_NEW) }
                    )
                }
                composable(ROUTE_REFLECTION_NEW) {
                    ReflectionEditorScreen(viewModel, reflectionId = null, onBack = { navController.popBackStack() })
                }
                composable(
                    ROUTE_REFLECTION_DETAIL,
                    arguments = listOf(navArgument(ARG_REFLECTION_ID) { type = NavType.LongType })
                ) { backStackEntry: NavBackStackEntry ->
                    val reflectionId = backStackEntry.arguments?.getLong(ARG_REFLECTION_ID)
                    if (reflectionId != null) {
                        ReflectionDetailScreen(
                            viewModel = viewModel,
                            reflectionId = reflectionId,
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate("reflections/$reflectionId/edit") }
                        )
                    }
                }
                composable(
                    ROUTE_REFLECTION_EDIT,
                    arguments = listOf(navArgument(ARG_REFLECTION_ID) { type = NavType.LongType })
                ) { backStackEntry: NavBackStackEntry ->
                    val reflectionId = backStackEntry.arguments?.getLong(ARG_REFLECTION_ID)
                    if (reflectionId != null) {
                        ReflectionEditorScreen(
                            viewModel = viewModel,
                            reflectionId = reflectionId,
                            onBack = { navController.popBackStack() }
                        )
                    }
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
