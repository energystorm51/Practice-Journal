package dev.practicejournal.vows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the vow sheet draws; [form] is null while it's closed. */
data class VowSheetUiState(val form: VowForm? = null)

/** How long typing has to pause before the estimate is worked out again. */
private const val ESTIMATE_DELAY_MS = 200L

class VowSheetViewModel(private val vows: VowsRepository, private val today: Flow<LocalDate>) : ViewModel() {

    private val form = MutableStateFlow<VowForm?>(null)

    val state: StateFlow<VowSheetUiState> =
        form.map { VowSheetUiState(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, VowSheetUiState())

    init {
        viewModelScope.launch { keepEstimating() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun keepEstimating() {
        form.map { it?.estimateInput }.distinctUntilChanged().debounce(ESTIMATE_DELAY_MS).collectLatest { input ->
            if (input == null) return@collectLatest
            val estimate = vows.estimate(input.checkIn, input.from, input.deadline, input.totalText)
            form.update { if (it?.estimateInput == input) it.copy(estimate = estimate, estimatedFor = input) else it }
        }
    }

    fun openCreate() = open { today ->
        VowForm(
            mode = VowSheetMode.CREATE, vowId = null, today = today, type = PracticeType.NIANJING, name = "",
            totalText = "", start = today, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
            durationUnit = DurationUnit.MONTH, endDate = today.plusMonths(1), checkIn = CheckIn.DAY, countFrom = today,
        )
    }

    /** Changing a vow: its end date as it stands; a duration, if chosen instead, counts from its start. */
    fun openEdit(vow: VowSummary) = open { today ->
        VowForm(
            mode = VowSheetMode.EDIT, vowId = vow.id, today = today, type = vow.type, name = vow.name.orEmpty(),
            totalText = vow.latestTotal.toString(), start = vow.startDate, deadlineChoice = DeadlineChoice.END_DATE,
            durationText = "", durationUnit = DurationUnit.MONTH, endDate = vow.latestEndDate, checkIn = vow.checkIn,
            countFrom = vow.startDate,
        )
    }

    /** Moving the end date out: a duration counts from the day after the current end date. */
    fun openExtend(vow: VowSummary) = open { today ->
        val from = vow.endDate.plusDays(1)
        VowForm(
            mode = VowSheetMode.EXTEND, vowId = vow.id, today = today, type = vow.type, name = vow.name.orEmpty(),
            totalText = vow.latestTotal.toString(), start = vow.startDate, deadlineChoice = DeadlineChoice.DURATION,
            durationText = "", durationUnit = DurationUnit.MONTH, endDate = from.plusMonths(1).minusDays(1),
            checkIn = vow.checkIn, countFrom = from,
        )
    }

    private fun open(build: (LocalDate) -> VowForm) {
        viewModelScope.launch { form.value = build(today.first()).checked() }
    }

    fun onTypeChange(type: PracticeType) = change { it.copy(type = type) }
    fun onNameChange(name: String) = change { it.copy(name = name) }
    fun onTotalChange(text: String) = change { it.copy(totalText = text) }
    fun onStartChange(date: LocalDate) = change { it.copy(start = date, countFrom = date) }
    fun onDeadlineChoice(choice: DeadlineChoice) = change { it.copy(deadlineChoice = choice) }
    fun onDurationChange(text: String) = change { it.copy(durationText = text) }
    fun onDurationUnitChange(unit: DurationUnit) = change { it.copy(durationUnit = unit) }
    fun onEndDateChange(date: LocalDate) = change { it.copy(endDate = date) }
    fun onCheckInChange(checkIn: CheckIn) = change { it.copy(checkIn = checkIn) }

    fun onNext() = form.update { if (it?.canGoNext == true) it.copy(step = VowSheetStep.CONFIRM) else it }

    fun onBack() = form.update { it?.copy(step = VowSheetStep.FORM) }

    /** 许愿 on the confirm page, or 保存 when changing or extending. */
    fun onSave() {
        val current = form.value ?: return
        if (!current.canSave) return
        form.value = current.copy(saving = true)
        viewModelScope.launch {
            val problems = when (current.mode) {
                VowSheetMode.CREATE -> vows.create(
                    current.type, current.name, current.totalText, current.start, current.deadline, current.checkIn,
                )
                VowSheetMode.EDIT -> vows.edit(current.vowId!!, current.name, current.totalText, current.deadline)
                VowSheetMode.EXTEND -> vows.extend(current.vowId!!, current.deadline)
            }
            form.value = if (problems.isEmpty()) {
                null
            } else {
                current.copy(problems = problems, step = VowSheetStep.FORM, saving = false)
            }
        }
    }

    fun onDismiss() {
        form.value = null
    }

    private fun change(edit: (VowForm) -> VowForm) = form.update { it?.let(edit)?.checked() }

    private fun VowForm.checked(): VowForm {
        // An extension keeps the name and total; only its new end date is checked.
        val checkedName = if (mode == VowSheetMode.EXTEND) "" else name
        return copy(problems = vows.problems(checkedName, totalText, countFrom, deadline))
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                VowSheetViewModel(container.vows, container.days.today)
            }
        }
    }
}
