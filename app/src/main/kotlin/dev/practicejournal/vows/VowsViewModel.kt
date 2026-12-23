package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything 许愿 draws. */
data class VowsUiState(
    val loading: Boolean = true,
    val active: List<VowSummary> = emptyList(),
    val finished: List<VowSummary> = emptyList(),
) {
    val isEmpty: Boolean get() = active.isEmpty() && finished.isEmpty()
}

class VowsViewModel(private val vows: VowsRepository) : ViewModel() {

    val state: StateFlow<VowsUiState> = vows.list
        .map { VowsUiState(loading = false, active = it.active, finished = it.finished) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VowsUiState())

    /** The active vows after a drag. */
    fun onReorder(orderedIds: List<Long>) {
        viewModelScope.launch { vows.reorder(orderedIds) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { VowsViewModel((this[APPLICATION_KEY] as PracticeJournalApp).container.vows) }
        }
    }
}
