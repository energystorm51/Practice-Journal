package dev.practicejournal.core.vows

import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CurrentPeriod
import dev.practicejournal.core.vows.model.Period
import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowPeriodView
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.core.vows.rules.PeriodAmount
import dev.practicejournal.core.vows.rules.VowFacts
import dev.practicejournal.core.vows.rules.VowTerms
import dev.practicejournal.core.vows.rules.amounts
import dev.practicejournal.core.vows.rules.completionDay
import dev.practicejournal.core.vows.rules.durationOf
import dev.practicejournal.core.vows.rules.estimatedCompletion
import dev.practicejournal.core.vows.rules.isActiveDuring
import dev.practicejournal.core.vows.rules.isActiveOn
import dev.practicejournal.core.vows.rules.isMet
import dev.practicejournal.core.vows.rules.openAmount
import dev.practicejournal.core.vows.rules.openPeriodOn
import dev.practicejournal.core.vows.rules.openPeriodsThrough
import dev.practicejournal.core.vows.rules.periodProgress
import dev.practicejournal.core.vows.rules.plan
import dev.practicejournal.core.vows.rules.plannedAmounts
import dev.practicejournal.core.vows.rules.status
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One vow's stored facts and counts by date, with what's worked out from them. Its plan and
 * completion day are each worked out once, and only when first needed, so building one for
 * every vow costs nothing until it's read.
 */
internal class VowWork(val vow: VowFacts, val storedCounts: Map<LocalDate, Int>) {

    /**
     * The counts from the start on. A start moved later keeps the earlier counts stored, but they
     * don't count unless it moves back.
     */
    val counts: Map<LocalDate, Int> = storedCounts.filterKeys { it >= vow.startDate }

    /** The planned periods; a vow with no end date has none, so ask [openEnded] first. */
    val plan by lazy { plan(vow.requiredCheckIn, vow.terms) }
    val completion by lazy { completionDay(vow, counts) }

    val openEnded: Boolean get() = vow.openEnded

    /** The current plan's last day; null for a vow with no end date. */
    val end: LocalDate? get() = if (openEnded) null else plan.end

    /** Closed vows leave the list at once, even one that still keeps today. */
    val isClosed: Boolean get() = vow.closedDate != null

    fun status(today: LocalDate): VowStatus =
        if (isClosed) VowStatus.CLOSED else status(vow, completion, end ?: LocalDate.MAX, today)

    /** Whether it's on the vow list, as opposed to the finished one. */
    fun isOnList(today: LocalDate): Boolean = status(today) in LISTED

    fun isActiveOn(date: LocalDate): Boolean = isActiveOn(vow, completion, date)

    /** Whether it's active on any day from [from] to [through]. Before its start, it's false without working anything out. */
    fun isActiveDuring(from: LocalDate, through: LocalDate): Boolean =
        vow.startDate <= through && isActiveDuring(vow, completion, from, through)

    /**
     * Whether counts on [date] can be changed: from the start until it's closed. Completion
     * doesn't end it, so the edit that moved the completion day can always be undone.
     */
    fun isEditableOn(date: LocalDate): Boolean =
        date >= vow.startDate && (vow.closedDate == null || date < vow.closedDate)

    /** The period holding [date] and what it asks for; [date] must be on or after the start. Dated vows only. */
    fun amountOn(date: LocalDate): PeriodAmount = amountOn(amounts(vow, counts, date), date)

    /**
     * The period holding [date] and what it asks for; [date] must be on or after the start. A vow
     * with no end date asks for its fixed amount per period, or nothing when none is set, and one
     * with no check-in period has no period at all (null).
     */
    fun periodOn(date: LocalDate): Pair<Period, Int?>? =
        if (openEnded) {
            vow.checkIn?.let { checkIn -> openPeriodOn(checkIn, vow.startDate, date).let { it to openAmount(vow, counts, it) } }
        } else {
            amountOn(date).let { it.period to it.amount }
        }

    /** Whether a vow with no end date met its period's amount by [date]; null when it asks for none. */
    fun openMetOn(date: LocalDate): Boolean? {
        val (period, amount) = periodOn(date) ?: return null
        return amount?.let { isMet(it, periodProgress(period, counts, date)) }
    }

    /** The last day it was kept, once it's finished. */
    private fun lastDay(status: VowStatus): LocalDate? = when (status) {
        VowStatus.CLOSED -> listOfNotNull(vow.closedDate!!.minusDays(1), completion).min()
        VowStatus.COMPLETED -> completion
        else -> null
    }

    /** The day it went to the finished list, to sort by. */
    fun finishedOn(today: LocalDate): LocalDate? = when (status(today)) {
        VowStatus.CLOSED -> vow.closedDate
        VowStatus.COMPLETED -> completion!!.plusDays(1)
        else -> null
    }

