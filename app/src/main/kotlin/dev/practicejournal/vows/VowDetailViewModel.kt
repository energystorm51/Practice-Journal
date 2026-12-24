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
    /** 删除许愿 was tapped, waiting for the user to confirm. */
    val confirmDelete: Boolean = false,
    /** Set once the vow is closed or deleted here, so the page goes back to the list. */
    val closed: Boolean = false,
    /** The edit sheet, while it's open. */
    val sheet: VowForm? = null,
    /** The page of the 每期 card on show. */
    val periods: PeriodPages = PeriodPages(page = 0, count = 1, shown = emptyList()),
) {
    /** A completed or closed vow's page is read-only. */
    val finished: Boolean
        get() = detail?.summary?.status.let { it == VowStatus.COMPLETED || it == VowStatus.CLOSED }
}

class VowDetailViewModel(private val id: Long, private val vows: VowsRepository, today: Flow<LocalDate>) : ViewModel() {

    private val confirmClose = MutableStateFlow(false)
    private val confirmDelete = MutableStateFlow(false)
    private val closed = MutableStateFlow(false)

    /** The 每期 page turned to, kept here so it survives rotation; null until one is turned to. */
    private val chosenPage = MutableStateFlow<Int?>(null)

    /** 修改. */
    val sheet = VowSheetState(vows, today, viewModelScope)

    val state: StateFlow<VowDetailUiState> =
        combine(combine(vows.detail(id), chosenPage, ::Pair), combine(confirmClose, confirmDelete, ::Pair), closed, sheet.form) {
                (detail, page), (confirm, confirmDeleting), closed, form ->
            VowDetailUiState(
                loading = false,
                detail = detail,
                confirmClose = confirm,
                confirmDelete = confirmDeleting,
                closed = closed,
                sheet = form,
                periods = PeriodPages.of(detail?.periods.orEmpty(), page),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VowDetailUiState())

    /** ‹ on the 每期 card. */
    fun onPreviousPage() {
        val periods = state.value.periods
        if (periods.hasPrevious) chosenPage.value = periods.page - 1
    }

    /** › on the 每期 card. */
    fun onNextPage() {
        val periods = state.value.periods
        if (periods.hasNext) chosenPage.value = periods.page + 1
    }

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

    /** 删除许愿: asks first. */
    fun onDelete() {
        confirmDelete.value = true
    }

    fun onDeleteCancel() {
        confirmDelete.value = false
    }

    fun onDeleteConfirm() {
        if (!confirmDelete.value) return
        confirmDelete.value = false
        viewModelScope.launch {
            vows.delete(id)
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
