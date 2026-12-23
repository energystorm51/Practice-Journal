package dev.practicejournal.core.vows

import dev.practicejournal.core.database.AppDatabase
import dev.practicejournal.core.database.PracticeDatabase
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.days.model.DayStatus
import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.CurrentPeriod
import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowDay
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowList
import dev.practicejournal.core.vows.model.VowPeriodView
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.core.vows.rules.PeriodAmount
import dev.practicejournal.core.vows.rules.VowFacts
import dev.practicejournal.core.vows.rules.VowTerms
import dev.practicejournal.core.vows.rules.amounts
import dev.practicejournal.core.vows.rules.completionDay
import dev.practicejournal.core.vows.rules.isActiveOn
import dev.practicejournal.core.vows.rules.isEnhanced
import dev.practicejournal.core.vows.rules.isMet
import dev.practicejournal.core.vows.rules.periodProgress
import dev.practicejournal.core.vows.rules.plan
import dev.practicejournal.core.vows.rules.plannedAmounts
import dev.practicejournal.core.vows.rules.status
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The vows: the list, each vow's periods and the vows kept on each day. Every read is a Flow,
 * worked out afresh from the stored terms and counts.
 */
class VowsRepository internal constructor(
    private val db: AppDatabase,
    private val today: Flow<LocalDate>,
    private val days: DaysRepository,
) {
    constructor(database: PracticeDatabase, today: Flow<LocalDate>, days: DaysRepository) :
        this(database.room, today, days)

    private val vowDao = db.vowDao()

    /** Every vow, closed and completed ones included, with its counts by date. */
    private val stored: Flow<List<Stored>> =
        combine(vowDao.vows(), vowDao.terms(), vowDao.counts()) { vows, terms, counts ->
            val termsByVow = terms.groupBy { it.vowId }
            val countsByVow = counts.groupBy({ it.vowId }, { it.date to it.count })
            vows.mapNotNull { vow ->
                val versions = termsByVow[vow.id]?.map { it.toTerms() } ?: return@mapNotNull null
                Stored(vow.toFacts(versions), countsByVow[vow.id].orEmpty().toMap())
            }
        }

    private val worked: Flow<List<Worked>> = combine(stored, today) { vows, today -> vows.map { Worked(it, today) } }

    val list: Flow<VowList> = worked.map { worked ->
        val (active, finished) = worked.partition { it.status in ACTIVE_STATUSES }
        VowList(
            active = active.sortedWith(compareBy({ it.vow.sortOrder }, { it.vow.id })).map { it.summary() },
            finished = finished
                .sortedWith(compareByDescending<Worked> { it.finishedOn }.thenByDescending { it.vow.id })
                .map { it.summary() },
        )
    }

    /** One vow with its periods; null if there's no such vow. */
    fun detail(id: Long): Flow<VowDetail?> = worked.map { worked ->
        worked.singleOrNull { it.vow.id == id }?.detail()
    }

    /** The vows to keep on [date], as they stood by the end of it. */
    fun day(date: LocalDate): Flow<VowDay> = combine(stored, days.day(date)) { vows, day ->
        val rows = rowsOn(vows, date)
        VowDay(rows, isEnhanced(day.status == DayStatus.LOTUS, rows.map { it.met }))
    }

    /** The days of [month] that were lotus days and kept every vow too. */
    fun enhancedDays(month: YearMonth): Flow<Set<LocalDate>> = combine(stored, days.month(month)) { vows, view ->
        val lotusDays = view.days.filter { it.status == DayStatus.LOTUS }.map { it.date }
        if (lotusDays.isEmpty() || vows.isEmpty()) return@combine emptySet()
        val through = lotusDays.max()
        // Each vow's amounts once for the whole month, not once a day.
        val byVow = vows.map { Triple(it, completionDay(it.vow, it.counts), amounts(it.vow, it.counts, through)) }
        lotusDays.filterTo(mutableSetOf()) { date ->
            val met = byVow
                .filter { (stored, completion) -> isActiveOn(stored.vow, completion, date) }
                .map { (stored, _, amounts) -> metOn(amounts, stored.counts, date) }
            isEnhanced(lotus = true, met)
        }
    }

    /** Expired vows not yet asked about for their current end date. Each end date asks once. */
    val toPrompt: Flow<List<VowSummary>> = worked.map { worked ->
        worked.filter { it.status == VowStatus.EXPIRED && it.vow.expiryPromptedFor != it.end }
            .sortedWith(compareBy({ it.vow.sortOrder }, { it.vow.id }))
            .map { it.summary() }
    }

    private fun rowsOn(vows: List<Stored>, date: LocalDate): List<VowRow> = vows
        .filter { isActiveOn(it.vow, completionDay(it.vow, it.counts), date) }
        .sortedWith(compareBy({ it.vow.sortOrder }, { it.vow.id }))
        .map { (vow, counts) ->
            val periodAmount = amountOn(amounts(vow, counts, date), date)
            val progress = periodProgress(periodAmount.period, counts, date)
            VowRow(
                id = vow.id,
                type = vow.type,
                name = vow.name,
                checkIn = vow.checkIn,
                count = counts[date] ?: 0,
                amount = periodAmount.amount,
                periodProgress = progress,
                met = isMet(periodAmount.amount, progress),
                done = doneThrough(counts, date),
                total = totalOn(vow.terms, date),
                expired = date > plan(vow.checkIn, vow.terms).end,
            )
        }

    private companion object {
        val ACTIVE_STATUSES = setOf(VowStatus.NOT_STARTED, VowStatus.ACTIVE, VowStatus.EXPIRED)
    }
}

