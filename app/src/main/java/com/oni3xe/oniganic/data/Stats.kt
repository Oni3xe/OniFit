package com.oni3xe.oniganic.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class MaxLift(val name: String, val weightKg: Double, val reps: Int)

data class StatsSummary(
    val workouts: Int,
    val totalSets: Int,
    val totalReps: Int,
    /** Sum of reps x weight, in kg. */
    val totalVolumeKg: Double,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val maxByGroup: List<Pair<BodyGroup, MaxLift>>,
    val maxByExercise: List<MaxLift>,
    val setsByGroup: Map<BodyGroup, Int>,
)

object Stats {
    fun compute(sessions: List<Session>, sets: List<SessionSet>, now: Long, zone: ZoneId = ZoneId.systemDefault()): StatsSummary {
        val done = sessions.filter { it.finishedAt != null }
        val ids = done.mapTo(HashSet()) { it.id }
        val s = sets.filter { it.sessionId in ids }
        val byGroup = HashMap<BodyGroup, MaxLift>()
        val byExercise = LinkedHashMap<String, MaxLift>()
        val setsByGroup = HashMap<BodyGroup, Int>()
        for (x in s) {
            val g = MuscleCatalog.groupOf(x.mainMuscle) ?: BodyGroup.parse(x.group)
            if (g != null) {
                setsByGroup[g] = (setsByGroup[g] ?: 0) + 1
                val cur = byGroup[g]
                if (cur == null || better(x, cur)) byGroup[g] = MaxLift(x.exerciseName, x.weightKg, x.reps)
            }
            val k = x.exerciseName.trim().lowercase()
            val cur = byExercise[k]
            if (cur == null || better(x, cur)) byExercise[k] = MaxLift(x.exerciseName, x.weightKg, x.reps)
        }
        val days = done.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }.toSortedSet()
        return StatsSummary(
            workouts = done.size,
            totalSets = s.size,
            totalReps = s.sumOf { it.reps },
            totalVolumeKg = s.sumOf { it.reps * it.weightKg },
            currentStreakDays = currentStreak(days, Instant.ofEpochMilli(now).atZone(zone).toLocalDate()),
            bestStreakDays = bestStreak(days),
            maxByGroup = BodyGroup.entries.mapNotNull { g -> byGroup[g]?.let { g to it } },
            maxByExercise = byExercise.values.sortedByDescending { it.weightKg },
            setsByGroup = setsByGroup,
        )
    }

    private fun better(x: SessionSet, cur: MaxLift) = x.weightKg > cur.weightKg || (x.weightKg == cur.weightKg && x.reps > cur.reps)

    /** Consecutive training days ending today, or yesterday when today has no session yet. */
    fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    fun bestStreak(days: Set<LocalDate>): Int {
        var best = 0
        for (d in days) {
            if (d.minusDays(1) in days) continue
            var n = 0; var x = d
            while (x in days) { n++; x = x.plusDays(1) }
            if (n > best) best = n
        }
        return best
    }
}
