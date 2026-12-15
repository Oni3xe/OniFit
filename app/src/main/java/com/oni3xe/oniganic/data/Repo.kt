package com.oni3xe.oniganic.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import androidx.room.withTransaction

/** All database work behind the view model. Weights are kg. */
class Repo(private val db: OniDb, private val clock: () -> Long = System::currentTimeMillis) {
    private val w = db.workouts()
    private val l = db.library()
    private val s = db.sessions()
    private val c = db.cardio()

    val workouts: Flow<List<WorkoutFull>> = combine(w.workouts(), w.allExercises()) { ws, es ->
        val by = es.groupBy { it.workoutId }
        ws.map { WorkoutFull(it, by[it.id].orEmpty().sortedBy { e -> e.position }) }
    }

    val history: Flow<List<SessionFull>> = combine(s.finished(), s.finishedSets()) { ss, sets ->
        val by = sets.groupBy { it.sessionId }
        ss.map { SessionFull(it, by[it.id].orEmpty()) }
    }

    val library: Flow<List<ExerciseEntry>> = l.exercises()

    val cardio: Flow<List<CardioSession>> = c.all()

    /** Logs one cardio session; values are clamped to sane ranges. Returns the saved row. */
    suspend fun logCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String): CardioSession {
        val row = clampCardio(type, startedAt, durationSec, distanceM, calories, notes)
        return row.copy(id = c.insert(row))
    }

    private fun clampCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) =
        CardioSession(
            type = type.name,
            startedAt = startedAt,
            durationSec = durationSec.coerceIn(1, Cardio.MAX_DURATION_SEC),
            distanceM = distanceM.coerceIn(0.0, Cardio.MAX_DISTANCE_KM * Cardio.M_PER_KM),
            calories = calories.coerceIn(0, Cardio.MAX_CALORIES),
            notes = notes.trim().take(Cardio.MAX_NOTES),
        )

    /** Replaces the fields of an existing cardio session (same clamping as [logCardio]). */
    suspend fun updateCardio(id: Long, type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {
        c.update(clampCardio(type, startedAt, durationSec, distanceM, calories, notes).copy(id = id))
    }

    suspend fun deleteCardio(id: Long) = c.delete(id)

    val muscles: Flow<Map<BodyGroup, List<String>>> = l.muscles().map { ms ->
        val by = ms.groupBy { BodyGroup.parse(it.group) }
        BodyGroup.entries.associateWith { g -> by[g].orEmpty().sortedBy { it.position }.map { it.name } }
    }

    /** Saves a template and remembers every exercise name (with its muscles) in the library. */
    suspend fun saveWorkout(id: Long?, name: String, exercises: List<WorkoutExercise>): Long {
        val now = clock()
        val wid = w.saveWorkout(id, name.trim(), now, exercises)
        exercises.forEach { remember(it.name, it.group, it.mainMuscle, it.secondaryMuscle, now) }
        return wid
    }

    /** Saves the default 5-day split (in day order) and adds its exercises to the library. */
    suspend fun loadDefaultTemplate(complexity: MuscleComplexity = MuscleComplexity.FULL) {
        val now = clock()
        DefaultTemplate.daysFor(complexity).forEachIndexed { i, (name, exercises) ->
            w.saveWorkout(null, name, now + i, exercises)
            exercises.forEach { remember(it.name, it.group, it.mainMuscle, it.secondaryMuscle, now) }
        }
    }

    suspend fun remember(name: String, group: String, main: String, secondary: String?, at: Long = clock()) {
        if (name.isBlank()) return
        l.upsert(ExerciseEntry(Templates.key(name), name.trim(), group, main, secondary, at))
    }

    suspend fun updateLibraryEntry(oldKey: String, e: ExerciseEntry) {
        if (oldKey != e.key) l.delete(oldKey)
        l.upsert(e)
    }

    suspend fun deleteLibraryEntry(key: String) = l.delete(key)

    /**
     * Renames a saved exercise (library entry, workout templates and history rows with that name).
     * False when the name is blank or another saved exercise already has it; a case-only change is allowed.
     */
    suspend fun renameLibraryEntry(key: String, newName: String): Boolean = db.withTransaction {
        val name = newName.trim()
        val e = l.entry(key) ?: return@withTransaction false
        val newKey = Templates.key(name)
        if (name.isEmpty() || (newKey != key && l.entry(newKey) != null)) return@withTransaction false
        if (name == e.name) return@withTransaction true
        l.renameInWorkouts(e.name, name)
        l.renameInHistory(e.name, name)
        if (newKey != key) l.delete(key)
        l.upsert(e.copy(key = newKey, name = name))
        true
    }

    suspend fun deleteWorkout(id: Long) = w.deleteWorkout(id)

    suspend fun startSession(workoutId: Long): Pair<Session, List<WorkoutExercise>>? {
        val wo = w.workout(workoutId) ?: return null
        val ex = w.exercisesOf(workoutId)
        val ses = Session(workoutId = workoutId, workoutName = wo.name, startedAt = clock(), finishedAt = null)
        return ses.copy(id = s.insertSession(ses)) to ex
    }

    /** The unfinished session (if any) with its template and logged sets, for resuming after a restart. */
    suspend fun activeSession(): Triple<Session, List<WorkoutExercise>, List<SessionSet>>? {
        val ses = s.active() ?: return null
        val ex = ses.workoutId?.let { w.exercisesOf(it) }.orEmpty()
        return Triple(ses, ex, s.setsOf(ses.id))
    }

    suspend fun logSet(set: SessionSet): SessionSet = set.copy(id = s.insertSet(set))

    suspend fun updateSet(set: SessionSet) = s.updateSet(set)

    /** "Add one more set?" yes: one more set on that exercise in the saved template. */
    suspend fun addSetToTemplate(exerciseId: Long): WorkoutExercise? {
        val e = w.exercise(exerciseId) ?: return null
        val updated = Templates.withExtraSet(w.exercisesOf(e.workoutId), exerciseId).first { it.id == exerciseId }
        w.updateExercise(updated)
        return updated
    }

    /** Finish: keeps the session in history when it has sets, drops it otherwise. Returns true when kept. */
    suspend fun finishSession(id: Long): Boolean {
        val sets = s.setsOf(id)
        return if (sets.isEmpty()) { s.deleteSession(id); false } else { s.finish(id, clock()); true }
    }

    suspend fun discardSession(id: Long) = s.deleteSession(id)

    /** Deletes one history entry (session and its sets). */
    suspend fun deleteHistory(id: Long) = s.deleteSession(id)

    /** Deletes all finished sessions; templates, library and settings stay. */
    suspend fun nukeHistory() = s.deleteFinished()

    suspend fun exportData(workouts: List<WorkoutFull>, library: List<ExerciseEntry>, history: List<SessionFull>, settings: Settings, cardio: List<CardioSession> = emptyList()): String =
        Backup.toJson(BackupData(workouts, library, history, settings, cardio), clock())

    /** Replaces all user data with [d] (the muscle seed stays). */
    suspend fun importData(d: BackupData) = db.withTransaction {
        db.clearUserData()
        d.workouts.forEach { wf -> w.saveWorkout(null, wf.workout.name, wf.workout.createdAt, wf.exercises) }
        d.library.forEach { l.upsert(it) }
        d.sessions.forEach { sf ->
            val id = s.insertSession(sf.session.copy(id = 0, workoutId = null))
            sf.sets.forEach { s.insertSet(it.copy(id = 0, sessionId = id)) }
        }
        d.cardio.forEach { c.insert(it.copy(id = 0)) }
        // Backups from before the exercise names carried their muscle.
        SeedNames.renameUntouched(db.openHelper.writableDatabase)
    }
}
