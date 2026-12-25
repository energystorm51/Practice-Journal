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
    val endDate: LocalDate?, // the current plan's last day; null for a vow with no end date
    val daysLeft: Int?, // from today to the end date, never below 0; null with no end date
    val checkIn: CheckIn?, // null only for a vow with no end date and no check-in period: no periods at all
    val status: VowStatus,
    val current: CurrentPeriod?, // the period holding today; null before the start and once finished
    // The latest terms, which a change waiting for the next period has already replaced: the edit sheet shows these.
    val latestTotal: Int,
    val latestCarriedOver: Int,
    val latestEndDate: LocalDate?,
    val latestPeriodAmount: Int?, // a vow with no end date's fixed amount per period; null when none is set
    // When a vow with no end date and an amount per period should be complete if each period gets its
    // amount from today; null otherwise, and once it's finished or its total is reached.
    val estimatedCompletion: LocalDate?,
    val anchor: Anchor,
    // The latest end date as a duration from the start, for a vow whose periods count on from the
    // start (made with a duration), so the edit sheet shows it as one; null otherwise.
    val latestDuration: Deadline.Duration? = null,
) {
    /** Made with no end date: never expires, and completes when 累计 reaches the total. */
    val openEnded: Boolean get() = endDate == null
}

/** The check-in period holding today, both dates included. */
data class CurrentPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val amount: Int?, // null for a vow with no end date and no amount set
    val progress: Int, // recorded in it through today
    val met: Boolean, // false when there's no amount to meet
)
