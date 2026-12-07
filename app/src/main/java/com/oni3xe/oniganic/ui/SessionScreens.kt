package com.oni3xe.oniganic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oni3xe.chromekit.HudDock
import com.oni3xe.chromekit.HudDockAction
import com.oni3xe.chromekit.HudDockEnd
import com.oni3xe.chromekit.HudEmptyState
import com.oni3xe.chromekit.HudList
import com.oni3xe.chromekit.HudListRow
import com.oni3xe.chromekit.HudRowButton
import com.oni3xe.chromekit.HudWindowButton
import com.oni3xe.chromekit.HudWindowButtonRow
import com.oni3xe.chromekit.rememberHudBackGuard
import com.oni3xe.chromekit.PressPhase
import com.oni3xe.chromekit.hudPanel
import com.oni3xe.chromekit.hudPress
import com.oni3xe.chromekit.rememberHudPress
import androidx.compose.foundation.lazy.rememberLazyListState
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.formatNumber
import com.oni3xe.oniganic.data.kgToUnit
import com.oni3xe.oniganic.data.unitToKg

/**
 * Start Workout: the saved workouts as a separator list (tapping a row asks "Start workout?"; the
 * EDIT in-window button on the row's end opens the builder). Dock: `[ CREATE ] [ BACK ]`.
 */
@Composable
fun StartListScreen(data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val lastRun = data.history.groupBy { it.session.workoutName }.mapValues { (_, v) -> v.maxOf { it.session.startedAt } }
    Column(Modifier.fillMaxSize()) {
        Header("Start workout")
        SectionLabel("Saved workouts", Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s))
        HudList(data.workouts, Modifier.weight(1f), key = { it.workout.id }, empty = "// NO WORKOUTS YET", state = rememberLazyListState(), scrollbar = true) { w ->
            val groups = w.exercises.mapNotNull { BodyGroup.parse(it.group) }.distinct().joinToString(" · ") { it.label.uppercase() }
            val last = lastRun[w.workout.name]?.let { "LAST ${formatShortDay(it)}" } ?: "NOT RUN YET"
            HudListRow(
                title = w.workout.name,
                modifier = Modifier.testTag("workout-${w.workout.id}"),
                subtitleEllipsis = true,
                subtitle = "${w.exercises.size} EX · ${w.exercises.sumOf { it.sets }} SETS · $last",
                trailing = { HudWindowButton("Edit", Modifier.testTag("edit-${w.workout.id}"), contentDescription = "Edit ${w.workout.name}") { a.editWorkout(w.workout.id) } },
                onClick = { a.showDialog(Dialog.ConfirmStart(w.workout.id, w.workout.name)) },
            )
            Text(
                groups, style = t.type.data, color = t.colors.textMuted, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(start = t.spacing.gutter, end = t.spacing.gutter, bottom = t.spacing.s),
            )
        }
        HudDock(
            HudDockEnd.Back(rememberHudBackGuard(dirty = false, onBack = a::back)),
            primary = HudDockAction("Create", t.colors.green, a::newWorkout, contentDescription = "Create workout"),
        )
    }
}

fun formatClock(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%02d:%02d".format(s / 60, s % 60)
}

/**
 * The running workout: exercises with a set button on the right, rest timer on top.
 *
 * [now] is read only by the two small clocks (elapsed time and rest timer), so the once-a-second tick
 * recomposes those and not the exercise list. The rest box is always there (idle before the first set)
 * and each exercise reserves one thin slot per planned set, so completing a set never moves anything.
 */
@Composable
fun SessionScreen(ui: OniUi, data: AppData, now: () -> Long, a: OniActions) {
    val t = CybrTheme.tokens
    val ses = ui.session
    // The running workout is saved as it goes, so Back never asks: it returns to the main screen and the
    // main dock offers Resume.
    val back = rememberHudBackGuard(dirty = false, onBack = a::back)
    Column(Modifier.fillMaxSize()) {
        Header(ses?.workoutName ?: "Workout")
        if (ses == null) {
            Box(Modifier.weight(1f).padding(t.spacing.gutter)) { HudEmptyState("// NO WORKOUT RUNNING") }
            HudDock(HudDockEnd.Back(back))
            return
        }
        val unit = data.settings.unit
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.gutter, vertical = t.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ElapsedClock(ses.startedAt, now, Modifier.weight(1f))
            Text("${ses.setsDone}/${ses.setsTotal} SETS", style = t.type.data, color = if (ses.allDone) t.colors.green else t.colors.cyan)
        }
        RestBanner(ui.rest, data.settings.restSeconds, now, a)
        HudList(ses.items.withIndex().toList(), Modifier.weight(1f), key = { (i, it) -> "${it.templateId}-$i" }, state = rememberLazyListState(), scrollbar = true) { (i, item) ->
            SessionRow(i, item, unit, a)
        }
        HudDock(
            HudDockEnd.Back(back),
            primary = HudDockAction("Finish", t.colors.green, { a.showDialog(Dialog.ConfirmFinish) }, contentDescription = "Finish workout"),
            secondary = HudDockAction("Delete", t.colors.error, { a.showDialog(Dialog.ConfirmDiscard) }, contentDescription = "Discard workout"),
        )
    }
}

@Composable
private fun ElapsedClock(startedAt: Long, now: () -> Long, modifier: Modifier) {
    val t = CybrTheme.tokens
    Text("T+ ${formatDuration(now() - startedAt)}", style = t.type.data, color = t.colors.cyan, modifier = modifier)
}

