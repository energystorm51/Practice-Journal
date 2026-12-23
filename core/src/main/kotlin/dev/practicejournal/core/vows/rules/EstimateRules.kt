package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowEstimate
import java.time.LocalDate

/**
 * The estimate for a new vow, sharing what's left once [carriedOver] is taken off the total.
 * The input must have no [vowProblems].
 */
internal fun estimate(checkIn: CheckIn, start: LocalDate, deadline: Deadline, total: Int, carriedOver: Int = 0): VowEstimate {
    val left = total - carriedOver
    val end = endDateOf(start, deadline)
    // Worked out from the periods directly: this runs as the total is typed, and a vow can have
    // hundreds of thousands of them.
    val planned = periods(checkIn, anchorOf(deadline), start, end)
    val shares = Shares(Plan(planned, end))
    val weight = shares.totalWeight
    return VowEstimate(
        endDate = end,
        averageHundredths = roundHalfUp(left * 100L * weight.den, weight.num),
        planned = firstFullAmount(shares, left),
        periodCount = planned.size,
    )
}

/** The first full period's amount once those before it are kept to; the first period's if none is full. */
private fun firstFullAmount(shares: Shares, total: Int): Int {
    val periods = shares.plan.periods
    val full = periods.indexOfFirst { !it.isPartial }.coerceAtLeast(0)
    var left = total.toLong()
    for (period in periods.take(full)) left -= shares.of(period, left)
    return shares.of(periods[full], left).toInt()
}
