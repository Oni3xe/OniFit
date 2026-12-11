package com.oni3xe.oniganic.data

import org.json.JSONArray
import org.json.JSONObject

/** Everything a backup holds. Weights are kg. */
data class BackupData(
    val workouts: List<WorkoutFull>,
    val library: List<ExerciseEntry>,
    val sessions: List<SessionFull>,
    val settings: Settings,
    val cardio: List<CardioSession> = emptyList(),
)

/** JSON backup format v1 (`{"app":"OniFit","format":1,...}`); backups from before the rename say "OniGanic" and still import. */
object Backup {
    const val FORMAT = 1
    const val APP = "OniFit"

    /** App ids accepted on import: the current one and the pre-rename "OniGanic". */
    val APP_IDS = setOf(APP, "OniGanic")

    fun toJson(d: BackupData, exportedAt: Long): String {
        val root = JSONObject()
        root.put("app", APP).put("format", FORMAT).put("exportedAt", exportedAt)
        root.put(
            "settings",
            JSONObject().put("unit", d.settings.unit.name).put("restSeconds", d.settings.restSeconds).put("naming", d.settings.naming.name)
                .put("recoveryHours", d.settings.recoveryHours).put("body", d.settings.body.name).put("complexity", d.settings.complexity.name),
        )
        root.put("workouts", JSONArray().apply {
            d.workouts.forEach { w ->
                put(JSONObject().put("name", w.workout.name).put("createdAt", w.workout.createdAt).put("exercises", JSONArray().apply {
                    w.exercises.sortedBy { it.position }.forEach { e ->
                        put(JSONObject().put("group", e.group).put("name", e.name).put("mainMuscle", e.mainMuscle)
                            .put("secondaryMuscle", e.secondaryMuscle ?: JSONObject.NULL)
                            .put("sets", e.sets).put("reps", e.reps).put("weightKg", e.weightKg))
                    }
                }))
            }
        })
        root.put("library", JSONArray().apply {
            d.library.forEach { e ->
                put(JSONObject().put("name", e.name).put("group", e.group).put("mainMuscle", e.mainMuscle)
                    .put("secondaryMuscle", e.secondaryMuscle ?: JSONObject.NULL).put("lastUsed", e.lastUsed))
            }
        })
        root.put("sessions", JSONArray().apply {
            d.sessions.forEach { s ->
                put(JSONObject().put("workoutName", s.session.workoutName).put("startedAt", s.session.startedAt)
                    .put("finishedAt", s.session.finishedAt ?: JSONObject.NULL).put("sets", JSONArray().apply {
                        s.sets.forEach { x ->
                            put(JSONObject().put("exercise", x.exerciseName).put("group", x.group).put("mainMuscle", x.mainMuscle)
                                .put("setIndex", x.setIndex).put("reps", x.reps).put("weightKg", x.weightKg).put("doneAt", x.doneAt))
                        }
                    }))
            }
        })
        root.put("cardio", JSONArray().apply {
            d.cardio.forEach { c ->
                put(JSONObject().put("type", c.type).put("startedAt", c.startedAt).put("durationSec", c.durationSec)
                    .put("distanceM", c.distanceM).put("calories", c.calories).put("notes", c.notes))
            }
        })
        return root.toString(2)
    }

    /** Parses a backup; throws IllegalArgumentException with a short reason on anything else. */
    fun fromJson(text: String): BackupData {
        val root = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("not JSON") }
        require(root.optString("app") in APP_IDS) { "not an OniFit backup" }
        require(root.optInt("format", -1) in 1..FORMAT) { "unsupported backup format" }
        val st = root.optJSONObject("settings")
        val settings = Settings(
            unit = runCatching { WeightUnit.valueOf(st?.optString("unit") ?: "KG") }.getOrDefault(WeightUnit.KG),
            restSeconds = st?.optInt("restSeconds", Settings().restSeconds) ?: Settings().restSeconds,
            naming = runCatching { MuscleNaming.valueOf(st?.optString("naming") ?: "GYM") }.getOrDefault(MuscleNaming.GYM),
            recoveryHours = (st?.optInt("recoveryHours", 48) ?: 48).takeIf { it in Settings.RECOVERY_CHOICES } ?: 48,
            body = runCatching { BodyType.valueOf(st?.optString("body") ?: "MALE") }.getOrDefault(BodyType.MALE),
            complexity = runCatching { MuscleComplexity.valueOf(st?.optString("complexity") ?: "SIMPLE") }.getOrDefault(MuscleComplexity.SIMPLE),
        )
        val workouts = root.optJSONArray("workouts").objects().map { w ->
            WorkoutFull(
                Workout(name = w.getString("name"), createdAt = w.optLong("createdAt")),
                w.optJSONArray("exercises").objects().mapIndexed { i, e ->
                    WorkoutExercise(
                        workoutId = 0, position = i, group = e.getString("group"), name = e.getString("name"),
                        mainMuscle = MuscleCatalog.migrate(e.getString("mainMuscle")), secondaryMuscle = secondaryOf(e),
                        sets = e.optInt("sets", 3), reps = e.optInt("reps", 10), weightKg = e.optDouble("weightKg", 0.0),
                    )
                },
            )
        }
        val library = root.optJSONArray("library").objects().map { e ->
            val name = e.getString("name")
            ExerciseEntry(Templates.key(name), name, e.getString("group"), MuscleCatalog.migrate(e.getString("mainMuscle")), secondaryOf(e), e.optLong("lastUsed"))
        }
        val sessions = root.optJSONArray("sessions").objects().map { s ->
            SessionFull(
                Session(workoutId = null, workoutName = s.getString("workoutName"), startedAt = s.getLong("startedAt"),
                    finishedAt = if (s.isNull("finishedAt")) null else s.getLong("finishedAt")),
                s.optJSONArray("sets").objects().map { x ->
                    SessionSet(sessionId = 0, templateExerciseId = null, exerciseName = x.getString("exercise"), group = x.getString("group"),
                        mainMuscle = MuscleCatalog.migrate(x.getString("mainMuscle")), setIndex = x.optInt("setIndex"), reps = x.getInt("reps"),
                        weightKg = x.getDouble("weightKg"), doneAt = x.getLong("doneAt"))
                },
            )
        }
        val cardio = root.optJSONArray("cardio").objects().mapNotNull { c ->
            val dur = c.optInt("durationSec", 0)
            if (dur !in 1..Cardio.MAX_DURATION_SEC) return@mapNotNull null
            CardioSession(
                type = CardioType.parse(c.optString("type")).name, startedAt = c.optLong("startedAt"), durationSec = dur,
                distanceM = c.optDouble("distanceM", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, Cardio.MAX_DISTANCE_KM * Cardio.M_PER_KM) ?: 0.0,
                calories = c.optInt("calories", 0).coerceIn(0, Cardio.MAX_CALORIES), notes = c.optString("notes").take(Cardio.MAX_NOTES),
            )
        }
        return BackupData(workouts, library, sessions, settings, cardio)
    }

    /** Secondary muscle with retired names merged; cleared when it now equals the main muscle. */
    private fun secondaryOf(e: JSONObject): String? =
        MuscleCatalog.migrateOrNull(e.optStringOrNull("secondaryMuscle"))?.takeUnless { it.equals(MuscleCatalog.migrate(e.getString("mainMuscle")), ignoreCase = true) }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optStringOrNull(k: String): String? = if (!has(k) || isNull(k)) null else getString(k).takeIf { it.isNotBlank() }
}
