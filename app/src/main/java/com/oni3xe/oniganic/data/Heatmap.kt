package com.oni3xe.oniganic.data

/**
 * Stats heatmap: total reps per muscle (main muscle only) and a relative heat 0..1 per muscle,
 * 0 = most neglected (red), 1 = most worked (green). Heat is the mean of the rank position and
 * the min-max position of the reps among all muscles, so one huge muscle does not turn every
 * other one red, while real gaps still show. Untrained muscles are always 0.
 */
data class Heatmap(
    val repsByMuscle: Map<String, Int>,
    /** Catalog-cased muscle -> heat 0..1 (every catalog muscle plus any user muscle that has reps). */
    val heat: Map<String, Float>,
    val repsByGroup: Map<BodyGroup, Int>,
    /** Relative heat of each of the six groups, same rule as muscles. */
    val groupHeat: Map<BodyGroup, Float>,
    val totalReps: Int,
) {
    val empty: Boolean get() = totalReps == 0

    /** Share of all reps for [g], 0..100 (rounded). */
    fun sharePct(g: BodyGroup): Int = if (totalReps == 0) 0 else Math.round(100f * (repsByGroup[g] ?: 0) / totalReps)

    /** Heat of a muscle by any casing; unknown = 0. */
    fun heatOf(muscle: String): Float = heat.entries.firstOrNull { it.key.equals(muscle, ignoreCase = true) }?.value ?: 0f

    companion object {
        /**
         * Reps per row of the [complexity] view (see [MuscleView]): a set on an umbrella ("Chest")
         * counts for each of its parts in FULL; granular sets roll up in SIMPLE. Group totals and
         * shares always count each set once.
         */
        fun compute(sets: List<SessionSet>, complexity: MuscleComplexity = MuscleComplexity.FULL): Heatmap {
            val reps = LinkedHashMap<String, Int>()
            val byGroup = BodyGroup.entries.associateWith { 0 }.toMutableMap()
            MuscleView.rows(complexity).values.flatten().forEach { reps[it] = 0 }
            var total = 0
            for (s in sets) {
                if (s.reps <= 0) continue
                total += s.reps
                for (name in MuscleView.targets(s.mainMuscle, complexity)) {
                    val key = reps.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: name
                    reps[key] = (reps[key] ?: 0) + s.reps
                }
                val g = MuscleCatalog.groupOf(s.mainMuscle) ?: BodyGroup.parse(s.group) ?: continue
                byGroup[g] = byGroup.getValue(g) + s.reps
            }
            return Heatmap(reps, relative(reps), byGroup, relative(byGroup), total)
        }

        /** Relative heat 0..1 of each value: mean of rank and min-max position among all keys; 0 stays 0. */
        fun <K> relative(values: Map<K, Int>): Map<K, Float> {
            if (values.isEmpty()) return emptyMap()
            val sorted = values.values.sorted()
            val lo = sorted.first()
            val hi = sorted.last()
            val n = sorted.size
            return values.mapValues { (_, v) ->
                if (v <= 0 || hi == lo) {
                    if (v <= 0) 0f else 1f
                } else {
                    // Average rank of ties, normalised to 0..1.
                    val first = sorted.indexOf(v)
                    val last = sorted.lastIndexOf(v)
                    val rank = ((first + last) / 2f) / (n - 1)
                    val minMax = (v - lo).toFloat() / (hi - lo)
                    ((rank + minMax) / 2f).coerceIn(0f, 1f)
                }
            }
        }
    }
}
