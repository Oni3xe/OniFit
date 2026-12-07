package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.DefaultTemplate
import com.oni3xe.oniganic.data.Heatmap
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.MuscleComplexity.FULL
import com.oni3xe.oniganic.data.MuscleComplexity.SIMPLE
import com.oni3xe.oniganic.data.MuscleNaming
import com.oni3xe.oniganic.data.MuscleView
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Recovery.HOUR_MS
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplexityTest {
    private val now = 1_000L * HOUR_MS
    private fun set(muscle: String, group: String, hoursAgo: Double, reps: Int = 10) = SessionSet(
        sessionId = 1, templateExerciseId = null, exerciseName = "x", group = group, mainMuscle = muscle,
        setIndex = 0, reps = reps, weightKg = 0.0, doneAt = now - (hoursAgo * HOUR_MS).toLong(),
    )

    @Test fun simpleListIsTheBigMuscles() {
        val s = MuscleCatalog.pickerFor(SIMPLE)
        assertEquals(listOf("Chest"), s[BodyGroup.CHEST])
        assertEquals(listOf("Quadriceps", "Hamstrings", "Abductors", "Adductors"), s[BodyGroup.LEGS])
        assertEquals(listOf("Trapezius", "Latissimus dorsi", "Erector spinae"), s[BodyGroup.BACK])
        assertEquals(listOf("Front deltoid", "Rear deltoid"), s[BodyGroup.SHOULDERS])
        assertEquals(listOf("Biceps", "Triceps"), s[BodyGroup.ARMS])
        assertEquals(MuscleCatalog.byGroup[BodyGroup.ABS], s[BodyGroup.ABS])
        assertEquals(SIMPLE, Settings().complexity)
    }

    @Test fun fullOffersGroupLevelAndGranular() {
        val f = MuscleCatalog.pickerFor(FULL)
        assertEquals(listOf("Chest", "Upper chest", "Mid chest", "Lower chest"), f[BodyGroup.CHEST])
        assertEquals(BodyGroup.CHEST, MuscleCatalog.groupOf("chest"))
        assertEquals("Pectoralis major", MuscleCatalog.label("Chest", MuscleNaming.SCIENTIFIC))
        // Every simple muscle is offered in Full too, so switching modes never strands a pick.
        MuscleCatalog.simpleByGroup.forEach { (g, list) -> assertTrue(f.getValue(g).containsAll(list)) }
    }

    @Test fun rollUpAndExpand() {
        assertEquals("Chest", MuscleCatalog.simpleOf("Upper chest"))
        assertEquals("Front deltoid", MuscleCatalog.simpleOf("Side deltoid"))
        assertEquals("Trapezius", MuscleCatalog.simpleOf("Rhomboids"))
        assertNull(MuscleCatalog.simpleOf("Calves"))
        assertNull(MuscleCatalog.simpleOf("Forearms"))
        assertEquals("My custom", MuscleCatalog.simpleOf("My custom"))
        assertEquals(listOf("Upper chest", "Mid chest", "Lower chest"), MuscleCatalog.expand("chest"))
        assertEquals(listOf("Chest"), MuscleView.panelRows(listOf("Upper chest"), SIMPLE))
        assertEquals(emptyList<String>(), MuscleView.panelRows(listOf("Calves"), SIMPLE))
    }

    @Test fun simpleChestSetLightsEveryChestPartInFull() {
        val r = Recovery.byMuscle(Recovery.compute(listOf(set("Chest", "CHEST", 0.0)), now, complexity = FULL))
        listOf("upper chest", "mid chest", "lower chest").forEach { assertEquals(0f, r.getValue(it).fraction, 0f) }
        assertNull(r["chest"])
    }

    @Test fun granularSetsRollUpInSimple() {
        val groups = Recovery.compute(listOf(set("Upper chest", "CHEST", 24.0), set("Mid chest", "CHEST", 12.0), set("Calves", "LEGS", 0.0)), now, complexity = SIMPLE)
        val r = Recovery.byMuscle(groups)
        assertEquals(0.25f, r.getValue("chest").fraction, 1e-5f) // latest of its parts wins
        assertEquals(listOf("Chest"), groups.first { it.group == BodyGroup.CHEST }.muscles.map { it.muscle })
        assertTrue(groups.first { it.group == BodyGroup.LEGS }.muscles.none { it.muscle == "Calves" })
    }

    @Test fun heatmapInBothModes() {
        val sets = listOf(set("Chest", "CHEST", 1.0, 30), set("Upper chest", "CHEST", 1.0, 10), set("Calves", "LEGS", 1.0, 60))
        val simple = Heatmap.compute(sets, SIMPLE)
        assertEquals(40, simple.repsByMuscle["Chest"])
        assertEquals(100, simple.totalReps)
        assertEquals(60, simple.sharePct(BodyGroup.LEGS))
        val full = Heatmap.compute(sets, FULL)
        assertEquals(40, full.repsByMuscle["Upper chest"])
        assertEquals(30, full.repsByMuscle["Lower chest"])
        assertEquals(100, full.totalReps)
    }

    @Test fun simpleTemplateUsesOnlySimpleMuscles() {
        val simple = MuscleCatalog.simpleByGroup.values.flatten()
        val days = DefaultTemplate.daysFor(SIMPLE)
        assertEquals(5, days.size)
        days.flatMap { it.second }.forEach { e ->
            assertTrue(e.name, e.mainMuscle in simple)
            assertTrue(e.name, e.secondaryMuscle == null || e.secondaryMuscle in simple)
            assertTrue(e.name, e.secondaryMuscle != e.mainMuscle)
        }
        assertTrue(days.flatMap { it.second }.none { it.name == "Standing calf raise" })
        assertEquals(DefaultTemplate.days, DefaultTemplate.daysFor(FULL))
    }
}
