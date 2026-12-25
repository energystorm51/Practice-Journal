package dev.practicejournal.vows

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.testing.TestRepositories
import dev.practicejournal.theme.AppTheme
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 修改 can change a vow's type and start; its check-in period and whether it has an end date stay as made. */
@RunWith(RobolectricTestRunner::class)
class VowSheetEditTest {

    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val dispatcher = StandardTestDispatcher()
    private val repositories = TestRepositories(today, dispatcher)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private fun settle() {
        dispatcher.scheduler.advanceUntilIdle()
        compose.waitForIdle()
    }

    @After fun tearDown() {
        scope.cancel()
        repositories.close()
    }

    @Test fun `type and start can change, check-in and 设定期限 can't`() {
        lateinit var vow: VowSummary
        runTest(dispatcher) {
            repositories.vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(5), Deadline.EndDate(today.plusDays(20)), CheckIn.DAY)
            vow = repositories.vows.list.first().active.single()
        }
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openEdit(vow)
        settle()

        compose.onNodeWithText("忏悔").assertIsEnabled()
        compose.onNodeWithContentDescription("开始（必填）").assertIsEnabled()
        compose.onNodeWithText("每周").assertIsNotEnabled()
        compose.onNodeWithText("设定期限").assertIsNotEnabled()
    }

    @Test fun `每年 is offered after 每月, and picks a yearly check-in`() {
        val sheet = VowSheetState(repositories.vows, flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        settle()
        val month = compose.onNodeWithText("每月").getUnclippedBoundsInRoot()
        val year = compose.onNodeWithText("每年").getUnclippedBoundsInRoot()
        assertTrue(year.left > month.left)
        // All four fit on one line, even on Robolectric's narrow 320 dp screen.
        assertEquals(month.top, year.top)
        assertTrue(year.right <= 320.dp)
        compose.onNodeWithText("每年").performScrollTo().performClick()
        settle()
        assertEquals(CheckIn.YEAR, sheet.form.value!!.checkIn)
    }
}
