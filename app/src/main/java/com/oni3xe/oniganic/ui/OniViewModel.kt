package com.oni3xe.oniganic.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oni3xe.oniganic.data.Backup
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.BackupData
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.OniDb
import com.oni3xe.oniganic.data.Prefs
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Repo
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Settings
import com.oni3xe.oniganic.data.Stats
import com.oni3xe.oniganic.data.WorkoutExercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OniViewModel(app: Application) : AndroidViewModel(app), OniActions {
    private val repo = Repo(OniDb.get(app))
    private val prefs = Prefs(app)
    private val clock: () -> Long = System::currentTimeMillis

    private val _ui = MutableStateFlow(OniUi())
    val ui: StateFlow<OniUi> = _ui

    /** Ticks with the data; recovery is recomputed against the clock by the screen. */
    val data: StateFlow<AppData> = combine(
        combine(repo.workouts, repo.library, repo.history, repo.muscles, prefs.settings) { w, l, h, m, s ->
            val sets = h.flatMap { it.sets }
            val now = clock()
            AppData(w, l, h, MuscleCatalog.pickerFor(s.complexity), s, Stats.compute(h.map { it.session }, sets, now), Recovery.compute(sets, now, s.fullRecoveryMs, s.complexity), loaded = true)
        },
        repo.cardio,
    ) { d, c -> d.copy(cardio = c) }.stateIn(viewModelScope, SharingStarted.Eagerly, AppData())

    private var pendingImport: BackupData? = null

    init {
        viewModelScope.launch {
            val active = repo.activeSession() ?: return@launch
            val (ses, template, logged) = active
            _ui.update {
                it.copy(
                    session = ActiveSession(ses.id, ses.workoutId, ses.workoutName, ses.startedAt, sessionItems(template, logged)),
                    stack = listOf(Screen.Main, Screen.Session),
                )
            }
        }
    }

    // ---- navigation ----
    override fun selectTab(tab: Tab) = _ui.update { it.copy(tab = tab) }
    override fun open(screen: Screen) = _ui.update { it.copy(stack = it.stack + screen) }
    override fun back() = _ui.update { if (it.stack.size > 1) it.copy(stack = it.stack.dropLast(1), dialog = null) else it }
    override fun requestBack() {
        if (_ui.value.dialog != null) showDialog(null) else back()
    }
    override fun showDialog(d: Dialog?) = _ui.update { it.copy(dialog = d) }
    override fun toggleExpanded(sessionId: Long) = _ui.update {
        it.copy(expanded = if (sessionId in it.expanded) it.expanded - sessionId else it.expanded + sessionId)
    }
    override fun toggleGroup(group: BodyGroup) = _ui.update {
        it.copy(openGroups = if (group in it.openGroups) emptySet() else setOf(group))
    }
    override fun toggleHeatmap() = _ui.update { it.copy(heatmapOpen = !it.heatmapOpen) }
    override fun setHeatRear(rear: Boolean) = _ui.update { it.copy(heatRear = rear) }
    override fun setRearView(rear: Boolean) = _ui.update { it.copy(rearView = rear) }
    private fun message(title: String, text: String) = showDialog(Dialog.Message(title, text))

    // ---- builder ----
    override fun newWorkout() = _ui.update { it.copy(draft = WorkoutDraft(), stack = it.stack + Screen.Builder) }

    override fun editWorkout(id: Long) {
        val w = data.value.workouts.firstOrNull { it.workout.id == id } ?: return
        _ui.update { it.copy(draft = WorkoutDraft(id, w.workout.name, w.exercises), stack = it.stack + Screen.Builder) }
    }

    override fun setDraftName(name: String) = _ui.update { it.copy(draft = it.draft.copy(name = name)) }

    override fun saveExercise(index: Int?, e: WorkoutExercise) {
        _ui.update {
            val list = it.draft.exercises.toMutableList()
            if (index != null && index in list.indices) list[index] = e.copy(id = list[index].id) else list += e
            it.copy(draft = it.draft.copy(exercises = list), stack = it.stack.dropLast(1))
        }
        viewModelScope.launch { repo.remember(e.name, e.group, e.mainMuscle, e.secondaryMuscle) }
    }

    override fun removeExercise(index: Int) = _ui.update {
        val list = it.draft.exercises.toMutableList()
        if (index in list.indices) list.removeAt(index)
        it.copy(draft = it.draft.copy(exercises = list), stack = if (it.screen is Screen.Editor) it.stack.dropLast(1) else it.stack)
    }

    override fun saveDraft() {
        val d = _ui.value.draft
        if (d.name.isBlank()) return message("Name needed", "Give the workout a name first.")
        if (d.exercises.isEmpty()) return message("No exercises", "Tap a body part to add at least one exercise.")
        viewModelScope.launch {
            repo.saveWorkout(d.id, d.name, d.exercises)
            _ui.update { it.copy(stack = it.stack.dropLast(1), draft = WorkoutDraft()) }
        }
    }

    override fun deleteWorkout(id: Long) {
        viewModelScope.launch {
            repo.deleteWorkout(id)
            _ui.update { s -> s.copy(dialog = null, stack = s.stack.filterNot { it == Screen.Builder }) }
        }
    }

    override fun deleteHistory(id: Long) {
        viewModelScope.launch {
            repo.deleteHistory(id)
            _ui.update { it.copy(dialog = null, expanded = it.expanded - id) }
        }
    }

    override fun nukeHistory() {
        viewModelScope.launch {
            repo.nukeHistory()
            _ui.update { it.copy(dialog = null, expanded = emptySet()) }
        }
    }

    // ---- cardio ----
    override fun logCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {
        viewModelScope.launch {
            repo.logCardio(type, startedAt, durationSec, distanceM, calories, notes)
            _ui.update { it.copy(dialog = null) }
        }
    }

    override fun updateCardio(id: Long, type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {
        viewModelScope.launch {
            repo.updateCardio(id, type, startedAt, durationSec, distanceM, calories, notes)
            _ui.update { it.copy(dialog = null) }
        }
    }

    override fun deleteCardio(id: Long) {
        viewModelScope.launch {
            repo.deleteCardio(id)
            _ui.update { it.copy(dialog = null) }
        }
    }

    // ---- session ----
    override fun startWorkout(id: Long) {
        if (_ui.value.session != null) return message("Workout running", "Finish or discard the current workout first.")
        viewModelScope.launch {
            val (ses, template) = repo.startSession(id) ?: return@launch
            _ui.update {
                it.copy(
                    dialog = null, rest = null,
                    session = ActiveSession(ses.id, ses.workoutId, ses.workoutName, ses.startedAt, sessionItems(template, emptyList())),
                    stack = listOf(Screen.Main, Screen.Session),
                )
            }
        }
    }

    private fun updateItem(i: Int, f: (SessionItem) -> SessionItem) = _ui.update { s ->
        val ses = s.session ?: return@update s
        if (i !in ses.items.indices) return@update s
        s.copy(session = ses.copy(items = ses.items.toMutableList().also { it[i] = f(it[i]) }))
    }

    override fun completeSet(item: Int) {
        val ses = _ui.value.session ?: return
        val it = ses.items.getOrNull(item) ?: return
        if (it.done) return showDialog(Dialog.ConfirmAddSet(item))
        val now = clock()
        val set = SessionSet(
            sessionId = ses.sessionId, templateExerciseId = it.templateId, exerciseName = it.name,
            group = recoveryGroup(it.mainMuscle, it.group), mainMuscle = it.mainMuscle, setIndex = it.logged.size,
            reps = it.nextReps, weightKg = it.nextWeightKg, doneAt = now,
        )
        viewModelScope.launch {
            val saved = repo.logSet(set)
            updateItem(item) { x -> x.copy(logged = x.logged + saved) }
            val rest = data.value.settings.restSeconds
            _ui.update { s -> s.copy(rest = RestTimer(now, now + rest * 1000L)) }
        }
    }

    override fun addSet(item: Int) {
        val it = _ui.value.session?.items?.getOrNull(item) ?: return
        updateItem(item) { x -> x.copy(targetSets = x.targetSets + 1) }
        showDialog(null)
        val id = it.templateId ?: return
        viewModelScope.launch { repo.addSetToTemplate(id) }
    }

    override fun setNext(item: Int, reps: Int, weightKg: Double) = updateItem(item) {
        it.copy(nextReps = reps.coerceIn(0, 999), nextWeightKg = weightKg.coerceIn(0.0, 2000.0))
    }

    override fun editLogged(item: Int, set: Int, reps: Int, weightKg: Double) {
        val old = _ui.value.session?.items?.getOrNull(item)?.logged?.getOrNull(set) ?: return
        val new = old.copy(reps = reps.coerceIn(0, 999), weightKg = weightKg.coerceIn(0.0, 2000.0))
        updateItem(item) { x -> x.copy(logged = x.logged.toMutableList().also { it[set] = new }) }
        viewModelScope.launch { repo.updateSet(new) }
    }

    override fun extendRest(seconds: Int) = _ui.update { s ->
        val r = s.rest ?: return@update s
        val now = clock()
        s.copy(rest = if (r.endsAt <= now) RestTimer(now, now + seconds * 1000L) else r.copy(endsAt = r.endsAt + seconds * 1000L))
    }

    override fun skipRest() = _ui.update { it.copy(rest = null) }

    override fun finishSession() {
        val ses = _ui.value.session ?: return
        viewModelScope.launch {
            val kept = repo.finishSession(ses.sessionId)
            _ui.update { it.copy(session = null, rest = null, dialog = null, stack = listOf(Screen.Main), tab = if (kept) Tab.HISTORY else it.tab) }
        }
    }

    override fun discardSession() {
        val ses = _ui.value.session ?: return
        viewModelScope.launch {
            repo.discardSession(ses.sessionId)
            _ui.update { it.copy(session = null, rest = null, dialog = null, stack = listOf(Screen.Main)) }
        }
    }

    // ---- more ----
    override fun updateSettings(s: Settings) = prefs.update(s)

    override fun finishSetup(c: SetupChoices) {
        prefs.update(prefs.settings.value.copy(unit = c.unit, naming = c.naming, complexity = c.complexity, setupDone = true))
        showDialog(null)
        if (c.loadTemplate) viewModelScope.launch { repo.loadDefaultTemplate(c.complexity) }
    }

    override fun saveLibraryEntry(oldKey: String, e: ExerciseEntry) {
        viewModelScope.launch { repo.updateLibraryEntry(oldKey, e); back() }
    }

    override fun renameLibraryEntry(key: String, newName: String) {
        viewModelScope.launch {
            if (repo.renameLibraryEntry(key, newName)) showDialog(null)
            else _ui.update { it.copy(dialog = Dialog.Message("Can't rename", "Enter a name that no other saved exercise has.")) }
        }
    }

    override fun deleteLibraryEntry(key: String) {
        viewModelScope.launch {
            repo.deleteLibraryEntry(key)
            _ui.update { s -> s.copy(dialog = null, stack = s.stack.filterNot { it is Screen.LibraryEdit }) }
        }
    }

    fun writeBackup(uri: Uri) {
        viewModelScope.launch {
            val d = data.value
            val result = runCatching {
                val text = repo.exportData(d.workouts, d.library, d.history, d.settings, d.cardio)
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }
            }
            result.fold(
                { message("Backup saved", "${d.workouts.size} workouts, ${d.history.size} sessions, ${d.library.size} exercises.") },
                { message("Backup failed", it.message ?: "could not write the file") },
            )
        }
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            val parsed = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { readCapped(it, 16 * 1024 * 1024) }
                        ?: throw IllegalArgumentException("file too large")
                    Backup.fromJson(String(bytes))
                }
            }
            parsed.fold(
                { b ->
                    pendingImport = b
                    showDialog(Dialog.ConfirmImport("${b.workouts.size} workouts, ${b.sessions.size} sessions, ${b.library.size} exercises. This replaces everything on this phone."))
                },
                { message("Import failed", it.message ?: "could not read the file") },
            )
        }
    }

    override fun confirmImport() {
        val b = pendingImport ?: return
        if (_ui.value.session != null) return message("Workout running", "Finish or discard the current workout before importing.")
        pendingImport = null
        viewModelScope.launch {
            val r = runCatching { repo.importData(b); prefs.update(b.settings.copy(setupDone = true)) }
            r.fold({ message("Import done", "Backup restored.") }, { message("Import failed", it.message ?: "database error") })
        }
    }
}

internal fun readCapped(stream: java.io.InputStream, max: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val n = stream.read(buf)
        if (n < 0) break
        total += n
        if (total > max) return null
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
