package dev.practicejournal.core.vows.model

import java.time.LocalDate

/** One vow with each of its check-in periods, oldest first. */
data class VowDetail(val summary: VowSummary, val periods: List<VowPeriodView>)

/**
 * One check-in period, both dates included. A planned one's amount assumes the plan is kept. A
 * vow with no end date has no planned periods and no amounts.
 */
data class VowPeriodView(
    val start: LocalDate,
    val end: LocalDate,
    val amount: Int?, // null for a vow with no end date
    val progress: Int,
    val state: PeriodState,
)

enum class PeriodState { PAST, CURRENT, PLANNED }
