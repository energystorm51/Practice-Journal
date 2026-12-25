package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowProblem
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import dev.practicejournal.testing.TestRepositories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The vow sheet's form against a real database: estimates, saving, and what each mode starts with. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VowSheetStateTest {

    private val today = LocalDate.of(2026, 12, 23)
    private val dispatcher = StandardTestDispatcher()
    private val repositories = TestRepositories(today, dispatcher)
    private val vows = repositories.vows

    @After fun tearDown() = repositories.close()

    /** Runs [test] in virtual time, so the estimate's pause after typing takes no real time. */
    private fun withSheet(test: suspend TestScope.(VowSheetState) -> Unit) = runTest(dispatcher) {
        // Its own scope on the test dispatcher, not backgroundScope, so advanceUntilIdle runs its work too.
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        try {
            test(VowSheetState(vows, flowOf(today), scope))
        } finally {
            scope.cancel()
        }
    }

    private suspend fun VowSheetState.opened(): VowForm = form.first { it != null }!!

    /** A new vow of 100 over 10 days, its deadline switched on, typed and ready for 下一步. */
    private suspend fun VowSheetState.readyToCreate(): VowForm {
        openCreate()
        opened()
        onHasDeadlineChange(true)
        onTotalChange("100")
        onDurationChange("10")
        return form.first { it!!.canGoNext }!!
    }

    private suspend fun savedVow(): VowSummary {
        vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), Deadline.EndDate(today.plusDays(20)), CheckIn.DAY)
        return vows.list.first().active.single()
    }

    @Test fun `下一步 waits for the estimate of exactly what's typed`() = withSheet { sheet ->
        val ready = sheet.readyToCreate()
        assertEquals(ready.estimateInput, ready.estimatedFor)

        sheet.onTotalChange("200")
        assertFalse(sheet.form.value!!.canGoNext)
        val again = sheet.form.first { it!!.canGoNext }!!
        assertEquals("200", again.estimatedFor!!.totalText)
    }

    @Test fun `a second tap while saving makes no second vow`() = withSheet { sheet ->
        sheet.readyToCreate()
        sheet.onNext()
        sheet.onSave()
        sheet.onSave()
        sheet.form.first { it == null }
        assertEquals(1, vows.list.first().active.size)
    }

    @Test fun `a save ending after the sheet was reopened leaves the new one alone`() = withSheet { sheet ->
        sheet.readyToCreate()
        sheet.onNext()
        sheet.onSave()
        sheet.onLeave()
        sheet.openCreate()
        vows.list.first { it.active.size == 1 }
        val reopened = sheet.form.first { it != null && it.totalText.isEmpty() }!!
        assertEquals(VowSheetStep.FORM, reopened.step)
        assertFalse(reopened.saving)
    }

    @Test fun `a refused save goes back to the form with the problems`() = withSheet { sheet ->
        val vow = savedVow()
        // The sheet thinks the vow ends earlier than it does, so an extension the vow refuses looks fine here.
        val end = vow.endDate!!
        sheet.openExtend(vow.copy(endDate = end.minusDays(30)))
        sheet.opened()
        sheet.onDeadlineChoice(DeadlineChoice.END_DATE)
        sheet.onEndDateChange(end.minusDays(10))
        assertTrue(sheet.form.value!!.canSave)
        sheet.onSave()
        val back = sheet.form.first { it != null && !it.saving }!!
        assertEquals(VowSheetStep.FORM, back.step)
        assertTrue(VowProblem.END_BEFORE_START in back.problems)
    }

    @Test fun `closing the sheet before it has opened keeps it closed`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.onClose()
        advanceUntilIdle()
        assertNull(sheet.form.value)

        sheet.openCreate()
        advanceUntilIdle()
        assertNotNull("a later opening still opens", sheet.form.value)
    }

    @Test fun `swiping the sheet down or tapping beside it doesn't close it`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.opened()
        sheet.onTotalChange("100")
        sheet.onDismiss()
        advanceUntilIdle()
        assertEquals("100", sheet.form.value!!.totalText)
    }

    @Test fun `⊗ closes an untouched form straight away, in every mode`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.opened()
        sheet.onClose()
        assertNull(sheet.form.value)

        val vow = savedVow()
        sheet.openEdit(vow)
        sheet.opened()
        sheet.onClose()
        assertNull(sheet.form.value)

        sheet.openExtend(vow)
        sheet.opened()
        sheet.onClose()
        assertNull(sheet.form.value)
    }

    @Test fun `⊗ with edits asks first, 继续编辑 keeps the draft and 离开 drops it`() = withSheet { sheet ->
        sheet.openEdit(savedVow())
        sheet.opened()
        sheet.onTotalChange("120")
        sheet.onClose()
        assertTrue(sheet.form.value!!.confirmLeave)

        sheet.onKeepEditing()
        assertFalse(sheet.form.value!!.confirmLeave)
        assertEquals("120", sheet.form.value!!.totalText)

        sheet.onClose()
        sheet.onLeave()
        assertNull(sheet.form.value)
        advanceUntilIdle()
        assertEquals(100, vows.list.first().active.single().latestTotal)
    }

    @Test fun `⊗ does nothing while saving`() = withSheet { sheet ->
        sheet.readyToCreate()
        sheet.onNext()
        sheet.onSave()
        sheet.onClose()
        assertFalse(sheet.form.value!!.confirmLeave)
        assertTrue(sheet.form.value!!.saving)
        advanceUntilIdle()
        assertEquals(1, vows.list.first().active.size)
    }

    @Test fun `of two quick openings, the later one wins`() = withSheet { sheet ->
        val vow = savedVow()
        sheet.openEdit(vow)
        sheet.openCreate()
        advanceUntilIdle()
        assertEquals(VowSheetMode.CREATE, sheet.form.value!!.mode)
    }

    @Test fun `the estimate waits for typing to pause`() = withSheet { sheet ->
        sheet.openCreate()
        advanceUntilIdle()
        sheet.onHasDeadlineChange(true)
        sheet.onTotalChange("100")
        sheet.onDurationChange("10")
        advanceUntilIdle()
        assertEquals("100", sheet.form.value!!.estimatedFor!!.totalText)

        sheet.onTotalChange("200")
        advanceTimeBy(150)
        assertEquals("not yet", "100", sheet.form.value!!.estimatedFor!!.totalText)
        advanceTimeBy(100)
        assertEquals("200", sheet.form.value!!.estimatedFor!!.totalText)
    }

    @Test fun `已完成 must be below the total, and the estimate shares what's left`() = withSheet { sheet ->
        sheet.openCreate()
        advanceUntilIdle()
        sheet.onHasDeadlineChange(true)
        sheet.onTotalChange("100")
        sheet.onDurationChange("10")
        sheet.onCarriedChange("100")
        advanceUntilIdle()
        assertEquals(setOf(VowProblem.CARRIED_INVALID), sheet.form.value!!.problems)
        assertFalse(sheet.form.value!!.canGoNext)

        sheet.onCarriedChange("50")
        advanceUntilIdle()
        val form = sheet.form.value!!
        assertTrue(form.canGoNext)
        assertEquals(vows.estimate(form.checkIn!!, form.countFrom, form.deadline!!, "50"), form.estimate)
    }

    @Test fun `a new vow is made with its 已完成`() = withSheet { sheet ->
        sheet.openCreate()
        advanceUntilIdle()
        sheet.onTotalChange("100")
        sheet.onCarriedChange("30")
        sheet.onDurationChange("10")
        advanceUntilIdle()
        sheet.onNext()
        sheet.onSave()
        advanceUntilIdle()
        assertEquals(30, vows.list.first().active.single().done)
    }

    @Test fun `editing starts from the latest 已完成, and saves a change to it`() = withSheet { sheet ->
        vows.create(
            PracticeType.BAIHUA, "", "100", today.minusDays(5), Deadline.EndDate(today.plusDays(20)), CheckIn.DAY,
            carriedText = "12",
        )
        val vow = vows.list.first().active.single()
        sheet.openEdit(vow)
        advanceUntilIdle()
        assertEquals("12", sheet.form.value!!.carriedText)
        sheet.onCarriedChange("20")
        sheet.onSave()
        advanceUntilIdle()
        assertEquals(20, vows.list.first().active.single().latestCarriedOver)
    }

    @Test fun `editing saves a new type and start`() = withSheet { sheet ->
        sheet.openEdit(savedVow())
        advanceUntilIdle()
        sheet.onTypeChange(PracticeType.CHANHUI)
        sheet.onStartChange(today.minusDays(9))
        advanceUntilIdle()
        sheet.onSave()
        advanceUntilIdle()
        val edited = vows.list.first().active.single()
        assertEquals(listOf<Any?>(PracticeType.CHANHUI, today.minusDays(9)), listOf(edited.type, edited.startDate))
    }

    @Test fun `a vow with nothing carried over opens its edit with the box empty`() = withSheet { sheet ->
        sheet.openEdit(savedVow())
        advanceUntilIdle()
        assertEquals("", sheet.form.value!!.carriedText)
    }

    @Test fun `a 其他 vow needs a name before it can go on`() = withSheet { sheet ->
        sheet.openCreate()
        advanceUntilIdle()
        sheet.onTypeChange(PracticeType.OTHER)
        sheet.onTotalChange("100")
        sheet.onDurationChange("10")
        advanceUntilIdle()
        assertEquals(setOf(VowProblem.NAME_REQUIRED), sheet.form.value!!.problems)
        assertFalse("the empty box says 必填 instead of being marked wrong", VowProblem.NAME_REQUIRED in sheet.form.value!!.shownProblems)
        assertFalse(sheet.form.value!!.canGoNext)

        sheet.onNameChange("抄经")
        advanceUntilIdle()
        assertTrue(sheet.form.value!!.canGoNext)
    }

    @Test fun `a vow with no end date is made without waiting for an estimate`() = withSheet { sheet ->
        sheet.openCreate()
        advanceUntilIdle()
        sheet.onTotalChange("100")
        sheet.onHasDeadlineChange(false)
        advanceUntilIdle()
        val form = sheet.form.value!!
        assertTrue(form.canGoNext)
        assertNull(form.shownEstimate)
        sheet.onNext()
        sheet.onSave()
        advanceUntilIdle()
        val made = vows.list.first().active.single()
        assertTrue(made.openEnded)
    }

    @Test fun `editing can give a vow with no end date a deadline, which needs a check-in period`() = withSheet { sheet ->
        vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), null, null)
        sheet.openEdit(vows.list.first().active.single())
        advanceUntilIdle()
        assertFalse(sheet.form.value!!.hasDeadline)
        sheet.onHasDeadlineChange(true)
        assertEquals("a deadline starts at 每天, as when making one", CheckIn.DAY, sheet.form.value!!.checkIn)
        sheet.onCheckInChange(CheckIn.DAY)
        assertEquals("and keeps one", CheckIn.DAY, sheet.form.value!!.checkIn)
        sheet.onDeadlineChoice(DeadlineChoice.DURATION)
        sheet.onDurationChange("30")
        sheet.onDurationUnitChange(DurationUnit.DAY)
        sheet.onSave()
        advanceUntilIdle()
        val edited = vows.list.first().active.single()
        assertEquals(listOf<Any?>(false, CheckIn.DAY, today.plusDays(24)), listOf(edited.openEnded, edited.checkIn, edited.endDate))
    }

    @Test fun `editing can turn a deadline off and drop the check-in period`() = withSheet { sheet ->
        sheet.openEdit(savedVow())
        advanceUntilIdle()
        sheet.onHasDeadlineChange(false)
        sheet.onCheckInChange(CheckIn.DAY)
        assertNull(sheet.form.value!!.checkIn)
        sheet.onSave()
        advanceUntilIdle()
        val edited = vows.list.first().active.single()
        assertEquals(listOf<Any?>(true, null), listOf(edited.openEnded, edited.checkIn))
    }

    @Test fun `editing changes the check-in period`() = withSheet { sheet ->
        sheet.openEdit(savedVow())
        advanceUntilIdle()
        sheet.onCheckInChange(CheckIn.WEEK)
        sheet.onSave()
        advanceUntilIdle()
        assertEquals(CheckIn.WEEK, vows.list.first().active.single().checkIn)
    }

    @Test fun `a vow made with a duration opens its edit as one, and saving it untouched changes nothing`() = withSheet { sheet ->
        vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), Deadline.Duration(4, DurationUnit.WEEK), CheckIn.WEEK)
        vows.tick(today, 1)
        sheet.openEdit(vows.list.first().active.single())
        val form = sheet.opened()
        assertEquals(listOf<Any?>(DeadlineChoice.DURATION, "4", DurationUnit.WEEK), listOf(form.deadlineChoice, form.durationText, form.durationUnit))
        assertFalse(form.hasEdits)
        val before = vows.detail(1).first()!!.periods
        sheet.onSave()
        advanceUntilIdle()
        assertEquals(before, vows.detail(1).first()!!.periods)
    }

    @Test fun `a vow with no end date can be made with an amount per period`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.opened()
        sheet.onTotalChange("100")
        sheet.onCarriedChange("10")
        sheet.onHasDeadlineChange(false)
        sheet.onCheckInChange(CheckIn.DAY)
        sheet.onPeriodAmountChange("91")
        advanceUntilIdle()
        assertEquals(setOf(VowProblem.PERIOD_AMOUNT_INVALID), sheet.form.value!!.shownProblems)
        assertFalse(sheet.form.value!!.canGoNext)

        sheet.onPeriodAmountChange("20")
        advanceUntilIdle()
        assertTrue(sheet.form.value!!.canGoNext)
        sheet.onNext()
        sheet.onSave()
        advanceUntilIdle()
        assertEquals(20, vows.list.first().active.single().latestPeriodAmount)
    }

    @Test fun `editing a vow with no end date starts from its amount per period, and can change it`() = withSheet { sheet ->
        vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), null, CheckIn.WEEK, periodAmountText = "15")
        sheet.openEdit(vows.list.first().active.single())
        assertEquals("15", sheet.opened().periodAmountText)
        sheet.onPeriodAmountChange("")
        sheet.onSave()
        advanceUntilIdle()
        assertNull(vows.list.first().active.single().latestPeriodAmount)
    }

    @Test fun `with an amount per period the sheet estimates when the vow will be complete`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.opened()
        sheet.onTotalChange("50")
        sheet.onHasDeadlineChange(false)
        sheet.onCheckInChange(CheckIn.WEEK)
        advanceUntilIdle()
        assertNull("no amount, no estimate", sheet.form.value!!.shownCompletion)
        sheet.onPeriodAmountChange("15")
        advanceUntilIdle()
        assertEquals("15, 15, 15, then 5, weeks from Wednesday", LocalDate.of(2027, 1, 19), sheet.form.value!!.shownCompletion)
        sheet.onPeriodAmountChange("51")
        advanceUntilIdle()
        assertNull("hidden while it can't be saved", sheet.form.value!!.shownCompletion)
    }

    @Test fun `editing estimates from the vow's progress and the change typed`() = withSheet { sheet ->
        vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), null, CheckIn.WEEK, periodAmountText = "15")
        val id = vows.list.first().active.single().id
        sheet.openEdit(vows.list.first().active.single())
        sheet.opened()
        advanceUntilIdle()
        assertEquals("seven weeks from Friday 12-18", LocalDate.of(2027, 2, 4), sheet.form.value!!.shownCompletion)
        sheet.onPeriodAmountChange("50")
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 31), sheet.form.value!!.shownCompletion)
        assertEquals(id, sheet.form.value!!.vowId)
    }

    @Test fun `a new vow starts without a deadline, and editing keeps the vow's own`() = withSheet { sheet ->
        sheet.openCreate()
        assertFalse(sheet.opened().hasDeadline)
        sheet.onClose()
        sheet.openEdit(savedVow())
        assertTrue(sheet.form.first { it?.mode == VowSheetMode.EDIT }!!.hasDeadline)
    }

    @Test fun `with no deadline the check-in period is optional, and a deadline needs one`() = withSheet { sheet ->
        sheet.openCreate()
        assertNull("none chosen at first", sheet.opened().checkIn)
        sheet.onCheckInChange(CheckIn.WEEK)
        sheet.onPeriodAmountChange("15")
        assertEquals(CheckIn.WEEK, sheet.form.value!!.checkIn)
        sheet.onCheckInChange(CheckIn.WEEK)
        assertNull("tapping the chosen one clears it", sheet.form.value!!.checkIn)
        assertEquals("and the amount per period with it", "", sheet.form.value!!.periodAmountText)

        sheet.onHasDeadlineChange(true)
        assertEquals("a deadline starts at 每天", CheckIn.DAY, sheet.form.value!!.checkIn)
        sheet.onCheckInChange(CheckIn.DAY)
        assertEquals("and can't be cleared", CheckIn.DAY, sheet.form.value!!.checkIn)
    }

    @Test fun `a vow with no end date can be made with no check-in period`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.opened()
        sheet.onTotalChange("100")
        advanceUntilIdle()
        assertTrue(sheet.form.value!!.canGoNext)
        sheet.onNext()
        sheet.onSave()
        advanceUntilIdle()
        assertNull(vows.list.first().active.single().checkIn)
    }

    @Test fun `editing starts from the latest total and end date`() = withSheet { sheet ->
        val vow = savedVow()
        sheet.openEdit(vow)
        val form = sheet.opened()
        assertEquals(VowSheetMode.EDIT, form.mode)
        assertEquals(vow.latestTotal.toString(), form.totalText)
        assertEquals(DeadlineChoice.END_DATE, form.deadlineChoice)
        assertEquals(vow.latestEndDate, form.endDate)
        assertEquals(vow.startDate, form.countFrom)
    }

    @Test fun `extending counts from the day after the current end`() = withSheet { sheet ->
        val vow = savedVow()
        sheet.openExtend(vow)
        val form = sheet.opened()
        assertEquals(VowSheetMode.EXTEND, form.mode)
        assertEquals(vow.endDate!!.plusDays(1), form.countFrom)
        assertEquals(vow.latestTotal.toString(), form.totalText)
        assertNotNull(form.shownTotal)
    }
}
