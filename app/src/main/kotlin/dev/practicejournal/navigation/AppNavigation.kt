package dev.practicejournal.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.practicejournal.calendar.CalendarScreen
import dev.practicejournal.day.DayScreen
import dev.practicejournal.goals.GoalsScreen
import dev.practicejournal.settings.ReminderGuide
import dev.practicejournal.settings.ReminderGuideViewModel
import dev.practicejournal.settings.SettingsScreen
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.vows.VowDetailScreen
import dev.practicejournal.vows.VowExpiredPrompt
import dev.practicejournal.vows.VowsScreen
import dev.practicejournal.weekly.WeeklyListScreen
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * The app's frame: the bottom tabs and the screen above them. 日历 is home.
 * Each value from [openToday] (a tapped reminder) goes to today's day screen.
 */
@Composable
fun AppNavigation(
    openToday: Flow<Unit> = emptyFlow(),
    navController: NavHostController = rememberNavController(),
) {
    val leaveGuard = remember { LeaveGuard() }
    // The 已到期 prompt waits while the reminder guide, a sheet or dialog, or an edit of counts is
    // open, instead of stacking on it or interrupting the edit.
    val guide: ReminderGuideViewModel = viewModel(factory = ReminderGuideViewModel.Factory)
    val guideState by guide.state.collectAsStateWithLifecycle()
    var vowSheetOpen by remember { mutableStateOf(false) }
    var goalsSheetOpen by remember { mutableStateOf(false) }
    LaunchedEffect(openToday) {
        // Through the leave guard, so unsaved counts on another day ask 放弃修改？ first.
        openToday.collect { leaveGuard.leave { goToToday(navController) } }
    }
    Scaffold(
        containerColor = AppTheme.colors.background,
        bottomBar = { TabBar(navController, leaveGuard) },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.Calendar.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            navigation(startDestination = CALENDAR_MONTH_ROUTE, route = Tab.Calendar.route) {
                composable(CALENDAR_MONTH_ROUTE) {
                    CalendarScreen(onOpenDay = { date -> navController.navigate(dayRoute(date)) })
                }
                composable(DAY_ROUTE) {
                    DayScreen(
                        onOpenDay = { date ->
                            // Moving day by day replaces the day screen, so Back returns to the month.
                            navController.navigate(dayRoute(date)) {
                                popUpTo(DAY_ROUTE) { inclusive = true }
                            }
                        },
                        onBackToMonth = { navController.popBackStack(CALENDAR_MONTH_ROUTE, inclusive = false) },
                        leaveGuard = leaveGuard,
                    )
                }
            }
            composable(Tab.Goals.route) { GoalsScreen(onSheetOpen = { goalsSheetOpen = it }) }
            navigation(startDestination = VOWS_LIST_ROUTE, route = Tab.Vows.route) {
                composable(VOWS_LIST_ROUTE) {
                    VowsScreen(
                        onOpen = { id -> navController.navigate(vowRoute(id)) },
                        onSheetOpen = { vowSheetOpen = it },
                    )
                }
                composable(VOW_ROUTE) {
                    VowDetailScreen(
                        onBack = { navController.popBackStack(VOWS_LIST_ROUTE, inclusive = false) },
                        onSheetOpen = { vowSheetOpen = it },
                    )
                }
            }
            composable(Tab.Weekly.route) { WeeklyListScreen() }
            composable(Tab.Settings.route) { SettingsScreen() }
        }
    }
    ReminderGuide(guide)
    VowExpiredPrompt(blocked = guideState.show || vowSheetOpen || goalsSheetOpen || leaveGuard.active)
}

@Composable
private fun TabBar(navController: NavHostController, leaveGuard: LeaveGuard) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination

    Column {
        HorizontalDivider(color = AppTheme.colors.border)
        NavigationBar(containerColor = AppTheme.colors.surface) {
            Tab.entries.forEach { tab ->
                val selected = current?.hierarchy?.any { it.route == tab.route } == true
                NavigationBarItem(
                    selected = selected,
                    onClick = { leaveGuard.leave { onTab(navController, tab, selected) } },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label)) },
                )
            }
        }
    }
}

/** 日历's month with today's day screen on top of it, whatever was showing before. */
private fun goToToday(navController: NavHostController) {
    navController.navigate(dayRoute(LocalDate.now())) {
        popUpTo(CALENDAR_MONTH_ROUTE)
        launchSingleTop = true
    }
}

/** What a tab tap does once nothing on screen is holding it back. */
private fun onTab(navController: NavHostController, tab: Tab, selected: Boolean) {
    if (selected) {
        // Tapping the tab you're on goes back to its first screen:
        // 日历 from a day returns to the month, 许愿 from a vow to the list.
        when (tab) {
            Tab.Calendar -> navController.popBackStack(CALENDAR_MONTH_ROUTE, inclusive = false)
            Tab.Vows -> navController.popBackStack(VOWS_LIST_ROUTE, inclusive = false)
            else -> Unit
        }
        return
    }
    navController.navigate(tab.route) {
        // One copy of each tab, each keeping its scroll and state,
        // and Back from any tab returns to 日历 before leaving the app.
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
