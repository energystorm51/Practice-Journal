package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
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

    /** A new vow of 100 over 10 days, typed and ready for 下一步. */
    private suspend fun VowSheetState.readyToCreate(): VowForm {
        openCreate()
        opened()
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
        sheet.onDismiss()
        sheet.openCreate()
        vows.list.first { it.active.size == 1 }
        val reopened = sheet.form.first { it != null && it.totalText.isEmpty() }!!
        assertEquals(VowSheetStep.FORM, reopened.step)
        assertFalse(reopened.saving)
    }

    @Test fun `a refused save goes back to the form with the problems`() = withSheet { sheet ->
        val vow = savedVow()
        // The sheet thinks the vow started earlier than it did, so an end date the vow refuses looks fine here.
        sheet.openEdit(vow.copy(startDate = vow.startDate.minusDays(60)))
        sheet.opened()
        sheet.onEndDateChange(vow.startDate.minusDays(10))
        assertTrue(sheet.form.value!!.canSave)
        sheet.onSave()
        val back = sheet.form.first { it != null && !it.saving }!!
        assertEquals(VowSheetStep.FORM, back.step)
        assertTrue(VowProblem.END_BEFORE_START in back.problems)
    }

    @Test fun `closing the sheet before it has opened keeps it closed`() = withSheet { sheet ->
        sheet.openCreate()
        sheet.onDismiss()
        advanceUntilIdle()
        assertNull(sheet.form.value)

        sheet.openCreate()
        advanceUntilIdle()
        assertNotNull("a later opening still opens", sheet.form.value)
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
        assertEquals(vow.endDate.plusDays(1), form.countFrom)
        assertEquals(vow.latestTotal.toString(), form.totalText)
        assertNotNull(form.shownTotal)
    }
}
