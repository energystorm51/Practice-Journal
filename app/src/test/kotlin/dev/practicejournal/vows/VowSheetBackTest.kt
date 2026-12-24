package dev.practicejournal.vows

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.ComponentDialog
import dev.practicejournal.testing.TestRepositories
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

/** On the confirm page, Back goes back to the form with what was typed, not out of the sheet. */
@RunWith(RobolectricTestRunner::class)
class VowSheetBackTest {

    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)

    // The sheet and the database work on a test dispatcher that only [settle] moves on, so nothing races the test.
    private val dispatcher = StandardTestDispatcher()
    private val repositories = TestRepositories(today, dispatcher)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** Runs the sheet's waiting work, the estimate's pause included, then lets the UI catch up. */
    private fun settle() {
        dispatcher.scheduler.advanceUntilIdle()
        compose.waitForIdle()
    }

    @After fun tearDown() {
        scope.cancel()
        repositories.close()
    }

    @Test fun `back on the confirm page returns to the form`() {
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        settle()
        sheet.onTotalChange("100")
        sheet.onDurationChange("10")
        settle()
        assertTrue(sheet.form.value!!.canGoNext)
        sheet.onNext()
        settle()
        compose.onNodeWithText("确认许愿").assertExists()

        // The sheet is its own dialog window: Back goes to that window's dispatcher.
        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        settle()

        val form = sheet.form.value!!
        assertEquals(VowSheetStep.FORM, form.step)
        assertEquals("100", form.totalText)
        compose.onNodeWithText("确认许愿").assertDoesNotExist()
    }

    @Test fun `the estimated completion shows under the amount per period and on the confirm page`() {
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        settle()
        sheet.onTotalChange("50")
        sheet.onHasDeadlineChange(false)
        sheet.onPeriodAmountChange("15")
        settle()
        // 15 a day from 12-23: the fourth day takes the last 5.
        compose.onNodeWithText("预计 2026-12-26 完成").assertExists()
        sheet.onNext()
        settle()
        compose.onNodeWithText("每天 15 ", substring = true).assertExists()
        compose.onNodeWithText("预计 2026-12-26 完成").assertExists()
    }
}
