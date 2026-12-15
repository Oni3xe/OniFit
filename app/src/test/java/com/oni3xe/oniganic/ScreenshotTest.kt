package com.oni3xe.oniganic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziActivity
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.registerRoborazziActivityToRobolectricIfNeeded
import com.oni3xe.chromekit.HudWindow
import com.oni3xe.chromekit.LocalReduceMotion
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.Cardio
import com.oni3xe.oniganic.data.CardioSession
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.Recovery.HOUR_MS
import com.oni3xe.oniganic.data.Session
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.SessionSet
import com.oni3xe.oniganic.data.Stats
import com.oni3xe.oniganic.data.Workout
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.WorkoutFull
import com.oni3xe.oniganic.ui.ActiveSession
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class ScreenshotTest {
    private val rule = createAndroidComposeRule<RoborazziActivity>()

    @get:Rule
    val rules: TestRule = RuleChain.outerRule(RegisterRoborazziActivity()).around(rule)

    private val now = 1_796_000_000_000L

    private fun ex(id: Long, pos: Int, g: BodyGroup, name: String, main: String, sec: String?, sets: Int, reps: Int, kg: Double) =
        WorkoutExercise(id, 1, pos, g.name, name, main, sec, sets, reps, kg)

    private val push = listOf(
        ex(1, 0, BodyGroup.CHEST, "Chest bench press", "Mid chest", "Triceps", 4, 8, 70.0),
        ex(2, 1, BodyGroup.CHEST, "Incline dumbbell chest press", "Upper chest", "Front deltoid", 3, 10, 26.0),
        ex(3, 2, BodyGroup.SHOULDERS, "Shoulder lateral raise", "Side deltoid", null, 3, 15, 8.0),
        ex(4, 3, BodyGroup.ARMS, "Triceps rope pushdown", "Triceps", null, 3, 12, 25.0),
    )
    private val workouts = listOf(
        WorkoutFull(Workout(1, "Push day", 1), push),
        WorkoutFull(Workout(2, "Leg day", 2), listOf(
            ex(5, 0, BodyGroup.LEGS, "Quad back squat", "Quadriceps", "Glutes", 5, 5, 110.0).copy(workoutId = 2),
            ex(6, 1, BodyGroup.LEGS, "Hamstring Romanian deadlift", "Hamstrings", "Erector spinae", 3, 8, 90.0).copy(workoutId = 2),
            ex(7, 2, BodyGroup.ABS, "Abs hanging leg raise", "Rectus abdominis", "Hip flexors", 3, 12, 0.0).copy(workoutId = 2),
        )),
        WorkoutFull(Workout(3, "Pull day", 3), listOf(
            ex(8, 0, BodyGroup.BACK, "Lat pull-up", "Latissimus dorsi", "Biceps", 4, 8, 0.0).copy(workoutId = 3),
            ex(9, 1, BodyGroup.BACK, "Back barbell row", "Trapezius", "Rear deltoid", 4, 8, 70.0).copy(workoutId = 3),
            ex(10, 2, BodyGroup.ARMS, "Biceps hammer curl", "Biceps", null, 3, 12, 16.0).copy(workoutId = 3),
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

    private val cardio = listOf(
        CardioSession(3, "BIKE", now - 20 * HOUR_MS, 3_600, 24_500.0, 610, "Canal loop"),
        CardioSession(2, "RUN", now - 50 * HOUR_MS, 1_725, 5_000.0, 380, ""),
        CardioSession(1, "ROW", now - 120 * HOUR_MS, 1_500, 5_200.0, 290, "Steady state"),
        CardioSession(4, "WALK", now - 400 * HOUR_MS, 2_700, 3_100.0, 150, ""),
    ).sortedByDescending { it.startedAt }

    private val data = run {
        val sets = history.flatMap { it.sets }
        AppData(workouts, library, history, stats = Stats.compute(history.map { it.session }, sets, now), recovery = Recovery.compute(sets, now), cardio = cardio)
    }

    private val session = run {
        val logged = listOf(
            SessionSet(900, 9, 1, "Chest bench press", "CHEST", "Mid chest", 0, 8, 70.0, now - 600_000),
            SessionSet(901, 9, 1, "Chest bench press", "CHEST", "Mid chest", 1, 8, 70.0, now - 420_000),
            SessionSet(902, 9, 1, "Chest bench press", "CHEST", "Mid chest", 2, 7, 72.5, now - 240_000),
            SessionSet(903, 9, 1, "Chest bench press", "CHEST", "Mid chest", 3, 6, 72.5, now - 60_000),
            SessionSet(904, 9, 2, "Incline dumbbell chest press", "CHEST", "Upper chest", 0, 10, 26.0, now - 30_000),
        )
        ActiveSession(9, 1, "Push day", now - 22 * 60_000L, sessionItems(push, logged))
    }

    private fun shot(name: String, ui: OniUi, expect: String) {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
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
        rule.onAllNodesWithText(expect, substring = true, ignoreCase = true).onFirst().assertExists()
        val dir = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots")
        dir.mkdirs()
        val file = File(dir, name)
        rule.onRoot().captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        assertTrue("missing $file", file.isFile && file.length() > 0)
    }

    @Test fun historyDeleteDialog() = shot(
        "history-delete.png",
        OniUi(tab = Tab.HISTORY, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteHistory(1L, "Push day", "MON 30 NOV 18:00")),
        "Delete workout log?",
    )

    @Test fun longPressAsksToDeleteTapExpands() {
        var asked: com.oni3xe.oniganic.ui.Dialog? = null
        var toggled: Long? = null
        val id = data.history.first().session.id
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                CybrTheme {
                    OniContent(OniUi(tab = Tab.HISTORY), data, now, object : OniActions {
                        override fun showDialog(d: com.oni3xe.oniganic.ui.Dialog?) { asked = d }
                        override fun toggleExpanded(sessionId: Long) { toggled = sessionId }
                    })
                }
            }
        }
        rule.onNodeWithTag("history-$id").performTouchInput { longClick() }
        rule.waitForIdle()
        val d = asked as com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteHistory
        assertEquals(id, d.id)
        assertEquals(null, toggled)
        rule.onNodeWithTag("history-$id").performClick()
        rule.waitForIdle()
        assertEquals(id, toggled)
        rule.onAllNodesWithText("Nuke history", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test fun nukeHistoryLivesInTheMoreMenu() {
        var asked: com.oni3xe.oniganic.ui.Dialog? = null
        content(OniUi(tab = Tab.HISTORY), object : OniActions { override fun showDialog(d: com.oni3xe.oniganic.ui.Dialog?) { asked = d } })
        dock("MORE").performClick()
        rule.waitForIdle()
        listOf("LIBRARY", "EXPORT", "IMPORT", "NUKE HISTORY").forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText("NUKE HISTORY").performClick()
        rule.waitForIdle()
        assertEquals(com.oni3xe.oniganic.ui.Dialog.ConfirmNukeHistory, asked)
        // The menu closes before the item runs.
        rule.onAllNodesWithText("NUKE HISTORY").assertCountEquals(0)
    }

    @Test fun moreMenuItemsRunTheirActions() {
        var opened: Screen? = null
        var exported = 0
        var imported = 0
        val actions = object : OniActions {
            override fun open(screen: Screen) { opened = screen }
            override fun exportBackup() { exported++ }
            override fun importBackup() { imported++ }
        }
        content(OniUi(tab = Tab.STATS), actions)
        dock("MORE").performClick(); rule.waitForIdle()
        rule.onNodeWithText("LIBRARY").performClick(); rule.waitForIdle()
        assertEquals(Screen.Library, opened)
        dock("MORE").performClick(); rule.waitForIdle()
        rule.onNodeWithText("EXPORT").performClick(); rule.waitForIdle()
        dock("MORE").performClick(); rule.waitForIdle()
        rule.onNodeWithText("IMPORT").performClick(); rule.waitForIdle()
        assertEquals(1, exported)
        assertEquals(1, imported)
    }

    @Test fun moreNukeDialog() = shot("more-nuke-dialog.png", OniUi(dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmNukeHistory), "Export important data first")

    @Test fun mainHistory() = shot("main-history.png", OniUi(tab = Tab.HISTORY, expanded = setOf(1L)), "Push day")
    @Config(sdk = [33], qualifiers = "w360dp-h740dp-xhdpi")
    @Test fun mainRecoveryNarrow() = shot("main-recovery-360dp.png", OniUi(tab = Tab.RECOVERY), "Recovery")
    @Test fun mainStats() = shot("main-stats.png", OniUi(tab = Tab.STATS), "Total reps")
    @Test fun statsHeatmap() = shot("main-stats-heatmap.png", OniUi(tab = Tab.STATS, heatmapOpen = true), "REPS")
    @Test fun mainRecovery() = shot("main-recovery.png", OniUi(tab = Tab.RECOVERY), "Shoulders")
    @Test fun mainSettings() = shot("main-settings.png", OniUi(tab = Tab.SETTINGS), "Full recovery time")
    @Test fun createWorkout() = shot(
        "create-workout.png",
        OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(null, "Push day", push)),
        "Chest bench press",
    )
    @Test fun createWorkoutEmpty() = shot("create-workout-empty.png", OniUi(stack = listOf(Screen.Main, Screen.Builder)), "add set")
    @Test fun setEditor() = shot(
        "set-editor.png",
        OniUi(stack = listOf(Screen.Main, Screen.Builder, Screen.Editor(BodyGroup.CHEST, 0)), draft = WorkoutDraft(null, "Push day", push)),
        "Main muscle",
    )
    @Test fun startList() = shot("start-workout.png", OniUi(stack = listOf(Screen.Main, Screen.StartList)), "CREATE")
    @Test fun sessionScreen() = shot(
        "session.png",
        OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, rest = RestTimer(now - 30_000, now + 60_000)),
        "DONE",
    )
    /** Fresh workout, then one set completed: the rest box and every slot stay where they were. */
    @Test fun completingASetDoesNotShiftLayout() {
        val fresh = ActiveSession(9, 1, "Push day", now - 60_000L, sessionItems(push, emptyList()))
        val state = mutableStateOf(OniUi(stack = listOf(Screen.Main, Screen.Session), session = fresh))
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                CybrTheme {
                    HudWindow(
                        modifier = Modifier.padding(8.dp),
                        backdrop = { Box(Modifier.fillMaxSize().background(CybrTheme.tokens.colors.bg)) },
                    ) { OniContent(state.value, data, now, object : OniActions {}) }
                }
            }
        }
        val dir = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots").also { it.mkdirs() }
        val tags = listOf("rest-box", "slot-0-0", "slot-0-3", "slot-1-0", "slot-1-2")
        fun bounds() = tags.associateWith { rule.onNodeWithTag(it, useUnmergedTree = true).getBoundsInRoot() }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(dir, "session-before-set.png"), RoborazziOptions(taskType = RoborazziTaskType.Record))
        val before = bounds()
        val set = SessionSet(950, 9, 1, "Chest bench press", "CHEST", "Mid chest", 0, 8, 70.0, now - 5_000)
        state.value = state.value.copy(
            session = fresh.copy(items = sessionItems(push, listOf(set))),
            rest = RestTimer(now - 5_000, now + 85_000),
        )
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(dir, "session-after-set.png"), RoborazziOptions(taskType = RoborazziTaskType.Record))
        assertEquals(before, bounds())
        rule.onAllNodesWithText("1·8×70", substring = true).onFirst().assertExists()
    }

    // ---- feedback round: Add/Edit exercise screen, Start workout list, top and bottom buttons ----

    private val editorUi = OniUi(stack = listOf(Screen.Main, Screen.Builder, Screen.Editor(BodyGroup.CHEST, null)), draft = WorkoutDraft(null, "Push day", push))

    private fun content(ui: OniUi, actions: OniActions = object : OniActions {}) = rule.setContent {
        CompositionLocalProvider(LocalReduceMotion provides true) {
            CybrTheme {
                HudWindow(
                    modifier = Modifier.padding(8.dp),
                    backdrop = { Box(Modifier.fillMaxSize().background(CybrTheme.tokens.colors.bg)) },
                ) { OniContent(ui, data, now, actions) }
            }
        }
    }

    /** A dock card by its word: the kit draws `[ WORD ]` or the bare `WORD`, whichever fits the card. */
    private fun dock(label: String) = rule.onNode(hasText("[ ${label.uppercase()} ]") or hasText(label.uppercase()))

    private fun capture(name: String) {
        val dir = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots").also { it.mkdirs() }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(dir, name), RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    @Test fun editorSearchLabelHintAndTopBack() {
        content(editorUi)
        rule.onNodeWithText("SEARCH OR\nCREATE NEW").assertExists()
        rule.onNodeWithText("Enter a new name to save a new exercise").assertExists()
        // Navigation sits at the bottom, not under the title.
        val title = rule.onNodeWithText("// CHEST · SET").getBoundsInRoot()
        val back = dock("BACK").getBoundsInRoot()
        val save = dock("SAVE SET").getBoundsInRoot()
        assertTrue("back ${back.top} under title ${title.bottom}", back.top >= title.bottom)
        assertEquals("save and back share a bottom row", save.top.value, back.top.value, 0.6f)
        capture("editor-search.png")
    }

    @Test fun savedExercisesShowFourRowsAndScroll() {
        content(editorUi)
        val list = "saved-exercises"
        val rows = data.library.map { "saved-${it.key}" }
        val shown = rows.count { runCatching { rule.onNodeWithTag(it).assertIsDisplayed() }.isSuccess }
        assertEquals(4, shown)
        // The box is exactly four rows tall (plus four 1dp separators).
        val box = rule.onNodeWithTag(list).getBoundsInRoot()
        assertEquals(64f * 4 + 4, (box.bottom - box.top).value, 0.6f)
        // Kit list rows (64dp) under full-width separators: the list spans the page.
        val row = rule.onNodeWithTag(rows.first()).getBoundsInRoot()
        assertEquals(64f, (row.bottom - row.top).value, 0.6f)
        assertEquals(box.left.value, row.left.value, 0.6f)
        assertEquals(box.right.value, row.right.value, 0.6f)
        rule.onNodeWithTag(rows.last()).performScrollTo().assertIsDisplayed()
        capture("editor-saved-list-scrolled.png")
    }

    @Test fun longPressSavedExerciseOpensRenameRemove() {
        var asked: com.oni3xe.oniganic.ui.Dialog? = null
        content(editorUi, object : OniActions { override fun showDialog(d: com.oni3xe.oniganic.ui.Dialog?) { asked = d } })
        val e = data.library.first()
        rule.onNodeWithTag("saved-${e.key}").performTouchInput { longClick() }
        rule.waitForIdle()
        assertEquals(com.oni3xe.oniganic.ui.Dialog.ExerciseActions(e.key, e.name), asked)
    }

    @Test fun exerciseActionsAndRenameDialogs() {
        val e = data.library.first()
        content(OniUi(stack = editorUi.stack, draft = editorUi.draft, dialog = com.oni3xe.oniganic.ui.Dialog.ExerciseActions(e.key, e.name)))
        rule.onNodeWithText("RENAME").assertExists()
        rule.onNodeWithText("REMOVE").assertExists()
        rule.onNodeWithText("BACK").assertExists()
        rule.onAllNodesWithText("Cancel", ignoreCase = true).assertCountEquals(0)
        capture("exercise-long-press-popup.png")
    }

    @Test fun saveButtonSaysNewForNewNames() {
        content(editorUi)
        dock("SAVE SET").assertExists()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Zottman curl")
        rule.waitForIdle()
        dock("SAVE NEW").assertExists()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Chest bench press")
        rule.waitForIdle()
        dock("SAVE SET").assertExists()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("chest BENCH press ")
        rule.waitForIdle()
        dock("SAVE SET").assertExists()
    }

    @Test fun showMoreExpandsAndMovesToTheBottomAsShowLess() {
        content(editorUi)
        rule.onAllNodesWithText("Inner thighs", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onNodeWithText("SHOW MORE").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("SHOW MORE").assertDoesNotExist()
        val less = rule.onNodeWithText("SHOW LESS").performScrollTo().getBoundsInRoot()
        val ham = rule.onAllNodesWithText("Inner thighs", substring = true, ignoreCase = true).onFirst().getBoundsInRoot()
        assertTrue("show less ${less.top} below the expanded list ${ham.bottom}", less.top >= ham.bottom)
        capture("editor-show-less.png")
        rule.onNodeWithText("SHOW LESS").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("SHOW MORE").assertExists()
    }

    @Test fun startListEditSitsOnTheRowEnd() {
        content(OniUi(stack = listOf(Screen.Main, Screen.StartList)))
        data.workouts.forEach { w ->
            val row = rule.onNodeWithTag("workout-${w.workout.id}", useUnmergedTree = true).getBoundsInRoot()
            val edit = rule.onNodeWithTag("edit-${w.workout.id}", useUnmergedTree = true).getBoundsInRoot()
            assertTrue("edit inside the row", edit.top >= row.top - 0.6.dp && edit.bottom <= row.bottom + 0.6.dp)
            assertEquals("edit centred on the row", (row.top + row.bottom).value / 2, (edit.top + edit.bottom).value / 2, 1f)
            assertEquals("edit on the row's end (gutter)", (row.right - 12.dp).value, edit.right.value, 0.6f)
        }
        capture("start-workout-edit.png")
    }

    @Test fun startListHasSavedWorkoutsTitleAndBottomCreateAndBack() {
        content(OniUi(stack = listOf(Screen.Main, Screen.StartList)))
        rule.onNodeWithText("// SAVED WORKOUTS").assertExists()
        val last = rule.onNodeWithTag("workout-${data.workouts.last().workout.id}", useUnmergedTree = true).getBoundsInRoot()
        val create = dock("CREATE").getBoundsInRoot()
        val back = dock("BACK").getBoundsInRoot()
        assertTrue(create.top >= last.bottom && back.top >= last.bottom)
        assertEquals(create.top.value, back.top.value, 0.6f)
        assertEquals(create.bottom.value, back.bottom.value, 0.6f)
        assertTrue("two buttons: primary left, back far right", create.right <= back.left)
        dock("CREATE").assertIsDisplayed()
    }

    @Test fun otherScreensKeepNavAtTheBottom() {
        content(OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(7L, "Push day", push)))
        val title = rule.onNodeWithText("// EDIT WORKOUT").getBoundsInRoot()
        val back = dock("BACK").getBoundsInRoot()
        val save = dock("SAVE").getBoundsInRoot()
        val delete = dock("DELETE").getBoundsInRoot()
        assertTrue(back.top >= title.bottom)
        assertEquals(save.top.value, back.top.value, 0.6f)
        assertEquals(delete.top.value, back.top.value, 0.6f)
        assertTrue("edit dock: [ DELETE ] [ SAVE ] [ BACK ]", delete.right <= save.left && save.right <= back.left)
        rule.onAllNodesWithText("DELETE WORKOUT", substring = true, ignoreCase = true).assertCountEquals(0)
        capture("builder-edit-buttons.png")
    }

    @Test fun sessionNavIsFinishAndBackAtTheBottom() {
        content(OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, rest = RestTimer(now - 30_000, now + 60_000)))
        val title = rule.onNodeWithText("// PUSH DAY").getBoundsInRoot()
        val finish = dock("FINISH").getBoundsInRoot()
        val back = dock("BACK").getBoundsInRoot()
        val discard = dock("DELETE").getBoundsInRoot()
        assertTrue(finish.top >= title.bottom && back.top >= title.bottom)
        assertEquals(finish.top.value, back.top.value, 0.6f)
        assertTrue("[ DELETE ] [ FINISH ] [ BACK ]", discard.right <= finish.left && finish.right <= back.left)
        capture("session-nav-bottom.png")
    }

    @Test fun libraryBackIsAtTheBottom() {
        content(OniUi(stack = listOf(Screen.Main, Screen.Library)))
        val title = rule.onNodeWithText("// EXERCISE LIBRARY").getBoundsInRoot()
        val back = dock("BACK").getBoundsInRoot()
        assertTrue(back.top >= title.bottom)
        capture("library-nav-bottom.png")
    }

    @Test fun backOnADirtyBuilderAsksThenKeepsOrDiscards() {
        var left = 0
        val ui = OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(null, "Push day", push))
        assertTrue(com.oni3xe.oniganic.ui.hasUnsavedChanges(ui, data))
        content(ui, object : OniActions { override fun back() { left++ } })
        dock("BACK").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("DISCARD CHANGES?").assertExists()
        rule.onNodeWithText("Your edits will be lost.").assertExists()
        assertEquals(0, left)
        capture("back-confirm.png")
        rule.onNodeWithText("KEEP EDITING").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("DISCARD CHANGES?").assertDoesNotExist()
        assertEquals(0, left)
        dock("BACK").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("DISCARD").performClick()
        rule.waitForIdle()
        assertEquals(1, left)
    }

    @Test fun backOnACleanBuilderLeavesAtOnce() {
        var left = false
        val ui = OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft())
        assertFalse(com.oni3xe.oniganic.ui.hasUnsavedChanges(ui, data))
        content(ui, object : OniActions { override fun back() { left = true } })
        dock("BACK").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("DISCARD CHANGES?").assertDoesNotExist()
        assertTrue(left)
    }

    @Test fun backOnADirtySetEditorAsks() {
        var left = false
        content(editorUi, object : OniActions { override fun back() { left = true } })
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Zottman curl")
        dock("BACK").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("DISCARD CHANGES?").assertExists()
        assertFalse(left)
    }

    // ---- cardio ----

    /** The cardio form on its own: a text field inside a dialog window never idles under Robolectric. */
    private fun cardioForm(old: CardioSession?, actions: OniActions) = rule.setContent {
        CompositionLocalProvider(LocalReduceMotion provides true) {
            CybrTheme {
                HudWindow(
                    modifier = Modifier.padding(8.dp),
                    backdrop = { Box(Modifier.fillMaxSize().background(CybrTheme.tokens.colors.bg)) },
                ) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
                        com.oni3xe.oniganic.ui.CardioLogForm(old, WeightUnit.KG, actions, today = Cardio.dayOf(now), clock = { now })
                    }
                }
            }
        }
    }

    private fun button(label: String) = rule.onNode(hasText("[ ${label.uppercase()} ]") or hasText(label.uppercase()))

    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]

    @Test fun cardioFormShots() {
        cardioForm(null, object : OniActions {})
        rule.waitForIdle()
        field(0).performTextInput("27:30")
        field(1).performTextInput("5")
        rule.waitForIdle()
        rule.onNodeWithText("// AVG PACE 5:30/KM").assertExists()
        capture("cardio-log-form.png")
    }

    @Test fun cardioFormSavesParsedValues() {
        var saved: List<Any>? = null
        cardioForm(null, object : OniActions {
            override fun logCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {
                saved = listOf(type, startedAt, durationSec, distanceM, calories, notes)
            }
        })
        rule.onNodeWithText("Bike", ignoreCase = true).performClick()
        field(0).performTextInput("1:02:03")
        field(1).performTextInput("20,5")
        field(2).performTextInput("640")
        field(4).performTextInput("Canal loop")
        button("Save").performClick()
        rule.waitForIdle()
        assertEquals(listOf(CardioType.BIKE, now, 3723, 20_500.0, 640, "Canal loop"), saved)
    }

    @Test fun cardioFormShowsTheErrorAndBlocksSave() {
        var saved = false
        cardioForm(null, object : OniActions {
            override fun logCardio(type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) { saved = true }
        })
        field(0).performTextInput("12:99")
        rule.waitForIdle()
        rule.onNodeWithText("DURATION", substring = true).assertExists()
        button("Save").performClick()
        rule.waitForIdle()
        assertFalse(saved)
    }

    @Test fun cardioEditPrefillsKeepsTimeAndOffersDelete() {
        val old = cardio.first()
        var updated: Pair<Long, Long>? = null
        var dialog: com.oni3xe.oniganic.ui.Dialog? = null
        cardioForm(old, object : OniActions {
            override fun updateCardio(id: Long, type: CardioType, startedAt: Long, durationSec: Int, distanceM: Double, calories: Int, notes: String) {
                updated = id to startedAt
            }
            override fun showDialog(d: com.oni3xe.oniganic.ui.Dialog?) { dialog = d }
        })
        rule.onNodeWithText("Canal loop").assertExists()
        rule.onNodeWithText("24.5").assertExists()
        capture("cardio-edit-form.png")
        button("Save").performClick()
        rule.waitForIdle()
        assertEquals(old.id to old.startedAt, updated)
        button("Delete").performClick()
        rule.waitForIdle()
        assertTrue(dialog is com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteCardio)
    }

    @Test fun cardioRowTapEditsLongPressDeletes() {
        var dialog: com.oni3xe.oniganic.ui.Dialog? = null
        content(OniUi(tab = Tab.CARDIO), object : OniActions { override fun showDialog(d: com.oni3xe.oniganic.ui.Dialog?) { dialog = d } })
        val first = cardio.first()
        rule.onNodeWithTag("cardio-${first.id}").performClick()
        rule.waitForIdle()
        assertEquals(com.oni3xe.oniganic.ui.Dialog.CardioLog(first.id), dialog)
        rule.onNodeWithTag("cardio-${first.id}").performTouchInput { longClick() }
        rule.waitForIdle()
        assertTrue(dialog is com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteCardio)
        rule.onNodeWithTag("cardio-by-type").assertExists()
    }

    // ---- layout standard v2 ----

    @Test fun mainTabsEndWithSettingsAndDockIsStartCreateMore() {
        content(OniUi(tab = Tab.HISTORY))
        // Four page tabs: the kit measures the labels and may draw Settings as its 3-bar tab, still last.
        val tabs = listOf("History", "Stats", "Recovery", "Cardio", "Settings").map { rule.onNodeWithContentDescription(it).getBoundsInRoot() }
        tabs.zipWithNext().forEach { (l, r) -> assertTrue("tab order", l.right <= r.left) }
        val start = dock("START").getBoundsInRoot()
        val create = dock("CREATE").getBoundsInRoot()
        val more = dock("MORE").getBoundsInRoot()
        assertTrue("[ START ] [ CREATE ] [ MORE ]", start.right <= create.left && create.right <= more.left)
        assertEquals(start.top.value, more.top.value, 0.6f)
        assertTrue("tabs on top, dock at the bottom", tabs.first().bottom <= start.top)
        rule.onAllNodesWithText("Cancel", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test fun liveWorkoutShowsResumeInTheStartSlot() =
        shot("main-live.png", OniUi(tab = Tab.HISTORY, session = session), "RESUME")

    @Test fun settingsTabStartsWithTheme() {
        var tab: Tab? = null
        content(OniUi(tab = Tab.HISTORY), object : OniActions { override fun selectTab(t: Tab) { tab = t } })
        rule.onNodeWithContentDescription("Settings").performClick()
        assertEquals(Tab.SETTINGS, tab)
    }

    @Test fun settingsPageThemeComesFirst() {
        content(OniUi(tab = Tab.SETTINGS))
        // Positions before clipping: the app's sections sit below the fold.
        val theme = rule.onNodeWithText("THEME").fetchSemanticsNode().positionInRoot.y
        val workout = rule.onNodeWithText("WORKOUT").fetchSemanticsNode().positionInRoot.y
        assertTrue("THEME first ($theme < $workout)", theme < workout)
    }

    @Test fun libraryEdit() = shot(
        "library-edit.png", OniUi(stack = listOf(Screen.Main, Screen.Library, Screen.LibraryEdit(library.first().key))), "DELETE",
    )
    @Test fun setEditorNew() = shot("set-editor-new.png", editorUi, "SEARCH OR")
    @Test fun confirmStartDialog() = shot(
        "dialog-start.png", OniUi(stack = listOf(Screen.Main, Screen.StartList), dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmStart(1, "Push day")), "Start workout?",
    )
    @Test fun finishDialog() = shot(
        "dialog-finish.png", OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmFinish), "Finish workout?",
    )
    @Config(sdk = [33], qualifiers = "w360dp-h740dp-xhdpi")
    @Test fun mainHistoryNarrow() = shot("main-history-360dp.png", OniUi(tab = Tab.HISTORY), "Push day")
    @Config(sdk = [33], qualifiers = "w360dp-h740dp-xhdpi")
    @Test fun sessionNarrow() = shot(
        "session-360dp.png", OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, rest = RestTimer(now - 30_000, now + 60_000)), "DONE",
    )
    @Config(sdk = [33], qualifiers = "w360dp-h740dp-xhdpi")
    @Test fun setEditorNarrow() = shot(
        "set-editor-360dp.png",
        OniUi(stack = listOf(Screen.Main, Screen.Builder, Screen.Editor(BodyGroup.CHEST, 0)), draft = WorkoutDraft(null, "Push day", push)),
        "SAVE",
    )

    @Test fun setupPopup() = shot("setup.png", OniUi(dialog = com.oni3xe.oniganic.ui.Dialog.Setup), "Skip leg day")
    @Test fun recoveryExpanded() = shot("main-recovery-expanded.png", OniUi(tab = Tab.RECOVERY, openGroups = setOf(BodyGroup.LEGS)), "Inner thighs")
    @Test fun library() = shot("library.png", OniUi(stack = listOf(Screen.Main, Screen.Library)), "Quad back squat")

    // ---- every screen at 360dp and 411dp (layout standard v2, ChromeKit 1.5.2) ----

    private class Shot(val name: String, val ui: OniUi, val expect: String, val then: (() -> Unit)? = null)


    private fun everyScreen(): List<Shot> = listOf(
        Shot("main-history", OniUi(tab = Tab.HISTORY, expanded = setOf(1L)), "Push day"),
        Shot("main-history-delete", OniUi(tab = Tab.HISTORY, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteHistory(1L, "Push day", "MON 30 NOV 18:00")), "Delete workout log?"),
        Shot("main-stats", OniUi(tab = Tab.STATS), "Total reps"),
        Shot("main-stats-heatmap", OniUi(tab = Tab.STATS, heatmapOpen = true), "REPS"),
        Shot("main-recovery", OniUi(tab = Tab.RECOVERY), "Shoulders"),
        Shot("main-recovery-open", OniUi(tab = Tab.RECOVERY, openGroups = setOf(BodyGroup.LEGS)), "Inner thighs"),
        Shot("main-cardio", OniUi(tab = Tab.CARDIO), "Last 7 days"),
        Shot("cardio-delete-dialog", OniUi(tab = Tab.CARDIO, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteCardio(3, "Bike")), "Delete cardio log?"),
        Shot("main-settings", OniUi(tab = Tab.SETTINGS), "THEME"),
        Shot("main-settings-app", OniUi(tab = Tab.SETTINGS), "Full recovery time") { rule.onNodeWithText("RUN SETUP").performScrollTo() },
        Shot("main-live", OniUi(tab = Tab.HISTORY, session = session), "RESUME"),
        Shot("main-more-menu", OniUi(tab = Tab.HISTORY), "NUKE HISTORY") { dock("MORE").performClick() },
        Shot("main-nuke-dialog", OniUi(tab = Tab.HISTORY, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmNukeHistory), "Export important data first"),
        Shot("main-import-dialog", OniUi(tab = Tab.HISTORY, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmImport("3 workouts, 9 exercises, 5 logged sessions")), "3 workouts"),
        Shot("setup", OniUi(dialog = com.oni3xe.oniganic.ui.Dialog.Setup), "Skip leg day"),
        Shot("start-workout", OniUi(stack = listOf(Screen.Main, Screen.StartList)), "Push day"),
        Shot("start-dialog", OniUi(stack = listOf(Screen.Main, Screen.StartList), dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmStart(1, "Push day")), "Start workout?"),
        Shot("create-workout-empty", OniUi(stack = listOf(Screen.Main, Screen.Builder)), "add set"),
        Shot("create-workout", OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(null, "Push day", push)), "Chest bench press"),
        Shot("create-workout-back-confirm", OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(null, "Push day", push)), "DISCARD CHANGES?") {
            dock("BACK").performClick()
        },
        Shot("edit-workout", OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(1L, "Push day", push)), "Chest bench press"),
        Shot("edit-workout-delete-dialog", OniUi(stack = listOf(Screen.Main, Screen.Builder), draft = WorkoutDraft(1L, "Push day", push), dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteWorkout(1L, "Push day")), "Push day"),
        Shot("set-editor-new", editorUi, "SEARCH OR"),
        Shot("set-editor-edit", OniUi(stack = listOf(Screen.Main, Screen.Builder, Screen.Editor(BodyGroup.CHEST, 0)), draft = WorkoutDraft(null, "Push day", push)), "Main muscle"),
        Shot("set-editor-exercise-actions", OniUi(stack = editorUi.stack, draft = editorUi.draft, dialog = com.oni3xe.oniganic.ui.Dialog.ExerciseActions(library.first().key, library.first().name)), "RENAME"),
        Shot("session", OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, rest = RestTimer(now - 30_000, now + 60_000)), "DONE"),
        Shot("session-finish-dialog", OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmFinish), "Finish workout?"),
        Shot("session-discard-dialog", OniUi(stack = listOf(Screen.Main, Screen.Session), session = session, dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDiscard), "Push day"),
        Shot("library", OniUi(stack = listOf(Screen.Main, Screen.Library)), "Chest bench press"),
        Shot("library-edit", OniUi(stack = listOf(Screen.Main, Screen.Library, Screen.LibraryEdit(library.first().key))), "Body part"),
        Shot("library-delete-dialog", OniUi(stack = listOf(Screen.Main, Screen.Library, Screen.LibraryEdit(library.first().key)), dialog = com.oni3xe.oniganic.ui.Dialog.ConfirmDeleteExercise(library.first().key, library.first().name)), "Chest bench press"),
    )

    /** One composition, every screen in turn; each PNG is the whole screen (popups and dialogs included). */
    private fun everyScreenAt(width: String) {
        val dir = File(System.getProperty("onifit.shots").takeUnless { it.isNullOrBlank() } ?: "build/reports/shots", "v2.2").also { it.mkdirs() }
        // Library: one exercise no workout uses, so a dimmed row shows.
        val lib = library + ExerciseEntry("zottman curl", "Zottman curl", BodyGroup.ARMS.name, "Biceps", "Forearms", 99L)
        val state = mutableStateOf(OniUi())
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                CybrTheme {
                    HudWindow(
                        modifier = Modifier.padding(8.dp),
                        backdrop = { Box(Modifier.fillMaxSize().background(CybrTheme.tokens.colors.bg)) },
                    ) { androidx.compose.runtime.key(state.value) { OniContent(state.value, data.copy(library = lib), now, object : OniActions {}) } }
                }
            }
        }
        everyScreen().forEach { s ->
            state.value = s.ui
            rule.waitForIdle()
            s.then?.invoke()
            rule.waitForIdle()
            rule.onAllNodesWithText(s.expect, substring = true, ignoreCase = true).onFirst().assertExists()
            rule.onAllNodesWithText("Cancel", ignoreCase = true).assertCountEquals(0)
            val file = File(dir, "${s.name}-$width.png")
            captureScreenRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
            assertTrue("missing $file", file.isFile && file.length() > 0)
        }
    }

    /**
     * The session dock's left button stays DELETE (spoken "Discard workout"): with ChromeKit 1.5.1's measured
     * labels, `[ DISCARD ]` does not fit a 411dp phone's three-button dock and would drop all three cards
     * to bare labels, while `[ DELETE ]` keeps the brackets. Neither is ever scaled down.
     */
    @Test fun sessionDockKeepsDeleteBecauseDiscardDoesNotFit() {
        val faces = mutableMapOf<String, List<com.oni3xe.chromekit.HudDockFace>>()
        rule.setContent {
            CybrTheme {
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val type = CybrTheme.tokens.type
                val density = androidx.compose.ui.platform.LocalDensity.current.density
                for (screen in listOf(360f, 411f)) for (first in listOf("Discard", "Delete")) {
                    val m = com.oni3xe.chromekit.hudDockMetrics(3, screen - 16f)
                    faces["$first@$screen"] = com.oni3xe.chromekit.hudDockFaces(listOf(first to null, "Finish" to null, "Back" to null), m.buttonWidthDp, m.label) { text, header ->
                        measurer.measure(text, if (header) type.header else type.label, maxLines = 1, softWrap = false).size.width / density
                    }
                }
            }
        }
        rule.waitForIdle()
        for (screen in listOf(360f, 411f)) {
            assertTrue(faces.getValue("Delete@$screen").all { it.scale == 1f })
            assertTrue(faces.getValue("Delete@$screen").first().tier.ordinal <= faces.getValue("Discard@$screen").first().tier.ordinal)
        }
        assertEquals("[ DELETE ]", faces.getValue("Delete@411.0").first().text)
        assertEquals("DISCARD", faces.getValue("Discard@411.0").first().text)
    }

    @Config(sdk = [33], qualifiers = "w360dp-h740dp-xhdpi")
    @Test fun everyScreenAt360dp() = everyScreenAt("360dp")

    @Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
    @Test fun everyScreenAt411dp() = everyScreenAt("411dp")
}

@OptIn(ExperimentalRoborazziApi::class)
private class RegisterRoborazziActivity : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            registerRoborazziActivityToRobolectricIfNeeded()
            base.evaluate()
        }
    }
}
