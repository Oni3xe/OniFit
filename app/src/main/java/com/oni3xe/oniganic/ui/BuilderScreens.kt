package com.oni3xe.oniganic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import com.oni3xe.chromekit.HudDock
import com.oni3xe.chromekit.HudDockAction
import com.oni3xe.chromekit.HudDockEnd
import com.oni3xe.chromekit.HudEditDock
import com.oni3xe.chromekit.HudForm
import com.oni3xe.chromekit.HudFormDefaults
import com.oni3xe.chromekit.HudFormRow
import com.oni3xe.chromekit.HudListRow
import com.oni3xe.chromekit.HudList
import androidx.compose.foundation.lazy.rememberLazyListState
import com.oni3xe.chromekit.HudSeparator
import com.oni3xe.chromekit.HudTextField
import com.oni3xe.chromekit.HudWindowButton
import com.oni3xe.chromekit.LocalHudFormMetrics
import com.oni3xe.chromekit.Tokens
import com.oni3xe.chromekit.rememberHudBackGuard
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.ExerciseEntry
import com.oni3xe.oniganic.data.Templates
import com.oni3xe.oniganic.data.WorkoutExercise
import com.oni3xe.oniganic.data.formatNumber
import com.oni3xe.oniganic.data.formatWeight
import com.oni3xe.oniganic.data.kgToUnit
import com.oni3xe.oniganic.data.unitToKg

/** Create / edit workout: name, the body map (tap a group to add a set), and the exercise list. */
@Composable
fun BuilderScreen(ui: OniUi, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val d = ui.draft
    val unit = data.settings.unit
    val back = rememberHudBackGuard(dirty = hasUnsavedChanges(ui, data), onBack = a::back)
    Column(Modifier.fillMaxSize()) {
        Header(if (d.id == null) "New workout" else "Edit workout")
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            HudForm(Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.m)) {
                HudFormRow("Name") {
                    HudTextField(value = d.name, onValueChange = a::setDraftName, placeholder = "push day", modifier = Modifier.fillMaxWidth())
                }
            }
            val accents = BodyGroup.entries.associateWith { accentOf(it) }
            BodyMap(colorOf = { g -> if (d.of(g).isNotEmpty()) accents[g] else null }, figure = figureFor(data.settings.body)) { g ->
                val items = d.of(g)
                Slot(if (g == BodyGroup.BACK) "Back · rear" else g.label, accentOf(g), selected = items.isNotEmpty(), onClick = { a.open(Screen.Editor(g, null)) }) {
                    Text(
                        if (items.isEmpty()) "+ ADD SET" else "${items.size} EX · ${items.sumOf { it.value.sets }} SETS",
                        style = t.type.data, color = if (items.isEmpty()) t.colors.textMuted else t.colors.cyan,
                    )
                }
            }
            SectionLabel("Exercises · ${d.exercises.size}", Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s))
            if (d.exercises.isEmpty()) {
                Text(
                    "Tap a body part to add an exercise.", style = t.type.body, color = t.colors.textMuted,
                    modifier = Modifier.padding(horizontal = t.spacing.gutter),
                )
            }
            // The exercise list: separator rows, no boxes.
            d.exercises.forEachIndexed { i, e ->
                val g = BodyGroup.parse(e.group) ?: BodyGroup.CHEST
                HudListRow(
                    title = e.name,
                    subtitle = musclePair(e.mainMuscle, e.secondaryMuscle).uppercase(),
                    leading = { GroupMark(e.group) },
                    trailing = { Text("${e.sets}×${e.reps} @ ${formatWeight(e.weightKg, unit)}".uppercase(), style = t.type.data, color = t.colors.cyan, maxLines = 1, softWrap = false) },
                    onClick = { a.open(Screen.Editor(g, i)) },
                )
                HudSeparator()
            }
            Spacer(Modifier.heightIn(min = t.spacing.l))
        }
        HudEditDock(
            onSave = a::saveDraft,
            back = back,
            onDelete = d.id?.let { id -> { a.showDialog(Dialog.ConfirmDeleteWorkout(id, d.name)) } },
        )
    }
}

