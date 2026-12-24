package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import java.time.LocalDate

/**
 * The terms for a change made [today]. It applies to the current period, or from the next if
 * that one is already met; either way the current period keeps its dates. Before the vow
 * starts it applies to everything. A vow with no end date has no amounts, so a change to it
 * always applies to the current period. Save it with [withTerms].
 */
internal fun newTerms(
    vow: VowFacts,
    counts: Map<LocalDate, Int>,
    today: LocalDate,
    total: Int,
    endDate: LocalDate?,
    anchor: Anchor,
    carriedOver: Int,
): VowTerms {
    if (today < vow.startDate) return VowTerms(vow.startDate, vow.startDate, total, endDate, anchor, carriedOver)
    if (vow.openEnded) {
        // No amount to have met, so a change always applies to the current period.
        val current = openPeriodOn(vow.checkIn, vow.startDate, today)
        return VowTerms(current.start, current.end.plusDays(1), total, null, Anchor.START, carriedOver)
    }
    val current = periodOn(vow.checkIn, plan(vow.checkIn, vow.terms), today)
    val next = current.end.plusDays(1)
    // Judged without any change already made in this period, so a correction isn't affected by
    // the mistake it corrects.
    val before = vow.copy(terms = vow.terms.filterNot { it.periodsFrom == next })
    val amount = amounts(before, counts, today).first { it.period.start == current.start }.amount
    val met = isMet(amount, periodProgress(current, counts, today))
    return VowTerms(if (met) next else current.start, next, total, endDate, anchor, carriedOver)
}

/**
 * [terms] with [new] added. Only the last change made in a period counts, so it takes the place
 * of any earlier one from the same period: those with the same periodsFrom.
 */
internal fun withTerms(terms: List<VowTerms>, new: VowTerms): List<VowTerms> =
    terms.filterNot { it.periodsFrom == new.periodsFrom } + new
