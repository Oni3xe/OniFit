package com.oni3xe.oniganic

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.DefaultTemplate
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.MuscleComplexity
import com.oni3xe.oniganic.data.OniDb
import com.oni3xe.oniganic.data.Repo
import com.oni3xe.oniganic.data.SeedNames
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.WorkoutExercise
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class SeedNamesTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), OniDb::class.java)
        .addCallback(OniDb.seed).allowMainThreadQueries().build()
    private val repo = Repo(db) { 1_000L }

    @After fun close() = db.close()

    private fun migrate() = OniDb.MIGRATION_1_2.migrate(db.openHelper.writableDatabase)

    @Test fun everySeedNameSaysItsMuscleAndOldNamesAreGone() {
        val names = DefaultTemplate.days.flatMap { it.second }.map { it.name }.toSet()
        SeedNames.renames.forEach { (old, new) ->
            assertTrue("$new is seeded", new in names)
            assertFalse("$old is no longer seeded", old in names)
            assertTrue("$new is longer than $old", new.length > old.length)
        }
        assertTrue("Triceps rope pushdown" in names)
        assertEquals(22, SeedNames.renames.size)
        assertEquals(SeedNames.renames.size, SeedNames.renames.map { it.second }.toSet().size)
    }

    @Test fun freshInstallSeedsTheNewNames() = runTest {
        repo.loadDefaultTemplate(MuscleComplexity.SIMPLE)
        val lib = repo.library.first().map { it.name }
        assertTrue("Triceps rope pushdown" in lib)
        assertFalse("Rope pushdown" in lib)
    }

    private suspend fun oldInstall(): Long {
        val w = db.workouts()
        val wid = w.saveWorkout(
            null, "Day 1", 1,
            listOf(
                WorkoutExercise(workoutId = 0, position = 0, group = "ARMS", name = "Rope pushdown", mainMuscle = "Triceps", secondaryMuscle = null, sets = 3, reps = 12, weightKg = 20.0),
                // Same name, different muscles: the user's own exercise, not the seeded one.
                WorkoutExercise(workoutId = 0, position = 1, group = "BACK", name = "Face pull", mainMuscle = "Trapezius", secondaryMuscle = null, sets = 3, reps = 15, weightKg = 20.0),
                WorkoutExercise(workoutId = 0, position = 2, group = "BACK", name = "Lat pulldown", mainMuscle = "Latissimus dorsi", secondaryMuscle = "Biceps", sets = 3, reps = 10, weightKg = 40.0),
            ),
        )
        val l = db.library()
        l.upsert(ExerciseEntry("rope pushdown", "Rope pushdown", "ARMS", "Triceps", null, 5))
        l.upsert(ExerciseEntry("face pull", "Face pull", "BACK", "Trapezius", null, 4))
        l.upsert(ExerciseEntry("lat pulldown", "Lat pulldown", "BACK", "Latissimus dorsi", "Biceps", 3))
        val sid = db.sessions().insertSession(Session(workoutId = wid, workoutName = "Day 1", startedAt = 10, finishedAt = 20))
        val tid = w.exercisesOf(wid).first().id
        db.sessions().insertSet(SessionSet(sessionId = sid, templateExerciseId = tid, exerciseName = "Rope pushdown", group = "ARMS", mainMuscle = "Triceps", setIndex = 0, reps = 12, weightKg = 20.0, doneAt = 15))
        return wid
    }

    @Test fun migrationRenamesUntouchedSeededEntriesAndKeepsHistoryLinked() = runTest {
        val wid = oldInstall()
        val before = db.workouts().exercisesOf(wid).map { it.id }
        migrate()
        val ex = db.workouts().exercisesOf(wid)
        assertEquals(before, ex.map { it.id })
        assertEquals(listOf("Triceps rope pushdown", "Face pull", "Lat pulldown"), ex.map { it.name })
        val lib = repo.library.first().associateBy { it.key }
        assertEquals("Triceps rope pushdown", lib["triceps rope pushdown"]?.name)
        assertEquals(5L, lib["triceps rope pushdown"]?.lastUsed)
        assertNull(lib["rope pushdown"])
        assertNotNull(lib["face pull"])
        assertNotNull(lib["lat pulldown"])
        val sets = db.sessions().setsOf(db.sessions().active()?.id ?: 1L)
        val hist = repo.history.first().single()
        assertEquals("Triceps rope pushdown", hist.sets.single().exerciseName)
        assertEquals(ex.first().id, hist.sets.single().templateExerciseId)
        assertTrue(sets.isEmpty() || sets.size == 1)
    }

    @Test fun migrationIsIdempotentAndDoesNotDuplicate() = runTest {
        oldInstall()
        // The new name is already in the library (e.g. the user re-ran setup): the old entry is dropped, not duplicated.
        db.library().upsert(ExerciseEntry("triceps rope pushdown", "Triceps rope pushdown", "ARMS", "Triceps", null, 9))
        migrate(); migrate()
        val names = repo.library.first().map { it.name }
        assertEquals(1, names.count { it.equals("Triceps rope pushdown", ignoreCase = true) })
        assertFalse(names.any { it == "Rope pushdown" })
        assertEquals(3, names.size)
        assertEquals(9L, repo.library.first().first { it.key == "triceps rope pushdown" }.lastUsed)
    }

    @Test fun simpleMuscleSeedEntriesAreRenamedToo() = runTest {
        // Simple mode stored the Simple muscle for Rhomboids (Trapezius): still the seeded exercise.
        val simple = com.oni3xe.oniganic.data.MuscleCatalog.simpleOf("Rhomboids")!!
        db.library().upsert(ExerciseEntry("seated cable row", "Seated cable row", "BACK", simple, "Biceps", 1))
        migrate()
        assertEquals("Back seated cable row", repo.library.first().single { it.key == "back seated cable row" }.name)
    }

    @Test fun renamingASavedExerciseFollowsIntoWorkoutsAndHistory() = runTest {
        val wid = oldInstall()
        assertTrue(repo.renameLibraryEntry("face pull", "Rear delt face pull"))
        val lib = repo.library.first().map { it.key }
        assertTrue("rear delt face pull" in lib && "face pull" !in lib)
        assertEquals("Rear delt face pull", db.workouts().exercisesOf(wid)[1].name)
        // Colliding or blank names are refused and change nothing.
        assertFalse(repo.renameLibraryEntry("rear delt face pull", "lat PULLDOWN"))
        assertFalse(repo.renameLibraryEntry("rear delt face pull", "   "))
        assertTrue("rear delt face pull" in repo.library.first().map { it.key })
        // A case-only change is allowed.
        assertTrue(repo.renameLibraryEntry("lat pulldown", "Lat Pulldown"))
        assertEquals("Lat Pulldown", repo.library.first().first { it.key == "lat pulldown" }.name)
        // History rows keep pointing at their template exercise and are renamed with it.
        assertTrue(repo.renameLibraryEntry("rope pushdown", "Cable pushdown"))
        val h = repo.history.first().single().sets.single()
        assertEquals("Cable pushdown", h.exerciseName)
        assertEquals(db.workouts().exercisesOf(wid).first().id, h.templateExerciseId)
    }
}
