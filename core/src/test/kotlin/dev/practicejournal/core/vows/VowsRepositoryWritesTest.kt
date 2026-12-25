package dev.practicejournal.core.vows

import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.goals.GoalsRepository
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.goals.model.PracticeType.CHANHUI
import dev.practicejournal.core.goals.model.PracticeType.NIANJING
import dev.practicejournal.core.goals.model.PracticeType.OTHER
import dev.practicejournal.core.testing.date
import dev.practicejournal.core.testing.fixedToday
import dev.practicejournal.core.testing.inMemoryDatabase
import dev.practicejournal.core.vows.data.VowCountEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.PeriodState.CURRENT
import dev.practicejournal.core.vows.model.PeriodState.PAST
import dev.practicejournal.core.vows.model.PeriodState.PLANNED
import dev.practicejournal.core.vows.model.VowEstimate
import dev.practicejournal.core.vows.model.VowProblem
import dev.practicejournal.core.vows.model.VowStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Today is Thursday 2026-12-10. */
@RunWith(RobolectricTestRunner::class)
class VowsRepositoryWritesTest {

    private val db = inMemoryDatabase()
    private val vows = VowsRepository(db, fixedToday(), DaysRepository(db, fixedToday()))

    @After fun close() = db.close()

    private fun weeks(n: Int) = Deadline.Duration(n, DurationUnit.WEEK)
    private fun months(n: Int) = Deadline.Duration(n, DurationUnit.MONTH)
    private fun days(n: Int) = Deadline.Duration(n, DurationUnit.DAY)

    private suspend fun create(
        start: String,
        deadline: Deadline,
        total: String,
        checkIn: CheckIn = CheckIn.WEEK,
        name: String = "",
        carriedText: String = "",
    ): Long {
        assertEquals(emptySet<VowProblem>(), vows.create(NIANJING, name, total, date(start), deadline, checkIn, carriedText))
        return db.vowDao().vows().first().maxOf { it.id }
    }

    /** 修改 with the vow's check-in period as it is. */
    private suspend fun editVow(
        id: Long,
        name: String,
        totalText: String,
        carriedText: String,
        deadline: Deadline?,
        periodAmountText: String = "",
        type: PracticeType? = null,
        start: LocalDate? = null,
    ) = vows.edit(id, name, totalText, carriedText, deadline, periodAmountText, type, start, checkIn = row(id).checkIn)

    private suspend fun row(id: Long) = db.vowDao().vows().first().single { it.id == id }
    private suspend fun termsOf(id: Long) = db.vowDao().terms().first().filter { it.vowId == id }
    private suspend fun countOn(id: Long, day: String) = db.vowDao().count(id, date(day))
    private suspend fun count(id: Long, day: String, count: Int) =
        db.vowDao().upsertCount(VowCountEntity(id, date(day), count))
    private suspend fun summary(id: Long) = vows.list.first().let { it.active + it.finished }.single { it.id == id }

    @Test fun `creating a vow stores it with one version of its terms, last in the order`() = runTest {
        val first = create("12-07", weeks(4), "40", name = " 四周 ")
        assertEquals(
            emptySet<VowProblem>(),
            vows.create(CHANHUI, "  ", "12", date("12-01"), Deadline.EndDate(LocalDate.parse("2027-11-30")), CheckIn.MONTH),
        )
        val second = db.vowDao().vows().first().maxOf { it.id }

        assertEquals("四周", row(first).name)
        assertNull(row(second).name)
        assertEquals(CHANHUI, row(second).type)
        assertTrue(row(second).sortOrder > row(first).sortOrder)
        assertEquals(listOf(VowTermsEntity(first, date("12-07"), date("12-07"), 40, LocalDate.parse("2027-01-03"), Anchor.START)), termsOf(first))
        assertEquals(Anchor.END, termsOf(second).single().anchor)
        assertEquals(listOf(first, second), vows.list.first().active.map { it.id })
    }

    @Test fun `a vow with problems isn't created`() = runTest {
        assertEquals(
            setOf(VowProblem.TOTAL_INVALID, VowProblem.END_BEFORE_START),
            vows.create(NIANJING, "", "0", date("12-10"), Deadline.EndDate(date("12-09")), CheckIn.DAY),
        )
        assertEquals(setOf(VowProblem.NAME_TOO_LONG), vows.problems(NIANJING, "一".repeat(21), "5", "", date("12-10"), days(1)))
        assertTrue(db.vowDao().vows().first().isEmpty())
    }

    @Test fun `the estimate is null until what's typed can be saved`() = runTest {
        assertNull(vows.estimate(CheckIn.WEEK, date("12-07"), weeks(4), ""))
        assertNull(vows.estimate(CheckIn.WEEK, date("12-07"), weeks(0), "40"))
        assertEquals(
            VowEstimate(LocalDate.parse("2027-01-03"), averageHundredths = 1000, planned = 10, periodCount = 4),
            vows.estimate(CheckIn.WEEK, date("12-07"), weeks(4), "40"),
        )
    }

    @Test fun `editing only the name changes it in place`() = runTest {
        val id = create("11-30", weeks(4), "40", name = "旧")

        assertEquals(emptySet<VowProblem>(), editVow(id, " 新 ", "40", "", weeks(4)))
        assertEquals("新", row(id).name)
        editVow(id, "", "40", "", weeks(4))
        assertNull(row(id).name)
        assertEquals(1, termsOf(id).size)
    }