/** A form row `LABEL  [ - ] [ field ] [ + ]`: typed or stepped numbers (in-window - and + buttons). */
@Composable
fun NumberField(label: String, value: String, onValue: (String) -> Unit, step: Double, decimal: Boolean, min: Double = 0.0) {
    val t = CybrTheme.tokens
    fun bump(d: Double) {
        val v = ((value.toDoubleOrNull() ?: 0.0) + d).coerceAtLeast(min)
        onValue(if (decimal) formatNumber(v) else v.toInt().toString())
    }
    HudFormRow(label) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.s)) {
            HudWindowButton("-", contentDescription = "$label minus", onClick = { bump(-step) })
            HudTextField(
                value = value, onValueChange = { s -> onValue(s.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }.replace(',', '.')) },
                modifier = Modifier.weight(1f), textStyle = t.type.title,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
            )
            HudWindowButton("+", contentDescription = "$label plus", onClick = { bump(step) })
        }
    }
}

/** Set editor for one body-part group: exercise name (with saved-name suggestions), muscles, sets / reps / weight. */
@Composable
fun EditorScreen(screen: Screen.Editor, ui: OniUi, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val unit = data.settings.unit
    val existing = screen.index?.let { ui.draft.exercises.getOrNull(it) }
    val group = existing?.let { BodyGroup.parse(it.group) } ?: screen.group
    val groupMuscles = data.muscles[group].orEmpty()
    var name by remember(screen) { mutableStateOf(existing?.name ?: "") }
    var main by remember(screen) { mutableStateOf(existing?.mainMuscle ?: groupMuscles.firstOrNull()) }
    var secondary by remember(screen) { mutableStateOf(existing?.secondaryMuscle) }
    var allSecondary by remember(screen) { mutableStateOf(existing?.secondaryMuscle?.let { it !in groupMuscles } ?: false) }
    var sets by remember(screen) { mutableStateOf((existing?.sets ?: 3).toString()) }
    var reps by remember(screen) { mutableStateOf((existing?.reps ?: 10).toString()) }
    var weight by remember(screen) { mutableStateOf(formatNumber(kgToUnit(existing?.weightKg ?: 0.0, unit))) }
    val valid = name.isNotBlank() && main != null && (sets.toIntOrNull() ?: 0) > 0 && (reps.toIntOrNull() ?: -1) >= 0
    val isNew = name.isNotBlank() && data.library.none { it.key == Templates.key(name) }
    val dirty = existing == null && (name.isNotBlank() || sets != "3" || reps != "10" || (weight.toDoubleOrNull() ?: 0.0) != 0.0) ||
        existing != null && (name.trim() != existing.name || main != existing.mainMuscle || secondary != existing.secondaryMuscle ||
            (sets.toIntOrNull() ?: 0) != existing.sets || (reps.toIntOrNull() ?: -1) != existing.reps ||
            unitToKg(weight.toDoubleOrNull() ?: 0.0, unit) != existing.weightKg)
    val back = rememberHudBackGuard(dirty = dirty, onBack = a::back)
    Column(Modifier.fillMaxSize()) {
        Header("${group.label} · set")
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(vertical = t.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(t.spacing.m),
        ) {
            // Everything keeps the page gutter except the saved-exercises list, whose separators run edge to edge.
            val gutter = Modifier.padding(horizontal = t.spacing.gutter)
            HudForm(gutter) {
                // The name row of the form: the two-line label sits in the form's label column, so the
                // field starts at the same x as every other field.
                val m = LocalHudFormMetrics.current
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HudFormDefaults.columnGap)) {
                    Text("SEARCH OR\nCREATE NEW", style = t.type.label, color = t.colors.textMuted, modifier = Modifier.width(m.labelWidth))
                    HudTextField(value = name, onValueChange = { name = it }, placeholder = "bench press", modifier = Modifier.weight(1f))
                }
                Text(
                    "Enter a new name to save a new exercise", style = t.type.data, color = t.colors.textMuted,
                    modifier = Modifier.padding(start = m.labelWidth + HudFormDefaults.columnGap),
                )
            }
            val hits = remember(data.library, name, group) { Templates.suggest(data.library, name, group, limit = Int.MAX_VALUE) }
            if (hits.isNotEmpty()) {
                SectionLabel("Saved exercises", gutter)
                // Four rows show at a time; the rest scroll inside (kit list with its scrollbar). Full width of the page.
                HudList(
                    hits, Modifier.fillMaxWidth().heightIn(max = SAVED_ROWS_HEIGHT).testTag("saved-exercises"),
                    key = { it.key }, state = rememberLazyListState(), scrollbar = true,
                ) { e ->
                    HudListRow(
                        e.name, Modifier.testTag("saved-${e.key}"),
                        subtitle = "${BodyGroup.parse(e.group)?.label ?: e.group} · ${muscleLabel(e.mainMuscle)}".uppercase(),
                        subtitleEllipsis = true,
                        leading = { GroupMark(e.group) },
                        onLongClick = { a.showDialog(Dialog.ExerciseActions(e.key, e.name)) },
                        onClick = {
                            name = e.name
                            main = e.mainMuscle
                            secondary = e.secondaryMuscle
                            allSecondary = e.secondaryMuscle != null && e.secondaryMuscle !in groupMuscles
                        },
                    )
                }
            }
            Column(gutter, verticalArrangement = Arrangement.spacedBy(t.spacing.m)) {
                val others = data.muscles.filterKeys { it != group }.values.flatten()
                val keep = listOfNotNull(existing?.secondaryMuscle, secondary)
                // A stored muscle the current complexity does not offer stays listed for this exercise (no silent rewrite).
                MusclePicker(
                    mainOptions = groupMuscles + listOfNotNull(existing?.mainMuscle, main),
                    main = main,
                    onMain = { main = it },
                    secondaryOptions = groupMuscles + keep + if (allSecondary) others else emptyList(),
                    secondary = secondary,
                    onSecondary = { secondary = it },
                )
                HudWindowButton(if (allSecondary) "Show less" else "Show more", onClick = { allSecondary = !allSecondary })
                SectionLabel("Target")
                HudForm {
                    NumberField("Sets", sets, { sets = it }, 1.0, decimal = false, min = 1.0)
                    NumberField("Reps", reps, { reps = it }, 1.0, decimal = false)
                    NumberField("Weight ${unit.label}", weight, { weight = it }, unit.step, decimal = true)
                }
            }
        }
        // [ DELETE ] (remove from this workout, only when editing one) [ SAVE SET | SAVE NEW ] [ BACK ].
        HudDock(
            HudDockEnd.Back(back),
            secondary = screen.index?.let { idx -> HudDockAction("Delete", t.colors.error, { a.removeExercise(idx) }, contentDescription = "Remove from workout") },
            primary = HudDockAction(if (isNew) "Save new" else "Save set", t.colors.green, shortLabel = "Save", enabled = valid, onClick = {
                a.saveExercise(
                    screen.index,
                    WorkoutExercise(
                        id = existing?.id ?: 0, workoutId = 0, position = 0, group = group.name, name = name.trim(),
                        mainMuscle = main!!, secondaryMuscle = secondary, sets = sets.toInt(), reps = reps.toInt(),
                        weightKg = unitToKg(weight.toDoubleOrNull() ?: 0.0, unit),
                    ),
                )
            }),
        )
    }
}