/** Rest box: idle (the configured rest, buttons off) until a set starts it; same size in every state. */
@Composable
private fun RestBanner(rest: RestTimer?, restSeconds: Int, now: () -> Long, a: OniActions) {
    val t = CybrTheme.tokens
    val time = if (rest == null) 0L else now()
    val left = rest?.remainingMs(time) ?: (restSeconds * 1000L)
    val done = rest != null && left == 0L
    val idle = rest == null
    Column(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.gutter, vertical = t.spacing.s).hudPanel().padding(t.spacing.m)
            .testTag("rest-box"),
        verticalArrangement = Arrangement.spacedBy(t.spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.s)) {
            Column(Modifier.weight(1f)) {
                Text(
                    when { idle -> "REST · STARTS ON SET"; done -> "REST DONE"; else -> "REST" },
                    style = t.type.label, color = t.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (done) "GO" else formatClock(left), style = t.type.display,
                    color = when { idle -> t.colors.textMuted; done -> t.colors.green; else -> t.colors.cyan },
                )
            }
            HudWindowButtonRow(
                listOf(
                    HudRowButton("+15s", enabled = !idle) { a.extendRest(15) },
                    HudRowButton(if (done) "Close" else "Skip", enabled = !idle, onClick = a::skipRest),
                ),
            )
        }
        CooldownBar(rest?.fraction(time) ?: 0f, if (done) t.colors.green else t.colors.cyan, height = 2.dp)
    }
}

/** Slots per row in the logged-set grid. */
private const val SLOTS_PER_ROW = 3

@Composable
private fun SessionRow(i: Int, item: SessionItem, unit: WeightUnit, a: OniActions) {
    val t = CybrTheme.tokens
    // A list row (no box): the separator under it comes from HudList; a done exercise has a green title.
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.gutter, vertical = t.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.s)) {
            Text(item.name, style = t.type.title, color = if (item.done) t.colors.green else t.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                musclePair(item.mainMuscle, item.secondaryMuscle).uppercase(),
                style = t.type.data, color = t.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            SetSlots(i, item, unit, a)
            // Kept when every set is done: the steppers set up an extra set, and the box keeps its height.
            Stepper("Reps", item.nextReps.toString(), { a.setNext(i, item.nextReps - 1, item.nextWeightKg) }, { a.setNext(i, item.nextReps + 1, item.nextWeightKg) }) {
                a.showDialog(Dialog.EditSet(i, null))
            }
            val shown = kgToUnit(item.nextWeightKg, unit)
            Stepper(
                unit.label, formatNumber(shown),
                { a.setNext(i, item.nextReps, unitToKg((shown - unit.step).coerceAtLeast(0.0), unit)) },
                { a.setNext(i, item.nextReps, unitToKg(shown + unit.step, unit)) },
            ) { a.showDialog(Dialog.EditSet(i, null)) }
        }
        SetButton(item) { a.completeSet(i) }
    }
}

/** One thin slot per planned set: logged sets fill theirs (tap to edit), the next one is outlined red. */
@Composable
private fun SetSlots(i: Int, item: SessionItem, unit: WeightUnit, a: OniActions) {
    val t = CybrTheme.tokens
    val count = maxOf(item.targetSets, item.logged.size)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (0 until count).chunked(SLOTS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { si ->
                    val s = item.logged.getOrNull(si)
                    val m = Modifier.weight(1f).testTag("slot-$i-$si")
                    if (s != null) {
                        LoggedChip("${si + 1}·${s.reps}×${formatNumber(kgToUnit(s.weightKg, unit))}", m) { a.showDialog(Dialog.EditSet(i, si)) }
                    } else {
                        EmptySlot(if (si == item.logged.size) "NEXT ${si + 1}" else "SET ${si + 1}", si == item.logged.size, m)
                    }
                }
                repeat(SLOTS_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

private val SLOT_HEIGHT = 24.dp

@Composable
private fun LoggedChip(label: String, modifier: Modifier, onClick: () -> Unit) {
    val t = CybrTheme.tokens
    val press = rememberHudPress()
    Box(
        modifier.height(SLOT_HEIGHT).hudPress(press, onClick = onClick)
            .background(if (press.phase == PressPhase.Pressed) t.colors.redDeep else t.colors.cyanDeep)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = t.type.data, color = t.colors.cyan, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip) }
}

@Composable
private fun EmptySlot(label: String, next: Boolean, modifier: Modifier) {
    val t = CybrTheme.tokens
    Box(
        modifier.height(SLOT_HEIGHT).border(1.dp, if (next) t.colors.red else t.colors.redDeep).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = t.type.label, color = if (next) t.colors.red else t.colors.textMuted, maxLines = 1, softWrap = false) }
}

/**
 * The set button, an in-window button (kit chrome, launcher style): `SET 2/4` while sets remain,
 * `DONE` (selected) when all are logged; tapping DONE offers one more set.
 */
@Composable
private fun SetButton(item: SessionItem, onClick: () -> Unit) {
    val label = if (item.done) "Done" else "Set ${item.logged.size}/${item.targetSets}"
    HudWindowButton(
        label, Modifier.width(SET_BUTTON_WIDTH), selected = item.done,
        contentDescription = if (item.done) "${item.name} done, add one more set" else "Complete set ${item.logged.size + 1} of ${item.name}",
        onClick = onClick,
    )
}

private val SET_BUTTON_WIDTH = 84.dp