    @Test fun `a new total applies from the current period and past periods keep their amounts`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-01", 4)

        editVow(id, "", "52", "", weeks(4))

        var detail = vows.detail(id).first()!!
        assertEquals(listOf(PAST, CURRENT, PLANNED, PLANNED), detail.periods.map { it.state })
        assertEquals(listOf(10, 16, 16, 16), detail.periods.map { it.amount })
        assertEquals(52, detail.summary.total)

        // A second change in the same period takes the first one's place.
        editVow(id, "", "64", "", weeks(4))

        detail = vows.detail(id).first()!!
        assertEquals(listOf(10, 20, 20, 20), detail.periods.map { it.amount })
        assertEquals(
            listOf(Triple(date("11-30"), date("11-30"), 40), Triple(date("12-07"), date("12-14"), 64)),
            termsOf(id).map { Triple(it.effectiveFrom, it.periodsFrom, it.total) },
        )
    }

    @Test fun `the summary carries the latest terms for the edit sheet`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-08", 13)
        editVow(id, "", "70", "", weeks(5))

        val summary = summary(id)

        assertEquals(40, summary.total)
        assertEquals(70, summary.latestTotal)
        assertEquals(LocalDate.parse("2027-01-03"), summary.latestEndDate)
        assertEquals(Anchor.START, summary.anchor)
    }

    @Test fun `a change waiting for the next period survives a name-only edit with the latest values`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-08", 13)
        editVow(id, "", "70", "", weeks(4))
        val before = termsOf(id)
        val summary = summary(id)

        editVow(id, "新", summary.latestTotal.toString(), "", Deadline.EndDate(summary.latestEndDate!!))

        assertEquals("新", row(id).name)
        assertEquals(before, termsOf(id))
        assertEquals(listOf(10, 13, 29, 28), vows.detail(id).first()!!.periods.map { it.amount })
    }

    @Test fun `a change waits for the next period once the current one is met`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-08", 13)

        editVow(id, "", "70", "", weeks(4))

        assertEquals(listOf(10, 13, 29, 28), vows.detail(id).first()!!.periods.map { it.amount })
        assertEquals(40, summary(id).total)
    }

    @Test fun `editing the deadline counts a duration from the start`() = runTest {
        val id = create("11-30", weeks(4), "40")

        editVow(id, "", "40", "", weeks(6))

        assertEquals(LocalDate.parse("2027-01-10"), summary(id).endDate)
        assertEquals(setOf(VowProblem.END_BEFORE_START), editVow(id, "", "40", "", Deadline.EndDate(date("11-29"))))
    }

    @Test fun `changing the type changes only the type, and the vow keeps its place`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-01", 4)
        val terms = termsOf(id)
        val place = row(id).sortOrder

        assertEquals(emptySet<VowProblem>(), editVow(id, "", "40", "", weeks(4), type = CHANHUI))

        assertEquals(CHANHUI, row(id).type)
        assertEquals(place, row(id).sortOrder)
        assertEquals(terms, termsOf(id))
        assertEquals(4, summary(id).done)
        // 其他 still needs a name.
        assertEquals(setOf(VowProblem.NAME_REQUIRED), editVow(id, "", "40", "", weeks(4), type = OTHER))
        assertEquals(CHANHUI, row(id).type)
    }

    @Test fun `changing the start redoes the whole schedule from it, with the latest terms`() = runTest {
        val id = create("12-07", weeks(4), "40")
        val end = LocalDate.parse("2027-01-03")
        count(id, "12-03", 5)
        count(id, "12-08", 2)
        editVow(id, "", "52", "", weeks(4))
        assertEquals(2, termsOf(id).size)
        assertEquals(2, summary(id).done) // 12-03 is before the start

        // Earlier: one fresh row from the new start; a duration-based vow keeps its end date.
        assertEquals(emptySet<VowProblem>(), editVow(id, "", "52", "", Deadline.EndDate(end), start = date("11-30")))
        assertEquals(date("11-30"), row(id).startDate)
        assertEquals(
            listOf(VowTermsEntity(id, date("11-30"), date("11-30"), 52, end, Anchor.START)),
            termsOf(id),
        )
        var detail = vows.detail(id).first()!!
        assertEquals(7, detail.summary.done)
        assertEquals(5, detail.periods.size)
        assertEquals(listOf(PAST, CURRENT), detail.periods.take(2).map { it.state })
        assertEquals(listOf(10, 12), detail.periods.take(2).map { it.amount })

        // Later: the count before the new start stays stored but doesn't count.
        editVow(id, "", "52", "", Deadline.EndDate(end), start = date("12-07"))
        detail = vows.detail(id).first()!!
        assertEquals(2, detail.summary.done)
        assertEquals(listOf(13, 13, 13, 13), detail.periods.map { it.amount })
        assertEquals(5, countOn(id, "12-03"))

        // Back again, and it counts once more.
        editVow(id, "", "52", "", Deadline.EndDate(end), start = date("11-30"))
        assertEquals(7, summary(id).done)
    }

    @Test fun `a start moved past the end date is refused`() = runTest {
        val id = create("12-07", weeks(4), "40")
        val end = LocalDate.parse("2027-01-03")

        assertEquals(
            setOf(VowProblem.END_BEFORE_START),
            editVow(id, "", "40", "", Deadline.EndDate(end), start = LocalDate.parse("2027-01-04")),
        )
        assertEquals(date("12-07"), row(id).startDate)
    }

    @Test fun `a new start with other changes saves them all in its one fresh row`() = runTest {
        val id = create("12-07", weeks(4), "40")
        val newEnd = LocalDate.parse("2027-01-31")
        db.vowDao().setExpiryPromptedFor(id, LocalDate.parse("2027-01-03"))

        editVow(id, "新", "60", "6", Deadline.EndDate(newEnd), start = date("12-01"), type = CHANHUI)

        assertEquals("新", row(id).name)
        assertEquals(CHANHUI, row(id).type)
        assertEquals(listOf(VowTermsEntity(id, date("12-01"), date("12-01"), 60, newEnd, Anchor.END, 6)), termsOf(id))
        assertNull(row(id).expiryPromptedFor)
    }

    @Test fun `changing the check-in period redoes the schedule from the start`() = runTest {
        val id = create("11-30", months(2), "60")
        count(id, "12-01", 4)
        editVow(id, "", "70", "", months(2))
        assertEquals(2, termsOf(id).size)

        vows.edit(id, "", "70", "", months(2), checkIn = CheckIn.MONTH)

        assertEquals(CheckIn.MONTH, row(id).checkIn)
        assertEquals(
            listOf(VowTermsEntity(id, date("11-30"), date("11-30"), 70, LocalDate.parse("2027-01-29"), Anchor.START)),
            termsOf(id),
        )
        val periods = vows.detail(id).first()!!.periods
        assertEquals(listOf(date("11-30"), date("12-30")), periods.map { it.start })
        assertEquals(35, periods.first().amount)
    }

    @Test fun `turning the deadline off makes it a vow with no end date, from the start`() = runTest {
        val id = create("12-07", weeks(4), "40")
        count(id, "12-08", 5)
        db.vowDao().setExpiryPromptedFor(id, LocalDate.parse("2027-01-03"))

        vows.edit(id, "", "40", "", null, "10", checkIn = CheckIn.WEEK)

        assertEquals(listOf(VowTermsEntity(id, date("12-07"), date("12-07"), 40, null, Anchor.START, 0, 10)), termsOf(id))
        assertNull(row(id).expiryPromptedFor)
        val summary = summary(id)
        assertTrue(summary.openEnded)
        assertEquals(10, summary.current!!.amount)
        assertEquals("10 a week, this week included", LocalDate.parse("2027-01-03"), summary.estimatedCompletion)
        vows.tick(date("12-10"), id)
        assertEquals(5, countOn(id, "12-10"))
    }

    @Test fun `with no deadline the check-in period can go, taking the amount with it`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, periodAmountText = "15")
        val id = db.vowDao().vows().first().single().id

        vows.edit(id, "", "50", "", null, "15", checkIn = null)

        assertNull(row(id).checkIn)
        assertNull(termsOf(id).single().periodAmount)
        assertNull(summary(id).current)
    }

    @Test fun `turning the deadline on drops the amount per period, from the start`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, periodAmountText = "15")
        val id = db.vowDao().vows().first().single().id
        count(id, "12-08", 3)

        vows.edit(id, "", "50", "", weeks(5), "15", checkIn = CheckIn.WEEK)

        assertEquals(listOf(VowTermsEntity(id, date("12-07"), date("12-07"), 50, LocalDate.parse("2027-01-10"), Anchor.START)), termsOf(id))
        assertEquals(listOf(10, 10, 10, 10, 10), vows.detail(id).first()!!.periods.map { it.amount })
        assertFalse(summary(id).openEnded)
    }

    @Test fun `a deadline needs a check-in period when editing too`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, null)
        val id = db.vowDao().vows().first().single().id
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { vows.edit(id, "", "50", "", weeks(4), checkIn = null) }
        }
    }

    @Test fun `switching between a duration and an end date redoes the schedule`() = runTest {
        val id = create("11-30", weeks(4), "40")
        count(id, "12-01", 4)
        editVow(id, "", "52", "", weeks(4))
        assertEquals(2, termsOf(id).size)

        // The same end date, picked as a date, changes nothing.
        editVow(id, "", "52", "", Deadline.EndDate(LocalDate.parse("2026-12-27")))
        assertEquals(2, termsOf(id).size)

        val end = LocalDate.parse("2027-01-31")
        editVow(id, "", "52", "", Deadline.EndDate(end))
        assertEquals(listOf(VowTermsEntity(id, date("11-30"), date("11-30"), 52, end, Anchor.END)), termsOf(id))

        editVow(id, "", "52", "", weeks(6))
        assertEquals(listOf(VowTermsEntity(id, date("11-30"), date("11-30"), 52, LocalDate.parse("2027-01-10"), Anchor.START)), termsOf(id))
    }

    @Test fun `a new end date of the same kind applies from the current period, keeping the history`() = runTest {
        val id = create("11-30", Deadline.EndDate(LocalDate.parse("2026-12-27")), "40")
        count(id, "12-01", 4)

        editVow(id, "", "40", "", Deadline.EndDate(LocalDate.parse("2027-01-03")))

        assertEquals(
            listOf(date("11-30") to LocalDate.parse("2026-12-27"), date("12-07") to LocalDate.parse("2027-01-03")),
            termsOf(id).map { it.effectiveFrom to it.endDate },
        )
        assertEquals(Anchor.END, termsOf(id).last().anchor)
    }

    @Test fun `the edit sheet's estimate follows a schedule the edit would redo`() = runTest {
        val id = create("12-07", weeks(4), "40")
        count(id, "12-08", 5)
        assertEquals(
            "turned into a vow with no end date, 10 a week",
            LocalDate.parse("2027-01-03"),
            vows.estimatedCompletion(id, CheckIn.WEEK, date("12-07"), "40", "", "10"),
        )
        assertEquals(
            "and by the month instead",
            LocalDate.parse("2027-04-06"),
            vows.estimatedCompletion(id, CheckIn.MONTH, date("12-07"), "40", "", "10"),
        )
        assertNull(vows.estimatedCompletion(id, null, date("12-07"), "40", "", "10"))
    }

    @Test fun `a closed vow can't be edited or extended`() = runTest {
        val id = create("12-01", days(31), "31", CheckIn.DAY)
        vows.close(id)

        editVow(id, "新", "62", "", days(31))
        vows.extend(id, days(10))

        assertNull(row(id).name)
        assertEquals(1, termsOf(id).size)
        assertEquals(31, termsOf(id).single().total)
    }

    @Test fun `extending an expired vow counts on from its old end and keeps the total`() = runTest {
        val id = create("11-01", months(1), "100", CheckIn.MONTH)
        count(id, "11-05", 40)
        assertEquals(VowStatus.EXPIRED, summary(id).status)

        assertEquals(emptySet<VowProblem>(), vows.extend(id, months(1)))

        val extended = summary(id)
        assertEquals(VowStatus.ACTIVE, extended.status)
        assertEquals(date("12-31"), extended.endDate)
        assertEquals(100, extended.total)
        assertEquals(60, extended.current!!.amount)
        assertEquals(40, vows.detail(id).first()!!.periods.first().progress)
    }

    @Test fun `an extension to an end date must come after the old end`() = runTest {
        val id = create("12-07", weeks(4), "40")

        assertEquals(setOf(VowProblem.END_BEFORE_START), vows.extend(id, Deadline.EndDate(LocalDate.parse("2027-01-03"))))
        assertEquals(LocalDate.parse("2027-01-03"), summary(id).endDate)

        assertEquals(emptySet<VowProblem>(), vows.extend(id, Deadline.EndDate(LocalDate.parse("2027-01-17"))))
        assertEquals(LocalDate.parse("2027-01-17"), summary(id).endDate)
        assertEquals(40, termsOf(id).last().total)
    }

    @Test fun `closing keeps today when today has a count`() = runTest {
        val idle = create("12-01", days(31), "31", CheckIn.DAY)
        val worked = create("12-01", days(31), "31", CheckIn.DAY)
        count(worked, "12-10", 1)

        vows.close(idle)
        vows.close(worked)

        assertEquals(date("12-10"), row(idle).closedDate)
        assertEquals(date("12-11"), row(worked).closedDate)
        assertEquals(listOf(worked, idle), vows.list.first().finished.map { it.id })
        assertEquals(listOf(VowStatus.CLOSED, VowStatus.CLOSED), vows.list.first().finished.map { it.status })
        assertTrue(vows.list.first().active.isEmpty())
        // The day screen still keeps it today, and today's count can still change.
        assertEquals(listOf(worked), vows.day(date("12-10")).first().rows.map { it.id })
        assertTrue(vows.setCount(date("12-10"), worked, "2"))
    }

    @Test fun `a vow closed today but keeping today can't be changed or reordered`() = runTest {
        val kept = create("12-01", days(31), "31", CheckIn.DAY)
        val other = create("12-01", days(31), "31", CheckIn.DAY)
        count(kept, "12-10", 1)
        vows.close(kept)

        editVow(kept, "新", "62", "", days(31))
        vows.extend(kept, days(10))
        vows.close(kept)

        assertNull(row(kept).name)
        assertEquals(1, termsOf(kept).size)
        assertEquals(date("12-11"), row(kept).closedDate)
        assertFalse(vows.reorder(NIANJING, listOf(other, kept)))
        assertTrue(vows.reorder(NIANJING, listOf(other)))
    }

    @Test fun `reordering moves vows within their type and keeps the other types' order`() = runTest {
        val a = create("12-01", days(31), "31", CheckIn.DAY)
        assertEquals(emptySet<VowProblem>(), vows.create(CHANHUI, "", "5", date("12-01"), days(31), CheckIn.DAY))
        val chanhui = db.vowDao().vows().first().maxOf { it.id }
        val b = create("12-01", days(31), "31", CheckIn.DAY)
        val c = create("12-01", days(31), "31", CheckIn.DAY)

        assertFalse("another type's vow", vows.reorder(NIANJING, listOf(c, chanhui, a, b)))
        assertTrue(vows.reorder(NIANJING, listOf(c, a, b)))
        assertEquals(listOf(c, chanhui, a, b), vows.list.first().active.map { it.id })
        assertTrue(vows.reorder(CHANHUI, listOf(chanhui)))
        assertEquals(listOf(c, chanhui, a, b), vows.list.first().active.map { it.id })

        val d = create("12-01", days(31), "31", CheckIn.DAY)
        assertEquals("a new vow goes last", d, vows.list.first().active.last().id)
    }

    @Test fun `reordering takes exactly the active vows`() = runTest {
        val a = create("12-01", days(31), "31", CheckIn.DAY)
        val b = create("12-01", days(31), "31", CheckIn.DAY)
        val closed = create("12-01", days(31), "31", CheckIn.DAY)
        vows.close(closed)

        assertFalse(vows.reorder(NIANJING, listOf(b, a, closed)))
        assertFalse(vows.reorder(NIANJING, listOf(b)))
        assertEquals(listOf(a, b), vows.list.first().active.map { it.id })

        assertTrue(vows.reorder(NIANJING, listOf(b, a)))
        assertEquals(listOf(b, a), vows.list.first().active.map { it.id })
    }

    @Test fun `typed counts are saved up to today, all or none`() = runTest {
        val a = create("12-01", days(31), "31", CheckIn.DAY)
        val b = create("12-01", days(31), "31", CheckIn.DAY)

        assertTrue(vows.setCount(date("12-09"), a, " 5 "))
        val large = create("12-01", days(31), "999999", CheckIn.DAY)
        assertTrue(vows.setCount(date("12-08"), large, "150000"))
        assertEquals(150_000, countOn(large, "12-08"))
        assertFalse(vows.setCount(date("12-08"), large, "1000000"))
        assertFalse(vows.setCount(date("12-09"), a, "abc"))
        assertFalse(vows.setCount(date("12-11"), a, "1"))
        assertFalse(vows.setCount(date("12-09"), 99, "1"))
        assertEquals(5, countOn(a, "12-09"))
        assertNull(countOn(a, "12-11"))

        assertFalse(vows.setCounts(date("12-10"), mapOf(a to "1", b to "x")))
        assertNull(countOn(a, "12-10"))
        assertTrue(vows.setCounts(date("12-10"), mapOf(a to "1", b to "")))
        assertEquals(listOf(1, 0), listOf(countOn(a, "12-10"), countOn(b, "12-10")))
    }

    @Test fun `a day's goal and vow counts are saved together, or neither`() = runTest {
        GoalsRepository(db, fixedToday()).add(NIANJING, "大悲咒", "21")
        val goal = db.goalDao().goals().first().single().id
        val vow = create("12-01", days(31), "31", CheckIn.DAY)
        suspend fun goalCountOn(day: String) = db.countDao().countsOn(date(day)).first().singleOrNull()?.count

        assertFalse("a vow box isn't a count", vows.setDayCounts(date("12-09"), mapOf(goal to "21"), mapOf(vow to "x")))
        assertFalse("a goal box isn't a count", vows.setDayCounts(date("12-09"), mapOf(goal to "x"), mapOf(vow to "1")))
        assertFalse("after today", vows.setDayCounts(date("12-11"), mapOf(goal to "21"), mapOf(vow to "1")))
        assertFalse("not the vow's day", vows.setDayCounts(date("11-30"), mapOf(goal to "21"), mapOf(vow to "1")))
        assertNull(goalCountOn("12-09"))
        assertNull(goalCountOn("11-30"))
        assertNull(countOn(vow, "12-09"))

        assertTrue(vows.setDayCounts(date("12-09"), mapOf(goal to "21"), mapOf(vow to "1")))
        assertEquals(21, goalCountOn("12-09"))
        assertEquals(1, countOn(vow, "12-09"))
        assertTrue("goals alone", vows.setDayCounts(date("12-08"), mapOf(goal to "3"), emptyMap()))
        assertEquals(3, goalCountOn("12-08"))
    }

    @Test fun `a 其他 vow is refused without a name, and its name can't be blanked`() = runTest {
        assertEquals(setOf(VowProblem.NAME_REQUIRED), vows.problems(OTHER, " ", "5", "", date("12-10"), days(1)))
        assertEquals(setOf(VowProblem.NAME_REQUIRED), vows.create(OTHER, " ", "40", date("12-07"), weeks(4), CheckIn.WEEK))
        assertEquals(emptyList<Any>(), db.vowDao().vows().first())

        assertEquals(emptySet<VowProblem>(), vows.create(OTHER, "抄经", "40", date("12-07"), weeks(4), CheckIn.WEEK))
        val id = db.vowDao().vows().first().single().id
        assertEquals(setOf(VowProblem.NAME_REQUIRED), editVow(id, "", "40", "", weeks(4)))
        assertEquals("抄经", row(id).name)
    }

    @Test fun `a vow with no end date just records, and completes at its total`() = runTest {
        assertEquals(emptySet<VowProblem>(), vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, "10"))
        val id = db.vowDao().vows().first().single().id
        assertEquals(listOf(null to Anchor.START), termsOf(id).map { it.endDate to it.anchor })
        count(id, "12-08", 4)
        count(id, "12-10", 3)

        val summary = summary(id)
        assertTrue(summary.openEnded)
        assertEquals(listOf(null, null, null), listOf(summary.endDate, summary.daysLeft, summary.latestEndDate))
        assertEquals(17, summary.done)
        val current = summary.current!!
        assertEquals(listOf<Any?>(date("12-07"), date("12-13"), null, 7, false), listOf(current.start, current.end, current.amount, current.progress, current.met))

        val row = vows.day(date("12-10")).first().rows.single()
        assertEquals(listOf<Any?>(null, 7, false, false), listOf(row.amount, row.periodProgress, row.met, row.expired))

        vows.tick(date("12-10"), id)
        assertEquals("nothing to tick to", 3, countOn(id, "12-10"))
        assertEquals(emptySet<VowProblem>(), vows.extend(id, weeks(2)))
        assertEquals("nothing to extend", listOf<Any?>(null), termsOf(id).map { it.endDate })

        count(id, "12-09", 36) // 10 + 4 + 36 = 50 by yesterday
        assertEquals(VowStatus.COMPLETED, vows.list.first().finished.single().status)
    }

    @Test fun `a vow with no end date lists only its periods so far, with no amounts`() = runTest {
        vows.create(NIANJING, "", "50", date("11-25"), null, CheckIn.WEEK)
        val id = db.vowDao().vows().first().single().id
        count(id, "11-26", 2)
        val periods = vows.detail(id).first()!!.periods
        assertEquals(listOf(date("11-25"), date("12-02"), date("12-09")), periods.map { it.start })
        assertEquals(listOf(PAST, PAST, CURRENT), periods.map { it.state })
        assertEquals(listOf<Int?>(null, null, null), periods.map { it.amount })
        assertEquals(listOf(2, 0, 0), periods.map { it.progress })
    }

    @Test fun `a vow with no end date never expires, so it's never asked about`() = runTest {
        vows.create(NIANJING, "", "50", date("01-05"), null, CheckIn.DAY)
        assertEquals(VowStatus.ACTIVE, vows.list.first().active.single().status)
        assertEquals(emptyList<Any>(), vows.toPrompt.first())
    }

    @Test fun `editing a vow with no end date changes its total and keeps it open`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK)
        val id = db.vowDao().vows().first().single().id
        assertEquals(emptySet<VowProblem>(), editVow(id, "新", "60", "5", null))
        assertEquals(listOf<Any?>(null, null), termsOf(id).map { it.endDate })
        assertEquals(listOf(50, 60), termsOf(id).map { it.total })
        assertEquals(60, summary(id).total)
    }

    @Test fun `a vow with no end date can ask for a fixed amount each period, and be ticked to it`() = runTest {
        assertEquals(emptySet<VowProblem>(), vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, "10", "15"))
        val id = db.vowDao().vows().first().single().id
        assertEquals(listOf<Int?>(15), termsOf(id).map { it.periodAmount })
        count(id, "12-08", 4)

        val summary = summary(id)
        assertTrue(summary.openEnded)
        assertEquals(15, summary.latestPeriodAmount)
        assertEquals(listOf<Any?>(15, 4, false), summary.current!!.let { listOf(it.amount, it.progress, it.met) })
        val row = vows.day(date("12-10")).first().rows.single()
        assertEquals(listOf<Any?>(15, false, false), listOf(row.amount, row.recordsOnly, row.met))

        vows.tick(date("12-10"), id)
        assertEquals("what the week still needs", 11, countOn(id, "12-10"))
        assertTrue(vows.day(date("12-10")).first().rows.single().met)
        assertTrue(summary(id).current!!.met)
    }

    @Test fun `a vow with no end date asks only for what's left in its last stretch`() = runTest {
        vows.create(NIANJING, "", "30", date("11-23"), null, CheckIn.WEEK, periodAmountText = "12")
        val id = db.vowDao().vows().first().single().id
        count(id, "11-24", 12)
        count(id, "12-01", 12)
        val periods = vows.detail(id).first()!!.periods
        assertEquals(listOf<Int?>(12, 12, 6), periods.map { it.amount })
        assertEquals(listOf(12, 12, 0), periods.map { it.progress })
        assertEquals(listOf(PAST, PAST, CURRENT), periods.map { it.state })
    }

    @Test fun `an amount per period can't be more than what's left to record`() = runTest {
        assertEquals(
            setOf(VowProblem.PERIOD_AMOUNT_INVALID),
            vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, "10", "41"),
        )
        assertEquals(setOf(VowProblem.PERIOD_AMOUNT_INVALID), vows.problems(NIANJING, "", "50", "10", date("12-07"), null, "0"))
        assertEquals(emptyList<Any>(), db.vowDao().vows().first())
    }

    @Test fun `changing the amount per period waits for the next period once this one is met`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, periodAmountText = "15")
        val id = db.vowDao().vows().first().single().id
        count(id, "12-08", 15)

        assertEquals(emptySet<VowProblem>(), editVow(id, "", "50", "", null, "20"))
        assertEquals(listOf<Int?>(15, 20), termsOf(id).map { it.periodAmount })
        assertEquals(listOf(date("12-07"), date("12-14")), termsOf(id).map { it.effectiveFrom })
        assertEquals(15, summary(id).current!!.amount)
        assertEquals(20, summary(id).latestPeriodAmount)

        editVow(id, "", "50", "", null, "")
        assertEquals("cleared, in place of the waiting change", listOf<Int?>(15, null), termsOf(id).map { it.periodAmount })
        assertNull(summary(id).latestPeriodAmount)
    }

    @Test fun `an amount added to a vow with no end date applies to this period`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK)
        val id = db.vowDao().vows().first().single().id
        count(id, "12-08", 30)
        editVow(id, "", "50", "", null, "10")
        assertEquals(listOf<Any?>(10, true), summary(id).current!!.let { listOf(it.amount, it.met) })
    }

    @Test fun `a vow with no end date and an amount per period has an estimated completion`() = runTest {
        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, periodAmountText = "15")
        val id = db.vowDao().vows().first().single().id
        count(id, "12-08", 4)
        assertEquals("15 a week, then the 5 left", LocalDate.of(2027, 1, 3), summary(id).estimatedCompletion)

        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK)
        val plain = db.vowDao().vows().first().maxOf { it.id }
        assertNull(summary(plain).estimatedCompletion)
        assertNull(summary(create("12-07", weeks(4), "40")).estimatedCompletion)
    }

    @Test fun `the sheet's estimated completion uses what's typed, and a vow's real progress when editing`() = runTest {
        assertEquals(
            LocalDate.of(2027, 1, 3),
            vows.estimatedCompletion(null, CheckIn.WEEK, date("12-07"), "50", "", "15"),
        )
        assertNull(vows.estimatedCompletion(null, CheckIn.WEEK, date("12-07"), "50", "", ""))
        assertNull(vows.estimatedCompletion(null, CheckIn.WEEK, date("12-07"), "50", "", "51"))

        vows.create(NIANJING, "", "50", date("12-07"), null, CheckIn.WEEK, periodAmountText = "15")
        val id = db.vowDao().vows().first().single().id
        count(id, "12-08", 4)
        assertEquals(
            "this week isn't met yet, so 25 applies now",
            date("12-20"),
            vows.estimatedCompletion(id, CheckIn.WEEK, date("12-07"), "50", "", "25"),
        )
    }

    @Test fun `a vow with no end date and no check-in period just records until its total`() = runTest {
        assertEquals(emptySet<VowProblem>(), vows.create(NIANJING, "", "50", date("12-07"), null, null, "10", "15"))
        val id = db.vowDao().vows().first().single().id
        assertNull(row(id).checkIn)
        assertEquals("no period, so no amount per period", listOf<Int?>(null), termsOf(id).map { it.periodAmount })
        count(id, "12-08", 4)

        val summary = summary(id)
        assertEquals(listOf<Any?>(null, null, null, 14), listOf(summary.checkIn, summary.current, summary.estimatedCompletion, summary.done))
        val dayRow = vows.day(date("12-10")).first().rows.single()
        assertEquals(listOf<Any?>(null, null, true, false), listOf(dayRow.checkIn, dayRow.amount, dayRow.recordsOnly, dayRow.met))
        assertEquals(emptyList<Any>(), vows.detail(id).first()!!.periods)
        assertNull(vows.estimatedCompletion(null, null, date("12-07"), "50", "", "15"))

        vows.tick(date("12-10"), id)
        assertNull("nothing to tick to", countOn(id, "12-10"))
        assertEquals(emptyList<Any>(), vows.toPrompt.first())

        editVow(id, "", "60", "10", null, "15")
        assertEquals(listOf<Any?>(date("12-07") to 50, date("12-10") to 60), termsOf(id).map { it.effectiveFrom to it.total })
        assertEquals(listOf<Int?>(null, null), termsOf(id).map { it.periodAmount })

        count(id, "12-09", 46) // 10 + 4 + 46 = 60 by yesterday
        assertEquals(VowStatus.COMPLETED, vows.list.first().finished.single().status)
    }

    @Test fun `a vow with an end date needs a check-in period`() = runTest {
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { vows.create(NIANJING, "", "50", date("12-07"), weeks(4), null) }
        }
    }

    @Test fun `deleting a vow removes it and everything recorded for it, running or finished`() = runTest {
        val kept = create("12-07", weeks(4), "40")
        val running = create("12-07", weeks(4), "40")
        val closed = create("12-01", weeks(4), "40")
        listOf(kept, running, closed).forEach { count(it, "12-08", 3) }
        editVow(running, "", "50", "", weeks(4))
        vows.close(closed)

        vows.delete(running)
        vows.delete(closed)
        assertEquals(listOf(kept), db.vowDao().vows().first().map { it.id })
        assertEquals(listOf(kept), db.vowDao().terms().first().map { it.vowId }.distinct())
        assertEquals(listOf(kept to 3), db.vowDao().counts().first().map { it.vowId to it.count })
    }

    @Test fun `a vow can start with 已完成 carried over, counted in what's done`() = runTest {
        assertEquals(
            setOf(VowProblem.CARRIED_INVALID),
            vows.create(NIANJING, "", "40", date("12-07"), weeks(4), CheckIn.WEEK, carriedText = "40"),
        )
        val id = create("12-07", weeks(4), "40", carriedText = "8")
        assertEquals(8, termsOf(id).single().carriedOver)
        count(id, "12-08", 2)
        val summary = summary(id)
        assertEquals(10, summary.done)
        assertEquals(8, summary.latestCarriedOver)
        // 40 − 8 = 32 over four weeks.
        assertEquals(8, summary.current!!.amount)
        assertEquals(10, vows.day(date("12-08")).first().rows.single().done)
    }

    @Test fun `the estimate shares what's left after 已完成`() = runTest {
        assertEquals(
            vows.estimate(CheckIn.WEEK, date("12-07"), weeks(4), "32"),
            vows.estimate(CheckIn.WEEK, date("12-07"), weeks(4), "40", "8"),
        )
        assertNull(vows.estimate(CheckIn.WEEK, date("12-07"), weeks(4), "40", "40"))
    }

    @Test fun `changing 已完成 applies like a total change, waiting once this period is met`() = runTest {
        val unmet = create("12-07", weeks(4), "40")
        assertEquals(setOf(VowProblem.CARRIED_INVALID), editVow(unmet, "", "40", "41", weeks(4)))
        editVow(unmet, "", "40", "20", weeks(4))
        assertEquals(listOf(date("12-07") to 0, date("12-07") to 20), termsOf(unmet).map { it.effectiveFrom to it.carriedOver })
        assertEquals("(40 − 20) ÷ 4", 5, summary(unmet).current!!.amount)

        val met = create("12-07", weeks(4), "40")
        count(met, "12-08", 10)
        editVow(met, "", "40", "20", weeks(4))
        assertEquals(listOf(date("12-07") to 0, date("12-14") to 20), termsOf(met).map { it.effectiveFrom to it.carriedOver })
        assertEquals("this week keeps its amount", 10, summary(met).current!!.amount)
        assertEquals(10, summary(met).done)
        assertEquals("the edit sheet shows the change", 20, summary(met).latestCarriedOver)
    }

    @Test fun `extending keeps 已完成`() = runTest {
        val id = create("11-02", weeks(4), "40", carriedText = "8")
        assertEquals(emptySet<VowProblem>(), vows.extend(id, weeks(2)))
        assertEquals(8, termsOf(id).last().carriedOver)
    }

    @Test fun `counts are refused before the start and from the closed date`() = runTest {
        val later = create("12-05", days(31), "31", CheckIn.DAY)
        val closed = create("12-01", days(31), "31", CheckIn.DAY)
        db.vowDao().setClosedDate(closed, date("12-08"))

        assertFalse(vows.setCount(date("12-04"), later, "1"))
        assertFalse(vows.setCount(date("12-08"), closed, "1"))
        assertFalse(vows.setCounts(date("12-08"), mapOf(later to "1", closed to "1")))
        vows.tick(date("12-04"), later)
        vows.tick(date("12-09"), closed)

        assertNull(countOn(later, "12-04"))
        assertNull(countOn(closed, "12-09"))
        assertNull(countOn(later, "12-08"))
        assertTrue(vows.setCount(date("12-07"), closed, "1"))
    }

    @Test fun `every day of a completed vow stays editable, so moving its completion can be undone`() = runTest {
        val id = create("12-01", days(31), "4", CheckIn.DAY)
        count(id, "12-05", 2)
        count(id, "12-07", 2)

        // Raising an earlier day completes it on 12-02; later days can still be changed back.
        assertTrue(vows.setCount(date("12-02"), id, "4"))
        assertTrue(vows.setCount(date("12-07"), id, "0"))
        assertTrue(vows.setCounts(date("12-09"), mapOf(id to "1")))
        vows.untick(date("12-05"), id)
        vows.tick(date("12-06"), id)

        assertEquals(listOf(4, 0, 0, 1), listOf("12-02", "12-05", "12-07", "12-09").map { countOn(id, it) })
        assertEquals("ticked, with nothing left to ask", 0, countOn(id, "12-06"))
        assertTrue(vows.setCount(date("12-02"), id, "0"))
        assertEquals(VowStatus.ACTIVE, summary(id).status)
    }

    @Test fun `ticking a daily vow never lowers what's already there`() = runTest {
        val id = create("12-10", days(10), "30", CheckIn.DAY)
        count(id, "12-10", 5)

        vows.tick(date("12-10"), id)

        assertEquals(5, countOn(id, "12-10"))
    }

    @Test fun `ticking a daily vow sets the day's amount and unticking sets 0`() = runTest {
        val id = create("12-10", days(10), "30", CheckIn.DAY)
        count(id, "12-10", 1)

        vows.tick(date("12-10"), id)
        assertEquals(3, countOn(id, "12-10"))
        assertTrue(vows.day(date("12-10")).first().rows.single().met)

        vows.untick(date("12-10"), id)
        assertEquals(0, countOn(id, "12-10"))
    }

    @Test fun `ticking a monthly vow adds what the month still needs`() = runTest {
        val id = create("12-01", months(2), "60", CheckIn.MONTH)
        count(id, "12-03", 10)

        vows.tick(date("12-10"), id)
        assertEquals(20, countOn(id, "12-10"))
        assertTrue(vows.day(date("12-10")).first().rows.single().met)

        vows.tick(date("12-10"), id)
        assertEquals(20, countOn(id, "12-10"))
    }

    @Test fun `a yearly vow is stored as such, and ticking adds what the year still needs`() = runTest {
        val id = create("12-01", Deadline.EndDate(LocalDate.parse("2028-11-30")), "60", CheckIn.YEAR)
        assertEquals(CheckIn.YEAR, row(id).checkIn)
        val periods = vows.detail(id).first()!!.periods
        assertEquals(listOf(date("12-01"), LocalDate.parse("2027-12-01")), periods.map { it.start })
        assertEquals(listOf(30, 30), periods.map { it.amount })
        count(id, "12-03", 10)

        vows.tick(date("12-10"), id)
        assertEquals(20, countOn(id, "12-10"))
        assertTrue(vows.day(date("12-10")).first().rows.single().met)
    }

    @Test fun `marking an expired vow as asked takes it off the prompt until its end date moves`() = runTest {
        val id = create("11-01", months(1), "100", CheckIn.MONTH)
        assertEquals(listOf(id), vows.toPrompt.first().map { it.id })

        vows.markPrompted(id)

        assertEquals(date("11-30"), row(id).expiryPromptedFor)
        assertTrue(vows.toPrompt.first().isEmpty())
    }
}