/** Height of the saved-exercises box: four kit list rows and their separators. */
val SAVED_ROWS_HEIGHT = (Tokens.Layout.LIST_ROW_MIN_HEIGHT_DP * 4 + 4).dp

/** Exercise library: saved names with their group and muscles. */
@Composable
fun LibraryScreen(data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val byGroup = BodyGroup.entries.map { g -> g to data.library.filter { it.group == g.name }.sortedBy { it.name.lowercase() } }.filter { it.second.isNotEmpty() }
    Column(Modifier.fillMaxSize()) {
        Header("Exercise library")
        // One kit list: a heading row per body group, then its exercises. An exercise no saved workout uses is dimmed (still opens).
        val inUse = remember(data.workouts) { data.workouts.flatMap { w -> w.exercises.map { Templates.key(it.name) } }.toSet() }
        val rows = byGroup.flatMap { (g, list) -> listOf<LibraryRow>(LibraryRow.Heading(g, list.size)) + list.map { LibraryRow.Item(it) } }
        HudList(
            rows, Modifier.fillMaxWidth().weight(1f), key = { it.key },
            empty = if (data.library.isEmpty()) "Exercises you add to a workout are saved here." else null,
            state = rememberLazyListState(), scrollbar = true,
        ) { r ->
            when (r) {
                is LibraryRow.Heading -> SectionLabel(
                    "${r.group.label} · ${r.count}", Modifier.padding(start = t.spacing.gutter, end = t.spacing.gutter, top = t.spacing.l, bottom = t.spacing.s),
                )
                is LibraryRow.Item -> {
                    val e = r.entry
                    val used = e.key in inUse
                    HudListRow(
                        e.name, Modifier.testTag("library-${e.key}"),
                        subtitle = (if (used) "" else "UNUSED · ") + musclePair(e.mainMuscle, e.secondaryMuscle).uppercase(),
                        leading = { GroupMark(e.group) },
                        dimmed = !used,
                        subtitleEllipsis = true,
                        trailing = { Text("EDIT", style = t.type.label, color = t.colors.cyan) },
                    ) { a.open(Screen.LibraryEdit(e.key)) }
                }
            }
        }
        HudDock(HudDockEnd.Back(rememberHudBackGuard(dirty = false, onBack = a::back)))
    }
}

