package com.oni3xe.oniganic.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Which figure the body map draws. */
enum class BodyType(val label: String) { MALE("Male"), FEMALE("Female") }

data class Settings(
    val unit: WeightUnit = WeightUnit.KG,
    val restSeconds: Int = 90,
    val naming: MuscleNaming = MuscleNaming.GYM,
    /** Hours from training to fully recovered (one of [RECOVERY_CHOICES]). */
    val recoveryHours: Int = 48,
    val body: BodyType = BodyType.MALE,
    val complexity: MuscleComplexity = MuscleComplexity.SIMPLE,
    /** The first-launch setup has been answered (not part of backups). */
    val setupDone: Boolean = false,
) {
    val fullRecoveryMs: Long get() = recoveryHours * Recovery.HOUR_MS

    companion object {
        val REST_CHOICES = listOf(30, 60, 90, 120, 180)
        val RECOVERY_CHOICES = listOf(24, 48, 72)
    }
}

/** Settings in SharedPreferences, exposed as a flow. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("oniganic", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings

    private inline fun <reified E : Enum<E>> enumOf(key: String, def: E): E =
        runCatching { enumValueOf<E>(sp.getString(key, def.name) ?: def.name) }.getOrDefault(def)

    private fun read() = Settings(
        unit = enumOf("unit", WeightUnit.KG),
        restSeconds = sp.getInt("restSeconds", 90),
        naming = enumOf("naming", MuscleNaming.GYM),
        recoveryHours = sp.getInt("recoveryHours", 48).takeIf { it in Settings.RECOVERY_CHOICES } ?: 48,
        body = enumOf("body", BodyType.MALE),
        complexity = enumOf("complexity", MuscleComplexity.SIMPLE),
        setupDone = sp.getBoolean("setupDone", false),
    )

    fun update(s: Settings) {
        sp.edit {
            putString("unit", s.unit.name).putInt("restSeconds", s.restSeconds).putString("naming", s.naming.name)
                .putInt("recoveryHours", s.recoveryHours).putString("body", s.body.name).putString("complexity", s.complexity.name).putBoolean("setupDone", s.setupDone)
        }
        _settings.value = s
    }
}
