package dev.practicejournal.vows

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.practicejournal.R
import dev.practicejournal.components.CircleIconButton
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.nameRes
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowLimits
import dev.practicejournal.core.vows.model.VowProblem
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.outlinedFieldColors
import dev.practicejournal.theme.segmentedButtonColors
import dev.practicejournal.components.vowName

/** The vow sheet while [form] is open: making a vow, changing one or extending one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VowSheet(form: VowForm?, sheet: VowSheetState) {
    form ?: return
    val confirming = form.step == VowSheetStep.CONFIRM
    // Swiping down and tapping beside the sheet do nothing, so a draft isn't lost by accident. It
    // closes only through ⊗ or Back, and leaves the screen when the form goes, after a save or 离开.
    ModalBottomSheet(
        onDismissRequest = sheet::onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden },
        ),
        containerColor = AppTheme.colors.surface,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        // On the confirm page Back returns to the form; on the form it does what ⊗ does.
        BackHandler(onBack = if (confirming) sheet::onBack else sheet::onClose)
        if (form.confirmLeave) LeaveDialog(onLeave = sheet::onLeave, onKeepEditing = sheet::onKeepEditing)
        // Each page starts at its top.
        val scroll = key(form.step) { rememberScrollState() }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = AppTheme.spacing.screenEdge)
                .padding(bottom = AppTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.l),
        ) {
            if (confirming) {
                VowConfirm(form, onBack = sheet::onBack, onCommit = sheet::onSave)
            } else {
                VowFormContent(form, sheet)
            }
        }
    }
}

@Composable
private fun VowFormContent(form: VowForm, sheet: VowSheetState) {
    val editable = !form.saving
    val problems = form.shownProblems
    val creating = form.mode == VowSheetMode.CREATE
    val extending = form.mode == VowSheetMode.EXTEND
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(
            R.drawable.ic_close,
            stringResource(R.string.vows_sheet_close),
            onClick = sheet::onClose,
            enabled = editable,
        )
        Text(
            stringResource(form.mode.titleRes),
            style = AppTheme.type.titleDate,
            color = AppTheme.colors.textPrimary,
            modifier = Modifier.padding(start = AppTheme.spacing.s),
        )
    }
    if (extending) {
        Caption(stringResource(R.string.vows_extend_current, LocalResources.current.vowName(form.type, form.name.trim().ifEmpty { null }, form.shownTotal ?: 0), dateNumeric(form.countFrom.minusDays(1))))
    }

    if (!extending) {
        Section(stringResource(R.string.vows_field_type), required = true) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                PracticeType.entries.forEach { type ->
                    FilterChip(
                        selected = form.type == type,
                        onClick = { sheet.onTypeChange(type) },
                        enabled = editable,
                        label = { Text(stringResource(type.nameRes)) },
                        shape = AppTheme.shapes.pill,
                    )
                }
            }
        }
        // A 其他 vow needs a name, so its box asks for one instead of suggesting the built name.
        val placeholder = if (form.type == PracticeType.OTHER) {
            stringResource(R.string.vows_field_name_required_hint)
        } else {
            LocalResources.current.vowName(form.type, null, form.totalText.trim().toIntOrNull() ?: 0)
        }
        val nameProblem = when {
            VowProblem.NAME_TOO_LONG in problems -> stringResource(R.string.vows_problem_name_too_long, VowLimits.MAX_NAME_LENGTH)
            VowProblem.NAME_REQUIRED in problems -> stringResource(R.string.vows_problem_name_required)
            else -> null
        }
        OutlinedTextField(
            value = form.name,
            onValueChange = sheet::onNameChange,
            enabled = editable,
            label = { FieldLabel(stringResource(R.string.vows_field_name), required = form.type == PracticeType.OTHER) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            isError = nameProblem != null,
            supportingText = problemText(nameProblem != null) { nameProblem.orEmpty() },
            colors = outlinedFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.totalText,
            onValueChange = sheet::onTotalChange,
            enabled = editable,
            label = { FieldLabel(stringResource(R.string.vows_field_total), required = true) },
            suffix = { Text(stringResource(form.type.unitRes)) },
            singleLine = true,
            isError = VowProblem.TOTAL_INVALID in problems,
            supportingText = problemText(VowProblem.TOTAL_INVALID in problems) {
                stringResource(R.string.vows_problem_total_invalid, 1, VowLimits.MAX_TOTAL)
            },
            colors = outlinedFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        val carriedWrong = VowProblem.CARRIED_INVALID in problems
        OutlinedTextField(
            value = form.carriedText,
            onValueChange = sheet::onCarriedChange,
            enabled = editable,
            label = { Text(stringResource(R.string.vows_field_carried)) },
            suffix = { Text(stringResource(form.type.unitRes)) },
            singleLine = true,
            isError = carriedWrong,
            supportingText = {
                Text(stringResource(if (carriedWrong) R.string.vows_problem_carried else R.string.vows_field_carried_hint))
            },
            colors = outlinedFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        DateRow(
            label = stringResource(R.string.vows_field_start),
            required = true,
            date = form.start,
            today = form.today,
            // Changing the start redoes the vow's whole schedule from the new day.
            enabled = editable,
            onPick = sheet::onStartChange,
        )
        // Whether a vow has an end date is chosen when it's made, so it's fixed afterwards.
        val deadlineLabel = stringResource(R.string.vows_field_has_deadline)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = AppTheme.spacing.minTouchTarget)
                .toggleable(
                    value = form.hasDeadline,
                    enabled = creating && editable,
                    role = Role.Switch,
                    onValueChange = sheet::onHasDeadlineChange,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                deadlineLabel,
                style = AppTheme.type.body,
                color = if (creating) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = form.hasDeadline, onCheckedChange = null, enabled = creating && editable)
        }
    }

    if (form.hasDeadline) DeadlineSection(form, problems, sheet)

    if (!extending) {
        // Required with a deadline; a vow with no end date may have none.
        Section(stringResource(R.string.vows_field_check_in), required = form.hasDeadline) {
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                CheckIn.entries.forEach { checkIn ->
                    FilterChip(
                        selected = form.checkIn == checkIn,
                        onClick = { sheet.onCheckInChange(checkIn) },
                        enabled = creating && editable,
                        label = { Text(stringResource(checkIn.everyRes)) },
                        shape = AppTheme.shapes.pill,
                    )
                }
            }
            // Only a new vow's average is its plan; a changed one's depends on what's been done.
            val estimate = form.shownEstimate
            val checkIn = form.checkIn
            if (creating && estimate != null && checkIn != null) {
                Caption(
                    stringResource(
                        R.string.vows_average,
                        stringResource(checkIn.everyRes),
                        formatHundredths(estimate.averageHundredths),
                        stringResource(form.type.unitRes),
                    ),
                )
            }
        }
        // Optional, and only for a vow with no end date: a fixed amount each check-in period chosen above.
        val checkIn = form.checkIn
        if (!form.hasDeadline && checkIn != null) PeriodAmountField(form, checkIn, problems, sheet)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        if (creating) {
            Button(onClick = sheet::onNext, enabled = form.canGoNext, shape = AppTheme.shapes.pill) {
                Text(stringResource(R.string.vows_next))
            }
        } else {
            Button(onClick = sheet::onSave, enabled = form.canSave, shape = AppTheme.shapes.pill) {
                Text(stringResource(R.string.common_save))
            }
        }
    }
}

/** 期限: a length of time or an end date, with the end date it comes to below. */
@Composable
private fun DeadlineSection(form: VowForm, problems: Set<VowProblem>, sheet: VowSheetState) {
    val editable = !form.saving
    Section(stringResource(R.string.vows_field_deadline)) {
        val choices = DeadlineChoice.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            choices.forEachIndexed { i, choice ->
                SegmentedButton(
                    selected = form.deadlineChoice == choice,
                    onClick = { sheet.onDeadlineChoice(choice) },
                    enabled = editable,
                    shape = SegmentedButtonDefaults.itemShape(i, choices.size),
                    colors = segmentedButtonColors(),
                    icon = {},
                ) {
                    Text(stringResource(choice.labelRes), style = AppTheme.type.body)
                }
            }
        }
        when (form.deadlineChoice) {
            DeadlineChoice.DURATION -> Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                OutlinedTextField(
                    value = form.durationText,
                    onValueChange = sheet::onDurationChange,
                    enabled = editable,
                    label = { FieldLabel(stringResource(R.string.vows_field_duration), required = true) },
                    singleLine = true,
                    isError = VowProblem.DURATION_INVALID in problems,
                    supportingText = problemText(VowProblem.DURATION_INVALID in problems) {
                        stringResource(R.string.vows_problem_duration_invalid, 1, VowLimits.MAX_DURATION)
                    },
                    colors = outlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.weight(1f),
                )
                UnitPicker(form.durationUnit, sheet::onDurationUnitChange, editable, Modifier.weight(1f))
            }
            DeadlineChoice.END_DATE -> {
                DateRow(
                    label = stringResource(R.string.vows_deadline_end_date),
                    required = true,
                    date = form.endDate,
                    today = form.today,
                    enabled = editable,
                    onPick = sheet::onEndDateChange,
                )
                if (VowProblem.END_BEFORE_START in problems) {
                    // An extension counts from the day after the current end, so it names that end.
                    Text(
                        if (form.mode == VowSheetMode.EXTEND) {
                            stringResource(R.string.vows_problem_extend_end, dateNumeric(form.countFrom.minusDays(1)))
                        } else {
                            stringResource(R.string.vows_problem_end_before_start)
                        },
                        style = AppTheme.type.label,
                        color = AppTheme.colors.warning,
                    )
                }
            }
        }
        form.shownEstimate?.let { Caption(stringResource(R.string.vows_until, dateNumeric(it.endDate))) }
    }
}

