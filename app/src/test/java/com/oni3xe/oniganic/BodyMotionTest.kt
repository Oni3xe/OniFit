package com.oni3xe.oniganic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziActivity
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.registerRoborazziActivityToRobolectricIfNeeded
import com.oni3xe.chromekit.HudWindow
import com.oni3xe.chromekit.LocalReduceMotion
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Recovery.HOUR_MS
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Stats
import com.oni3xe.oniganic.data.Workout
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.WorkoutFull
import com.oni3xe.oniganic.ui.ActiveSession
import com.oni3xe.oniganic.data.BodyType
import com.oni3xe.oniganic.ui.figureFor
import com.oni3xe.oniganic.ui.PanelLook
import com.oni3xe.oniganic.ui.Silhouette
import com.oni3xe.oniganic.ui.Figure
import com.oni3xe.oniganic.ui.BodyFrame
import com.oni3xe.oniganic.ui.LocalBodyFrame
import com.oni3xe.oniganic.ui.BodyCanvas
import com.oni3xe.oniganic.ui.AppData
import com.oni3xe.oniganic.ui.OniActions
import com.oni3xe.oniganic.ui.OniContent
import com.oni3xe.oniganic.ui.OniUi
import com.oni3xe.oniganic.ui.RestTimer
import com.oni3xe.oniganic.ui.Screen
import com.oni3xe.oniganic.ui.Tab
import com.oni3xe.oniganic.ui.WorkoutDraft
import com.oni3xe.oniganic.ui.sessionItems
import java.io.File
import org.junit.Assert.assertTrue
import android.provider.Settings
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens ([OniContent]) with seeded fake data (no emulator needed).
 * PNGs go to build/reports/shots, or -Donifit.shots=DIR.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w400dp-h860dp-xhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class BodyMotionTest {
    private val rule = createAndroidComposeRule<RoborazziActivity>()

    @get:Rule
    val rules: TestRule = RuleChain.outerRule(RegisterRoborazziActivityMotion()).around(rule)

    private val now = 1_796_000_000_000L

    private fun ex(id: Long, pos: Int, g: BodyGroup, name: String, main: String, sec: String?, sets: Int, reps: Int, kg: Double) =
        WorkoutExercise(id, 1, pos, g.name, name, main, sec, sets, reps, kg)

    private val push = listOf(
        ex(1, 0, BodyGroup.CHEST, "Bench press", "Mid chest", "Triceps", 4, 8, 70.0),
        ex(2, 1, BodyGroup.CHEST, "Incline dumbbell press", "Upper chest", "Front deltoid", 3, 10, 26.0),
        ex(3, 2, BodyGroup.SHOULDERS, "Lateral raise", "Side deltoid", null, 3, 15, 8.0),
        ex(4, 3, BodyGroup.ARMS, "Rope pushdown", "Triceps", null, 3, 12, 25.0),
    )
    private val workouts = listOf(
        WorkoutFull(Workout(1, "Push day", 1), push),
        WorkoutFull(Workout(2, "Leg day", 2), listOf(
            ex(5, 0, BodyGroup.LEGS, "Back squat", "Quadriceps", "Glutes", 5, 5, 110.0).copy(workoutId = 2),
            ex(6, 1, BodyGroup.LEGS, "Romanian deadlift", "Hamstrings", "Erector spinae", 3, 8, 90.0).copy(workoutId = 2),
            ex(7, 2, BodyGroup.ABS, "Hanging leg raise", "Rectus abdominis", "Hip flexors", 3, 12, 0.0).copy(workoutId = 2),
        )),
        WorkoutFull(Workout(3, "Pull day", 3), listOf(
            ex(8, 0, BodyGroup.BACK, "Pull-up", "Latissimus dorsi", "Biceps", 4, 8, 0.0).copy(workoutId = 3),
            ex(9, 1, BodyGroup.BACK, "Barbell row", "Trapezius", "Rear deltoid", 4, 8, 70.0).copy(workoutId = 3),
            ex(10, 2, BodyGroup.ARMS, "Hammer curl", "Biceps", null, 3, 12, 16.0).copy(workoutId = 3),
        )),
    )

    private fun setsFor(sid: Long, w: WorkoutFull, at: Long) = w.exercises.flatMap { e ->
        (0 until e.sets).map { i ->
            SessionSet(sid * 100 + e.id * 10 + i, sid, e.id, e.name, e.group, e.mainMuscle, i, e.reps, e.weightKg + if (i == e.sets - 1) 2.5 else 0.0, at + i * 120_000L)
        }
    }

    private val history: List<SessionFull> = listOf(
        Triple(1L, workouts[0], now - 10 * HOUR_MS),
        Triple(2L, workouts[1], now - 30 * HOUR_MS),
        Triple(3L, workouts[2], now - 44 * HOUR_MS),
        Triple(4L, workouts[0], now - 72 * HOUR_MS),
        Triple(5L, workouts[1], now - 98 * HOUR_MS),
    ).map { (id, w, at) -> SessionFull(Session(id, w.workout.id, w.workout.name, at, at + 52 * 60_000L), setsFor(id, w, at)) }

    private val library = workouts.flatMap { it.exercises }.mapIndexed { i, e ->
        ExerciseEntry(e.name.lowercase(), e.name, e.group, e.mainMuscle, e.secondaryMuscle, i.toLong())
    }

    private val data = run {
        val sets = history.flatMap { it.sets }
        AppData(workouts, library, history, stats = Stats.compute(history.map { it.session }, sets, now), recovery = Recovery.compute(sets, now))
    }

    private val session = run {
        val logged = listOf(
            SessionSet(900, 9, 1, "Bench press", "CHEST", "Mid chest", 0, 8, 70.0, now - 600_000),
            SessionSet(901, 9, 1, "Bench press", "CHEST", "Mid chest", 1, 8, 70.0, now - 420_000),
            SessionSet(902, 9, 1, "Bench press", "CHEST", "Mid chest", 2, 7, 72.5, now - 240_000),
            SessionSet(903, 9, 1, "Bench press", "CHEST", "Mid chest", 3, 6, 72.5, now - 60_000),
            SessionSet(904, 9, 2, "Incline dumbbell press", "CHEST", "Upper chest", 0, 10, 26.0, now - 30_000),
        )
        ActiveSession(9, 1, "Push day", now - 22 * 60_000L, sessionItems(push, logged))
    }

    private fun frame(name: String, ui: OniUi, frame: BodyFrame?, reduce: Boolean = false, tag: String) {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduce, LocalBodyFrame provides frame) {
                CybrTheme {
                    HudWindow(
                        modifier = Modifier.padding(8.dp),
                        backdrop = { Box(Modifier.fillMaxSize().background(CybrTheme.tokens.colors.bg)) },
                    ) {
                        OniContent(ui, data, now, object : OniActions {})
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag(tag).assertExists()
        val dir = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots").resolve("anim")
        dir.mkdirs()
        val file = File(dir, name)
        rule.onRoot().captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        assertTrue("missing $file", file.isFile && file.length() > 0)
    }

    private val builder = OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(null, "Push day", push))
    private val recovery = OniUi(tab = Tab.RECOVERY)

    @Test fun drawInOutline() = frame("1-draw-in-outline.png", builder, BodyFrame(0.38f, -1f), tag = "body-animated")
    @Test fun drawInLeaders() = frame("2-draw-in-leaders.png", builder, BodyFrame(0.82f, -1f), tag = "body-animated")
    @Test fun scan() = frame("3-scan.png", builder, BodyFrame(1f, 0.27f, loop = 3), tag = "body-animated")
    /** Early-recovery (red end) glow, 3 s cycle: brightest at 0.5, dimmest at 0. No scan line. */
    @Test fun pulseBright() = frame("4-recovery-pulse-bright.png", recovery, BodyFrame(1f, -1f, pulse = 0.5f), tag = "body-animated")
    @Test fun pulseDim() = frame("5-recovery-pulse-dim.png", recovery, BodyFrame(1f, -1f, pulse = 0f), tag = "body-animated")
    /** Bars and body on the heatmap gradient (static frame). */
    @Test fun recoveryGradient() = frame("9-recovery-gradient.png", recovery, BodyFrame(1f, -1f, pulse = 0.5f), tag = "body-animated")
    /** Early draw-in (outline still tracing): the callout boxes are already fully drawn and usable. */
    @Test fun boxesVisibleImmediately() {
        frame("10-recovery-boxes-immediate.png", recovery, BodyFrame(0.2f, -1f), tag = "body-animated")
        rule.onAllNodesWithText("SHOULDERS", substring = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("%", substring = true).onFirst().assertIsDisplayed()
    }
    @Test fun heatmapConnectors() = frame("11-stats-heatmap.png", OniUi(tab = Tab.STATS, heatmapOpen = true), BodyFrame(1f, -1f), tag = "body-animated")
    @Test fun recoveryScan() = frame("6-recovery-scan.png", recovery, BodyFrame(1f, 0.33f, loop = 5), tag = "body-animated")

    /** Standalone figure (the real body canvas, no ticks): [lit] = every group in its accent, else idle. */
    private fun figureShot(name: String, lit: Boolean, figure: Figure = Silhouette.male) {
        rule.setContent {
            CybrTheme {
                val c = CybrTheme.tokens.colors
                val accent = if (!lit) emptyMap() else mapOf(BodyGroup.BACK to c.green, BodyGroup.SHOULDERS to c.cyan, BodyGroup.CHEST to c.gold, BodyGroup.ARMS to c.green, BodyGroup.ABS to c.cyan, BodyGroup.LEGS to c.gold)
                Box(Modifier.fillMaxSize().background(c.bg).padding(start = 130.dp, top = 16.dp, bottom = 16.dp)) {
                    BodyCanvas(figure, { p -> p.group?.let { accent[it] }?.let { PanelLook(it) } }, { 1f }, { -1f }, { 0f }, animated = false, modifier = Modifier.fillMaxSize(), ticks = false)
                }
            }
        }
        rule.waitForIdle()
        val file = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots").resolve(name)
        file.parentFile?.mkdirs()
        rule.onRoot().captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        assertTrue(file.isFile)
    }

    @Test fun figure() = figureShot("figure-muscular.png", lit = true)

    @Test fun femaleFront() = figureShot("figure-female-front.png", lit = true, figure = figureFor(BodyType.FEMALE))
    @Test fun femaleBack() = figureShot("figure-female-back.png", lit = true, figure = figureFor(BodyType.FEMALE, back = true))
    @Test fun glitch() = frame("7-glitch.png", recovery, BodyFrame(1f, -1f, glitch = 0.5f), tag = "body-animated")
    @Test fun recoveryExpanded() = frame("8-recovery-expanded.png", recovery.copy(openGroups = setOf(BodyGroup.LEGS)), BodyFrame(1f, -1f), tag = "body-animated")

    /** System "remove animations" (animator scale 0): no clock, full static figure. */
    @Test fun staticWhenAnimatorScaleZero() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            frame("static-animator-off.png", builder, null, tag = "body-static")
        } finally {
            Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }
}

@OptIn(ExperimentalRoborazziApi::class)
private class RegisterRoborazziActivityMotion : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            registerRoborazziActivityToRobolectricIfNeeded()
            base.evaluate()
        }
    }
}
