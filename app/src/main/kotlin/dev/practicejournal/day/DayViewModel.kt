package dev.practicejournal.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.practicejournal.PracticeJournalApp
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.days.model.DayView
import dev.practicejournal.core.days.model.GoalGroup
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.core.vows.model.VowDay
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.core.vows.model.isEnhancedDay
import dev.practicejournal.core.vows.model.withCount
import dev.practicejournal.navigation.DAY_DATE_ARG
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the day screen draws. */
data class DayUiState(
    val date: LocalDate,
    val loading: Boolean = true,
    /** False on today: ‹ › never goes past today. */
    val canGoNext: Boolean = false,
    val met: Int = 0,
    val total: Int = 0,
    /** In edit mode, the ring and the ticks follow the boxes, not what's saved. */
    val groups: List<GoalGroup> = emptyList(),
    /** The vows kept on this day, each shown in its type's group after the goals. They don't count towards the ring. */
    val vows: List<VowRow> = emptyList(),
    /** Non-null in edit mode: each box's text by row. */
    val drafts: Map<RowKey, String>? = null,
    /** In edit mode, whether any box differs from what's saved. */
    val hasChanges: Boolean = false,
    /** Non-null while a double-tapped count is open (quick edit). */
    val quick: QuickEdit? = null,
    /** Above 0 when finishing today here has a sparkle still to play; 0 once it's played. */
    val celebration: Int = 0,
    /** A lotus day that also kept every vow: the lotus has gold rays. */
    val enhanced: Boolean = false,
    /** Above 0 when making today enhanced here has rays still to grow in; 0 once they have. */
    val rays: Int = 0,
) {
    val editing: Boolean get() = drafts != null

    /** The goals and vows together, one group per type, as the screen draws them. */
    val typeGroups: List<DayGroup> get() = dayGroups(groups, vows)

    /** Whether there's any count on this day to edit. */
    val hasRows: Boolean get() = total > 0 || vows.isNotEmpty()

    /** Every row's saved-or-typed count, by row. */
    val counts: Map<RowKey, Int>
        get() = groups.flatMap { it.goals }.associate { RowKey.Goal(it.goalId) to it.count } +
            vows.associate { RowKey.Vow(it.id) to it.count }
}

