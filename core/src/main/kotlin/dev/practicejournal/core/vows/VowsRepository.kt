package dev.practicejournal.core.vows

import androidx.room.withTransaction
import dev.practicejournal.core.database.AppDatabase
import dev.practicejournal.core.database.PracticeDatabase
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.days.data.GoalCountEntity
import dev.practicejournal.core.days.rules.parseTyped
import dev.practicejournal.core.days.model.DayStatus
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.goals.rules.reorderedPlaces
import dev.practicejournal.core.vows.data.VowCountEntity
import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowDay
import dev.practicejournal.core.vows.model.isEnhancedDay
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowEstimate
import dev.practicejournal.core.vows.model.VowList
import dev.practicejournal.core.vows.model.VowProblem
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.core.vows.rules.amounts
import dev.practicejournal.core.vows.rules.anchorOf
import dev.practicejournal.core.vows.rules.closingDate
import dev.practicejournal.core.vows.rules.endDateOf
import dev.practicejournal.core.vows.rules.VowFacts
import dev.practicejournal.core.vows.rules.VowTerms
import dev.practicejournal.core.vows.rules.estimatedCompletion as estimatedCompletionOf
import dev.practicejournal.core.vows.rules.estimate as estimateOf
import dev.practicejournal.core.vows.rules.isEnhanced
import dev.practicejournal.core.vows.rules.newTerms
import dev.practicejournal.core.vows.rules.parseCarried
import dev.practicejournal.core.vows.rules.parsePeriodAmount
import dev.practicejournal.core.vows.rules.parseTotal
import dev.practicejournal.core.vows.rules.parseVowCount
import dev.practicejournal.core.vows.rules.periodProgress
import dev.practicejournal.core.vows.rules.vowProblems
import dev.practicejournal.core.vows.rules.withTerms
import java.time.LocalDate
import kotlin.coroutines.CoroutineContext
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * The vows: the list, each vow's periods and the vows kept on each day, and the changes made to
 * them. Every read is a Flow, worked out afresh from the stored terms and counts.
 */