/** 每期数量: optional for a vow with no end date, a fixed amount each check-in period, with when it comes to the total. */
@Composable
private fun PeriodAmountField(form: VowForm, checkIn: CheckIn, problems: Set<VowProblem>, sheet: VowSheetState) {
    val wrong = VowProblem.PERIOD_AMOUNT_INVALID in problems
    OutlinedTextField(
        value = form.periodAmountText,
        onValueChange = sheet::onPeriodAmountChange,
        enabled = !form.saving,
        label = { Text(stringResource(R.string.vows_field_period_amount)) },
        placeholder = { Text(stringResource(R.string.vows_field_period_amount_hint, stringResource(checkIn.everyRes))) },
        suffix = { Text(stringResource(form.type.unitRes)) },
        singleLine = true,
        isError = wrong,
        supportingText = problemText(wrong) { stringResource(R.string.vows_problem_period_amount) },
        colors = outlinedFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
    form.shownCompletion?.let { Caption(stringResource(R.string.vows_estimated_completion, dateNumeric(it))) }
}

/** 天 / 周 / 月 / 年, picked from a menu. */
@Composable
private fun UnitPicker(unit: DurationUnit, onPick: (DurationUnit) -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val description = stringResource(R.string.vows_unit_picker)
    Box(modifier) {
        OutlinedTextField(
            value = stringResource(unit.labelRes),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stringResource(R.string.vows_unit_picker)) },
            singleLine = true,
            colors = outlinedFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        // A read-only field swallows taps, so a layer over it opens the menu.
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = enabled, role = Role.DropdownList) { open = true }
                .semantics { contentDescription = description },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DurationUnit.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes)) },
                    onClick = {
                        open = false
                        onPick(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun Section(label: String, required: Boolean = false, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
        FieldLabel(label, required, style = AppTheme.type.label, color = AppTheme.colors.textSecondary)
        content()
    }
}

/**
 * A field's label. One that must be filled gets a red * after it, and is read out as
 * "…（必填）" rather than the star.
 */
@Composable
internal fun FieldLabel(
    label: String,
    required: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    if (!required) {
        Text(label, modifier, style = style, color = color)
        return
    }
    val mark = stringResource(R.string.vows_required_mark)
    val spoken = stringResource(R.string.vows_field_required, label)
    val warning = AppTheme.colors.warning
    Text(
        buildAnnotatedString {
            append(label)
            withStyle(SpanStyle(color = warning)) { append(mark) }
        },
        modifier.clearAndSetSemantics { contentDescription = spoken },
        style = style,
        color = color,
    )
}

@Composable
internal fun Caption(text: String) {
    Text(text, style = AppTheme.type.label, color = AppTheme.colors.textSecondary)
}

private fun problemText(shown: Boolean, text: @Composable () -> String): (@Composable () -> Unit)? =
    if (shown) ({ Text(text()) }) else null

private val VowSheetMode.titleRes: Int
    get() = when (this) {
        VowSheetMode.CREATE -> R.string.vows_sheet_create_title
        VowSheetMode.EDIT -> R.string.vows_sheet_edit_title
        VowSheetMode.EXTEND -> R.string.vows_sheet_extend_title
    }

private val DeadlineChoice.labelRes: Int
    get() = when (this) {
        DeadlineChoice.DURATION -> R.string.vows_deadline_duration
        DeadlineChoice.END_DATE -> R.string.vows_deadline_end_date
    }

private val DurationUnit.labelRes: Int
    get() = when (this) {
        DurationUnit.DAY -> R.string.vows_unit_day
        DurationUnit.WEEK -> R.string.vows_unit_week
        DurationUnit.MONTH -> R.string.vows_unit_month
        DurationUnit.YEAR -> R.string.vows_unit_year
    }

/** 每天 / 每周 / 每月 / 每年. */
internal val CheckIn.everyRes: Int
    get() = when (this) {
        CheckIn.DAY -> R.string.vows_check_in_day
        CheckIn.WEEK -> R.string.vows_check_in_week
        CheckIn.MONTH -> R.string.vows_check_in_month
        CheckIn.YEAR -> R.string.vows_check_in_year
    }
