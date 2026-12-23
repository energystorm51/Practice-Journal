package dev.practicejournal.day

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewModelScope
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.navigation.LeaveGuard
import dev.practicejournal.testing.TestRepositories
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The tab a quick edit's banner goes on to (spec §3.2) is forgotten once the banner is put away. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class QuickEditLeaveTest {

    @get:Rule val compose = createComposeRule()

    private val guard = LeaveGuard()
    private var left = 0

    // The ViewModel and the database work on a test dispatcher that the waits below move on, so nothing races the test.
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 22)
    private val repositories = TestRepositories(today, dispatcher)
    private lateinit var viewModel: DayViewModel

    @Before fun show() {
        Dispatchers.setMain(dispatcher)
        runTest(dispatcher) { repositories.goals.add(PracticeType.NIANJING, "大悲咒", "21") }
        viewModel = DayViewModel(today, repositories.days, repositories.vows)
        compose.setContent {
            AppTheme { DayScreen(onOpenDay = {}, onBackToMonth = {}, leaveGuard = guard, viewModel = viewModel) }
        }
    }

    @After fun tearDown() {
        viewModel.viewModelScope.cancel()
        repositories.close()
        Dispatchers.resetMain()
    }

    private fun openAndType(text: String) {
        // Any earlier box has finished saving and closed.
        settleUntil {
            compose.onAllNodesWithTag(COUNT_TEXT_TAG).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag(COUNT_BOX_TAG).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag(COUNT_TEXT_TAG).performScrollTo().performTouchInput { doubleClick() }
        waitForTag(COUNT_BOX_TAG)
        compose.onNodeWithTag(COUNT_BOX_TAG).performTextReplacement(text)
    }

    private fun tapTab() {
        settle()
        compose.runOnIdle { guard.leave { left++ } }
        waitForBanner()
    }

    /** Opens another edit, taps off the box and answers the banner with [answer]. */
    private fun editAgainAndAnswer(answer: String) {
        openAndType("9")
        compose.onNodeWithText("/ 21 遍").performTouchInput { down(center); up() }
        waitForBanner()
        press(answer)
        settle()
        waitForTag(COUNT_TEXT_TAG)
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    }

    /** Runs the ViewModel's waiting work, then lets the UI catch up. */
    private fun settle() {
        dispatcher.scheduler.advanceUntilIdle()
        compose.waitForIdle()
    }

    /** Runs the ViewModel's waiting work until [done], letting the UI catch up in between. */
    private fun settleUntil(done: () -> Boolean) = compose.waitUntil(5_000) {
        dispatcher.scheduler.advanceUntilIdle()
        done()
    }

    private fun waitForTag(tag: String) =
        settleUntil { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForBanner() =
        settleUntil { compose.onAllNodesWithText("有未保存的修改").fetchSemanticsNodes().isNotEmpty() }

    @Test fun `answering the banner after a tab tap goes on to the tab`() {
        openAndType("5")
        tapTab()
        press("保存")
        waitForTag(COUNT_TEXT_TAG)
        compose.runOnIdle { assertEquals(1, left) }
    }

    @Test fun `typing again and saving forgets the tab`() {
        openAndType("5")
        tapTab()
        compose.onNodeWithTag(COUNT_BOX_TAG).performTextReplacement("6")
        compose.onNodeWithTag(COUNT_BOX_TAG).performImeAction()

        editAgainAndAnswer("保存")
        compose.runOnIdle { assertEquals(0, left) }
    }

    @Test fun `the tick beside undo forgets the tab`() {
        openAndType("5")
        tapTab()
        compose.onNodeWithContentDescription("保存").performSemanticsAction(SemanticsActions.OnClick)

        editAgainAndAnswer("放弃")
        compose.runOnIdle { assertEquals(0, left) }
    }

    @Test fun `undo forgets the tab`() {
        openAndType("5")
        tapTab()
        compose.onNodeWithTag(UNDO_TAG).performSemanticsAction(SemanticsActions.OnClick)

        editAgainAndAnswer("放弃")
        compose.runOnIdle { assertEquals(0, left) }
    }
}
