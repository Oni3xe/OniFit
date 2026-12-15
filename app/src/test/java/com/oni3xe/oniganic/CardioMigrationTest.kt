package com.oni3xe.oniganic

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.OniDb
import com.oni3xe.oniganic.data.Repo
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A version-2 database (built from the exported schema) upgrades to 3 without losing workouts or history. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class CardioMigrationTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"

    private fun createV2() {
        val file = ctx.getDatabasePath(name).also { it.parentFile?.mkdirs(); it.delete() }
        val schema = JSONObject(File("schemas/com.oni3xe.oniganic.data.OniDb/2.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val idx = e.optJSONArray("indices") ?: continue
                for (j in 0 until idx.length()) db.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO workouts (id, name, createdAt) VALUES (1, 'Push day', 10)")
            db.execSQL("INSERT INTO sessions (id, workoutId, workoutName, startedAt, finishedAt) VALUES (5, 1, 'Push day', 100, 200)")
            db.execSQL(
                "INSERT INTO session_sets (sessionId, templateExerciseId, exerciseName, groupName, mainMuscle, setIndex, reps, weightKg, doneAt) " +
                    "VALUES (5, NULL, 'Bench press', 'CHEST', 'Chest', 0, 8, 60.0, 150)",
            )
            db.version = 2
        }
    }

    @Test fun migrate2To3KeepsDataAndAddsCardio() = runTest {
        createV2()
        val db = Room.databaseBuilder(ctx, OniDb::class.java, name)
            .addMigrations(OniDb.MIGRATION_1_2, OniDb.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = Repo(db, clock = { 1_000L })
            assertEquals(listOf("Push day"), repo.workouts.first().map { it.workout.name })
            val history = repo.history.first()
            assertEquals(1, history.size)
            assertEquals(8, history[0].sets.single().reps)
            assertTrue(repo.cardio.first().isEmpty())
            repo.logCardio(CardioType.WALK, 500, 1200, 2000.0, 90, "")
            assertEquals(1, repo.cardio.first().size)
        } finally {
            db.close()
            ctx.deleteDatabase(name)
        }
    }
}
