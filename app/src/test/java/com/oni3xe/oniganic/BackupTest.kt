package com.oni3xe.oniganic

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oni3xe.oniganic.data.Backup
import com.oni3xe.oniganic.data.BackupData
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Settings
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.Workout
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.WorkoutFull
import com.oni3xe.oniganic.data.formatNumber
import com.oni3xe.oniganic.data.kgToUnit
import com.oni3xe.oniganic.data.unitToKg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class BackupTest {
    @Test fun roundTrip() {
        val d = BackupData(
            workouts = listOf(WorkoutFull(Workout(0, "Push", 10), listOf(
                WorkoutExercise(0, 0, 0, "CHEST", "Bench press", "Mid chest", "Triceps", 4, 8, 62.5),
                WorkoutExercise(0, 0, 1, "SHOULDERS", "Lateral raise", "Side deltoid", null, 3, 15, 8.0),
            ))),
            library = listOf(ExerciseEntry("bench press", "Bench press", "CHEST", "Mid chest", "Triceps", 99)),
            sessions = listOf(SessionFull(Session(0, null, "Push", 100, 200), listOf(SessionSet(0, 0, null, "Bench press", "CHEST", "Mid chest", 0, 8, 62.5, 150)))),
            settings = Settings(WeightUnit.LB, 120),
        )
        val back = Backup.fromJson(Backup.toJson(d, 1234))
        assertEquals(d.settings, back.settings)
        assertEquals(d.library, back.library)
        assertEquals(d.workouts.map { it.workout.name }, back.workouts.map { it.workout.name })
        assertEquals(d.workouts[0].exercises, back.workouts[0].exercises)
        assertEquals(d.sessions[0].session, back.sessions[0].session)
        assertEquals(d.sessions[0].sets, back.sessions[0].sets)
    }

    @Test fun rejectsForeignJson() {
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("{\"app\":\"Other\"}") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("not json") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("{\"app\":\"OniGanic\",\"format\":99}") }
    }

    @Test fun preRenameBackupsStillImport() {
        assertEquals("OniFit", org.json.JSONObject(Backup.toJson(BackupData(emptyList(), emptyList(), emptyList(), Settings()), 1)).getString("app"))
        val old = Backup.fromJson("{\"app\":\"OniGanic\",\"format\":1,\"settings\":{\"unit\":\"LB\"}}")
        assertEquals(WeightUnit.LB, old.settings.unit)
    }

    @Test fun unitsConvertBothWays() {
        assertEquals("135", formatNumber(kgToUnit(unitToKg(135.0, WeightUnit.LB), WeightUnit.LB)))
        assertEquals("61.2", formatNumber(unitToKg(135.0, WeightUnit.LB)))
        assertEquals("2.5", formatNumber(2.5))
        assertEquals(60.0, kgToUnit(60.0, WeightUnit.KG), 0.0)
    }
}
