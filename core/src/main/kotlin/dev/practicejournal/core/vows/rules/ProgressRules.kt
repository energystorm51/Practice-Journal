package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate

/** What has been recorded in [period] up to and including [date]. */
internal fun periodProgress(period: Period, counts: Map<LocalDate, Int>, date: LocalDate): Int {
    val through = minOf(date, period.end)
    return counts.entries.sumOf { (day, count) -> if (day >= period.start && day <= through) count else 0 }
}

/** An amount of 0 is always met. */
internal fun isMet(amount: Int, progress: Int): Boolean = progress >= amount
