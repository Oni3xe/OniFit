package com.oni3xe.oniganic.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.Flow

/** Kind of cardio session. */
enum class CardioType(val label: String) {
    RUN("Run"), BIKE("Bike"), ROW("Row"), WALK("Walk");

    companion object {
        fun parse(name: String?): CardioType = entries.firstOrNull { it.name == name } ?: RUN
    }
}

/** One logged cardio session. Distance is stored in metres, duration in seconds; the UI converts. */
@Entity(tableName = "cardio_sessions")
data class CardioSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val startedAt: Long,
    val durationSec: Int,
    val distanceM: Double,
    val calories: Int,
    val notes: String,
) {
    val kind: CardioType get() = CardioType.parse(type)
}

@Dao
interface CardioDao {
    @Query("SELECT * FROM cardio_sessions ORDER BY startedAt DESC, id DESC")
    fun all(): Flow<List<CardioSession>>

    @Insert
    suspend fun insert(s: CardioSession): Long

    @Update
    suspend fun update(s: CardioSession): Int

    @Query("DELETE FROM cardio_sessions WHERE id = :id")
    suspend fun delete(id: Long)
}

/** A validated cardio form, ready to save (distance in metres). */
data class CardioInput(val durationSec: Int, val distanceM: Double, val calories: Int, val date: LocalDate)

/** Result of checking the cardio form: either [input] or the first [error] to show. */
data class CardioCheck(val input: CardioInput? = null, val error: String? = null)

/** Totals over a set of cardio sessions. */
data class CardioTotals(val sessions: Int = 0, val durationSec: Long = 0, val distanceM: Double = 0.0, val calories: Long = 0) {
    /** Average pace over the whole set, seconds per km (null without distance). */
    val paceSecPerKm: Double? get() = Cardio.paceSecPerKm(distanceM, durationSec)
}

/** Pure cardio maths and formatting (no Android), unit-tested. */
object Cardio {
    const val M_PER_KM = 1000.0
    const val M_PER_MI = 1609.344
    const val MAX_DURATION_SEC = 24 * 3600
    const val MAX_DISTANCE_KM = 1000.0
    const val MAX_CALORIES = 20_000
    const val MAX_NOTES = 500
    const val WEEK_MS = 7 * 24 * 3600 * 1000L

    /** Distance shown in miles when the user's weight unit is lb, kilometres otherwise. */
    fun distanceLabel(unit: WeightUnit) = if (unit == WeightUnit.LB) "mi" else "km"

    private fun perUnit(unit: WeightUnit) = if (unit == WeightUnit.LB) M_PER_MI else M_PER_KM

    fun metersToUnit(m: Double, unit: WeightUnit) = m / perUnit(unit)

    fun unitToMeters(v: Double, unit: WeightUnit) = v * perUnit(unit)

    fun paceSecPerKm(distanceM: Double, durationSec: Long): Double? =
        if (distanceM <= 0.0 || durationSec <= 0) null else durationSec / (distanceM / M_PER_KM)

    /** Average pace in seconds per km or per mile (null when there is no distance). */
    fun paceSecPerUnit(distanceM: Double, durationSec: Long, unit: WeightUnit): Double? =
        if (distanceM <= 0.0 || durationSec <= 0) null else durationSec / (distanceM / perUnit(unit))

    /** "5:30/km"; "--" without a distance. */
    fun formatPace(distanceM: Double, durationSec: Long, unit: WeightUnit): String {
        val p = paceSecPerUnit(distanceM, durationSec, unit) ?: return "--"
        val s = Math.round(p).toInt()
        return String.format(Locale.US, "%d:%02d/%s", s / 60, s % 60, distanceLabel(unit))
    }

