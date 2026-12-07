package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Recovery.HOUR_MS
import com.oni3xe.oniganic.data.RecoveryLevel
import com.oni3xe.oniganic.data.SessionSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecoveryTest {
    private val now = 1_800_000_000_000L

    private fun set(muscle: String, group: String, hoursAgo: Double) = SessionSet(
        sessionId = 1, templateExerciseId = null, exerciseName = "x", group = group, mainMuscle = muscle,
        setIndex = 0, reps = 10, weightKg = 50.0, doneAt = now - (hoursAgo * HOUR_MS).toLong(),
    )

    @Test fun fractionIsTimeSinceOver48h() {
        assertEquals(0f, Recovery.fraction(now, now), 0f)
        assertEquals(0.5f, Recovery.fraction(now - 24 * HOUR_MS, now), 1e-6f)
        assertEquals(0.25f, Recovery.fraction(now - 12 * HOUR_MS, now), 1e-6f)
        assertEquals(1f, Recovery.fraction(now - 48 * HOUR_MS, now), 0f)
        assertEquals(1f, Recovery.fraction(now - 100 * HOUR_MS, now), 0f)
        assertEquals(1f, Recovery.fraction(null, now), 0f)
        // Clock skew: a set "in the future" is just trained.
        assertEquals(0f, Recovery.fraction(now + HOUR_MS, now), 0f)
    }

    @Test fun colourBands() {
        assertEquals(RecoveryLevel.RED, Recovery.level(Recovery.fraction(now - 1 * HOUR_MS, now)))
        assertEquals(RecoveryLevel.RED, Recovery.level(Recovery.fraction(now - 16 * HOUR_MS, now)))
        assertEquals(RecoveryLevel.YELLOW, Recovery.level(Recovery.fraction(now - 24 * HOUR_MS, now)))
        assertEquals(RecoveryLevel.YELLOW, Recovery.level(Recovery.fraction(now - 36 * HOUR_MS, now)))
        assertEquals(RecoveryLevel.GREEN, Recovery.level(Recovery.fraction(now - 44 * HOUR_MS, now)))
        assertEquals(RecoveryLevel.GREEN, Recovery.level(Recovery.fraction(null, now)))
    }

    @Test fun hoursLeftRoundsUp() {
        assertEquals(48, Recovery.hoursLeft(now, now))
        assertEquals(24, Recovery.hoursLeft(now - 24 * HOUR_MS, now))
        assertEquals(1, Recovery.hoursLeft(now - 47 * HOUR_MS - 1, now))
        assertEquals(0, Recovery.hoursLeft(now - 49 * HOUR_MS, now))
        assertEquals(0, Recovery.hoursLeft(null, now))
    }

    @Test fun onlyTheMainMuscleCountsAndLatestSetWins() {
        val sets = listOf(
            set("Upper chest", "CHEST", 30.0),
            set("Mid chest", "CHEST", 2.0),
            set("Triceps", "CHEST", 1.0), // stored under Chest, but main muscle is an arm muscle
            set("Quadriceps", "LEGS", 50.0),
        )
        val r = Recovery.compute(sets, now).associateBy { it.group }
        assertEquals(now - 2 * HOUR_MS, r[BodyGroup.CHEST]!!.lastTrainedAt)
        assertEquals(now - HOUR_MS, r[BodyGroup.ARMS]!!.lastTrainedAt)
        assertEquals(RecoveryLevel.GREEN, r[BodyGroup.LEGS]!!.level)
        assertNull(r[BodyGroup.BACK]!!.lastTrainedAt)
        assertEquals(1f, r[BodyGroup.BACK]!!.fraction, 0f)
        assertEquals(6, r.size)
    }

    @Test fun unknownMuscleFallsBackToStoredGroup() {
        val r = Recovery.compute(listOf(set("Neck", "SHOULDERS", 3.0)), now).associateBy { it.group }
        val neck = r[BodyGroup.SHOULDERS]!!.muscles.first { it.muscle == "Neck" }
        assertEquals(RecoveryLevel.RED, neck.level)
        assertEquals(4, r[BodyGroup.SHOULDERS]!!.muscles.size)
    }

    @Test fun groupIsTheAverageOfItsMuscles() {
        val r = Recovery.compute(listOf(set("Biceps", "ARMS", 0.0), set("Triceps", "ARMS", 24.0)), now).associateBy { it.group }
        val arms = r[BodyGroup.ARMS]!!
        // 3 arm muscles: 0, 0.5 and Forearms untrained (1).
        assertEquals((0f + 0.5f + 1f) / 3f, arms.fraction, 1e-5f)
        assertEquals(RecoveryLevel.RED, arms.muscles.first { it.muscle == "Biceps" }.level)
    }

    @Test fun fullRecoveryTimeIsASetting() {
        val s = listOf(set("Calves", "LEGS", 24.0))
        val calf24 = Recovery.compute(s, now, 24 * HOUR_MS).first { it.group == BodyGroup.LEGS }.muscles.first { it.muscle == "Calves" }
        val calf72 = Recovery.compute(s, now, 72 * HOUR_MS).first { it.group == BodyGroup.LEGS }.muscles.first { it.muscle == "Calves" }
        assertEquals(1f, calf24.fraction, 0f)
        assertEquals(1f / 3f, calf72.fraction, 1e-5f)
        assertEquals(48, Recovery.hoursLeft(now - 24 * HOUR_MS, now, 72 * HOUR_MS))
    }
}
