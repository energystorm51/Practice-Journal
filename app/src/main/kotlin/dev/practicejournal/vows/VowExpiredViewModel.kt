package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The 已到期 prompt: the vow it's asking about, if any, whether 结束 is waiting to be confirmed,
 * and the extend sheet that 延期 opens.
 */
data class VowExpiredUiState(
    val vow: VowSummary? = null,
    val confirmClose: Boolean = false,
    val sheet: VowForm? = null,
)

/**
 * Asks once about each vow that passes its end date, one at a time. A vow is marked as asked only
 * once the prompt has really been shown ([onShown]); from then on the repository no longer offers
 * it, so it's held here until dismissed, and the next one waiting follows.
 */
class VowExpiredViewModel(private val vows: VowsRepository, today: Flow<LocalDate>) : ViewModel() {

    private val shown = MutableStateFlow<VowSummary?>(null)
    private val confirmClose = MutableStateFlow(false)

    /** 延期. */
    val sheet = VowSheetState(vows, today, viewModelScope)

    // Read only while the app is on screen: the prompt collects this with the lifecycle.
    val state: StateFlow<VowExpiredUiState> =
        combine(vows.toPrompt, shown, confirmClose, sheet.form) { waiting, shown, confirm, form ->
            VowExpiredUiState(vow = shown ?: waiting.firstOrNull(), confirmClose = confirm, sheet = form)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VowExpiredUiState())

    /** The prompt is on screen for [vow]: hold it, and mark its current end date as asked about. */
    fun onShown(vow: VowSummary) {
        if (shown.value?.id == vow.id) return
        shown.value = vow
        viewModelScope.launch { vows.markPrompted(vow.id) }
    }

    fun onDismiss() {
        confirmClose.value = false
        shown.value = null
    }

    fun onExtend() {
        val vow = shown.value ?: return
        onDismiss()
        sheet.openExtend(vow)
    }

    fun onClose() {
        confirmClose.value = true
    }

    fun onCloseCancel() {
        confirmClose.value = false
    }

    fun onCloseConfirm() {
        val vow = shown.value ?: return
        onDismiss()
        viewModelScope.launch { vows.close(vow.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                VowExpiredViewModel(container.vows, container.days.today)
            }
        }
    }
}
