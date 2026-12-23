package dev.practicejournal.vows

import androidx.lifecycle.viewModelScope
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.testing.TestRepositories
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The 已到期 prompt: one vow at a time, the next after a dismiss, and marked only once shown. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VowExpiredViewModelTest {

    private val today = LocalDate.of(2026, 12, 23)
    private val dispatcher = StandardTestDispatcher()
    private val repositories = TestRepositories(today, dispatcher)
    private val vows = repositories.vows
    private lateinit var viewModel: VowExpiredViewModel

    @Before fun setUp() = runTest(dispatcher) {
        Dispatchers.setMain(dispatcher)
        listOf("甲", "乙").forEach { name ->
            vows.create(PracticeType.BAIHUA, name, "100", today.minusDays(20), Deadline.EndDate(today.minusDays(1)), CheckIn.DAY)
        }
        viewModel = VowExpiredViewModel(vows, flowOf(today))
    }

    @After fun tearDown() {
        viewModel.viewModelScope.cancel()
        repositories.close()
        Dispatchers.resetMain()
    }

    private fun test(body: suspend () -> Unit) = runTest(dispatcher) { body() }

    private suspend fun prompted() = viewModel.state.first { it.vow != null }.vow!!

    @Test fun `asks about one vow at a time`() = test {
        assertEquals("甲", prompted().name)
    }

    @Test fun `a vow is marked only once it's shown`() = test {
        val vow = prompted()
        assertEquals(2, vows.toPrompt.first().size)
        viewModel.onShown(vow)
        vows.toPrompt.first { it.size == 1 }
        assertEquals("甲", prompted().name)
    }

    @Test fun `the next vow follows a dismiss`() = test {
        viewModel.onShown(prompted())
        vows.toPrompt.first { it.size == 1 }
        viewModel.onDismiss()
        assertEquals("乙", viewModel.state.first { it.vow?.name == "乙" }.vow!!.name)
    }
}
