package dev.practicejournal.vows

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.ComponentDialog
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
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
import org.junit.Assert.assertNull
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
        sheet.onCheckInChange(CheckIn.DAY)
        sheet.onPeriodAmountChange("15")
        settle()
        // 15 a day from 12-23: the fourth day takes the last 5.
        compose.onNodeWithText("预计 2026-12-26 完成").assertExists()
        sheet.onNext()
        settle()
        compose.onNodeWithText("每天 15 ", substring = true).assertExists()
        compose.onNodeWithText("预计 2026-12-26 完成").assertExists()
    }

    @Test fun `required fields are marked, and read out as 必填`() {
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        settle()
        listOf("类型", "总数", "开始").forEach {
            compose.onNodeWithContentDescription("$it（必填）", useUnmergedTree = true).assertExists()
        }
        listOf("检查周期", "名称", "已完成", "每期数量", "时长", "截止日期").forEach {
            compose.onNodeWithContentDescription("$it（必填）", useUnmergedTree = true).assertDoesNotExist()
        }
        // 每期数量 sits under 检查周期, once a check-in period is chosen.
        sheet.onCheckInChange(CheckIn.WEEK)
        settle()
        val checkInTop = compose.onNodeWithText("检查周期", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val amountTop = compose.onNodeWithText("每期数量", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertTrue(amountTop > checkInTop)

        sheet.onTypeChange(PracticeType.OTHER)
        sheet.onHasDeadlineChange(true)
        settle()
        compose.onNodeWithContentDescription("名称（必填）", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("时长（必填）", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("检查周期（必填）", useUnmergedTree = true).assertExists()
        sheet.onDeadlineChoice(DeadlineChoice.END_DATE)
        settle()
        compose.onNodeWithContentDescription("截止日期（必填）", useUnmergedTree = true).assertExists()
    }

    private fun pressBack() =
        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }

    private fun showSheet(): VowSheetState {
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        settle()
        return sheet
    }

    @Test fun `⊗ on an untouched form closes it`() {
        val sheet = showSheet()
        compose.onNodeWithContentDescription("关闭").performClick()
        settle()
        assertNull(sheet.form.value)
    }

    @Test fun `⊗ with edits asks first, and 继续编辑 keeps the draft`() {
        val sheet = showSheet()
        sheet.onTotalChange("100")
        settle()
        compose.onNodeWithContentDescription("关闭").performClick()
        settle()
        compose.onNodeWithText("离开后，所有修改都会丢失。").assertExists()
        compose.onNodeWithText("继续编辑").performClick()
        settle()
        compose.onNodeWithText("离开后，所有修改都会丢失。").assertDoesNotExist()
        assertEquals("100", sheet.form.value!!.totalText)

        compose.onNodeWithContentDescription("关闭").performClick()
        settle()
        compose.onNodeWithText("离开").performClick()
        settle()
        assertNull(sheet.form.value)
    }

    @Test fun `back on the form does what ⊗ does`() {
        val sheet = showSheet()
        // The sheet's own window; the leave dialog opens a later one.
        val sheetWindow = ShadowDialog.getLatestDialog() as ComponentDialog
        sheet.onTotalChange("100")
        settle()
        pressBack()
        settle()
        assertTrue(sheet.form.value!!.confirmLeave)

        sheet.onKeepEditing()
        sheet.onTotalChange("")
        settle()
        compose.runOnUiThread { sheetWindow.onBackPressedDispatcher.onBackPressed() }
        settle()
        assertNull(sheet.form.value)
    }
}