    /** "45:30" under an hour, "1:05:30" from an hour. */
    fun formatDuration(sec: Long): String {
        val s = sec.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val r = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, r) else String.format(Locale.US, "%d:%02d", m, r)
    }

    /** "5.2 km" with at most two decimals, no trailing zeros. */
    fun formatDistance(m: Double, unit: WeightUnit): String {
        val v = Math.round(metersToUnit(m, unit) * 100) / 100.0
        val text = if (v == Math.rint(v)) v.toLong().toString() else String.format(Locale.US, "%.2f", v).trimEnd('0')
        return "$text ${distanceLabel(unit)}"
    }

    /**
     * Parses a duration typed as plain minutes ("45"), "mm:ss" ("45:30") or "h:mm:ss" ("1:05:30").
     * Null when empty, malformed, zero or over 24 hours.
     */
    fun parseDuration(text: String): Int? {
        val parts = text.trim().split(':')
        if (parts.isEmpty() || parts.size > 3 || parts.any { it.isEmpty() || !it.all(Char::isDigit) || it.length > 4 }) return null
        val n = parts.map { it.toInt() }
        val sec = when (n.size) {
            1 -> n[0] * 60
            2 -> if (n[1] >= 60) return null else n[0] * 60 + n[1]
            else -> if (n[1] >= 60 || n[2] >= 60) return null else n[0] * 3600 + n[1] * 60 + n[2]
        }
        return sec.takeIf { it in 1..MAX_DURATION_SEC }
    }

    /** Parses a distance in the user's unit to metres. Blank is 0 (no distance); null when invalid or too large. */
    fun parseDistance(text: String, unit: WeightUnit): Double? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return 0.0
        val v = t.toDoubleOrNull() ?: return null
        if (v < 0 || v.isNaN() || v.isInfinite()) return null
        val m = unitToMeters(v, unit)
        return m.takeIf { it <= MAX_DISTANCE_KM * M_PER_KM }
    }

    /** Parses calories. Blank is 0; null when invalid or too large. */
    fun parseCalories(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty()) return 0
        if (!t.all(Char::isDigit) || t.length > 6) return null
        return t.toInt().takeIf { it <= MAX_CALORIES }
    }

    /** Parses "yyyy-mm-dd"; null when invalid. */
    fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text.trim()) }.getOrNull()

    /** Start time for a logged date: the current moment when it is today, noon local time otherwise. */
    fun startedAtFor(date: LocalDate, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (date == java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) now
        else date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    /** Start time when editing: keeps the logged moment while the day is unchanged. */
    fun startedAtForEdit(date: LocalDate, original: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (date == java.time.Instant.ofEpochMilli(original).atZone(zone).toLocalDate()) original else startedAtFor(date, now, zone)

    /** Local day of a logged session, for the date field. */
    fun dayOf(startedAt: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = java.time.Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

    /** Plain text for the duration field: "45:30" or "1:05:30". */
    fun durationField(sec: Int): String = formatDuration(sec.toLong())

    /** Plain text for the distance field in the user's unit (blank without distance). */
    fun distanceField(m: Double, unit: WeightUnit): String =
        if (m <= 0.0) "" else formatDistance(m, unit).substringBefore(' ')

    /**
     * Checks the cardio form. Duration is required; distance and calories are optional; the date must be
     * yyyy-mm-dd and not after [today].
     */
    fun check(duration: String, distance: String, calories: String, date: String, unit: WeightUnit, today: LocalDate): CardioCheck {
        val sec = parseDuration(duration) ?: return CardioCheck(error = if (duration.isBlank()) "Enter a duration" else "Duration: minutes, mm:ss or h:mm:ss (max 24h)")
        val m = parseDistance(distance, unit) ?: return CardioCheck(error = "Distance: a number up to ${MAX_DISTANCE_KM.toInt()} km")
        val kcal = parseCalories(calories) ?: return CardioCheck(error = "Calories: a whole number up to $MAX_CALORIES")
        val day = parseDate(date) ?: return CardioCheck(error = "Date: yyyy-mm-dd")
        if (day.isAfter(today)) return CardioCheck(error = "Date is in the future")
        return CardioCheck(CardioInput(sec, m, kcal, day))
    }

    fun totals(list: List<CardioSession>, sinceMs: Long = Long.MIN_VALUE): CardioTotals =
        list.filter { it.startedAt >= sinceMs }.let { l ->
            CardioTotals(l.size, l.sumOf { it.durationSec.toLong() }, l.sumOf { it.distanceM }, l.sumOf { it.calories.toLong() })
        }

    /** Last seven days up to [now] (inclusive). */
    fun lastWeek(list: List<CardioSession>, now: Long): CardioTotals = totals(list.filter { it.startedAt <= now }, now - WEEK_MS)

    fun byType(list: List<CardioSession>): Map<CardioType, CardioTotals> =
        CardioType.entries.associateWith { t -> totals(list.filter { it.kind == t }) }.filterValues { it.sessions > 0 }
}
