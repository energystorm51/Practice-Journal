package dev.practicejournal.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.practicejournal.R

/** The five bottom tabs, in order. A route is an internal id, never shown. */
enum class Tab(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Calendar("calendar", R.string.calendar_title, R.drawable.ic_tab_calendar),
    Goals("goals", R.string.goals_title, R.drawable.ic_tab_goals),
    Vows("vows", R.string.vows_title, R.drawable.ic_tab_vows),
    Weekly("weekly", R.string.weekly_title, R.drawable.ic_tab_weekly),
    Settings("settings", R.string.settings_title, R.drawable.ic_tab_settings),
}
