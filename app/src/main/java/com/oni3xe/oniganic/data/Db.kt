package com.oni3xe.oniganic.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** A saved workout template. */
@Entity(tableName = "workouts")
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/** One exercise of a template. Weight is stored in kg; the UI converts. */
@Entity(
    tableName = "workout_exercises",
    foreignKeys = [ForeignKey(entity = Workout::class, parentColumns = ["id"], childColumns = ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutId")],
)
data class WorkoutExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val position: Int,
    @ColumnInfo(name = "groupName") val group: String,
    val name: String,
    val mainMuscle: String,
    val secondaryMuscle: String?,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
)

/** Saved exercise name for fast re-selection (the exercise library). Keyed by the lower-cased name. */
@Entity(tableName = "exercises")
data class ExerciseEntry(
    @PrimaryKey val key: String,
    val name: String,
    @ColumnInfo(name = "groupName") val group: String,
    val mainMuscle: String,
    val secondaryMuscle: String?,
    val lastUsed: Long,
)

/** Seeded muscle database (see [MuscleCatalog]). */
@Entity(tableName = "muscles")
data class Muscle(
    @PrimaryKey val name: String,
    @ColumnInfo(name = "groupName") val group: String,
    val position: Int,
)

/** A workout run. finishedAt == null means it is still in progress. */
@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long?,
    val workoutName: String,
    val startedAt: Long,
    val finishedAt: Long?,
)

