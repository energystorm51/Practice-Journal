package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowEstimate
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate

/** What the vow sheet is for: a new vow, changing one, or moving its end date out. */
enum class VowSheetMode { CREATE, EDIT, EXTEND }

/** How the deadline is typed: a length of time, or a date. */
enum class DeadlineChoice { DURATION, END_DATE }

/** A new vow is checked on a second page before it's made. */
enum class VowSheetStep { FORM, CONFIRM }

/** What an estimate is worked out from; a new one is needed whenever this changes. */
data class EstimateInput(
    val checkIn: CheckIn,
    val from: LocalDate,
    val deadline: Deadline,
    val totalText: String,
    val carriedText: String,
)

/** What the estimated completion of a vow with no end date is worked out from; null [vowId] for a new vow. */
data class CompletionInput(
    val vowId: Long?,
    val checkIn: CheckIn,
    val start: LocalDate,
    val totalText: String,
    val carriedText: String,
    val periodAmountText: String,
)

/** Everything the user can type or pick on the form, to tell whether anything has changed since it opened. */
data class VowDraft(
    val type: PracticeType,
    val name: String,
    val totalText: String,
    val carriedText: String,
    val start: LocalDate,
    val hasDeadline: Boolean,
    val deadlineChoice: DeadlineChoice,
    val durationText: String,
    val durationUnit: DurationUnit,
    val endDate: LocalDate,
    val checkIn: CheckIn?,
    val periodAmountText: String,
)

/** The vow sheet as typed so far. */
data class VowForm(
    val mode: VowSheetMode,
    val vowId: Long?,
    val today: LocalDate,
    val type: PracticeType,
    val name: String,
    val totalText: String,
    val start: LocalDate,
    val deadlineChoice: DeadlineChoice,
    val durationText: String,
    val durationUnit: DurationUnit,
    val endDate: LocalDate,
    /** Optional only with no deadline: a vow with no end date may have no check-in period. */
    val checkIn: CheckIn?,
    /** The day a duration counts from: the start, or for an extension the day after the old end. */
    val countFrom: LocalDate,
    val problems: Set<VowProblem> = emptySet(),
    val estimate: VowEstimate? = null,
    val estimatedFor: EstimateInput? = null,
    val step: VowSheetStep = VowSheetStep.FORM,
    val saving: Boolean = false,
    /** Which opening of the sheet this is, so a late save result can tell it's still the same one. */
    val opening: Int = 0,
    /** The total the vow's card shows, to name an unnamed vow the same way here. */
    val shownTotal: Int? = null,
    /** 已完成: what was done before the vow was recorded here, such as on paper. Blank for 0. */
    val carriedText: String = "",
    /** 设定期限: off for a vow with no end date, as a new vow starts. */
    val hasDeadline: Boolean = true,
    /** 每期数量: a vow with no end date's fixed amount per period. Blank for none, which just records. */
    val periodAmountText: String = "",
    /** When a vow with no end date should be complete at its amount per period, as last worked out. */
    val completion: LocalDate? = null,
    /** What the form held when it opened; see [hasEdits]. */
    val openedDraft: VowDraft? = null,
    /** ⊗ or Back was pressed with edits, so it asks before dropping them. */
    val confirmLeave: Boolean = false,
) {
    val draft: VowDraft
        get() = VowDraft(
            type, name, totalText, carriedText, start, hasDeadline, deadlineChoice, durationText, durationUnit,
            endDate, checkIn, periodAmountText,
        )

    /** Remembers what it holds now as what it opened with. */
    fun opened(): VowForm = copy(openedDraft = draft)

    /** Whether anything typed or picked differs from what it opened with, so leaving would lose it. */
    val hasEdits: Boolean get() = openedDraft != null && draft != openedDraft

    /** 已完成 as a number, 0 while blank or not a number. */
    val carried: Int get() = carriedText.trim().toIntOrNull() ?: 0

    /** The amount per period as a number; null while blank or not a number. */
    val periodAmount: Int? get() = periodAmountText.trim().toIntOrNull()

    /** The deadline as typed; null for a vow with no end date. */
    val deadline: Deadline?
        get() = if (!hasDeadline) null else when (deadlineChoice) {
            DeadlineChoice.DURATION -> Deadline.Duration(durationText.trim().toIntOrNull() ?: 0, durationUnit)
            DeadlineChoice.END_DATE -> Deadline.EndDate(endDate)
        }

    /** What the estimate needs; null with no end date, which has no amounts to estimate. */
    val estimateInput: EstimateInput?
        get() {
            val checkIn = checkIn ?: return null
            return deadline?.let { EstimateInput(checkIn, countFrom, it, totalText, carriedText) }
        }

    /** What the estimated completion needs: only a vow with no end date that sets an amount per period. */
    val completionInput: CompletionInput?
        get() {
            val checkIn = checkIn ?: return null
            if (hasDeadline || mode == VowSheetMode.EXTEND || periodAmountText.isBlank()) return null
            return CompletionInput(vowId, checkIn, start, totalText, carriedText, periodAmountText)
        }

    /** The estimated completion, while what's typed is valid; it may trail the typing by a moment. */
    val shownCompletion: LocalDate? get() = completion.takeIf { problems.isEmpty() && completionInput != null }

    /** Problems worth showing: a box nobody has typed in yet isn't marked wrong. */
    val shownProblems: Set<VowProblem>
        get() = problems.filterTo(mutableSetOf()) {
            when (it) {
                VowProblem.NAME_REQUIRED -> name.isNotEmpty() // an empty box says 必填 instead
                VowProblem.TOTAL_INVALID -> totalText.isNotBlank()
                VowProblem.DURATION_INVALID -> durationText.isNotBlank()
                else -> true
            }
        }

    /** The estimate, while what's typed is valid; it may trail the typing by a moment. */
    val shownEstimate: VowEstimate? get() = estimate.takeIf { problems.isEmpty() && hasDeadline }

    val canSave: Boolean get() = problems.isEmpty() && !saving

    /**
     * 下一步 waits for the estimate of exactly what's typed, so the next page matches it. A vow
     * with no end date has nothing to estimate.
     */
    val canGoNext: Boolean
        get() = canSave && (estimateInput == null || (estimate != null && estimatedFor == estimateInput))
}

/** An average kept in hundredths, written with up to two decimals: 274 → 2.74, 250 → 2.5, 300 → 3. */
fun formatHundredths(hundredths: Long): String {
    val whole = hundredths / 100
    val fraction = hundredths % 100
    return when {
        fraction == 0L -> "$whole"
        fraction % 10 == 0L -> "$whole.${fraction / 10}"
        else -> "$whole.${fraction.toString().padStart(2, '0')}"
    }
}
