package dev.practicejournal.vows

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.viewModelScope
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.testing.TestRepositories
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A vow's 每期 card shows eight periods a page, opening on the page that holds today. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VowDetailPagesTest {

    @get:Rule val compose = createComposeRule()

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 24)
    private val repositories = TestRepositories(today, dispatcher)
    private var viewModel: VowDetailViewModel? = null

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() {
        viewModel?.viewModelScope?.cancel()
        repositories.close()
        Dispatchers.resetMain()
    }

    private fun show(start: LocalDate, end: LocalDate, checkIn: CheckIn) {
        runTest(dispatcher) {
            repositories.vows.create(PracticeType.BAIHUA, "", "100", start, Deadline.EndDate(end), checkIn)
        }
        val id = 1L // the first vow in a fresh database
        val model = VowDetailViewModel(id, repositories.vows, flowOf(today)).also { viewModel = it }
        compose.setContent { AppTheme { VowDetailScreen(onBack = {}, viewModel = model) } }
        compose.waitUntil(5_000) {
            dispatcher.scheduler.advanceUntilIdle()
            model.state.value.detail != null
        }
        settle()
    }

    /** The page's list composes only what's on screen, so scroll to [text] before looking for it. */
    private fun pageText(text: String) =
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))

    private fun settle() {
        dispatcher.scheduler.advanceUntilIdle()
        compose.waitForIdle()
    }

    private fun press(description: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription(description))
        compose.onNodeWithContentDescription(description).performSemanticsAction(SemanticsActions.OnClick)
        settle()
    }

    @Test fun `opens on today's page and moves between pages`() {
        // 20 days, today the 11th: the second of three pages.
        show(today.minusDays(10), today.plusDays(9), CheckIn.DAY)
        pageText("2 / 3")

        press("下一页")
        pageText("3 / 3")
        compose.onNodeWithContentDescription("下一页").assertIsNotEnabled()

        press("上一页")
        press("上一页")
        pageText("1 / 3")
        compose.onNodeWithContentDescription("上一页").assertIsNotEnabled()
        compose.onNodeWithContentDescription("下一页").assertIsEnabled()
    }

    @Test fun `one page has no footer`() {
        show(today.minusDays(3), today.plusDays(24), CheckIn.WEEK)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("每期"))
        compose.onNodeWithText("1 / 1").assertDoesNotExist()
        compose.onNodeWithContentDescription("下一页").assertDoesNotExist()
        compose.onAllNodesWithText("每期").fetchSemanticsNodes().single()
    }

    private fun showActions(deadline: Deadline?, checkIn: CheckIn?) {
        runTest(dispatcher) {
            repositories.vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(3), deadline, checkIn)
        }
        val model = VowDetailViewModel(1L, repositories.vows, flowOf(today)).also { viewModel = it }
        compose.setContent { AppTheme { VowDetailScreen(onBack = {}, viewModel = model) } }
        compose.waitUntil(5_000) {
            dispatcher.scheduler.advanceUntilIdle()
            model.state.value.detail != null
        }
        settle()
        pageText("结束许愿")
        pageText("删除许愿")
    }

    @Test fun `a vow with no end date and no check-in can still be closed or deleted`() {
        showActions(deadline = null, checkIn = null)
        compose.onNodeWithText("每期").assertDoesNotExist()
    }

    @Test fun `a vow with no end date and a check-in can be closed or deleted`() =
        showActions(deadline = null, checkIn = CheckIn.WEEK)

    @Test fun `a dated vow can be closed or deleted`() =
        showActions(deadline = Deadline.EndDate(today.plusDays(30)), checkIn = CheckIn.WEEK)

    @Test fun `删除许愿 asks first, then removes the vow and goes back`() {
        var backs = 0
        runTest(dispatcher) {
            repositories.vows.create(PracticeType.BAIHUA, "", "100", today.minusDays(3), Deadline.EndDate(today.plusDays(30)), CheckIn.WEEK)
        }
        val model = VowDetailViewModel(1L, repositories.vows, flowOf(today)).also { viewModel = it }
        compose.setContent { AppTheme { VowDetailScreen(onBack = { backs++ }, viewModel = model) } }
        compose.waitUntil(5_000) {
            dispatcher.scheduler.advanceUntilIdle()
            model.state.value.detail != null
        }
        settle()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("删除许愿"))
        compose.onNodeWithText("删除许愿").performClick()
        settle()
        compose.onNodeWithText("删除后，这个许愿和它的所有记录都会被清除，无法恢复。").assertExists()
        compose.onNodeWithText("删除").performClick()
        compose.waitUntil(5_000) {
            dispatcher.scheduler.advanceUntilIdle()
            backs > 0
        }
        runTest(dispatcher) { org.junit.Assert.assertEquals(0, repositories.vows.list.first().active.size) }
    }
}
