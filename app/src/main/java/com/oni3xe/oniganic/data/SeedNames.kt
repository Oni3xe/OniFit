package com.oni3xe.oniganic.data

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The preloaded exercises used to be named without their muscle ("Rope pushdown"); they now say it
 * ("Triceps rope pushdown"). [renameUntouched] brings existing installs (and old backups) along:
 * a stored exercise is renamed only when it is still the seeded one (old name, seeded body part, seeded
 * or Simple main muscle), so an exercise the user made or changed is left alone. Names that stay
 * clear (Lat pulldown, Ab wheel rollout, ...) are not listed.
 *
 * Runs on the 1 -> 2 migration and after a backup import. Idempotent. Workout rows, history rows
 * (matched by name, so max-lift stats stay one series) and the library entry all follow; a library
 * entry whose new name already exists is dropped instead of duplicated.
 */
object SeedNames {
    /** Old seeded name -> name with the muscle in it. */
    val renames: List<Pair<String, String>> = listOf(
        "Bench press" to "Chest bench press",
        "Incline dumbbell press" to "Incline dumbbell chest press",
        "Cable fly" to "Cable chest fly",
        "Overhead press" to "Shoulder overhead press",
        "Lateral raise" to "Shoulder lateral raise",
        "Rope pushdown" to "Triceps rope pushdown",
        "Pull-up" to "Lat pull-up",
        "Barbell row" to "Back barbell row",
        "Seated cable row" to "Back seated cable row",
        "Barbell curl" to "Biceps barbell curl",
        "Hammer curl" to "Biceps hammer curl",
        "Hanging leg raise" to "Abs hanging leg raise",
        "Cable crunch" to "Abs cable crunch",
        "Russian twist" to "Obliques Russian twist",
        "Seated dumbbell press" to "Shoulder seated dumbbell press",
        "Face pull" to "Rear delt face pull",
        "Back squat" to "Quad back squat",
        "Romanian deadlift" to "Hamstring Romanian deadlift",
        "Leg press" to "Quad leg press",
        "Leg extension" to "Quad leg extension",
        "Lying leg curl" to "Hamstring lying leg curl",
        "Hip adduction" to "Inner thigh hip adduction"
    )

    fun renameUntouched(db: SupportSQLiteDatabase) {
        val seeded = DefaultTemplate.days.flatMap { it.second }.associateBy { it.name.lowercase() }
        for ((old, new) in renames) {
            val def = seeded[new.lowercase()] ?: continue
            val mains = listOfNotNull(def.mainMuscle, MuscleCatalog.simpleOf(def.mainMuscle)).map { it.lowercase() }.distinct()
            val marks = mains.joinToString(",") { "?" }
            val match = "groupName = ? AND lower(mainMuscle) IN ($marks)"
            val args = arrayOf<Any>(def.group, *mains.toTypedArray())
            val oldKey = Templates.key(old)
            val newKey = Templates.key(new)
            db.execSQL("UPDATE workout_exercises SET name = ? WHERE name = ? COLLATE NOCASE AND $match", arrayOf<Any>(new, old, *args))
            db.execSQL("UPDATE session_sets SET exerciseName = ? WHERE exerciseName = ? COLLATE NOCASE AND $match", arrayOf<Any>(new, old, *args))
            db.execSQL("DELETE FROM exercises WHERE `key` = ? AND $match AND EXISTS (SELECT 1 FROM exercises WHERE `key` = ?)", arrayOf<Any>(oldKey, *args, newKey))
            db.execSQL("UPDATE exercises SET `key` = ?, name = ? WHERE `key` = ? AND $match", arrayOf<Any>(newKey, new, oldKey, *args))
        }
    }
}