class VowsRepository internal constructor(
    private val db: AppDatabase,
    private val today: Flow<LocalDate>,
    private val days: DaysRepository,
    /** Where plans and amounts are worked out: off the main thread, or a test's own dispatcher. */
    private val workContext: CoroutineContext = Dispatchers.Default,
) {
    constructor(
        database: PracticeDatabase,
        today: Flow<LocalDate>,
        days: DaysRepository,
        workContext: CoroutineContext = Dispatchers.Default,
    ) : this(database.room, today, days, workContext)

    private val vowDao = db.vowDao()

    /** Every vow, closed and completed ones included, with its counts. */
    private val vows: Flow<List<VowWork>> =
        combine(vowDao.vows(), vowDao.terms(), vowDao.counts()) { vows, terms, counts ->
            val termsByVow = terms.groupBy { it.vowId }
            val countsByVow = counts.groupBy({ it.vowId }, { it.date to it.count })
            vows.mapNotNull { vow ->
                val versions = termsByVow[vow.id]?.map { it.toTerms() } ?: return@mapNotNull null
                VowWork(vow.toFacts(versions), countsByVow[vow.id].orEmpty().toMap())
            }
        }

    // Each public read ends in flowOn, so plans and amounts are never worked out on the
    // collector's thread, which is usually the main one.

    val list: Flow<VowList> = combine(vows, today) { vows, today ->
        val (active, finished) = vows.partition { it.isOnList(today) }
        VowList(
            active = active.inOrder().map { it.summary(today) },
            finished = finished
                .sortedWith(compareByDescending<VowWork> { it.finishedOn(today) }.thenByDescending { it.vow.id })
                .map { it.summary(today) },
        )
    }.flowOn(workContext)

    /** One vow with its periods; null if there's no such vow. */
    fun detail(id: Long): Flow<VowDetail?> = combine(vows, today) { vows, today ->
        vows.singleOrNull { it.vow.id == id }?.detail(today)
    }.flowOn(workContext)

    /** The vows to keep on [date], as they stood by the end of it. */
    fun day(date: LocalDate): Flow<VowDay> = combine(vows, days.day(date)) { vows, day ->
        val rows = vows.filter { it.isActiveOn(date) }.inOrder().map { it.row(date) }
        VowDay(rows, isEnhancedDay(day.status == DayStatus.LOTUS, rows))
    }.flowOn(workContext)

    /** The days of [month] that were lotus days and kept every vow that asks for an amount too. */
    fun enhancedDays(month: YearMonth): Flow<Set<LocalDate>> = combine(vows, days.month(month)) { vows, view ->
        val lotusDays = view.days.filter { it.status == DayStatus.LOTUS }.map { it.date }
        if (lotusDays.isEmpty() || vows.isEmpty()) return@combine emptySet()
        val from = lotusDays.min()
        val through = lotusDays.max()
        // Only vows active somewhere in those days are worked out, each dated one's amounts once
        // for the whole month. A vow with no end date counts only on days its period asks for an
        // amount; with none it never counts towards the rays.
        val inMonth = vows.filter { it.isActiveDuring(from, through) }
        val amountsByVow = inMonth.filterNot { it.openEnded }.associateWith { amounts(it.vow, it.counts, through) }
        lotusDays.filterTo(mutableSetOf()) { date ->
            val met = inMonth.filter { it.isActiveOn(date) }.mapNotNull { work ->
                if (work.openEnded) work.openMetOn(date) else metOn(amountsByVow.getValue(work), work.counts, date)
            }
            isEnhanced(lotus = true, met)
        }
    }.flowOn(workContext)

    /** Expired vows not yet asked about for their current end date. Each end date asks once. */
    val toPrompt: Flow<List<VowSummary>> = combine(vows, today) { vows, today ->
        vows.filter { it.status(today) == VowStatus.EXPIRED && it.vow.expiryPromptedFor != it.end }
            .inOrder()
            .map { it.summary(today) }
    }.flowOn(workContext)

    /**
     * What stops a vow of [type] from being saved; empty when it can be. [carriedText] is 已完成,
     * blank for 0. A 其他 vow needs a name. [periodAmountText] is a vow with no end date's fixed
     * amount per period, blank for none.
     */
    fun problems(
        type: PracticeType,
        name: String,
        totalText: String,
        carriedText: String,
        start: LocalDate,
        deadline: Deadline?,
        periodAmountText: String = "",
    ): Set<VowProblem> = vowProblems(type, name, totalText, carriedText, start, deadline, periodAmountText)

    /** What a new vow would ask for, sharing what's left after 已完成, or null while what's typed can't be saved. */
    suspend fun estimate(
        checkIn: CheckIn,
        start: LocalDate,
        deadline: Deadline,
        totalText: String,
        carriedText: String = "",
    ): VowEstimate? {
        // The estimate doesn't depend on the type or name, so a missing 其他 name doesn't hold it up.
        if (vowProblems(PracticeType.NIANJING, "", totalText, carriedText, start, deadline).isNotEmpty()) return null
        val total = parseTotal(totalText)!!
        val carried = parseCarried(carriedText)!!
        // A long daily vow has hundreds of periods to share the total across.
        return withContext(workContext) { estimateOf(checkIn, start, deadline, total, carried) }
    }

    /**
     * When a vow with no end date should be complete if each period gets the [periodAmountText]
     * typed: a new one when [id] is null, or that vow with its records so far and the change typed
     * into its edit sheet. Null while what's typed can't be saved or sets no amount. An edit that
     * would redo the vow's schedule (a dated vow made open, or a new start or check-in period) is
     * estimated from the start as saving it would make it.
     */
    suspend fun estimatedCompletion(
        id: Long?,
        checkIn: CheckIn?,
        start: LocalDate,
        totalText: String,
        carriedText: String,
        periodAmountText: String,
    ): LocalDate? {
        if (vowProblems(PracticeType.NIANJING, "", totalText, carriedText, start, null, periodAmountText).isNotEmpty()) return null
        val amount = parsePeriodAmount(periodAmountText) ?: return null
        val total = parseTotal(totalText)!!
        val carried = parseCarried(carriedText)!!
        val today = today.first()
        val work = id?.let { workNow(it) ?: return null }
        if (checkIn == null) return null
        val redone = work != null && (!work.openEnded || checkIn != work.vow.checkIn || start != work.vow.startDate)
        return withContext(workContext) {
            if (work == null || redone) {
                val terms = VowTerms(start, start, total, null, Anchor.START, carried, amount)
                val vow = VowFacts(0, PracticeType.NIANJING, null, start, checkIn, 0, null, null, listOf(terms))
                val counts = work?.storedCounts.orEmpty().filterKeys { it >= start }
                estimatedCompletionOf(vow, counts, today)
            } else {
                val vow = work.vow
                val changed = newTerms(vow, work.counts, today, total, null, Anchor.START, carried, amount)
                estimatedCompletionOf(vow.copy(terms = withTerms(vow.terms, changed)), work.counts, today)
            }
        }
    }

    /**
     * Makes a vow, last in the order. [carriedText] is 已完成, what was done before, such as on
     * paper: blank for 0. A null [deadline] makes a vow with no end date, which completes when 累计
     * reaches the total: it asks each period for [periodAmountText], or for nothing when that's
     * blank. Returns its problems instead if it can't be saved.
     */
    suspend fun create(
        type: PracticeType,
        name: String,
        totalText: String,
        start: LocalDate,
        deadline: Deadline?,
        checkIn: CheckIn?,
        carriedText: String = "",
        periodAmountText: String = "",
    ): Set<VowProblem> {
        require(deadline == null || checkIn != null) { "a vow with an end date needs a check-in period" }
        val problems = vowProblems(type, name, totalText, carriedText, start, deadline, periodAmountText)
        if (problems.isNotEmpty()) return problems
        vowDao.insertVowWithTerms(
            VowEntity(type = type, name = name.cleanName(), startDate = start, checkIn = checkIn, sortOrder = 0),
            VowTermsEntity(
                0, start, start, parseTotal(totalText)!!, deadline?.let { endDateOf(start, it) },
                deadline?.let(::anchorOf) ?: Anchor.START,
                parseCarried(carriedText)!!,
                // Only a vow with no end date that has a check-in period can ask for an amount each period.
                if (deadline == null && checkIn != null) parsePeriodAmount(periodAmountText) else null,
            ),
        )
        return problems
    }

    /**
     * Saves the edit sheet. The name changes in place, and a new [type] changes only its type and
     * unit. A new total, 已完成, end date of the same kind, or 每期数量 applies from the current
     * period, or from the next if that one is met, and past periods keep their amounts. A duration
     * counts from the vow's start. [deadline] null means no end date. [periodAmountText], blank
     * for none, counts only for a vow with no end date that has a check-in period.
     *
     * A new [start], [checkIn], deadline on or off, or a switch between a duration and an end date
     * redoes the whole schedule, as if the vow had been made with these settings on its start: its
     * terms become one row from the start with the values saved here. Picking the end date it
     * already has, by either kind, changes nothing. A completed or closed vow is left as it is.
     */
    suspend fun edit(
        id: Long,
        name: String,
        totalText: String,
        carriedText: String,
        deadline: Deadline?,
        periodAmountText: String = "",
        type: PracticeType? = null,
        start: LocalDate? = null,
        checkIn: CheckIn?,
    ): Set<VowProblem> {
        require(deadline == null || checkIn != null) { "a vow with an end date needs a check-in period" }
        val worked = workNow(id) ?: return emptySet()
        val newType = type ?: worked.vow.type
        val newStart = start ?: worked.vow.startDate
        // Only a vow with no end date that has a check-in period can ask for an amount each period.
        val amountText = periodAmountText.takeIf { deadline == null && checkIn != null }.orEmpty()
        val problems = vowProblems(newType, name, totalText, carriedText, newStart, deadline, amountText)
        if (problems.isNotEmpty() || worked.isFinished()) return problems
        val total = parseTotal(totalText)!!
        val carried = parseCarried(carriedText)!!
        val latest = worked.vow.terms.last()
        val end = deadline?.let { endDateOf(newStart, it) }
        val anchor = when {
            deadline == null -> Anchor.START
            end == latest.endDate -> latest.anchor
            else -> anchorOf(deadline)
        }
        val amount = parsePeriodAmount(amountText).takeIf { deadline == null && checkIn != null }
        val restarted = newStart != worked.vow.startDate || checkIn != worked.vow.checkIn ||
            (deadline == null) != worked.openEnded || anchor != latest.anchor
        val changed = total != latest.total || carried != latest.carriedOver || end != latest.endDate ||
            amount != latest.periodAmount
        val terms = when {
            restarted -> listOf(VowTermsEntity(id, newStart, newStart, total, end, anchor, carried, amount))
            changed -> changedTerms(worked, total, carried, end, anchor, amount)
            else -> null
        }
        db.withTransaction {
            vowDao.setName(id, name.cleanName())
            if (newType != worked.vow.type) vowDao.setType(id, newType)
            if (newStart != worked.vow.startDate) vowDao.setStartDate(id, newStart)
            if (checkIn != worked.vow.checkIn) vowDao.setCheckIn(id, checkIn)
            terms?.let { vowDao.replaceTerms(id, it) }
            // A new end date is asked about again once it has passed.
            if (restarted && end != latest.endDate) vowDao.setExpiryPromptedFor(id, null)
        }
        return problems
    }

    /**
     * Moves the end date out, keeping the total and 已完成. A duration counts from the day after the current
     * end date; an end date must come after it. A completed or closed vow is left as it is.
     */
    suspend fun extend(id: Long, deadline: Deadline): Set<VowProblem> {
        val worked = workNow(id) ?: return emptySet()
        // A vow with no end date has nothing to move out.
        val from = worked.end?.plusDays(1) ?: return emptySet()
        val latest = worked.vow.terms.last()
        // Only the new end date is checked: the vow keeps its name, total and 已完成.
        val problems = vowProblems(PracticeType.NIANJING, "", latest.total.toString(), "", from, deadline)
        if (problems.isNotEmpty() || worked.isFinished()) return problems
        vowDao.replaceTerms(
            id,
            changedTerms(worked, latest.total, latest.carriedOver, endDateOf(from, deadline), anchorOf(deadline)),
        )
        return problems
    }

    /** Closes a vow. Like a deleted goal, it keeps today if today has a count. */
    suspend fun close(id: Long) {
        val worked = workNow(id) ?: return
        if (worked.isFinished()) return
        val today = today.first()
        vowDao.setClosedDate(id, closingDate(today, vowDao.count(id, today) ?: 0))
    }

    /** Deletes a vow, running or finished, and everything recorded for it, for good. */
    suspend fun delete(id: Long) {
        vowDao.deleteVow(id)
    }

    /**
     * Puts the active vows of [type] in [orderedIds] order, among the places they already hold,
     * so other types keep theirs. False, and nothing changed, unless it's exactly them.
     */
    suspend fun reorder(type: PracticeType, orderedIds: List<Long>): Boolean {
        val today = today.first()
        val places = vows.first()
            .filter { it.vow.type == type && it.isOnList(today) }
            .associate { it.vow.id to it.vow.sortOrder }
        val reordered = reorderedPlaces(places, orderedIds) ?: return false
        vowDao.setSortOrders(reordered)
        return true
    }

    /**
     * Saves what was typed for a vow on [date]. Blank means 0. False, and nothing saved, if it
     * isn't a count, or the day is after today, before the vow's start or from its closed date.
     */
    suspend fun setCount(date: LocalDate, id: Long, text: String): Boolean {
        val count = parseVowCount(text) ?: return false
        return save(date, mapOf(id to count))
    }

    /** Saves several vows' typed counts for [date] in one go: all or none, as [setCount]. */
    suspend fun setCounts(date: LocalDate, texts: Map<Long, String>): Boolean {
        val counts = texts.mapValues { (_, text) -> parseVowCount(text) ?: return false }
        return save(date, counts)
    }

    /**
     * Saves the day screen's boxes for [date] in one transaction: goal id to typed text and vow id
     * to typed text. False, and nothing saved, if any text isn't a count, the day is after today,
     * or a vow can't be edited that day.
     */
    suspend fun setDayCounts(date: LocalDate, goalTexts: Map<Long, String>, vowTexts: Map<Long, String>): Boolean {
        val goalCounts = goalTexts.mapValues { (_, text) -> parseTyped(text) ?: return false }
        val vowCounts = vowTexts.mapValues { (_, text) -> parseVowCount(text) ?: return false }
        if (date > today.first()) return false
        if (vowCounts.isNotEmpty() && !editableOn(date, vowCounts.keys)) return false
        db.withTransaction {
            if (goalCounts.isNotEmpty()) {
                db.countDao().upsertAll(goalCounts.map { (goalId, count) -> GoalCountEntity(goalId, date, count) })
            }
            if (vowCounts.isNotEmpty()) {
                vowDao.upsertCounts(vowCounts.map { (id, count) -> VowCountEntity(id, date, count) })
            }
        }
        return true
    }

    /**
     * Ticks a vow on [date]. A daily vow's count becomes at least the day's amount; a weekly or
     * monthly one gets what its period still needs added to that day's count.
     */
    suspend fun tick(date: LocalDate, id: Long) {
        val work = vows.first().singleOrNull { it.vow.id == id } ?: return
        if (!work.isEditableOn(date)) return
        val ticked = withContext(workContext) {
            // A vow that asks for no amount, or has no period at all, has nothing to tick to.
            val (period, amount) = work.periodOn(date) ?: return@withContext null
            amount ?: return@withContext null
            val count = work.counts[date] ?: 0
            when (work.vow.requiredCheckIn) {
                CheckIn.DAY -> maxOf(count, amount)
                CheckIn.WEEK, CheckIn.MONTH, CheckIn.YEAR -> count + maxOf(0, amount - periodProgress(period, work.counts, date))
            }
        } ?: return
        save(date, mapOf(id to ticked))
    }

    /** Unticks a vow on [date]: that day's count goes back to 0. */
    suspend fun untick(date: LocalDate, id: Long) {
        save(date, mapOf(id to 0))
    }

    /** Remembers that the user was asked about the vow's current end date. */
    suspend fun markPrompted(id: Long) {
        val worked = workNow(id) ?: return
        vowDao.setExpiryPromptedFor(id, worked.end)
    }

    /** Whether every one of [ids] is a vow whose count can be edited on [date]. */
    private suspend fun editableOn(date: LocalDate, ids: Set<Long>): Boolean =
        vows.first().filter { it.isEditableOn(date) }.map { it.vow.id }.toSet().containsAll(ids)

    private suspend fun workNow(id: Long): VowWork? = vows.first().singleOrNull { it.vow.id == id }

    /** Closed or completed: no longer changed. A closed vow counts at once, even while it keeps today. */
    private suspend fun VowWork.isFinished(): Boolean = !isOnList(today.first())

    /** The vow's terms with a change made today, as rows to store in place of the old ones. */
    private suspend fun changedTerms(
        work: VowWork,
        total: Int,
        carried: Int,
        end: LocalDate?,
        anchor: Anchor,
        periodAmount: Int? = null,
    ): List<VowTermsEntity> {
        val vow = work.vow
        val today = today.first()
        return withContext(workContext) {
            withTerms(vow.terms, newTerms(vow, work.counts, today, total, end, anchor, carried, periodAmount)).map { it.toEntity(vow.id) }
        }
    }

    /** Saves counts for [date]: none unless it's not after today and every vow can be edited that day. */
    private suspend fun save(date: LocalDate, counts: Map<Long, Int>): Boolean {
        if (date > today.first()) return false
        if (!editableOn(date, counts.keys)) return false
        vowDao.upsertCounts(counts.map { (id, count) -> VowCountEntity(id, date, count) })
        return true
    }
}

private fun List<VowWork>.inOrder(): List<VowWork> = sortedWith(compareBy({ it.vow.sortOrder }, { it.vow.id }))
