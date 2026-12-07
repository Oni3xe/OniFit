package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.DefaultTemplate
import com.oni3xe.oniganic.data.Insights
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Recovery.HOUR_MS
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Workout
import com.oni3xe.oniganic.data.WorkoutFull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private val now = 1_800_000_000_000L

    private fun session(id: Long, workoutId: Long, hoursAgo: Long, muscle: String) = SessionFull(
        Session(id, workoutId, "w$workoutId", now - hoursAgo * HOUR_MS - 3_600_000, now - hoursAgo * HOUR_MS),
        listOf(SessionSet(id * 10, id, null, "x", "CHEST", muscle, 0, 8, 50.0, now - hoursAgo * HOUR_MS)),
    )

    private val workouts = (1L..3L).map { WorkoutFull(Workout(it, "Day $it", createdAt = it), emptyList()) }

    @Test fun computedFromData() {
        val history = listOf(session(1, 1, 200, "Mid chest"), session(2, 2, 5, "Biceps"))
        val groups = Recovery.compute(history.flatMap { it.sets }, now)
        val i = Insights.compute(groups, history, workouts, now)
        assertEquals(5 * HOUR_MS, i.sinceLastMs)
        assertEquals("Day 3", i.nextSession)
        assertEquals(1, i.weekSets)
        assertEquals(6, i.totalGroups)
        val avg = groups.map { it.fraction }.average()
        assertEquals(Math.round((1 - avg) * 100).toInt(), i.avgLoadPct)
        assertEquals(groups.count { it.level == com.oni3xe.oniganic.data.RecoveryLevel.GREEN }, i.readyGroups)
    }

    @Test fun nextWrapsAndEmpty() {
        val i = Insights.compute(Recovery.compute(emptyList(), now), listOf(session(1, 3, 1, "Calves")), workouts, now)
        assertEquals("Day 1", i.nextSession)
        val none = Insights.compute(Recovery.compute(emptyList(), now), emptyList(), emptyList(), now)
        assertNull(none.sinceLastMs)
        assertNull(none.nextSession)
        assertEquals(0, none.avgLoadPct)
    }

    @Test fun span() {
        assertEquals("17M", Insights.span(17 * 60_000L))
        assertEquals("04H 05M", Insights.span(4 * HOUR_MS + 5 * 60_000L))
        assertEquals("2D 01H 00M", Insights.span(49 * HOUR_MS))
    }

    @Test fun defaultTemplateIsAFiveDaySplitOfCatalogMuscles() {
        assertEquals(5, DefaultTemplate.days.size)
        assertTrue(DefaultTemplate.days[3].first.contains("Legs"))
        DefaultTemplate.days.flatMap { it.second }.forEach { e ->
            assertEquals(e.name, MuscleCatalog.groupOf(e.mainMuscle)?.name, e.group)
            e.secondaryMuscle?.let { assertTrue(e.name, MuscleCatalog.canonical(it) != null) }
        }
    }
}
