package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The 已到期 prompt: the vow it's asking about, if any, and whether 结束 is waiting to be confirmed. */
data class VowExpiredUiState(val vow: VowSummary? = null, val confirmClose: Boolean = false)

/**
 * Asks once about each vow that passes its end date. A vow counts as asked as soon as the prompt
 * shows it, so it's held here until dismissed rather than read back from [VowsRepository.toPrompt].
 */
class VowExpiredViewModel(private val vows: VowsRepository) : ViewModel() {

    private val shown = MutableStateFlow<VowSummary?>(null)
    private val confirmClose = MutableStateFlow(false)

    val state: StateFlow<VowExpiredUiState> = combine(shown, confirmClose) { vow, confirm ->
        VowExpiredUiState(vow, confirm)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, VowExpiredUiState())

    init {
        viewModelScope.launch {
            combine(vows.toPrompt, shown) { waiting, showing -> waiting.firstOrNull().takeIf { showing == null } }
                .collect { next ->
                    if (next == null) return@collect
                    shown.value = next
                    vows.markPrompted(next.id)
                }
        }
    }

    fun onDismiss() {
        confirmClose.value = false
        shown.value = null
    }

    fun onClose() {
        confirmClose.value = true
    }

    fun onCloseCancel() {
        confirmClose.value = false
    }

    fun onCloseConfirm() {
        val vow = shown.value ?: return
        viewModelScope.launch {
            vows.close(vow.id)
            onDismiss()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { VowExpiredViewModel((this[APPLICATION_KEY] as PracticeJournalApp).container.vows) }
        }
    }
}
