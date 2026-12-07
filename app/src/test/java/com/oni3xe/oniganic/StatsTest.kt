package com.oni3xe.oniganic

import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Stats
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val zone = ZoneOffset.UTC
    private fun day(d: Int, h: Int = 18) = LocalDate.of(2026, 11, d).atTime(h, 0).toInstant(zone).toEpochMilli()

    private fun session(id: Long, d: Int, finished: Boolean = true) = Session(id, 1, "Push", day(d), if (finished) day(d) + 3_600_000 else null)
    private fun set(sid: Long, name: String, muscle: String, group: String, reps: Int, kg: Double) =
        SessionSet(0, sid, null, name, group, muscle, 0, reps, kg, day(1))

    @Test fun totalsMaxesAndStreaks() {
        val sessions = listOf(session(1, 26), session(2, 27), session(3, 28), session(4, 30), session(5, 30, finished = false))
        val sets = listOf(
            set(1, "Bench press", "Mid chest", "CHEST", 10, 60.0),
            set(1, "Bench press", "Mid chest", "CHEST", 8, 70.0),
            set(2, "Squat", "Quadriceps", "LEGS", 5, 100.0),
            set(3, "Curl", "Biceps", "ARMS", 12, 15.0),
            set(4, "bench press", "Mid chest", "CHEST", 6, 70.0),
            set(5, "Deadlift", "Erector spinae", "BACK", 5, 200.0), // unfinished session: ignored
        )
        val s = Stats.compute(sessions, sets, day(30, 20), zone)
        assertEquals(4, s.workouts)
        assertEquals(5, s.totalSets)
        assertEquals(10 + 8 + 5 + 12 + 6, s.totalReps)
        assertEquals(600.0 + 560 + 500 + 180 + 420, s.totalVolumeKg, 1e-9)
        assertEquals(1, s.currentStreakDays) // 30th only (29th missing)
        assertEquals(3, s.bestStreakDays) // 26-28
        val byGroup = s.maxByGroup.toMap()
        assertEquals(70.0, byGroup[BodyGroup.CHEST]!!.weightKg, 0.0)
        assertEquals(8, byGroup[BodyGroup.CHEST]!!.reps) // tie on weight: more reps wins
        assertEquals(100.0, byGroup[BodyGroup.LEGS]!!.weightKg, 0.0)
        assertEquals(null, byGroup[BodyGroup.BACK])
        // Exercise names merge case-insensitively; sorted by weight.
        assertEquals(listOf("Squat", "Bench press", "Curl"), s.maxByExercise.map { it.name })
        assertEquals(3, s.setsByGroup[BodyGroup.CHEST])
    }

    @Test fun streakCountsFromYesterdayWhenTodayIsEmpty() {
        val days = setOf(LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 29))
        assertEquals(2, Stats.currentStreak(days, LocalDate.of(2026, 11, 30)))
        assertEquals(0, Stats.currentStreak(days, LocalDate.of(2026, 12, 2)))
        assertEquals(0, Stats.bestStreak(emptySet()))
    }

    @Test fun emptyHistory() {
        val s = Stats.compute(emptyList(), emptyList(), day(30), zone)
        assertEquals(0, s.workouts); assertEquals(0, s.totalReps); assertEquals(0.0, s.totalVolumeKg, 0.0)
        assertEquals(0, s.currentStreakDays)
    }
}