    fun summary(today: LocalDate): VowSummary {
        val status = status(today)
        val current = if (status == VowStatus.ACTIVE || status == VowStatus.EXPIRED) periodOn(today) else null
        val latest = vow.terms.last()
        val end = end
        return VowSummary(
            id = vow.id,
            type = vow.type,
            name = vow.name,
            total = termsOn(vow.terms, today).total,
            done = termsOn(vow.terms, today).carriedOver + doneThrough(counts, today),
            startDate = vow.startDate,
            endDate = end,
            daysLeft = end?.let { ChronoUnit.DAYS.between(today, it).coerceAtLeast(0).toInt() },
            checkIn = vow.checkIn,
            status = status,
            current = current?.let { (period, amount) ->
                val progress = periodProgress(period, counts, today)
                CurrentPeriod(period.start, period.end, amount, progress, metOrNot(amount, progress))
            },
            latestTotal = latest.total,
            latestCarriedOver = latest.carriedOver,
            latestEndDate = latest.endDate,
            latestPeriodAmount = latest.periodAmount,
            estimatedCompletion = if (status in LISTED) estimatedCompletion(vow, counts, today) else null,
            anchor = latest.anchor,
            latestDuration = latest.endDate?.takeIf { latest.anchor == Anchor.START && it >= vow.startDate }
                ?.let { durationOf(vow.startDate, it) },
        )
    }

    fun detail(today: LocalDate): VowDetail {
        val lastDay = lastDay(status(today))
        val checkIn = vow.checkIn
        val periods = if (openEnded && checkIn == null) {
            emptyList() // no check-in period, so no periods
        } else if (openEnded && checkIn != null) {
            // Only the periods so far: with no end date nothing is planned ahead.
            val through = lastDay ?: today
            openPeriodsThrough(checkIn, vow.startDate, through).map { period ->
                val state = if (lastDay == null && period.end >= today) PeriodState.CURRENT else PeriodState.PAST
                view(PeriodView(period, openAmount(vow, counts, period)), minOf(period.end, through), state)
            }
        } else if (lastDay != null) {
            // A finished vow shows its periods through the last day it was kept, all past.
            amounts(vow, counts, lastDay)
                .filter { it.period.start <= lastDay }
                .map { view(PeriodView(it.period, it.amount), minOf(it.period.end, lastDay), PeriodState.PAST) }
        } else {
            plannedAmounts(vow, counts, today).map {
                val state = when {
                    it.period.end < today -> PeriodState.PAST
                    it.period.start > today -> PeriodState.PLANNED
                    else -> PeriodState.CURRENT
                }
                view(PeriodView(it.period, it.amount), minOf(it.period.end, today), state)
            }
        }
        return VowDetail(summary(today), periods)
    }

    /** The vow on [date], which it must be active on. */
    fun row(date: LocalDate): VowRow {
        val periodAmount = periodOn(date)
        val amount = periodAmount?.second
        // With no check-in period there's no period to count in.
        val progress = periodAmount?.let { periodProgress(it.first, counts, date) } ?: 0
        return VowRow(
            id = vow.id,
            type = vow.type,
            name = vow.name,
            checkIn = vow.checkIn,
            count = counts[date] ?: 0,
            amount = amount,
            periodProgress = progress,
            met = metOrNot(amount, progress),
            done = termsOn(vow.terms, date).carriedOver + doneThrough(counts, date),
            total = termsOn(vow.terms, date).total,
            expired = end?.let { date > it } ?: false,
        )
    }

    /** A period and its amount, which a vow with no end date may not have. */
    private data class PeriodView(val period: Period, val amount: Int?)

    private fun view(periodView: PeriodView, through: LocalDate, state: PeriodState): VowPeriodView {
        val period = periodView.period
        val progress = if (through < period.start) 0 else periodProgress(period, counts, through)
        return VowPeriodView(period.start, period.end, periodView.amount, progress, state)
    }

    /** Met when there's an amount and it's reached; never with no amount to meet. */
    private fun metOrNot(amount: Int?, progress: Int): Boolean = amount?.let { isMet(it, progress) } ?: false

    private companion object {
        val LISTED = setOf(VowStatus.NOT_STARTED, VowStatus.ACTIVE, VowStatus.EXPIRED)
    }
}

/** The period holding [date] and its amount, from a vow's amounts through at least that date. */
internal fun amountOn(amounts: List<PeriodAmount>, date: LocalDate): PeriodAmount {
    val index = amounts.binarySearch { periodAmount ->
        when {
            periodAmount.period.end < date -> -1
            periodAmount.period.start > date -> 1
            else -> 0
        }
    }
    check(index >= 0) { "no period holds $date" }
    return amounts[index]
}

internal fun metOn(amounts: List<PeriodAmount>, counts: Map<LocalDate, Int>, date: LocalDate): Boolean {
    val periodAmount = amountOn(amounts, date)
    return isMet(periodAmount.amount, periodProgress(periodAmount.period, counts, date))
}

private fun doneThrough(counts: Map<LocalDate, Int>, date: LocalDate): Int =
    counts.entries.sumOf { (day, count) -> if (day <= date) count else 0 }

/** The terms in force on [date]; the first ones before the vow starts. */
private fun termsOn(terms: List<VowTerms>, date: LocalDate): VowTerms =
    terms.lastOrNull { it.effectiveFrom <= date } ?: terms.first()

/** An optional name: trimmed, and null when blank. */
internal fun String.cleanName(): String? = trim().ifEmpty { null }

internal fun VowEntity.toFacts(terms: List<VowTerms>) =
    VowFacts(id, type, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor, terms)

internal fun VowTermsEntity.toTerms() = VowTerms(effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount)

internal fun VowTerms.toEntity(vowId: Long) =
    VowTermsEntity(vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount)
