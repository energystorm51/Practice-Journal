package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import java.time.LocalDate

/**
 * The terms for a change made [today]. It applies to the current period, or from the next if
 * that one is already met; either way the current period keeps its dates. Before the vow
 * starts it applies to everything. Save it with [withTerms].
 */
internal fun newTerms(
    vow: VowFacts,
    counts: Map<LocalDate, Int>,
    today: LocalDate,
    total: Int,
    endDate: LocalDate,
    anchor: Anchor,
): VowTerms {
    if (today < vow.startDate) return VowTerms(vow.startDate, vow.startDate, total, endDate, anchor)
    val current = periodOn(vow.checkIn, plan(vow.checkIn, vow.terms), today)
    val amount = amounts(vow, counts, today).first { it.period.start == current.start }.amount
    val met = isMet(amount, periodProgress(current, counts, today))
    val next = current.end.plusDays(1)
    return VowTerms(if (met) next else current.start, next, total, endDate, anchor)
}

/**
 * [terms] with [new] added. Only the last change made in a period counts, so it takes the place
 * of an earlier one from the same period, unless that one is already in force and [new] waits
 * for the next. Changes from the same period are the ones with the same periodsFrom.
 */
internal fun withTerms(terms: List<VowTerms>, new: VowTerms): List<VowTerms> =
    terms.filterNot { it.periodsFrom == new.periodsFrom && it.effectiveFrom >= new.effectiveFrom } + new
