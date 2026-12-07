package com.oni3xe.oniganic

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.OniDb
import com.oni3xe.oniganic.data.Repo
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Templates
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.ui.sessionItems
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TemplateTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), OniDb::class.java)
        .addCallback(OniDb.seed).allowMainThreadQueries().build()
    private var clock = 1_000L
    private val repo = Repo(db) { clock }

    @After fun close() = db.close()

    private fun ex(name: String, group: BodyGroup, main: String, sets: Int) =
        WorkoutExercise(workoutId = 0, position = 0, group = group.name, name = name, mainMuscle = main, secondaryMuscle = null, sets = sets, reps = 10, weightKg = 40.0)

    @Test fun withExtraSetOnlyTouchesThatExercise() {
        val list = listOf(ex("A", BodyGroup.CHEST, "Mid chest", 3).copy(id = 1), ex("B", BodyGroup.ARMS, "Biceps", 4).copy(id = 2))
        val out = Templates.withExtraSet(list, 2)
        assertEquals(listOf(3, 5), out.map { it.sets })
        assertEquals(list, Templates.withExtraSet(list, 99))
        assertEquals(8, Templates.totalSets(out) - 0)
    }

    @Test fun addSetUpdatesTheSavedTemplate() = runTest {
        val wid = repo.saveWorkout(null, "Push", listOf(ex("Bench press", BodyGroup.CHEST, "Mid chest", 3), ex("Dips", BodyGroup.ARMS, "Triceps", 2)))
        val saved = db.workouts().exercisesOf(wid)
        val bench = saved.first { it.name == "Bench press" }
        val updated = repo.addSetToTemplate(bench.id)!!
        assertEquals(4, updated.sets)
        val after = db.workouts().exercisesOf(wid)
        assertEquals(4, after.first { it.name == "Bench press" }.sets)
        assertEquals(2, after.first { it.name == "Dips" }.sets)
        assertNull(repo.addSetToTemplate(12345))
    }

    @Test fun savingAWorkoutRemembersExerciseNames() = runTest {
        repo.saveWorkout(null, "Legs", listOf(ex("Back squat", BodyGroup.LEGS, "Quadriceps", 5)))
        val lib = repo.library.first()
        assertEquals(listOf("Back squat"), lib.map { it.name })
        assertEquals("Quadriceps", lib[0].mainMuscle)
        // Same name, other case: one entry.
        repo.remember("back SQUAT", BodyGroup.LEGS.name, "Glutes", null)
        assertEquals(1, repo.library.first().size)
    }

    @Test fun muscleTableIsSeeded() = runTest {
        val m = repo.muscles.first()
        assertEquals(MuscleCatalog.byGroup, m)
        assertEquals(MuscleCatalog.all.size, db.library().muscles().first().size)
    }

    @Test fun deleteOneHistoryEntryAndNukeKeepsRunningWorkout() = runTest {
        val wid = repo.saveWorkout(null, "Push", listOf(ex("Bench press", BodyGroup.CHEST, "Mid chest", 2)))
        val ids = (1..3).map {
            val (ses, t) = repo.startSession(wid)!!
            repo.logSet(SessionSet(sessionId = ses.id, templateExerciseId = t[0].id, exerciseName = "Bench press", group = "CHEST",
                mainMuscle = "Mid chest", setIndex = 0, reps = 8, weightKg = 60.0, doneAt = clock))
            assertTrue(repo.finishSession(ses.id))
            ses.id
        }
        repo.deleteHistory(ids[1])
        assertEquals(listOf(ids[0], ids[2]).toSet(), repo.history.first().map { it.session.id }.toSet())
        val (running, _) = repo.startSession(wid)!!
        repo.nukeHistory()
        assertEquals(0, repo.history.first().size)
        assertEquals(running.id, repo.activeSession()!!.first.id)
        assertEquals(1, db.workouts().workouts().first().size) // templates stay
    }

    @Test fun sessionFlowLogsResumesAndFinishes() = runTest {
        val wid = repo.saveWorkout(null, "Push", listOf(ex("Bench press", BodyGroup.CHEST, "Mid chest", 2)))
        val (ses, template) = repo.startSession(wid)!!
        clock = 5_000
        repo.logSet(SessionSet(sessionId = ses.id, templateExerciseId = template[0].id, exerciseName = "Bench press", group = "CHEST",
            mainMuscle = "Mid chest", setIndex = 0, reps = 8, weightKg = 62.5, doneAt = clock))
        val (active, t2, logged) = repo.activeSession()!!
        assertEquals(ses.id, active.id)
        val items = sessionItems(t2, logged)
        assertEquals(1, items[0].logged.size)
        assertEquals(8, items[0].nextReps) // next set starts from the last logged values
        assertEquals(62.5, items[0].nextWeightKg, 0.0)
        assertFalse(items[0].done)
        assertTrue(repo.finishSession(ses.id))
        assertNull(repo.activeSession())
        assertEquals(1, repo.history.first().size)
    }

    @Test fun finishingAnEmptySessionDropsIt() = runTest {
        val wid = repo.saveWorkout(null, "Push", listOf(ex("Bench press", BodyGroup.CHEST, "Mid chest", 2)))
        val (ses, _) = repo.startSession(wid)!!
        assertFalse(repo.finishSession(ses.id))
        assertEquals(0, repo.history.first().size)
    }

    @Test fun suggestionsPreferTheGroupAndPrefix() {
        val lib = listOf(
            ExerciseEntry("incline press", "Incline press", "CHEST", "Upper chest", null, 3),
            ExerciseEntry("press down", "Press down", "ARMS", "Triceps", null, 9),
            ExerciseEntry("bench press", "Bench press", "CHEST", "Mid chest", null, 5),
        )
        assertEquals(listOf("Bench press", "Incline press", "Press down"), Templates.suggest(lib, "pre", BodyGroup.CHEST).map { it.name })
        assertEquals(listOf("Press down", "Bench press", "Incline press"), Templates.suggest(lib, "press", BodyGroup.ARMS).map { it.name })
        assertTrue(Templates.suggest(lib, "Bench press", BodyGroup.CHEST).none { it.name == "Bench press" })
    }

    @Test fun retiredMusclesAreRemappedInStoredData() = runTest {
        val w = db.openHelper.writableDatabase
        w.execSQL("INSERT INTO muscles(name, groupName, position) VALUES ('Teres major', 'BACK', 9)")
        val wid = repo.saveWorkout(null, "Old", listOf(
            ex("Hammer curl", BodyGroup.ARMS, "Brachialis", 3).copy(secondaryMuscle = "Biceps"),
            ex("Leg extension", BodyGroup.LEGS, "outer quads", 3).copy(secondaryMuscle = "Inner quads"),
        ))
        OniDb.remapRetired(w)
        val saved = db.workouts().exercisesOf(wid)
        assertEquals("Biceps", saved[0].mainMuscle)
        assertNull(saved[0].secondaryMuscle)
        assertEquals("Quadriceps", saved[1].mainMuscle)
        assertNull(saved[1].secondaryMuscle)
        val muscles = db.library().muscles().first().map { it.name }
        assertFalse("Teres major" in muscles)
        assertTrue(db.library().exercises().first().none { it.mainMuscle == "Brachialis" })
    }
}