/** A vow's stored facts and its counts by date. */
internal data class Stored(val vow: VowFacts, val counts: Map<LocalDate, Int>)

/** What a vow comes to [today], worked out once per emission. */
internal class Worked(stored: Stored, private val today: LocalDate) {
    val vow = stored.vow
    val counts = stored.counts
    private val plan = plan(vow.checkIn, vow.terms)
    private val completion = completionDay(vow, counts)
    val status = status(vow, counts, today)

    /** The current plan's last day. */
    val end: LocalDate get() = plan.end

    /** The last day it was kept, once it's finished. */
    private val lastDay: LocalDate? = when (status) {
        VowStatus.CLOSED -> listOfNotNull(vow.closedDate!!.minusDays(1), completion).min()
        VowStatus.COMPLETED -> completion
        else -> null
    }

    /** The day it went to the finished list, to sort by. */
    val finishedOn: LocalDate? = when (status) {
        VowStatus.CLOSED -> vow.closedDate
        VowStatus.COMPLETED -> completion!!.plusDays(1)
        else -> null
    }

    /** The period holding today and what it asks for; null before the start and once finished. */
    val current: PeriodAmount? =
        if (status == VowStatus.ACTIVE || status == VowStatus.EXPIRED) amountOn(amounts(vow, counts, today), today) else null

    fun summary(): VowSummary = VowSummary(
        id = vow.id,
        type = vow.type,
        name = vow.name,
        total = totalOn(vow.terms, today),
        done = doneThrough(counts, today),
        startDate = vow.startDate,
        endDate = plan.end,
        daysLeft = ChronoUnit.DAYS.between(today, plan.end).coerceAtLeast(0).toInt(),
        checkIn = vow.checkIn,
        status = status,
        current = current?.let {
            val progress = periodProgress(it.period, counts, today)
            CurrentPeriod(it.period.start, it.period.end, it.amount, progress, isMet(it.amount, progress))
        },
    )

    fun detail(): VowDetail {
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
        return VowDetail(summary(), periods)
    }

    private fun view(periodAmount: PeriodAmount, through: LocalDate, state: PeriodState): VowPeriodView {
        val period = periodAmount.period
        val progress = if (through < period.start) 0 else periodProgress(period, counts, through)
        return VowPeriodView(period.start, period.end, periodAmount.amount, progress, state)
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

private fun metOn(amounts: List<PeriodAmount>, counts: Map<LocalDate, Int>, date: LocalDate): Boolean {
    val periodAmount = amountOn(amounts, date)
    return isMet(periodAmount.amount, periodProgress(periodAmount.period, counts, date))
}

private fun doneThrough(counts: Map<LocalDate, Int>, date: LocalDate): Int =
    counts.entries.sumOf { (day, count) -> if (day <= date) count else 0 }

/** The total in force on [date]; the first one before the vow starts. */
private fun totalOn(terms: List<VowTerms>, date: LocalDate): Int =
    (terms.lastOrNull { it.effectiveFrom <= date } ?: terms.first()).total

private fun VowEntity.toFacts(terms: List<VowTerms>) =
    VowFacts(id, type, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor, terms)

private fun VowTermsEntity.toTerms() = VowTerms(effectiveFrom, periodsFrom, total, endDate, anchor)

internal fun VowTerms.toEntity(vowId: Long) = VowTermsEntity(vowId, effectiveFrom, periodsFrom, total, endDate, anchor)
