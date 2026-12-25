package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How long typing has to pause before the estimate is worked out again. */
private const val ESTIMATE_DELAY_MS = 200L

/**
 * The vow sheet: making a vow, changing one or extending one. Not a ViewModel of its own: each
 * screen that opens the sheet owns one in its ViewModel, runs it in that ViewModel's [scope], and
 * draws [form] as part of its own UI state.
 */
class VowSheetState(
    private val vows: VowsRepository,
    private val today: Flow<LocalDate>,
    private val scope: CoroutineScope,
) {
    private val current = MutableStateFlow<VowForm?>(null)

    /** The sheet as typed so far; null while it's closed. */
    val form: StateFlow<VowForm?> = current.asStateFlow()

    /** Each opening gets its own number, so a save that ends after the sheet was closed or reopened is dropped. */
    private var openings = 0

    init {
        scope.launch { keepEstimating() }
        scope.launch { keepEstimatingCompletion() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun keepEstimating() {
        current.map { it?.estimateInput }.distinctUntilChanged().debounce(ESTIMATE_DELAY_MS).collectLatest { input ->
            if (input == null) return@collectLatest
            val estimate = vows.estimate(input.checkIn, input.from, input.deadline, input.totalText, input.carriedText)
            current.update { if (it?.estimateInput == input) it.copy(estimate = estimate, estimatedFor = input) else it }
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun keepEstimatingCompletion() {
        current.map { it?.completionInput }.distinctUntilChanged().debounce(ESTIMATE_DELAY_MS).collectLatest { input ->
            if (input == null) return@collectLatest
            val completion = with(input) {
                vows.estimatedCompletion(vowId, checkIn, start, totalText, carriedText, periodAmountText)
            }
            current.update { if (it?.completionInput == input) it.copy(completion = completion) else it }
        }
    }

    fun openCreate() = open { today, opening ->
        VowForm(
            mode = VowSheetMode.CREATE, vowId = null, today = today, type = PracticeType.NIANJING, name = "",
            totalText = "", start = today, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
            durationUnit = DurationUnit.MONTH, endDate = today.plusMonths(1), checkIn = null, countFrom = today,
            opening = opening, hasDeadline = false,
        )
    }

    /**
     * Changing a vow: its deadline as it stands, as a duration from its start if it was made with
     * one, else as its end date.
     */
    fun openEdit(vow: VowSummary) = open { today, opening ->
        val duration = vow.latestDuration
        VowForm(
            mode = VowSheetMode.EDIT, vowId = vow.id, today = today, type = vow.type, name = vow.name.orEmpty(),
            totalText = vow.latestTotal.toString(), start = vow.startDate,
            deadlineChoice = if (duration != null) DeadlineChoice.DURATION else DeadlineChoice.END_DATE,
            durationText = duration?.amount?.toString().orEmpty(), durationUnit = duration?.unit ?: DurationUnit.MONTH,
            endDate = vow.latestEndDate ?: today.plusMonths(1),
            checkIn = vow.checkIn, countFrom = vow.startDate, opening = opening,
            carriedText = vow.latestCarriedOver.takeIf { it > 0 }?.toString().orEmpty(),
            hasDeadline = !vow.openEnded,
            periodAmountText = vow.latestPeriodAmount?.toString().orEmpty(),
        )
    }

    /** Moving the end date out: a duration counts from the day after the current end date. Dated vows only. */
    fun openExtend(vow: VowSummary) {
        val end = vow.endDate ?: return
        openExtend(vow, end)
    }

    private fun openExtend(vow: VowSummary, end: LocalDate) = open { today, opening ->
        val from = end.plusDays(1)
        VowForm(
            mode = VowSheetMode.EXTEND, vowId = vow.id, today = today, type = vow.type, name = vow.name.orEmpty(),
            totalText = vow.latestTotal.toString(), start = vow.startDate, deadlineChoice = DeadlineChoice.DURATION,
            durationText = "", durationUnit = DurationUnit.MONTH, endDate = from.plusMonths(1).minusDays(1),
            checkIn = vow.checkIn, countFrom = from, opening = opening, shownTotal = vow.total,
        )
    }

    private fun open(build: (LocalDate, Int) -> VowForm) {
        val opening = ++openings
        // Reading today can suspend: a dismiss or another opening in the meantime wins.
        scope.launch {
            val day = today.first()
            if (opening == openings && !dismissedSince(opening)) current.value = build(day, opening).opened().checked()
        }
    }

    /** The opening number at the last dismiss, so an opening still reading today knows it was closed. */
    private var dismissedAt = 0

    private fun dismissedSince(opening: Int): Boolean = dismissedAt >= opening

    fun onTypeChange(type: PracticeType) = change { it.copy(type = type) }
    fun onNameChange(name: String) = change { it.copy(name = name) }
    fun onTotalChange(text: String) = change { it.copy(totalText = text) }

    /** 设定期限, when making or changing a vow; changing it redoes a vow's whole schedule. */
    fun onHasDeadlineChange(on: Boolean) = change {
        when {
            it.mode == VowSheetMode.EXTEND -> it
            // A deadline needs a check-in period, so it starts at 每天 if none is chosen.
            on -> it.copy(hasDeadline = true, checkIn = it.checkIn ?: CheckIn.DAY)
            else -> it.copy(hasDeadline = false)
        }
    }
    fun onCarriedChange(text: String) = change { it.copy(carriedText = text) }
    fun onPeriodAmountChange(text: String) = change { it.copy(periodAmountText = text) }
    fun onStartChange(date: LocalDate) = change { it.copy(start = date, countFrom = date) }
    fun onDeadlineChoice(choice: DeadlineChoice) = change { it.copy(deadlineChoice = choice) }
    fun onDurationChange(text: String) = change { it.copy(durationText = text) }
    fun onDurationUnitChange(unit: DurationUnit) = change { it.copy(durationUnit = unit) }
    fun onEndDateChange(date: LocalDate) = change { it.copy(endDate = date) }
    /**
     * With no deadline the check-in period is optional: tapping the chosen one clears it, and the
     * amount per period, which needs a period, goes with it.
     */
    fun onCheckInChange(checkIn: CheckIn) = change {
        if (!it.hasDeadline && it.checkIn == checkIn) it.copy(checkIn = null, periodAmountText = "") else it.copy(checkIn = checkIn)
    }

    fun onNext() = current.update { if (it?.canGoNext == true) it.copy(step = VowSheetStep.CONFIRM) else it }

    fun onBack() = current.update { if (it?.saving == false) it.copy(step = VowSheetStep.FORM) else it }

    /** 许愿 on the confirm page, or 保存 when changing or extending. A second tap while saving does nothing. */
    fun onSave() {
        val saving = current.value?.takeIf { it.canSave }?.copy(saving = true) ?: return
        current.value = saving
        scope.launch {
            val problems = when (saving.mode) {
                VowSheetMode.CREATE -> vows.create(
                    saving.type, saving.name, saving.totalText, saving.start, saving.deadline, saving.checkIn,
                    saving.carriedText, saving.periodAmountText,
                )
                VowSheetMode.EDIT -> vows.edit(
                    saving.vowId!!, saving.name, saving.totalText, saving.carriedText, saving.deadline,
                    saving.periodAmountText, type = saving.type, start = saving.start, checkIn = saving.checkIn,
                )
                VowSheetMode.EXTEND -> vows.extend(saving.vowId!!, requireNotNull(saving.deadline))
            }
            current.update { now ->
                when {
                    now?.opening != saving.opening -> now
                    problems.isEmpty() -> null
                    else -> now.copy(problems = problems, step = VowSheetStep.FORM, saving = false)
                }
            }
        }
    }

    /**
     * Swiping the sheet down or tapping beside it: ignored, so a draft can't be lost by accident.
     * Only ⊗ or Back close it, through [onClose].
     */
    fun onDismiss() = Unit

    /** ⊗ or Back on the form: closes at once with no edits, else asks first. Nothing while saving. */
    fun onClose() {
        val form = current.value
        when {
            form?.saving == true -> Unit
            form?.hasEdits == true -> current.value = form.copy(confirmLeave = true)
            else -> onLeave()
        }
    }

    /** 继续编辑: back to the form as it was. */
    fun onKeepEditing() = current.update { it?.copy(confirmLeave = false) }

    /** 离开: closes the sheet and drops the draft. */
    fun onLeave() {
        dismissedAt = openings
        current.value = null
    }

    /** Typing is ignored while a save is under way, so what's saved is what was shown. */
    private fun change(edit: (VowForm) -> VowForm) =
        current.update { form -> form?.takeUnless { it.saving }?.let(edit)?.checked() ?: form }

    private fun VowForm.checked(): VowForm {
        // An extension keeps the name, total and 已完成; only its new end date is checked.
        val extending = mode == VowSheetMode.EXTEND
        val checkedType = if (extending) PracticeType.NIANJING else type
        val checkedName = if (extending) "" else name
        val checkedCarried = if (extending) "" else carriedText
        val checkedAmount = if (extending) "" else periodAmountText
        return copy(
            problems = vows.problems(checkedType, checkedName, totalText, checkedCarried, countFrom, deadline, checkedAmount),
        )
    }
}
