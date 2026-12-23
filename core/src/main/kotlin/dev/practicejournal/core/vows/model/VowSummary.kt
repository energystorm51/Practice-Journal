package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType
import java.time.LocalDate

/** A vow as it stands today. */
data class VowSummary(
    val id: Long,
    val type: PracticeType,
    val name: String?,
    val total: Int, // the total in force today
    val done: Int, // 已完成 carried over, plus everything recorded through today
    val startDate: LocalDate,
    val endDate: LocalDate, // the current plan's last day
    val daysLeft: Int, // from today to the end date, never below 0
    val checkIn: CheckIn,
    val status: VowStatus,
    val current: CurrentPeriod?, // the period holding today; null before the start and once finished
    // The latest terms, which a change waiting for the next period has already replaced: the edit sheet shows these.
    val latestTotal: Int,
    val latestCarriedOver: Int,
    val latestEndDate: LocalDate,
    val anchor: Anchor,
)

/** The check-in period holding today, both dates included. */
data class CurrentPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val amount: Int,
    val progress: Int, // recorded in it through today
    val met: Boolean,
)
