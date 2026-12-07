package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.Heatmap
import com.oni3xe.oniganic.data.SessionSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapTest {
    private fun set(muscle: String, group: String, reps: Int) =
        SessionSet(sessionId = 1, templateExerciseId = null, exerciseName = "x", group = group, mainMuscle = muscle, setIndex = 0, reps = reps, weightKg = 0.0, doneAt = 0)

    @Test fun relativeIsRankAndMinMaxAndZeroStaysRed() {
        val h = Heatmap.relative(mapOf("a" to 0, "b" to 10, "c" to 20, "d" to 1000))
        assertEquals(0f, h.getValue("a"), 0f)
        assertEquals(1f, h.getValue("d"), 0f)
        assertTrue(h.getValue("b") < h.getValue("c"))
        // Rank keeps the middle muscles off pure red even next to a huge one.
        assertTrue(h.getValue("c") > 0.3f)
    }

    @Test fun tiesShareTheHeat() {
        val h = Heatmap.relative(mapOf("a" to 5, "b" to 5, "c" to 10))
        assertEquals(h.getValue("a"), h.getValue("b"), 0f)
        val all = Heatmap.relative(mapOf("a" to 7, "b" to 7))
        assertEquals(1f, all.getValue("a"), 0f)
    }

    @Test fun repsPerMainMuscleAndGroupShare() {
        val m = Heatmap.compute(listOf(set("Mid chest", "CHEST", 30), set("mid chest", "CHEST", 10), set("Biceps", "ARMS", 60), set("Neck", "SHOULDERS", 0)))
        assertEquals(40, m.repsByMuscle["Mid chest"])
        assertEquals(100, m.totalReps)
        assertEquals(40, m.sharePct(BodyGroup.CHEST))
        assertEquals(60, m.sharePct(BodyGroup.ARMS))
        assertEquals(1f, m.heatOf("biceps"), 0f)
        assertEquals(0f, m.heatOf("Calves"), 0f)
        assertTrue(m.heatOf("Mid chest") in 0.01f..0.99f)
        assertEquals(1f, m.groupHeat.getValue(BodyGroup.ARMS), 0f)
        assertEquals(0f, m.groupHeat.getValue(BodyGroup.LEGS), 0f)
    }

    @Test fun emptyHistory() {
        val m = Heatmap.compute(emptyList())
        assertTrue(m.empty)
        assertEquals(0, m.sharePct(BodyGroup.CHEST))
    }
}
