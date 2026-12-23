package dev.practicejournal.day

import androidx.lifecycle.viewModelScope
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.testing.TestRepositories
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Today, with one goal of 21 and one daily vow asking 1 a day. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DayViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 23)
    private val repositories = TestRepositories(today, dispatcher)
    private lateinit var viewModel: DayViewModel
    private val goal = RowKey.Goal(1)
    private val vow = RowKey.Vow(1)

    @Before fun setUp() = runTest(dispatcher) {
        Dispatchers.setMain(dispatcher)
        repositories.goals.add(PracticeType.NIANJING, "大悲咒", "21")
        repositories.vows.create(
            PracticeType.BAIHUA, "", "31", today.minusDays(1), Deadline.Duration(31, DurationUnit.DAY), CheckIn.DAY,
        )
        viewModel = DayViewModel(today, repositories.days, repositories.vows)
    }

    @After fun tearDown() {
        viewModel.viewModelScope.cancel()
        repositories.close()
        Dispatchers.resetMain()
    }

    /** Runs [body] with the state collected, as the screen would. */
    private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.state.first { !it.loading && it.vows.isNotEmpty() }
        body()
    }

    private val state get() = viewModel.state.value

    private suspend fun savedGoal() = repositories.days.day(today).first().groups.single().goals.single().count
    private suspend fun savedVow() = repositories.vows.day(today).first().rows.single().count

    @Test fun `saving writes the goal and the vow together`() = test {
        viewModel.onEdit()
        viewModel.onDraftTyped(goal, "21")
        viewModel.onDraftTyped(vow, "3")
        viewModel.onSave()
        advanceUntilIdle()
        assertFalse(state.editing)
        assertEquals(21, savedGoal())
        assertEquals(3, savedVow())
    }

    @Test fun `a refused save keeps the boxes open and saves neither`() = test {
        viewModel.onEdit()
        viewModel.onDraftTyped(goal, "21")
        viewModel.onDraftTyped(vow, "1000000") // more than a vow's count can be
        viewModel.onSave()
        advanceUntilIdle()
        assertTrue(state.editing)
        assertEquals(0, savedGoal())
        assertEquals(0, savedVow())
    }

    @Test fun `a vow's quick edit shows the typed count, then saves it`() = test {
        viewModel.onQuickEdit(vow)
        viewModel.onQuickTyped("5")
        advanceUntilIdle()
        assertEquals(5, state.vows.single().count)
        assertEquals(0, savedVow())

        viewModel.onQuickSave()
        advanceUntilIdle()
        assertNull(state.quick)
        assertEquals(5, savedVow())
    }

    @Test fun `typed boxes preview the rays before they're saved`() = test {
        viewModel.onEdit()
        viewModel.onDraftTyped(goal, "21")
        advanceUntilIdle()
        assertFalse("the vow isn't met yet", state.enhanced)
        viewModel.onDraftTyped(vow, "1")
        advanceUntilIdle()
        assertTrue(state.enhanced)
        viewModel.onDraftTyped(goal, "20")
        advanceUntilIdle()
        assertFalse("not a lotus", state.enhanced)
    }

    @Test fun `the sparkle and rays play once, and not again once shown`() = test {
        viewModel.onTick(vow)
        advanceUntilIdle()
        viewModel.onTick(goal)
        advanceUntilIdle()
        assertEquals(1, state.celebration)
        assertEquals(1, state.rays)
        assertTrue(state.enhanced)

        viewModel.onCelebrationShown(1)
        viewModel.onRaysShown(1)
        advanceUntilIdle()
        assertEquals(0, state.celebration)
        assertEquals(0, state.rays)

        // Typing that takes the rays away and back again doesn't grow them in a second time.
        viewModel.onEdit()
        viewModel.onDraftTyped(vow, "0")
        advanceUntilIdle()
        assertFalse(state.enhanced)
        viewModel.onDraftTyped(vow, "1")
        advanceUntilIdle()
        assertTrue(state.enhanced)
        assertEquals(0, state.rays)
    }
}
