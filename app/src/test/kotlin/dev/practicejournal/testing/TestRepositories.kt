package dev.practicejournal.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.practicejournal.core.database.PracticeDatabase
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.goals.GoalsRepository
import dev.practicejournal.core.vows.VowsRepository
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOf

/**
 * The repositories on a fresh in-memory database, fixed on [today]. Queries run on the asking
 * thread and the vows' working out on [dispatcher], so a test dispatcher decides when everything
 * happens. Close it after the test.
 */
internal class TestRepositories(val today: LocalDate, dispatcher: CoroutineDispatcher) : AutoCloseable {
    val database = PracticeDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    val goals = GoalsRepository(database, flowOf(today))
    val days = DaysRepository(database, flowOf(today))
    val vows = VowsRepository(database, flowOf(today), days, dispatcher)

    override fun close() = database.close()
}