class DayViewModel(
    private val date: LocalDate,
    private val days: DaysRepository,
    private val vows: VowsRepository,
) : ViewModel() {

    private val edit = MutableStateFlow<CountEdit?>(null)
    private val quick = MutableStateFlow<QuickEdit?>(null)

    /** The last sparkle and rays numbers played, so each plays once however often the screen is drawn again. */
    private val shown = MutableStateFlow(Shown(celebration = 0, rays = 0))

    private data class Shown(val celebration: Int, val rays: Int)

    /** The saved day with its finish count, from one stream so the lotus and the sparkle arrive together. */
    private val saved: Flow<Saved> =
        combine(days.day(date), vows.day(date), days.today) { day, vowDay, today -> Triple(day, vowDay, today) }
            .runningFold<Triple<DayView, VowDay, LocalDate>, Saved?>(null) { last, (day, vowDay, today) ->
                Saved(
                    day = day,
                    vowDay = vowDay,
                    celebration = nextCelebration(last?.celebration ?: 0, last?.day?.status, day.status),
                    rays = nextRays(last?.rays ?: 0, last?.vowDay?.enhanced, vowDay.enhanced, isToday = date == today),
                )
            }
            .filterNotNull()

    private data class Saved(val day: DayView, val vowDay: VowDay, val celebration: Int, val rays: Int)

    val state: StateFlow<DayUiState> =
        combine(saved, days.today, edit, quick, shown) { saved, today, edit, quick, shown ->
            val typed: Map<RowKey, Int> = when {
                edit != null -> edit.counts
                quick != null -> mapOf(quick.key to quick.count)
                else -> emptyMap()
            }
            val goalCounts = typed.entries.mapNotNull { (key, count) -> (key as? RowKey.Goal)?.let { it.id to count } }.toMap()
            val day = if (goalCounts.isEmpty()) saved.day else saved.day.withCounts(goalCounts)
            val vowRows = saved.vowDay.rows.map { row -> typed[RowKey.Vow(row.id)]?.let(row::withCount) ?: row }
            // While boxes are open the rays follow them, like the ring: a lotus with every vow met.
            val enhanced = if (typed.isEmpty()) {
                saved.vowDay.enhanced
            } else {
                isEnhancedDay(lotus = day.total > 0 && day.met == day.total, vowRows)
            }
            DayUiState(
                date = date,
                loading = false,
                canGoNext = date < today,
                met = day.met,
                total = day.total,
                groups = day.groups,
                vows = vowRows,
                drafts = edit?.drafts,
                hasChanges = edit?.hasChanges == true,
                quick = quick,
                celebration = saved.celebration.takeIf { it > shown.celebration } ?: 0,
                enhanced = enhanced,
                rays = saved.rays.takeIf { it > shown.rays } ?: 0,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayUiState(date))

    /** The ring has played sparkle [n]. */
    fun onCelebrationShown(n: Int) {
        shown.update { it.copy(celebration = maxOf(it.celebration, n)) }
    }

    /** The ring has grown in rays [n]. */
    fun onRaysShown(n: Int) {
        shown.update { it.copy(rays = maxOf(it.rays, n)) }
    }

    /** ✎: every count becomes a box, starting from what's saved. */
    fun onEdit() {
        edit.value = CountEdit.start(state.value.counts)
    }

    fun onDraftTyped(key: RowKey, text: String) {
        edit.update { it?.typed(key, text) }
    }

    /** 保存: writes the boxes that changed, then leaves edit mode. */
    fun onSave() {
        val open = edit.value ?: return
        viewModelScope.launch {
            if (!open.hasChanges || save(open.changed)) edit.value = null
        }
    }

    /** Goals' and vows' typed counts, saved together or not at all. False, and the boxes stay open, if refused. */
    private suspend fun save(texts: Map<RowKey, String>): Boolean {
        val goalTexts = texts.entries.mapNotNull { (key, text) -> (key as? RowKey.Goal)?.let { it.id to text } }.toMap()
        val vowTexts = texts.entries.mapNotNull { (key, text) -> (key as? RowKey.Vow)?.let { it.id to text } }.toMap()
        return vows.setDayCounts(date, goalTexts, vowTexts)
    }

    /** Leaves edit mode and drops whatever the boxes hold. */
    fun onDiscard() {
        edit.value = null
    }

    /** A double-tap on a count: a box on that row alone, unless a box is already open. */
    fun onQuickEdit(key: RowKey) {
        if (edit.value != null || quick.value != null) return
        val count = state.value.counts[key] ?: return
        quick.value = QuickEdit.start(key, count)
    }

    fun onQuickTyped(text: String) {
        quick.update { it?.typed(text) }
    }

    /** 完成, or 保存 on the banner: writes the count if it changed, closes the box, then [then]. */
    fun onQuickSave(then: () -> Unit = {}) {
        val open = quick.value ?: return
        viewModelScope.launch {
            if (!open.hasChanges || save(mapOf(open.key to open.draft))) {
                quick.value = null
                then()
            }
        }
    }

    /** ↶, Back, or 放弃 on the banner: closes the box and keeps the saved count. */
    fun onQuickUndo() {
        quick.value = null
    }

    /** A tap off the box: asks about a change (the banner), or just closes the box. */
    fun onQuickTappedElsewhere() {
        quick.update { it?.tappedElsewhere() }
    }

    /** A goal's tick saves its target; a vow's fills what its period still needs. */
    fun onTick(key: RowKey) {
        viewModelScope.launch {
            when (key) {
                is RowKey.Goal -> days.tick(date, key.id)
                is RowKey.Vow -> vows.tick(date, key.id)
            }
        }
    }

    /** Unticking puts the day's count back to 0. */
    fun onUntick(key: RowKey) {
        viewModelScope.launch {
            when (key) {
                is RowKey.Goal -> days.untick(date, key.id)
                is RowKey.Vow -> vows.untick(date, key.id)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val date = LocalDate.parse(createSavedStateHandle().get<String>(DAY_DATE_ARG))
                val container = (this[APPLICATION_KEY] as PracticeJournalApp).container
                DayViewModel(date, container.days, container.vows)
            }
        }
    }
}
