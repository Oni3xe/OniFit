package com.oni3xe.oniganic.ui

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.CardioSession
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.GroupRecovery
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.MuscleComplexity
import com.oni3xe.oniganic.data.MuscleNaming
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Settings
import com.oni3xe.oniganic.data.StatsSummary
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.WorkoutFull

/**
 * Main-screen tabs. The page tabs come first; [SETTINGS] is the kit's Settings tab at the far right of
 * the tab row (layout standard v2), not a page tab. [short] is the face drawn on the tab, [label] its
 * accessibility name.
 */
enum class Tab(val label: String, val short: String) {
    HISTORY("History", "History"), STATS("Stats", "Stats"), RECOVERY("Recovery", "Recovery"), CARDIO("Cardio", "Cardio"), SETTINGS("Settings", "Settings");

    companion object {
        /** The page tabs, left to right (Settings is drawn by the kit after them). */
        val pages: List<Tab> get() = listOf(HISTORY, STATS, RECOVERY, CARDIO)
    }
}

sealed interface Screen {
    data object Main : Screen
    /** Create / edit a workout ([OniUi.draft]). */
    data object Builder : Screen
    /** Set editor for one group of the draft; [index] is the draft exercise being edited, null for a new one. */
    data class Editor(val group: BodyGroup, val index: Int?) : Screen
    data object StartList : Screen
    data object Session : Screen
    data object Library : Screen
    /** Edit one saved exercise of the library. */
    data class LibraryEdit(val key: String) : Screen
}

sealed interface Dialog {
    data class ConfirmStart(val workoutId: Long, val name: String) : Dialog
    data class ConfirmAddSet(val item: Int) : Dialog
    /** Edit reps/weight of a logged set ([set] index) or of the next set ([set] null). */
    data class EditSet(val item: Int, val set: Int?) : Dialog
    data object ConfirmFinish : Dialog
    data object ConfirmDiscard : Dialog
    data class ConfirmDeleteWorkout(val id: Long, val name: String) : Dialog
    /** Long-press on a history entry. */
    data class ConfirmDeleteHistory(val id: Long, val name: String, val whenText: String) : Dialog
    /** Delete all history (with a reminder to export first). */
    data object ConfirmNukeHistory : Dialog
    data class ConfirmDeleteExercise(val key: String, val name: String) : Dialog
    /** Long-press on a saved exercise: Rename or Remove. */
    data class ExerciseActions(val key: String, val name: String) : Dialog
    data class RenameExercise(val key: String, val name: String) : Dialog
    data class ConfirmImport(val summary: String) : Dialog
    data class Message(val title: String, val text: String) : Dialog
    /** First-launch setup (also from Settings, Run setup). */
    data object Setup : Dialog
    /** Log a new cardio session ([id] null) or edit the logged one with that id. */
    data class CardioLog(val id: Long? = null) : Dialog
    /** Long-press on a cardio entry. */
    data class ConfirmDeleteCardio(val id: Long, val label: String) : Dialog
}

/** Answers of the setup popup. */
data class SetupChoices(
    val loadTemplate: Boolean = true,
    val unit: WeightUnit = WeightUnit.LB,
    val naming: MuscleNaming = MuscleNaming.GYM,
    val complexity: MuscleComplexity = MuscleComplexity.SIMPLE,
)

/** The workout being created or edited. Exercises reuse [WorkoutExercise] with workoutId 0. */
data class WorkoutDraft(val id: Long? = null, val name: String = "", val exercises: List<WorkoutExercise> = emptyList()) {
    fun of(group: BodyGroup) = exercises.withIndex().filter { it.value.group == group.name }
}

/** One exercise of the running session. */
data class SessionItem(
    val templateId: Long?,
    val name: String,
    val group: String,
    val mainMuscle: String,
    val secondaryMuscle: String?,
    val targetSets: Int,
    val nextReps: Int,
    val nextWeightKg: Double,
    val logged: List<SessionSet> = emptyList(),
) {
    val done: Boolean get() = logged.size >= targetSets
}

data class ActiveSession(
    val sessionId: Long,
    val workoutId: Long?,
    val workoutName: String,
    val startedAt: Long,
    val items: List<SessionItem>,
) {
    val setsDone: Int get() = items.sumOf { it.logged.size }
    val setsTotal: Int get() = items.sumOf { maxOf(it.targetSets, it.logged.size) }
    val allDone: Boolean get() = items.isNotEmpty() && items.all { it.done }
}

/** Rest countdown started by a set tap. */
data class RestTimer(val startedAt: Long, val endsAt: Long) {
    fun remainingMs(now: Long) = (endsAt - now).coerceAtLeast(0)
    fun fraction(now: Long) = if (endsAt <= startedAt) 1f else ((now - startedAt).toFloat() / (endsAt - startedAt)).coerceIn(0f, 1f)
}