@Composable
fun LibraryEditScreen(screen: Screen.LibraryEdit, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val e = data.library.firstOrNull { it.key == screen.key }
    if (e == null) {
        Column(Modifier.fillMaxSize()) {
            Header("Exercise")
            Box(Modifier.weight(1f))
            HudDock(HudDockEnd.Back(rememberHudBackGuard(dirty = false, onBack = a::back)))
        }
        return
    }
    var name by remember(screen) { mutableStateOf(e.name) }
    var group by remember(screen) { mutableStateOf(BodyGroup.parse(e.group) ?: BodyGroup.CHEST) }
    var main by remember(screen) { mutableStateOf<String?>(e.mainMuscle) }
    var secondary by remember(screen) { mutableStateOf(e.secondaryMuscle) }
    val muscles = data.muscles[group].orEmpty()
    val dirty = name.trim() != e.name || group.name != e.group || main != e.mainMuscle || secondary != e.secondaryMuscle
    val back = rememberHudBackGuard(dirty = dirty, onBack = a::back)
    Column(Modifier.fillMaxSize()) {
        Header("Edit exercise")
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(t.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(t.spacing.m),
        ) {
            HudForm {
                HudFormRow("Name") { HudTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth()) }
            }
            SectionLabel("Body part")
            ChoiceGrid(BodyGroup.entries.map { it.label }, group.label, label = { it }) { l ->
                val g = BodyGroup.entries.first { it.label == l }
                if (g != group) { group = g; main = data.muscles[g].orEmpty().firstOrNull() }
            }
            MusclePicker(
                mainOptions = muscles + listOfNotNull(e.mainMuscle.takeIf { BodyGroup.parse(e.group) == group }),
                main = main,
                onMain = { main = it },
                secondaryOptions = data.muscles.values.flatten() + listOfNotNull(e.secondaryMuscle),
                secondary = secondary,
                onSecondary = { secondary = it },
            )
        }
        HudEditDock(
            onSave = { a.saveLibraryEntry(e.key, ExerciseEntry(Templates.key(name), name.trim(), group.name, main!!, secondary, e.lastUsed)) },
            back = back,
            onDelete = { a.showDialog(Dialog.ConfirmDeleteExercise(e.key, e.name)) },
            saveEnabled = name.isNotBlank() && main != null,
        )
    }
}

/** A row of the exercise library list: a body-group heading or one saved exercise. */
private sealed interface LibraryRow {
    val key: String
    data class Heading(val group: BodyGroup, val count: Int) : LibraryRow { override val key get() = "h-${group.name}" }
    data class Item(val entry: ExerciseEntry) : LibraryRow { override val key get() = entry.key }
}

/**
 * Main and secondary muscle choice grids. Secondary starts with "None" (no secondary) and never offers
 * the chosen main muscle. Duplicates are dropped, first one wins.
 */
@Composable
private fun MusclePicker(
    mainOptions: List<String>,
    main: String?,
    onMain: (String) -> Unit,
    secondaryOptions: List<String>,
    secondary: String?,
    onSecondary: (String?) -> Unit,
) {
    SectionLabel("Main muscle")
    ChoiceGrid(mainOptions.distinct(), main) { onMain(it) }
    SectionLabel("Secondary muscle")
    ChoiceGrid((listOf("None") + secondaryOptions).distinct().filter { it != main }, secondary ?: "None") {
        onSecondary(if (it == "None") null else it)
    }
}
