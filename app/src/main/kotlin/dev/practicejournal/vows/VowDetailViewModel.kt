package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.navigation.VOW_ID_ARG
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything a vow's page draws. */
data class VowDetailUiState(
    val loading: Boolean = true,
    val detail: VowDetail? = null,
    val confirmClose: Boolean = false,
    /** Set once the vow is closed here, so the page goes back to the list. */
    val closed: Boolean = false,
    /** The edit sheet, while it's open. */
    val sheet: VowForm? = null,
) {
    /** A completed or closed vow's page is read-only. */
    val finished: Boolean
        get() = detail?.summary?.status.let { it == VowStatus.COMPLETED || it == VowStatus.CLOSED }
}

class VowDetailViewModel(private val id: Long, private val vows: VowsRepository, today: Flow<LocalDate>) : ViewModel() {

    private val confirmClose = MutableStateFlow(false)
    private val closed = MutableStateFlow(false)

    /** 修改. */
    val sheet = VowSheetState(vows, today, viewModelScope)

    val state: StateFlow<VowDetailUiState> =
        combine(vows.detail(id), confirmClose, closed, sheet.form) { detail, confirm, closed, form ->
            VowDetailUiState(loading = false, detail = detail, confirmClose = confirm, closed = closed, sheet = form)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VowDetailUiState())

    fun onClose() {
        confirmClose.value = true
    }

    fun onCloseCancel() {
        confirmClose.value = false
    }

    fun onCloseConfirm() {
        if (!confirmClose.value) return
        confirmClose.value = false
        viewModelScope.launch {
            vows.close(id)
            closed.value = true
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val id = checkNotNull(createSavedStateHandle().get<String>(VOW_ID_ARG)).toLong()
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                VowDetailViewModel(id, container.vows, container.days.today)
            }
        }
    }
}
