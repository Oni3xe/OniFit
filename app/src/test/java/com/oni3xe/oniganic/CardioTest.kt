package com.oni3xe.oniganic

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oni3xe.oniganic.data.Backup
import com.oni3xe.oniganic.data.BackupData
import com.oni3xe.oniganic.data.Cardio
import com.oni3xe.oniganic.data.CardioSession
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.OniDb
import com.oni3xe.oniganic.data.Repo
import com.oni3xe.oniganic.data.Settings
import com.oni3xe.oniganic.data.WeightUnit
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class CardioTest {
    private val km = WeightUnit.KG
    private val mi = WeightUnit.LB
    private lateinit var db: OniDb

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), OniDb::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    // ---- pace and formatting ----

    @Test fun paceIsSecondsPerDistance() {
        // 5 km in 25:00 -> 5:00 per km.
        assertEquals(300.0, Cardio.paceSecPerKm(5000.0, 1500)!!, 1e-9)
        assertEquals("5:00/km", Cardio.formatPace(5000.0, 1500, km))
        // 1 mile in 8:30 -> 8:30 per mile.
        assertEquals("8:30/mi", Cardio.formatPace(Cardio.M_PER_MI, 510, mi))
    }

    @Test fun paceNeedsDistanceAndTime() {
        assertNull(Cardio.paceSecPerKm(0.0, 600))
        assertNull(Cardio.paceSecPerKm(1000.0, 0))
        assertEquals("--", Cardio.formatPace(0.0, 600, km))
    }

    @Test fun durationFormats() {
        assertEquals("0:45", Cardio.formatDuration(45))
        assertEquals("45:30", Cardio.formatDuration(2730))
        assertEquals("1:05:30", Cardio.formatDuration(3930))
        assertEquals("0:00", Cardio.formatDuration(-5))
    }

    @Test fun distanceFormatsInTheUsersUnit() {
        assertEquals("5 km", Cardio.formatDistance(5000.0, km))
        assertEquals("5.25 km", Cardio.formatDistance(5250.0, km))
        assertEquals("1.2 km", Cardio.formatDistance(1200.0, km))
        assertEquals("1 mi", Cardio.formatDistance(Cardio.M_PER_MI, mi))
        assertEquals("0 km", Cardio.formatDistance(0.0, km))
    }

    // ---- parsing ----

    @Test fun parseDurationForms() {
        assertEquals(45 * 60, Cardio.parseDuration("45"))
        assertEquals(45 * 60 + 30, Cardio.parseDuration("45:30"))
        assertEquals(3600 + 5 * 60 + 30, Cardio.parseDuration("1:05:30"))
        assertEquals(30 * 60, Cardio.parseDuration(" 30 "))
    }

    @Test fun parseDurationRejectsBadInput() {
        listOf("", "0", "0:00", "abc", "1:60", "1:2:60", "1:2:3:4", ":30", "45:", "25:00:00", "-5", "1.5").forEach {
            assertNull("'$it' should be rejected", Cardio.parseDuration(it))
        }
        assertEquals(24 * 3600, Cardio.parseDuration("24:00:00"))
    }

    @Test fun parseDistanceConvertsToMetres() {
        assertEquals(5000.0, Cardio.parseDistance("5", km)!!, 1e-9)
        assertEquals(5500.0, Cardio.parseDistance("5,5", km)!!, 1e-9)
        assertEquals(Cardio.M_PER_MI * 2, Cardio.parseDistance("2", mi)!!, 1e-9)
        assertEquals(0.0, Cardio.parseDistance("", km)!!, 0.0)
        assertNull(Cardio.parseDistance("abc", km))
        assertNull(Cardio.parseDistance("-1", km))
        assertNull(Cardio.parseDistance("1001", km))
    }

    @Test fun parseCalories() {
        assertEquals(0, Cardio.parseCalories(""))
        assertEquals(450, Cardio.parseCalories("450"))
        assertNull(Cardio.parseCalories("12a"))
        assertNull(Cardio.parseCalories("20001"))
        assertNull(Cardio.parseCalories("9999999"))
    }

    @Test fun parseDateAndStartTime() {
        val zone = ZoneId.of("UTC")
        val now = LocalDate.of(2026, 12, 11).atTime(15, 30).atZone(zone).toInstant().toEpochMilli()
        assertNull(Cardio.parseDate("11/12/2026"))
        assertEquals(LocalDate.of(2026, 12, 9), Cardio.parseDate("2026-12-09"))
        // Today keeps the current moment; another day is noon local.
        assertEquals(now, Cardio.startedAtFor(LocalDate.of(2026, 12, 11), now, zone))
        assertEquals(LocalDate.of(2026, 12, 9).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), Cardio.startedAtFor(LocalDate.of(2026, 12, 9), now, zone))
    }

    // ---- totals ----

    private val now = 1_796_000_000_000L
    private val day = 24 * 3600 * 1000L
    private val sample = listOf(
        CardioSession(1, "RUN", now - 1 * day, 1500, 5000.0, 400, ""),
        CardioSession(2, "BIKE", now - 3 * day, 3600, 24000.0, 600, "loop"),
        CardioSession(3, "RUN", now - 10 * day, 1800, 6000.0, 450, ""),
        CardioSession(4, "ROW", now - 20 * day, 1200, 0.0, 200, ""),
    )

    @Test fun allTimeTotals() {
        val t = Cardio.totals(sample)
        assertEquals(4, t.sessions)
        assertEquals(8100L, t.durationSec)
        assertEquals(35000.0, t.distanceM, 1e-9)
        assertEquals(1650L, t.calories)
    }

    @Test fun lastWeekTotalsOnlyCountTheLastSevenDays() {
        val t = Cardio.lastWeek(sample, now)
        assertEquals(2, t.sessions)
        assertEquals(5100L, t.durationSec)
        assertEquals(29000.0, t.distanceM, 1e-9)
        assertEquals(1000L, t.calories)
    }

    @Test fun lastWeekIgnoresFutureEntries() {
        val future = sample + CardioSession(9, "RUN", now + day, 600, 2000.0, 100, "")
        assertEquals(2, Cardio.lastWeek(future, now).sessions)
    }

    @Test fun emptyTotalsHaveNoPace() {
        val t = Cardio.totals(emptyList())
        assertEquals(0, t.sessions)
        assertNull(t.paceSecPerKm)
    }

    @Test fun totalsPaceUsesOnlyTotalDistance() {
        // 5 km in 1500 s plus 24 km in 3600 s -> 5100 s over 29 km.
        val t = Cardio.lastWeek(sample, now)
        assertEquals(5100.0 / 29.0, t.paceSecPerKm!!, 1e-9)
    }

    @Test fun byTypeSkipsUnusedTypes() {
        val m = Cardio.byType(sample)
        assertEquals(setOf(CardioType.RUN, CardioType.BIKE, CardioType.ROW), m.keys)
        assertEquals(2, m.getValue(CardioType.RUN).sessions)
    }

    @Test fun unknownTypeFallsBackToRun() {
        assertEquals(CardioType.RUN, CardioType.parse("SWIM"))
        assertEquals(CardioType.ROW, CardioType.parse("ROW"))
        assertEquals(CardioType.BIKE, CardioSession(type = "BIKE", startedAt = 0, durationSec = 1, distanceM = 0.0, calories = 0, notes = "").kind)
    }

    // ---- Room ----

    @Test fun logPersistsAndListsNewestFirst() = runTest {
        val repo = Repo(db, clock = { now })
        repo.logCardio(CardioType.RUN, now - 2 * day, 1500, 5000.0, 400, "easy")
        repo.logCardio(CardioType.BIKE, now - 1 * day, 3600, 24000.0, 600, "")
        val list = repo.cardio.first()
        assertEquals(listOf(CardioType.BIKE, CardioType.RUN), list.map { it.kind })
        assertEquals("easy", list[1].notes)
        assertEquals(5000.0, list[1].distanceM, 0.0)
        assertTrue(list.all { it.id > 0 })
    }

    @Test fun logClampsOutOfRangeValues() = runTest {
        val repo = Repo(db, clock = { now })
        val row = repo.logCardio(CardioType.WALK, now, 999_999, -5.0, 999_999, "  " + "x".repeat(900) + "  ")
        assertEquals(Cardio.MAX_DURATION_SEC, row.durationSec)
        assertEquals(0.0, row.distanceM, 0.0)
        assertEquals(Cardio.MAX_CALORIES, row.calories)
        assertEquals(Cardio.MAX_NOTES, row.notes.length)
    }

    @Test fun deleteRemovesOnlyThatRow() = runTest {
        val repo = Repo(db, clock = { now })
        val a = repo.logCardio(CardioType.RUN, now, 600, 1000.0, 50, "")
        repo.logCardio(CardioType.ROW, now, 600, 1000.0, 50, "")
        repo.deleteCardio(a.id)
        assertEquals(listOf(CardioType.ROW), repo.cardio.first().map { it.kind })
    }

    @Test fun clearUserDataWipesCardioToo() = runTest {
        val repo = Repo(db, clock = { now })
        repo.logCardio(CardioType.RUN, now, 600, 1000.0, 50, "")
        db.clearUserData()
        assertTrue(repo.cardio.first().isEmpty())
    }

    // ---- backup ----

    @Test fun backupRoundTripKeepsCardio() {
        val d = BackupData(emptyList(), emptyList(), emptyList(), Settings(), sample.take(2).map { it.copy(id = 0) })
        val back = Backup.fromJson(Backup.toJson(d, 1))
        assertEquals(d.cardio, back.cardio)
    }

    @Test fun oldBackupWithoutCardioStillImports() {
        val json = """{"app":"OniFit","format":1,"exportedAt":1,"settings":{},"workouts":[],"library":[],"sessions":[]}"""
        assertTrue(Backup.fromJson(json).cardio.isEmpty())
    }

    @Test fun importDropsInvalidCardioRowsAndClamps() {
        val json = """{"app":"OniFit","format":1,"exportedAt":1,"settings":{},"workouts":[],"library":[],"sessions":[],
            "cardio":[{"type":"RUN","startedAt":5,"durationSec":0,"distanceM":1000,"calories":10,"notes":""},
                      {"type":"SWIM","startedAt":6,"durationSec":600,"distanceM":9999999999,"calories":999999,"notes":"ok"}]}"""
        val c = Backup.fromJson(json).cardio
        assertEquals(1, c.size)
        assertEquals(CardioType.RUN, c[0].kind)
        assertEquals(Cardio.MAX_DISTANCE_KM * Cardio.M_PER_KM, c[0].distanceM, 0.0)
        assertEquals(Cardio.MAX_CALORIES, c[0].calories)
        assertNotNull(c[0].notes)
        assertFalse(c[0].durationSec == 0)
    }

    @Test fun importReplacesCardio() = runTest {
        val repo = Repo(db, clock = { now })
        repo.logCardio(CardioType.RUN, now, 600, 1000.0, 50, "old")
        repo.importData(BackupData(emptyList(), emptyList(), emptyList(), Settings(), listOf(CardioSession(7, "ROW", now, 900, 3000.0, 120, "new"))))
        val list = repo.cardio.first()
        assertEquals(1, list.size)
        assertEquals("new", list[0].notes)
    }

    // ---- form validation and edit ----

    private val today = LocalDate.of(2026, 12, 11)

    @Test fun checkAcceptsAValidForm() {
        val c = Cardio.check("30:00", "5,5", "", "2026-12-10", km, today)
        assertNull(c.error)
        assertEquals(1800, c.input!!.durationSec)
        assertEquals(5500.0, c.input!!.distanceM, 1e-9)
        assertEquals(0, c.input!!.calories)
        assertEquals(LocalDate.of(2026, 12, 10), c.input!!.date)
    }

    @Test fun checkNamesTheFirstBadField() {
        assertEquals("Enter a duration", Cardio.check("", "", "", "2026-12-10", km, today).error)
        assertTrue(Cardio.check("12:99", "", "", "2026-12-10", km, today).error!!.startsWith("Duration"))
        assertTrue(Cardio.check("30", "1.2.3", "", "2026-12-10", km, today).error!!.startsWith("Distance"))
        assertTrue(Cardio.check("30", "1001", "", "2026-12-10", km, today).error!!.startsWith("Distance"))
        assertTrue(Cardio.check("30", "", "20001", "2026-12-10", km, today).error!!.startsWith("Calories"))
        assertTrue(Cardio.check("30", "", "", "2026-13-01", km, today).error!!.startsWith("Date"))
        assertEquals("Date is in the future", Cardio.check("30", "", "", "2026-12-12", km, today).error)
        assertNull(Cardio.check("30", "", "", "2026-12-12", km, today).input)
    }

    @Test fun editFieldsRoundTripThroughCheck() {
        val s = CardioSession(1, "RUN", 0, 3930, 10_250.0, 700, "")
        assertEquals("1:05:30", Cardio.durationField(s.durationSec))
        assertEquals("10.25", Cardio.distanceField(s.distanceM, km))
        assertEquals("", Cardio.distanceField(0.0, km))
        val c = Cardio.check(Cardio.durationField(s.durationSec), Cardio.distanceField(s.distanceM, km), "700", "2026-12-01", km, today)
        assertEquals(s.durationSec, c.input!!.durationSec)
        assertEquals(s.distanceM, c.input!!.distanceM, 1e-6)
    }

    @Test fun editKeepsTheLoggedTimeOnTheSameDay() {
        val zone = ZoneId.of("UTC")
        val logged = LocalDate.of(2026, 12, 9).atTime(7, 15).atZone(zone).toInstant().toEpochMilli()
        val now = LocalDate.of(2026, 12, 11).atTime(15, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(logged, Cardio.startedAtForEdit(LocalDate.of(2026, 12, 9), logged, now, zone))
        assertEquals(LocalDate.of(2026, 12, 8).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), Cardio.startedAtForEdit(LocalDate.of(2026, 12, 8), logged, now, zone))
        assertEquals(LocalDate.of(2026, 12, 9), Cardio.dayOf(logged, zone))
    }

    @Test fun updateReplacesFieldsAndKeepsTheId() = runTest {
        val repo = Repo(db, clock = { now })
        val a = repo.logCardio(CardioType.RUN, now, 600, 1000.0, 50, "")
        val b = repo.logCardio(CardioType.ROW, now - day, 900, 2000.0, 80, "keep")
        repo.updateCardio(a.id, CardioType.BIKE, now - 2 * day, 3600, 999_999_999.0, 300, "  edited  ")
        val list = repo.cardio.first()
        assertEquals(2, list.size)
        val e = list.first { it.id == a.id }
        assertEquals(CardioType.BIKE, e.kind)
        assertEquals(3600, e.durationSec)
        assertEquals(Cardio.MAX_DISTANCE_KM * Cardio.M_PER_KM, e.distanceM, 0.0)
        assertEquals("edited", e.notes)
        assertEquals(b, list.first { it.id == b.id })
        // Newest first after the date change.
        assertEquals(listOf(b.id, a.id), list.map { it.id })
    }

    @Test fun byTypeSummaryLine() {
        val line = com.oni3xe.oniganic.ui.byTypeSummary(Cardio.byType(sample), km)
        assertEquals("RUN 2 · 11 KM   BIKE 1 · 24 KM   ROW 1", line)
    }
}
