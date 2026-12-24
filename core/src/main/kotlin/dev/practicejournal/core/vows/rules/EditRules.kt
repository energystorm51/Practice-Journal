package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import java.time.LocalDate

/**
 * The terms for a change made [today]. It applies to the current period, or from the next if
 * that one is already met; either way the current period keeps its dates. Before the vow
 * starts it applies to everything. A vow with no end date counts as met only when its period
 * asks for an amount; [periodAmount] is its fixed amount per period, and null for a dated vow.
 * A vow with no check-in period has no periods, so a change to it applies from [today].
 * Save it with [withTerms].
 */
internal fun newTerms(
    vow: VowFacts,
    counts: Map<LocalDate, Int>,
    today: LocalDate,
    total: Int,
    endDate: LocalDate?,
    anchor: Anchor,
    carriedOver: Int,
    periodAmount: Int? = null,
): VowTerms {
    if (today < vow.startDate) {
        return VowTerms(vow.startDate, vow.startDate, total, endDate, anchor, carriedOver, periodAmount)
    }
    if (vow.openEnded) {
        // With no check-in period there are no periods: the change applies from today.
        val checkIn = vow.checkIn ?: return VowTerms(today, today, total, null, Anchor.START, carriedOver, null)
        val current = openPeriodOn(checkIn, vow.startDate, today)
        val next = current.end.plusDays(1)
        val before = vow.copy(terms = vow.terms.filterNot { it.periodsFrom == next })
        // With no amount there's nothing to have met, so the change applies to this period.
        val met = openAmount(before, counts, current)?.let { isMet(it, periodProgress(current, counts, today)) } ?: false
        return VowTerms(if (met) next else current.start, next, total, null, Anchor.START, carriedOver, periodAmount)
    }
    val current = periodOn(vow.requiredCheckIn, plan(vow.requiredCheckIn, vow.terms), today)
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
