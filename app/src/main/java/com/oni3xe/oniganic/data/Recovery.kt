package com.oni3xe.oniganic.data

/** Recovery colour band: red right after training, yellow around half way, green when (nearly) recovered. */
enum class RecoveryLevel { RED, YELLOW, GREEN }

/** Recovery of one muscle (main muscle of its sets only). */
data class MuscleRecovery(
    val muscle: String,
    val group: BodyGroup,
    /** Last set with this as its main muscle, or null when never trained. */
    val lastTrainedAt: Long?,
    /** 0 right after training, 1 at the full recovery time or later (and when never trained). */
    val fraction: Float,
    val level: RecoveryLevel,
)

/** Recovery of one group: the average of all of its muscles (the untrained ones count as recovered). */
data class GroupRecovery(
    val group: BodyGroup,
    /** Latest set of any muscle in this group, or null when never trained. */
    val lastTrainedAt: Long?,
    val fraction: Float,
    val level: RecoveryLevel,
    val muscles: List<MuscleRecovery> = emptyList(),
)

object Recovery {
    const val HOUR_MS = 3_600_000L
    const val FULL_MS = 48 * HOUR_MS

    /** Below this fraction the bar is red; at or above [GREEN_FROM] it is green; yellow between. */
    const val YELLOW_FROM = 0.35f
    const val GREEN_FROM = 0.85f

    /** Fill of the cooldown bar: time since the last session over [fullMs], clamped to 0..1. */
    fun fraction(lastTrainedAt: Long?, now: Long, fullMs: Long = FULL_MS): Float {
        if (lastTrainedAt == null) return 1f
        val elapsed = (now - lastTrainedAt).coerceAtLeast(0L)
        return (elapsed.toDouble() / fullMs).coerceIn(0.0, 1.0).toFloat()
    }

    fun level(fraction: Float): RecoveryLevel = when {
        fraction < YELLOW_FROM -> RecoveryLevel.RED
        fraction < GREEN_FROM -> RecoveryLevel.YELLOW
        else -> RecoveryLevel.GREEN
    }

    /** Hours left until fully recovered (0 when ready). */
    fun hoursLeft(lastTrainedAt: Long?, now: Long, fullMs: Long = FULL_MS): Long {
        if (lastTrainedAt == null) return 0
        val left = fullMs - (now - lastTrainedAt).coerceAtLeast(0L)
        return if (left <= 0) 0 else (left + HOUR_MS - 1) / HOUR_MS
    }

    /**
     * Per-muscle and per-group recovery from finished sets. Only the main muscle counts.
     * [complexity] picks the rows: FULL lists the granular muscles (a set on an umbrella such as
     * "Chest" trains each of its parts); SIMPLE lists the Simple muscles, granular sets rolling up
     * into their parent (muscles with no parent, e.g. Calves, are left out). A set is attributed to
     * its main muscle's catalog group (falling back to the stored group); muscles outside the
     * catalog are listed after the catalog ones of their group.
     */
    fun compute(
        sets: List<SessionSet>,
        now: Long,
        fullMs: Long = FULL_MS,
        complexity: MuscleComplexity = MuscleComplexity.FULL,
    ): List<GroupRecovery> {
        val rows = MuscleView.rows(complexity)
        val last = LinkedHashMap<Pair<BodyGroup, String>, Long>()
        for (s in sets) {
            val g = MuscleCatalog.groupOf(s.mainMuscle) ?: BodyGroup.parse(s.group) ?: continue
            for (name in MuscleView.targets(s.mainMuscle, complexity)) {
                val k = g to name
                if (s.doneAt > (last[k] ?: Long.MIN_VALUE)) last[k] = s.doneAt
            }
        }
        return BodyGroup.entries.map { g ->
            val names = rows[g].orEmpty().toMutableList()
            last.keys.filter { it.first == g && names.none { n -> n.equals(it.second, ignoreCase = true) } }.forEach { names += it.second }
            val muscles = names.map { n ->
                val at = last.entries.firstOrNull { it.key.first == g && it.key.second.equals(n, ignoreCase = true) }?.value
                val f = fraction(at, now, fullMs)
                MuscleRecovery(n, g, at, f, level(f))
            }
            val avg = if (muscles.isEmpty()) 1f else muscles.map { it.fraction }.average().toFloat()
            GroupRecovery(g, muscles.mapNotNull { it.lastTrainedAt }.maxOrNull(), avg, level(avg), muscles)
        }
    }

    /** Muscle -> recovery, for the body map glow (case-insensitive keys). */
    fun byMuscle(groups: List<GroupRecovery>): Map<String, MuscleRecovery> =
        groups.flatMap { it.muscles }.associateBy { it.muscle.lowercase() }
}

/**
 * The one muscle model behind recovery, the heatmap and the figure. Stored names stay as they are;
 * a view maps them to rows: FULL rows are the granular muscles (umbrellas expand to their parts),
 * SIMPLE rows are the Simple muscles (granular names roll up to their parent).
 */
object MuscleView {
    /** Rows per group for [c]. */
    fun rows(c: MuscleComplexity): Map<BodyGroup, List<String>> =
        if (c == MuscleComplexity.SIMPLE) MuscleCatalog.simpleByGroup else MuscleCatalog.byGroup

    /** Rows a set on stored [muscle] counts for in [c] (empty = not shown in this view). */
    fun targets(muscle: String, c: MuscleComplexity): List<String> =
        if (c == MuscleComplexity.SIMPLE) listOfNotNull(MuscleCatalog.simpleOf(muscle)) else MuscleCatalog.expand(muscle)

    /** Rows a figure panel tagged with granular [panelMuscles] reads in [c]. */
    fun panelRows(panelMuscles: List<String>, c: MuscleComplexity): List<String> =
        panelMuscles.flatMap { targets(it, c) }.distinct()
}