data class OniUi(
    val tab: Tab = Tab.HISTORY,
    val stack: List<Screen> = listOf(Screen.Main),
    val dialog: Dialog? = null,
    val draft: WorkoutDraft = WorkoutDraft(),
    val session: ActiveSession? = null,
    val rest: RestTimer? = null,
    /** History rows expanded to show their sets. */
    val expanded: Set<Long> = emptySet(),
    /** Recovery category opened as a focused panel (at most one). */
    val openGroups: Set<BodyGroup> = emptySet(),
    /** Recovery map shows the rear view (female figure). */
    val rearView: Boolean = false,
    /** Stats heatmap panel open, and its rear view (female). */
    val heatmapOpen: Boolean = false,
    val heatRear: Boolean = false,
) {
    val screen: Screen get() = stack.last()
}

/** Everything read from storage, plus derived stats and recovery. */
data class AppData(
    val workouts: List<WorkoutFull> = emptyList(),
    val library: List<ExerciseEntry> = emptyList(),
    val history: List<SessionFull> = emptyList(),
    val muscles: Map<BodyGroup, List<String>> = MuscleCatalog.byGroup,
    val settings: Settings = Settings(),
    val stats: StatsSummary? = null,
    val recovery: List<GroupRecovery> = emptyList(),
    val cardio: List<CardioSession> = emptyList(),
    /** True once storage has been read (the setup popup waits for it). */
    val loaded: Boolean = false,
)

/** UI -> view model. Defaults are no-ops so screenshot tests can render with `object : OniActions {}`. */
interface OniActions {
    fun selectTab(tab: Tab) {}
    fun open(screen: Screen) {}
    fun back() {}
    /**
     * System back outside the edit screens: closes an open dialog, otherwise leaves the screen. Edit
     * screens confirm unsaved edits through the kit's HudBackGuard instead.
     */
    fun requestBack() = back()
    fun showDialog(d: Dialog?) {}
    fun toggleExpanded(sessionId: Long) {}
    fun toggleGroup(group: BodyGroup) {}
    fun setRearView(rear: Boolean) {}
    fun toggleHeatmap() {}
    fun setHeatRear(rear: Boolean) {}
    fun finishSetup(c: SetupChoices) {}

    fun newWorkout() {}
    fun editWorkout(id: Long) {}
    fun setDraftName(name: String) {}
    fun saveExercise(index: Int?, e: WorkoutExercise) {}
    fun removeExercise(index: Int) {}
    fun saveDraft() {}
    fun deleteWorkout(id: Long) {}
    fun deleteHistory(id: Long) {}
    fun nukeHistory() {}

    fun logCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {}
    fun updateCardio(id: Long, type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {}
    fun deleteCardio(id: Long) {}

    fun startWorkout(id: Long) {}
    fun completeSet(item: Int) {}
    fun addSet(item: Int) {}
    fun setNext(item: Int, reps: Int, weightKg: Double) {}
    fun editLogged(item: Int, set: Int, reps: Int, weightKg: Double) {}
    fun extendRest(seconds: Int) {}
    fun skipRest() {}
    fun finishSession() {}
    fun discardSession() {}

    fun updateSettings(s: Settings) {}
    fun saveLibraryEntry(oldKey: String, e: ExerciseEntry) {}
    fun deleteLibraryEntry(key: String) {}
    fun renameLibraryEntry(key: String, newName: String) {}
    fun exportBackup() {}
    fun importBackup() {}
    fun confirmImport() {}
}

/** Builds the session rows from a template and any sets already logged (resume after restart). */
fun sessionItems(template: List<WorkoutExercise>, logged: List<SessionSet>): List<SessionItem> {
    val byTemplate = logged.groupBy { it.templateExerciseId }
    return template.sortedBy { it.position }.map { e ->
        val done = byTemplate[e.id].orEmpty().sortedBy { it.setIndex }
        val last = done.lastOrNull()
        SessionItem(
            templateId = e.id, name = e.name, group = e.group, mainMuscle = e.mainMuscle, secondaryMuscle = e.secondaryMuscle,
            targetSets = maxOf(e.sets, done.size), nextReps = last?.reps ?: e.reps, nextWeightKg = last?.weightKg ?: e.weightKg,
            logged = done,
        )
    }
}

/** Group that a set counts for in recovery and stats: the main muscle's group. */
fun recoveryGroup(mainMuscle: String, fallback: String): String = (MuscleCatalog.groupOf(mainMuscle)?.name) ?: fallback

/**
 * True when leaving [ui.screen] would drop edits that have not been saved (the Builder's `dirty` for
 * its HudBackGuard). The running workout is saved as it goes (Back keeps it running; Finish / Discard
 * end it). Read-only screens (Start list, Library) never confirm.
 */
fun hasUnsavedChanges(ui: OniUi, data: AppData): Boolean = when (val s = ui.screen) {
    Screen.Builder -> {
        val d = ui.draft
        if (d.id == null) d.name.isNotBlank() || d.exercises.isNotEmpty()
        else data.workouts.firstOrNull { it.workout.id == d.id }?.let { it.workout.name != d.name || it.exercises != d.exercises } ?: true
    }
    else -> false
}
