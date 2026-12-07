package com.oni3xe.oniganic.data

import kotlin.math.roundToInt

/** The terminal lines under the recovery map. Every value is computed from stored data. */
data class Insights(
    /** 100 minus the average category bar: how much recovery is still owed, in percent. */
    val avgLoadPct: Int,
    /** Time since the last finished workout, or null when none. */
    val sinceLastMs: Long?,
    val readyGroups: Int,
    val totalGroups: Int,
    /** The template after the last one trained (saved order), or the first one; null without templates. */
    val nextSession: String?,
    /** Sets logged in the last 7 days. */
    val weekSets: Int,
) {
    companion object {
        const val WEEK_MS = 7 * 24 * Recovery.HOUR_MS

        fun compute(groups: List<GroupRecovery>, history: List<SessionFull>, workouts: List<WorkoutFull>, now: Long): Insights {
            val avg = if (groups.isEmpty()) 1f else groups.map { it.fraction }.average().toFloat()
            val last = history.maxByOrNull { it.session.finishedAt ?: it.session.startedAt }
            val ordered = workouts.sortedWith(compareBy({ it.workout.createdAt }, { it.workout.id }))
            val lastIdx = last?.session?.workoutId?.let { id -> ordered.indexOfFirst { it.workout.id == id } } ?: -1
            val next = ordered.getOrNull(if (lastIdx < 0) 0 else (lastIdx + 1) % ordered.size)
            return Insights(
                avgLoadPct = ((1f - avg) * 100f).roundToInt().coerceIn(0, 100),
                sinceLastMs = last?.let { (now - (it.session.finishedAt ?: it.session.startedAt)).coerceAtLeast(0L) },
                readyGroups = groups.count { it.level == RecoveryLevel.GREEN },
                totalGroups = groups.size,
                nextSession = next?.workout?.name,
                weekSets = history.sumOf { s -> s.sets.count { now - it.doneAt in 0 until WEEK_MS } },
            )
        }

        /** "2D 04H 17M" / "04H 17M" / "17M". */
        fun span(ms: Long): String {
            val m = ms / 60_000
            val d = m / (60 * 24)
            val h = (m / 60) % 24
            val mm = m % 60
            return when {
                d > 0 -> "${d}D %02dH %02dM".format(h, mm)
                h > 0 -> "%02dH %02dM".format(h, mm)
                else -> "${mm}M"
            }
        }
    }
}
