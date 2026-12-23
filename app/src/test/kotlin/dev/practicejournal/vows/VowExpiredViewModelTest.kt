package dev.practicejournal.vows

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.practicejournal.core.database.PracticeDatabase
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
    private val database = PracticeDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val days = DaysRepository(database, flowOf(today))
    private val vows = VowsRepository(database, flowOf(today), days)
    private lateinit var viewModel: VowExpiredViewModel

    @Before fun setUp() = runBlocking {
        // The test thread is Robolectric's main thread, so the ViewModel works elsewhere.
        Dispatchers.setMain(Dispatchers.Default)
        listOf("甲", "乙").forEach { name ->
            vows.create(PracticeType.BAIHUA, name, "100", today.minusDays(20), Deadline.EndDate(today.minusDays(1)), CheckIn.DAY)
        }
        viewModel = VowExpiredViewModel(vows, flowOf(today))
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun test(body: suspend () -> Unit) = runBlocking { withTimeout(10_000) { body() } }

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
