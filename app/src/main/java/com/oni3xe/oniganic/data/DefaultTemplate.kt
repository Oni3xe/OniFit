package com.oni3xe.oniganic.data

/**
 * The default 5-day split offered by the setup popup. Standard exercises with their muscles
 * (main muscle drives recovery); weights start at 0 for the user to fill in.
 */
object DefaultTemplate {
    private fun ex(g: BodyGroup, name: String, main: String, secondary: String?, sets: Int, reps: Int) =
        WorkoutExercise(workoutId = 0, position = 0, group = g.name, name = name, mainMuscle = main, secondaryMuscle = secondary, sets = sets, reps = reps, weightKg = 0.0)

    private val C = BodyGroup.CHEST
    private val S = BodyGroup.SHOULDERS
    private val A = BodyGroup.ARMS
    private val B = BodyGroup.BACK
    private val L = BodyGroup.LEGS
    private val AB = BodyGroup.ABS

    val days: List<Pair<String, List<WorkoutExercise>>> = listOf(
        "Day 1 · Chest / Triceps / Shoulders" to listOf(
            ex(C, "Chest bench press", "Mid chest", "Triceps", 4, 8),
            ex(C, "Incline dumbbell chest press", "Upper chest", "Front deltoid", 3, 10),
            ex(C, "Cable chest fly", "Lower chest", "Mid chest", 3, 12),
            ex(S, "Shoulder overhead press", "Front deltoid", "Triceps", 3, 8),
            ex(S, "Shoulder lateral raise", "Side deltoid", null, 3, 15),
            ex(A, "Triceps rope pushdown", "Triceps", null, 3, 12),
            ex(A, "Overhead triceps extension", "Triceps", null, 3, 12),
        ),
        "Day 2 · Back / Biceps" to listOf(
            ex(B, "Lat pull-up", "Latissimus dorsi", "Biceps", 4, 8),
            ex(B, "Back barbell row", "Trapezius", "Rear deltoid", 4, 8),
            ex(B, "Lat pulldown", "Latissimus dorsi", "Biceps", 3, 10),
            ex(B, "Back seated cable row", "Rhomboids", "Biceps", 3, 10),
            ex(A, "Biceps barbell curl", "Biceps", "Forearms", 3, 10),
            ex(A, "Biceps hammer curl", "Biceps", "Forearms", 3, 12),
        ),
        "Day 3 · Abs / Shoulders" to listOf(
            ex(AB, "Abs hanging leg raise", "Rectus abdominis", "Hip flexors", 3, 12),
            ex(AB, "Abs cable crunch", "Rectus abdominis", "Obliques", 3, 15),
            ex(AB, "Obliques Russian twist", "Obliques", "Rectus abdominis", 3, 20),
            ex(AB, "Ab wheel rollout", "Rectus abdominis", "Obliques", 3, 10),
            ex(S, "Shoulder seated dumbbell press", "Front deltoid", "Triceps", 3, 10),
            ex(S, "Shoulder lateral raise", "Side deltoid", null, 3, 15),
            ex(S, "Rear delt face pull", "Rear deltoid", "Trapezius", 3, 15),
        ),
        "Day 4 · Legs" to listOf(
            ex(L, "Quad back squat", "Quadriceps", "Glutes", 5, 5),
            ex(L, "Hamstring Romanian deadlift", "Hamstrings", "Erector spinae", 3, 8),
            ex(L, "Quad leg press", "Quadriceps", "Glutes", 3, 10),
            ex(L, "Quad leg extension", "Quadriceps", null, 3, 12),
            ex(L, "Hamstring lying leg curl", "Hamstrings", "Calves", 3, 12),
            ex(L, "Inner thigh hip adduction", "Adductors", null, 3, 15),
            ex(L, "Standing calf raise", "Calves", null, 4, 15),
        ),
        "Day 5 · Full Upper" to listOf(
            ex(C, "Chest bench press", "Mid chest", "Triceps", 3, 8),
            ex(B, "Lat pull-up", "Latissimus dorsi", "Biceps", 3, 8),
            ex(S, "Shoulder overhead press", "Front deltoid", "Triceps", 3, 8),
            ex(B, "Back barbell row", "Trapezius", "Rear deltoid", 3, 8),
            ex(A, "Biceps barbell curl", "Biceps", "Forearms", 2, 12),
            ex(A, "Triceps rope pushdown", "Triceps", null, 2, 12),
            ex(S, "Shoulder lateral raise", "Side deltoid", null, 2, 15),
        ),
    )

    /**
     * The split for [c]. SIMPLE rolls every muscle up to its Simple muscle (secondary cleared when it
     * has none or equals the main one) and drops exercises whose main muscle is not in Simple (calf raise).
     */
    fun daysFor(c: MuscleComplexity): List<Pair<String, List<WorkoutExercise>>> =
        if (c == MuscleComplexity.FULL) days else days.map { (name, list) ->
            name to list.mapNotNull { e ->
                val main = MuscleCatalog.simpleOf(e.mainMuscle) ?: return@mapNotNull null
                e.copy(mainMuscle = main, secondaryMuscle = e.secondaryMuscle?.let(MuscleCatalog::simpleOf)?.takeUnless { it == main })
            }
        }
}
