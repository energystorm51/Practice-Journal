package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything 许愿 draws. */
data class VowsUiState(
    val loading: Boolean = true,
    val active: List<VowSummary> = emptyList(),
    /** [active] grouped by type, as the page draws them. */
    val groups: List<VowGroup> = emptyList(),
    val finished: List<VowSummary> = emptyList(),
    /** The vow 结束 was tapped on, waiting for the user to confirm. */
    val confirmClose: Long? = null,
    /** The vow sheet, while it's open. */
    val sheet: VowForm? = null,
) {
    val isEmpty: Boolean get() = active.isEmpty() && finished.isEmpty()
}

class VowsViewModel(private val vows: VowsRepository, today: Flow<LocalDate>) : ViewModel() {

    private val confirmClose = MutableStateFlow<Long?>(null)

    /** + 许愿, and 延期 on an expired card. */
    val sheet = VowSheetState(vows, today, viewModelScope)

    val state: StateFlow<VowsUiState> = combine(vows.list, confirmClose, sheet.form) { list, confirm, form ->
        VowsUiState(loading = false, active = list.active, groups = vowGroups(list.active), finished = list.finished, confirmClose = confirm, sheet = form)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VowsUiState())

    /** The active vows after a drag. */
    fun onReorder(type: PracticeType, orderedIds: List<Long>) {
        viewModelScope.launch { vows.reorder(type, orderedIds) }
    }

    fun onClose(id: Long) {
        confirmClose.value = id
    }

    fun onCloseCancel() {
        confirmClose.value = null
    }

    fun onCloseConfirm() {
        val id = confirmClose.value ?: return
        confirmClose.value = null
        viewModelScope.launch { vows.close(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                VowsViewModel(container.vows, container.days.today)
            }
        }
    }
}
