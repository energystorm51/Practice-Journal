package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate

/** [num] / [den] to the nearest whole number, exact halves up. Neither may be negative. */
internal fun roundHalfUp(num: Long, den: Long): Long = (2 * num + den) / (2 * den)

/** What a period asks for. */
internal data class PeriodAmount(val period: Period, val amount: Int)

/**
 * The amount of every planned period, and of any overdue ones up to [through], oldest first.
 * Each is what was left when the period started (the total, less what was carried over and
 * what was recorded before it), shared by weight with the periods planned
 * after it; the last planned period and every overdue one ask for all of it. [counts] are
 * this vow's counts by date.
 *
 * Closing a vow isn't taken into account: callers stop [through] at the last day they want.
 */
internal fun amounts(vow: VowFacts, counts: Map<LocalDate, Int>, through: LocalDate): List<PeriodAmount> =
    walk(vow, counts, through) { 0 }

/**
 * [amounts] as they'll be if kept to plan: periods that have started by [today] ask what they
 * do ask, and each later one assumes that the current period and those between are finished.
 */
internal fun plannedAmounts(vow: VowFacts, counts: Map<LocalDate, Int>, today: LocalDate): List<PeriodAmount> =
    walk(vow, counts, today) { (period, amount) ->
        if (period.end < today) 0 else maxOf(0, amount - periodProgress(period, counts, period.end))
    }

/** Goes through the periods in order; [assumed] is what to count in each on top of [counts]. */
private fun walk(
    vow: VowFacts,
    counts: Map<LocalDate, Int>,
    through: LocalDate,
    assumed: (PeriodAmount) -> Int,
): List<PeriodAmount> {
    // One plan for each version of the terms, not each period: a daily vow has hundreds.
    val shares = vow.terms.indices.map { Shares(plan(vow.requiredCheckIn, vow.terms.subList(0, it + 1))) }
    val dated = counts.entries.sortedBy { it.key }
    var counted = 0
    var done = 0L
    return periodsThrough(vow.requiredCheckIn, shares.last().plan, through).map { period ->
        while (counted < dated.size && dated[counted].key < period.start) done += dated[counted++].value
        val termsIndex = vow.terms.indexOfLast { it.effectiveFrom <= period.start }
        val left = maxOf(0L, vow.terms[termsIndex].toRecord - done)
        PeriodAmount(period, shares[termsIndex].of(period, left).toInt()).also { done += assumed(it) }
    }
}

/** How one version of the plan splits what's left. */
internal class Shares(val plan: Plan) {

    private val indexByStart = plan.periods.withIndex().associate { (index, period) -> period.start to index }

    // ahead[i] is the weight of period i and every planned period after it.
    private val ahead: List<Fraction> = plan.periods
        .asReversed()
        .runningFold(Fraction.of(0)) { sum, period -> sum + period.weight }
        .drop(1)
        .asReversed()

    /** The weight of the whole plan. */
    val totalWeight: Fraction get() = ahead.first()

    fun of(period: Period, left: Long): Long {
        if (period.start > plan.end) return left
        val index = indexByStart.getValue(period.start)
        if (index == plan.periods.lastIndex) return left
        val weight = period.weight
        val total = ahead[index]
        return roundHalfUp(left * weight.num * total.den, weight.den * total.num)
    }
}