/** One completed set. [group] is the group of the main muscle (what recovery counts). */
@Entity(
    tableName = "session_sets",
    foreignKeys = [ForeignKey(entity = Session::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class SessionSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val templateExerciseId: Long?,
    val exerciseName: String,
    @ColumnInfo(name = "groupName") val group: String,
    val mainMuscle: String,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double,
    val doneAt: Long,
)

data class WorkoutFull(val workout: Workout, val exercises: List<WorkoutExercise>)

data class SessionFull(val session: Session, val sets: List<SessionSet>)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY createdAt DESC, id DESC")
    fun workouts(): Flow<List<Workout>>

    @Query("SELECT * FROM workout_exercises ORDER BY workoutId, position")
    fun allExercises(): Flow<List<WorkoutExercise>>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workout(id: Long): Workout?

    @Query("SELECT * FROM workout_exercises WHERE workoutId = :workoutId ORDER BY position")
    suspend fun exercisesOf(workoutId: Long): List<WorkoutExercise>

    @Insert
    suspend fun insertWorkout(w: Workout): Long

    @Update
    suspend fun updateWorkout(w: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Insert
    suspend fun insertExercises(e: List<WorkoutExercise>)

    @Update
    suspend fun updateExercise(e: WorkoutExercise)

    @Query("DELETE FROM workout_exercises WHERE workoutId = :workoutId")
    suspend fun clearExercises(workoutId: Long)

    @Query("SELECT * FROM workout_exercises WHERE id = :id")
    suspend fun exercise(id: Long): WorkoutExercise?

    /** Replace a template's name and exercises in one transaction; returns the workout id. */
    @Transaction
    suspend fun saveWorkout(id: Long?, name: String, createdAt: Long, exercises: List<WorkoutExercise>): Long {
        val wid = if (id == null) insertWorkout(Workout(name = name, createdAt = createdAt)) else {
            val old = workout(id)
            updateWorkout(Workout(id, name, old?.createdAt ?: createdAt)); clearExercises(id); id
        }
        insertExercises(exercises.mapIndexed { i, e -> e.copy(id = 0, workoutId = wid, position = i) })
        return wid
    }
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM exercises ORDER BY lastUsed DESC, name")
    fun exercises(): Flow<List<ExerciseEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: ExerciseEntry)

    @Query("DELETE FROM exercises WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT * FROM exercises WHERE `key` = :key")
    suspend fun entry(key: String): ExerciseEntry?

    /** Rename follows into the workout templates and the history rows, so stats stay one series per exercise. */
    @Query("UPDATE workout_exercises SET name = :new WHERE name = :old COLLATE NOCASE")
    suspend fun renameInWorkouts(old: String, new: String)

    @Query("UPDATE session_sets SET exerciseName = :new WHERE exerciseName = :old COLLATE NOCASE")
    suspend fun renameInHistory(old: String, new: String)

    @Query("SELECT * FROM muscles ORDER BY groupName, position")
    fun muscles(): Flow<List<Muscle>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMuscles(m: List<Muscle>)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun finished(): Flow<List<Session>>

    @Query("SELECT session_sets.* FROM session_sets JOIN sessions ON sessions.id = session_sets.sessionId WHERE sessions.finishedAt IS NOT NULL ORDER BY session_sets.doneAt")
    fun finishedSets(): Flow<List<SessionSet>>

    @Query("SELECT * FROM sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): Session?

    @Query("SELECT * FROM session_sets WHERE sessionId = :sessionId ORDER BY doneAt")
    suspend fun setsOf(sessionId: Long): List<SessionSet>

    @Insert
    suspend fun insertSession(s: Session): Long

    @Insert
    suspend fun insertSet(s: SessionSet): Long

    @Update
    suspend fun updateSet(s: SessionSet)

    @Query("UPDATE sessions SET finishedAt = :at WHERE id = :id")
    suspend fun finish(id: Long, at: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    /** Every finished session (their sets cascade); a running workout is kept. */
    @Query("DELETE FROM sessions WHERE finishedAt IS NOT NULL")
    suspend fun deleteFinished()
}

@Database(entities = [Workout::class, WorkoutExercise::class, ExerciseEntry::class, Muscle::class, Session::class, SessionSet::class, CardioSession::class], version = 3, exportSchema = true)
abstract class OniDb : RoomDatabase() {
    abstract fun workouts(): WorkoutDao
    abstract fun library(): LibraryDao
    abstract fun sessions(): SessionDao
    abstract fun cardio(): CardioDao

    /** Wipe everything except the muscle seed (used by backup import). */
    suspend fun clearUserData() = withTransaction {
        val w = openHelper.writableDatabase
        listOf("session_sets", "sessions", "workout_exercises", "workouts", "exercises", "cardio_sessions").forEach { w.execSQL("DELETE FROM $it") }
    }

    companion object {
        /** Seeds the muscle table on create, and tops it up on open (new catalog muscles, new positions). */
        val seed = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = fill(db)
            override fun onOpen(db: SupportSQLiteDatabase) = fill(db)

            private fun fill(db: SupportSQLiteDatabase) {
                remapRetired(db)
                MuscleCatalog.all.forEach { m ->
                    db.execSQL("INSERT OR REPLACE INTO muscles(name, groupName, position) VALUES (?, ?, ?)", arrayOf<Any>(m.name, m.group, m.position))
                }
            }
        }

        /**
         * Rewrites merged/removed muscle names (MuscleCatalog.retired) to their replacement in every
         * stored row and drops them from the muscle table. Data only, no schema change; idempotent,
         * so it runs on every open. A secondary muscle that now equals the main one is cleared.
         */
        fun remapRetired(db: SupportSQLiteDatabase) {
            val cols = listOf("workout_exercises" to "mainMuscle", "workout_exercises" to "secondaryMuscle", "exercises" to "mainMuscle", "exercises" to "secondaryMuscle", "session_sets" to "mainMuscle")
            MuscleCatalog.retired.forEach { (old, new) ->
                cols.forEach { (t, c) -> db.execSQL("UPDATE $t SET $c = ? WHERE $c = ? COLLATE NOCASE", arrayOf<Any>(new, old)) }
                db.execSQL("DELETE FROM muscles WHERE name = ? COLLATE NOCASE", arrayOf<Any>(old))
            }
            listOf("workout_exercises", "exercises").forEach { t ->
                db.execSQL("UPDATE $t SET secondaryMuscle = NULL WHERE secondaryMuscle = mainMuscle COLLATE NOCASE")
            }
        }

        /**
         * 1 -> 2: no table changes. The preloaded exercises now carry their muscle in the name
         * ([SeedNames]); untouched seeded entries are renamed in place.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                remapRetired(db)
                SeedNames.renameUntouched(db)
            }
        }

        /** 2 -> 3: adds the cardio log table; nothing else changes. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cardio_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, `durationSec` INTEGER NOT NULL, `distanceM` REAL NOT NULL, `calories` INTEGER NOT NULL, `notes` TEXT NOT NULL)",
                )
            }
        }

        @Volatile private var instance: OniDb? = null

        fun get(context: Context): OniDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, OniDb::class.java, "oniganic.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(seed)
                .build().also { instance = it }
        }
    }
}
