package dev.practicejournal.core.vows

import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.CurrentPeriod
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
import dev.practicejournal.core.vows.rules.isActiveDuring
import dev.practicejournal.core.vows.rules.isActiveOn
import dev.practicejournal.core.vows.rules.isMet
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
internal class VowWork(val vow: VowFacts, val counts: Map<LocalDate, Int>) {

    val plan by lazy { plan(vow.checkIn, vow.terms) }
    val completion by lazy { completionDay(vow, counts) }

    /** The current plan's last day. */
    val end: LocalDate get() = plan.end

    /** Closed vows leave the list at once, even one that still keeps today. */
    val isClosed: Boolean get() = vow.closedDate != null

    fun status(today: LocalDate): VowStatus =
        if (isClosed) VowStatus.CLOSED else status(vow, completion, plan.end, today)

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

    /** The period holding [date] and what it asks for; [date] must be on or after the start. */
    fun amountOn(date: LocalDate): PeriodAmount = amountOn(amounts(vow, counts, date), date)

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
        val current = if (status == VowStatus.ACTIVE || status == VowStatus.EXPIRED) amountOn(today) else null
        val latest = vow.terms.last()
        return VowSummary(
            id = vow.id,
            type = vow.type,
            name = vow.name,
            total = termsOn(vow.terms, today).total,
            done = termsOn(vow.terms, today).carriedOver + doneThrough(counts, today),
            startDate = vow.startDate,
            endDate = plan.end,
            daysLeft = ChronoUnit.DAYS.between(today, plan.end).coerceAtLeast(0).toInt(),
            checkIn = vow.checkIn,
            status = status,
            current = current?.let {
                val progress = periodProgress(it.period, counts, today)
                CurrentPeriod(it.period.start, it.period.end, it.amount, progress, isMet(it.amount, progress))
            },
            latestTotal = latest.total,
            latestCarriedOver = latest.carriedOver,
            latestEndDate = latest.endDate,
            anchor = latest.anchor,
        )
    }

    fun detail(today: LocalDate): VowDetail {
        val lastDay = lastDay(status(today))
        val periods = if (lastDay != null) {
            // A finished vow shows its periods through the last day it was kept, all past.
            amounts(vow, counts, lastDay)
                .filter { it.period.start <= lastDay }
                .map { view(it, minOf(it.period.end, lastDay), PeriodState.PAST) }
        } else {
            plannedAmounts(vow, counts, today).map {
                val state = when {
                    it.period.end < today -> PeriodState.PAST
                    it.period.start > today -> PeriodState.PLANNED
                    else -> PeriodState.CURRENT
                }
                view(it, minOf(it.period.end, today), state)
            }
        }
        return VowDetail(summary(today), periods)
    }

    /** The vow on [date], which it must be active on. */
    fun row(date: LocalDate): VowRow {
        val periodAmount = amountOn(date)
        val progress = periodProgress(periodAmount.period, counts, date)
        return VowRow(
            id = vow.id,
            type = vow.type,
            name = vow.name,
            checkIn = vow.checkIn,
            count = counts[date] ?: 0,
            amount = periodAmount.amount,
            periodProgress = progress,
            met = isMet(periodAmount.amount, progress),
            done = termsOn(vow.terms, date).carriedOver + doneThrough(counts, date),
            total = termsOn(vow.terms, date).total,
            expired = date > plan.end,
        )
    }

    private fun view(periodAmount: PeriodAmount, through: LocalDate, state: PeriodState): VowPeriodView {
        val period = periodAmount.period
        val progress = if (through < period.start) 0 else periodProgress(period, counts, through)
        return VowPeriodView(period.start, period.end, periodAmount.amount, progress, state)
    }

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

internal fun VowTermsEntity.toTerms() = VowTerms(effectiveFrom, periodsFrom, total, requireNotNull(endDate), anchor, carriedOver)

internal fun VowTerms.toEntity(vowId: Long) =
    VowTermsEntity(vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver)
