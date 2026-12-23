package dev.practicejournal.navigation

import java.time.LocalDate

/** The month view, the start of the 日历 tab. */
internal const val CALENDAR_MONTH_ROUTE = "calendar/month"

internal const val DAY_DATE_ARG = "date"

/** The day screen opens inside the 日历 tab, so the tab bar stays and 日历 stays selected. */
internal const val DAY_ROUTE = "day/{$DAY_DATE_ARG}"

/** The date travels as ISO text: day/2026-12-10. */
internal fun dayRoute(date: LocalDate): String = "day/$date"

/** The vow list, the start of the 许愿 tab. */
internal const val VOWS_LIST_ROUTE = "vows/list"

internal const val VOW_ID_ARG = "id"

/** A vow's page opens inside the 许愿 tab, so the tab bar stays and 许愿 stays selected. */
internal const val VOW_ROUTE = "vow/{$VOW_ID_ARG}"

internal fun vowRoute(id: Long): String = "vow/$id"
