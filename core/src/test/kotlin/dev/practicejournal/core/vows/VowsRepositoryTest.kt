package dev.practicejournal.core.vows

import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.days.data.GoalCountEntity
import dev.practicejournal.core.goals.model.PracticeType.CHANHUI
import dev.practicejournal.core.goals.model.PracticeType.NIANJING
import dev.practicejournal.core.testing.SettableClock
import dev.practicejournal.core.testing.adelaide
import dev.practicejournal.core.testing.date
import dev.practicejournal.core.testing.inMemoryDatabase
import dev.practicejournal.core.today
import dev.practicejournal.core.vows.data.VowCountEntity
import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.CurrentPeriod
import dev.practicejournal.core.vows.model.PeriodState.CURRENT
import dev.practicejournal.core.vows.model.PeriodState.PAST
import dev.practicejournal.core.vows.model.PeriodState.PLANNED
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.core.vows.model.VowStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VowsRepositoryTest {

    private val db = inMemoryDatabase()

    // Thursday 2026-12-10, 09:00, as in the other repository tests; tests may move it.
    private val clock = SettableClock("2026-12-10T09:00")
    private val todayFlow = today(clock)
    private val vows = VowsRepository(db, todayFlow, DaysRepository(db, todayFlow))

    @After fun close() = db.close()

    private fun moveTo(day: String) {
        clock.now = LocalDateTime.parse("2026-${day}T09:00").atZone(adelaide).toInstant()
    }

    private suspend fun vow(
        start: String,
        end: String,
        total: Int,
        checkIn: CheckIn = CheckIn.WEEK,
        name: String? = null,
        anchor: Anchor = Anchor.START,
    ): Long = db.vowDao().insertVowWithTerms(
        VowEntity(type = NIANJING, name = name, startDate = date(start), checkIn = checkIn, sortOrder = 0),
        VowTermsEntity(0, date(start), date(start), total, day(end), anchor),
    )

    /** A date in 2026 as "MM-dd", or any date in full. */
    private fun day(text: String): LocalDate = if (text.length > 5) LocalDate.parse(text) else date(text)

    private suspend fun count(id: Long, day: String, count: Int) =
        db.vowDao().upsertCount(VowCountEntity(id, date(day), count))

    @Test fun `the list splits active vows from finished ones and shows the current period`() = runTest {
        val weekly = vow("12-07", "2027-01-03", 40, name = "四周")
        val notStarted = vow("12-20", "12-31", 10, CheckIn.DAY)
        val closed = vow("12-01", "12-31", 10, CheckIn.DAY)
        val completed = vow("12-01", "12-31", 5, CheckIn.DAY)
        val expired = vow("11-01", "11-30", 100, CheckIn.MONTH)
        db.vowDao().setClosedDate(closed, date("12-05"))
        count(completed, "12-02", 5)
        count(weekly, "12-08", 3)
        count(weekly, "12-10", 2)
        count(weekly, "12-11", 9)

        val list = vows.list.first()

        assertEquals(listOf(weekly, notStarted, expired), list.active.map { it.id })
        assertEquals(listOf(VowStatus.ACTIVE, VowStatus.NOT_STARTED, VowStatus.EXPIRED), list.active.map { it.status })
        assertEquals(listOf(closed, completed), list.finished.map { it.id })
        assertEquals(listOf(VowStatus.CLOSED, VowStatus.COMPLETED), list.finished.map { it.status })

        val summary = list.active.first()
        assertEquals("四周", summary.name)
        assertEquals(listOf(40, 5), listOf(summary.total, summary.done))
        assertEquals(LocalDate.parse("2027-01-03"), summary.endDate)
        assertEquals(24, summary.daysLeft)
        assertEquals(CurrentPeriod(date("12-07"), date("12-13"), 10, 5, false), summary.current)
        assertNull(list.active[1].current)
        assertEquals(0, list.active[2].daysLeft)
        assertEquals(100, list.active[2].current!!.amount)
        assertNull(list.finished[0].current)
    }

    @Test fun `a day's rows follow the period holding that day`() = runTest {
        val weekly = vow("12-07", "2027-01-03", 40)
        count(weekly, "12-07", 4)
        moveTo("12-13")
        assertEquals(CurrentPeriod(date("12-07"), date("12-13"), 10, 4, false), vows.list.first().active.single().current)

        moveTo("12-14")

        assertEquals(CurrentPeriod(date("12-14"), date("12-20"), 12, 0, false), vows.list.first().active.single().current)
        assertEquals(
            VowRow(weekly, NIANJING, null, CheckIn.WEEK, 4, 10, 4, false, 4, 40, false),
            vows.day(date("12-07")).first().rows.single(),
        )
        assertEquals(
            VowRow(weekly, NIANJING, null, CheckIn.WEEK, 0, 10, 4, false, 4, 40, false),
            vows.day(date("12-13")).first().rows.single(),
        )
        assertEquals(
            VowRow(weekly, NIANJING, null, CheckIn.WEEK, 0, 12, 0, false, 4, 40, false),
            vows.day(date("12-14")).first().rows.single(),
        )
    }

    @Test fun `a day after the plan's end asks for all that's left and shows as expired`() = runTest {
        val daily = vow("12-01", "12-03", 3, CheckIn.DAY)
        count(daily, "12-01", 1)

        val row = vows.day(date("12-05")).first().rows.single()

        assertEquals(listOf(2, 0, false), listOf(row.amount, row.periodProgress, row.met))
        assertTrue(row.expired)
        assertFalse(vows.day(date("12-03")).first().rows.single().expired)
    }

    @Test fun `a day lists only the vows active on it, in the order set`() = runTest {
        val first = vow("12-01", "12-31", 31, CheckIn.DAY)
        val second = vow("12-01", "12-31", 31, CheckIn.DAY)
        val later = vow("12-09", "12-31", 23, CheckIn.DAY)
        val closed = vow("12-01", "12-31", 31, CheckIn.DAY)
        db.vowDao().setClosedDate(closed, date("12-08"))
        db.vowDao().setSortOrders(mapOf(first to 2, second to 1))

        assertEquals(listOf(second, first, closed), vows.day(date("12-07")).first().rows.map { it.id })
        assertEquals(listOf(second, first), vows.day(date("12-08")).first().rows.map { it.id })
        assertEquals(listOf(second, first, later), vows.day(date("12-09")).first().rows.map { it.id })
    }

    @Test fun `detail shows past, current and planned periods`() = runTest {
        val weekly = vow("11-30", "12-27", 40)
        count(weekly, "12-01", 4)
        count(weekly, "12-09", 5)

        val detail = vows.detail(weekly).first()!!

        assertEquals(weekly, detail.summary.id)
        assertEquals(listOf(PAST, CURRENT, PLANNED, PLANNED), detail.periods.map { it.state })
        assertEquals(listOf(10, 12, 12, 12), detail.periods.map { it.amount })
        assertEquals(listOf(4, 5, 0, 0), detail.periods.map { it.progress })
        assertEquals(listOf(date("11-30"), date("12-07"), date("12-14"), date("12-21")), detail.periods.map { it.start })
    }

    @Test fun `a planned period assumes the current one is finished`() = runTest {
        val weekly = vow("12-07", "2027-01-03", 40)
        count(weekly, "12-07", 4)

        assertEquals(listOf(10, 10, 10, 10), vows.detail(weekly).first()!!.periods.map { it.amount })
    }

    @Test fun `a finished vow lists its periods through its last day, all past`() = runTest {
        val daily = vow("12-01", "12-31", 31, CheckIn.DAY)
        db.vowDao().setClosedDate(daily, date("12-04"))
        count(daily, "12-02", 2)

        val periods = vows.detail(daily).first()!!.periods

        assertEquals(listOf(date("12-01"), date("12-02"), date("12-03")), periods.map { it.start })
        assertEquals(listOf(PAST, PAST, PAST), periods.map { it.state })
        assertEquals(listOf(0, 2, 0), periods.map { it.progress })
    }

    @Test fun `there's no detail for an unknown vow`() = runTest {
        assertNull(vows.detail(42).first())
    }

    @Test fun `a day is enhanced only when it's a lotus and every vow is met`() = runTest {
        val goal = db.goalDao().insertGoalWithTarget(NIANJING, "大悲咒", date("12-01"), 1)
        listOf("12-07", "12-08", "12-09").forEach { db.countDao().upsert(GoalCountEntity(goal, date(it), 1)) }
        val daily = vow("12-08", "12-17", 30, CheckIn.DAY)
        count(daily, "12-08", 3)
        count(daily, "12-10", 3)

        assertEquals(setOf(date("12-08")), vows.enhancedDays(YearMonth.of(2026, 12)).first())
        assertTrue(vows.day(date("12-08")).first().enhanced)
        assertFalse("lotus, vow not met", vows.day(date("12-09")).first().enhanced)
        assertFalse("vow met, not a lotus", vows.day(date("12-10")).first().enhanced)
        assertFalse("lotus, no vow", vows.day(date("12-07")).first().enhanced)
    }

    @Test fun `a vow with no end date never counts towards the rays`() = runTest {
        val goal = db.goalDao().insertGoalWithTarget(NIANJING, "大悲咒", date("12-01"), 1)
        listOf("12-07", "12-08").forEach { db.countDao().upsert(GoalCountEntity(goal, date(it), 1)) }
        val open = db.vowDao().insertVowWithTerms(
            VowEntity(type = NIANJING, name = null, startDate = date("12-01"), checkIn = CheckIn.DAY, sortOrder = 0),
            VowTermsEntity(0, date("12-01"), date("12-01"), 100, null, Anchor.START),
        )
        count(open, "12-07", 5)
        assertEquals("only an open vow", emptySet<LocalDate>(), vows.enhancedDays(YearMonth.of(2026, 12)).first())
        assertFalse(vows.day(date("12-07")).first().enhanced)

        val daily = vow("12-08", "12-17", 10, CheckIn.DAY)
        count(daily, "12-08", 1)
        assertEquals("the open vow, unmet, doesn't matter", setOf(date("12-08")), vows.enhancedDays(YearMonth.of(2026, 12)).first())
        assertTrue(vows.day(date("12-08")).first().enhanced)
    }

    @Test fun `a vow with no end date counts towards the rays once it has an amount per period`() = runTest {
        val goal = db.goalDao().insertGoalWithTarget(NIANJING, "大悲咒", date("12-01"), 1)
        listOf("12-07", "12-08").forEach { db.countDao().upsert(GoalCountEntity(goal, date(it), 1)) }
        val open = db.vowDao().insertVowWithTerms(
            VowEntity(type = NIANJING, name = null, startDate = date("12-01"), checkIn = CheckIn.DAY, sortOrder = 0),
            VowTermsEntity(0, date("12-01"), date("12-01"), 100, null, Anchor.START, periodAmount = 5),
        )
        count(open, "12-07", 5)
        count(open, "12-08", 3)
        assertEquals(setOf(date("12-07")), vows.enhancedDays(YearMonth.of(2026, 12)).first())
        assertTrue(vows.day(date("12-07")).first().enhanced)
        assertFalse(vows.day(date("12-08")).first().enhanced)
    }

    @Test fun `a vow with no check-in period never counts towards the rays`() = runTest {
        val goal = db.goalDao().insertGoalWithTarget(NIANJING, "大悲咒", date("12-01"), 1)
        db.countDao().upsert(GoalCountEntity(goal, date("12-07"), 1))
        val plain = db.vowDao().insertVowWithTerms(
            VowEntity(type = NIANJING, name = null, startDate = date("12-01"), checkIn = null, sortOrder = 0),
            VowTermsEntity(0, date("12-01"), date("12-01"), 100, null, Anchor.START),
        )
        count(plain, "12-07", 5)
        assertEquals(emptySet<LocalDate>(), vows.enhancedDays(YearMonth.of(2026, 12)).first())
        assertFalse(vows.day(date("12-07")).first().enhanced)
    }

    @Test fun `an expired vow is to be asked about once for each end date`() = runTest {
        val expired = vow("11-01", "11-30", 100, CheckIn.MONTH)
        vow("12-01", "12-31", 10, CheckIn.DAY)
        assertEquals(listOf(expired), vows.toPrompt.first().map { it.id })

        db.vowDao().setExpiryPromptedFor(expired, date("11-30"))
        assertEquals(emptyList<Long>(), vows.toPrompt.first().map { it.id })

        db.vowDao().replaceTerms(
            expired,
            listOf(VowTermsEntity(expired, date("11-01"), date("11-01"), 100, date("12-05"), Anchor.START)),
        )
        assertEquals(listOf(expired), vows.toPrompt.first().map { it.id })
    }

    @Test fun `a 忏悔 vow reads back with its type`() = runTest {
        db.vowDao().insertVowWithTerms(
            VowEntity(type = CHANHUI, name = null, startDate = date("12-01"), checkIn = CheckIn.MONTH, sortOrder = 0),
            VowTermsEntity(0, date("12-01"), date("12-01"), 12, LocalDate.parse("2027-11-30"), Anchor.START),
        )
        assertEquals(CHANHUI, vows.list.first().active.single().type)
    }
}
