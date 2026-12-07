package com.oni3xe.oniganic.data

/** Pure template edits, shared by the session screen and its tests. */
object Templates {
    /** "Add one more set?" yes: the exercise [exerciseId] gets one more set in the saved template. */
    fun withExtraSet(exercises: List<WorkoutExercise>, exerciseId: Long): List<WorkoutExercise> =
        exercises.map { if (it.id == exerciseId) it.copy(sets = it.sets + 1) else it }

    fun totalSets(exercises: List<WorkoutExercise>): Int = exercises.sumOf { it.sets }

    /** Library key for an exercise name: trimmed, case-insensitive. */
    fun key(name: String): String = name.trim().lowercase()

    /** Saved names matching [query] (prefix matches first, then contains), the [group]'s own first. */
    fun suggest(library: List<ExerciseEntry>, query: String, group: BodyGroup, limit: Int = 6): List<ExerciseEntry> {
        val q = query.trim().lowercase()
        val hits = library.filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .filter { !it.name.equals(query.trim(), ignoreCase = true) }
        return hits.sortedWith(
            compareBy<ExerciseEntry>({ it.group != group.name }, { !it.name.lowercase().startsWith(q) }, { -it.lastUsed }),
        ).take(limit)
    }
}
