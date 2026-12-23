package dev.practicejournal.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.days.model.DayStatus
import dev.practicejournal.core.days.model.DayView
import dev.practicejournal.core.vows.VowsRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** Everything 日历 draws. */
data class CalendarUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.of(2000, 1),
    /** False on the current month: there's nothing to record after today. */
    val canGoNext: Boolean = false,
    val cells: List<DayCell> = emptyList(),
    val streak: Int = 0,
    val monthLotus: Int = 0,
)

data class DayCell(val date: LocalDate, val isToday: Boolean, val mark: CellMark, val canOpen: Boolean)

/** What a cell shows under its date (spec §4.1). */
sealed interface CellMark {
    /** A lotus day; [enhanced] when it kept every vow too, which adds gold rays. */
    data class Lotus(val enhanced: Boolean = false) : CellMark
    data class Today(val met: Int, val total: Int) : CellMark

    data object MissedDot : CellMark
    data object Nothing : CellMark
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(private val days: DaysRepository, private val vows: VowsRepository) : ViewModel() {

    /** null means "the month today is in", so the screen follows today across midnight. */
    private val chosenMonth = MutableStateFlow<YearMonth?>(null)

    val state: StateFlow<CalendarUiState> =
        combine(chosenMonth, days.today) { chosen, today -> chosen ?: YearMonth.from(today) }
            .distinctUntilChanged()
            .flatMapLatest { month ->
                combine(days.month(month), days.streak, days.today, vows.enhancedDays(month)) { view, streak, today, enhanced ->
                    CalendarUiState(
                        loading = false,
                        month = month,
                        canGoNext = month < YearMonth.from(today),
                        cells = view.days.map { it.toCell(today, enhanced) },
                        streak = streak,
                        monthLotus = view.lotusCount,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun onPreviousMonth() {
        chosenMonth.value = state.value.month.minusMonths(1)
    }

    fun onNextMonth() {
        if (state.value.canGoNext) chosenMonth.value = state.value.month.plusMonths(1)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                CalendarViewModel(container.days, container.vows)
            }
        }
    }
}

internal fun DayView.toCell(today: LocalDate, enhanced: Set<LocalDate>): DayCell {
    val mark = when (status) {
        DayStatus.LOTUS -> CellMark.Lotus(enhanced = date in enhanced)
        DayStatus.IN_PROGRESS -> CellMark.Today(met, total)
        DayStatus.MISSED -> CellMark.MissedDot
        DayStatus.NONE, DayStatus.FUTURE -> CellMark.Nothing
    }
    return DayCell(date, isToday = date == today, mark = mark, canOpen = date <= today)
}
