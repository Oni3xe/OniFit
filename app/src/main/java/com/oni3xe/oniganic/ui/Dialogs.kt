package com.oni3xe.oniganic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog as ComposeDialog
import androidx.compose.ui.window.DialogProperties
import com.oni3xe.chromekit.HudRowButton
import com.oni3xe.chromekit.HudWindowButtonRow
import com.oni3xe.chromekit.HudSegmentedButtons
import com.oni3xe.oniganic.data.MuscleComplexity
import com.oni3xe.oniganic.data.MuscleNaming
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.chromekit.HudTextField
import com.oni3xe.chromekit.hudPanel
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.formatNumber
import com.oni3xe.oniganic.data.kgToUnit
import com.oni3xe.oniganic.data.unitToKg

@Composable
fun OniDialogs(ui: OniUi, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    // The setup popup opens by itself once, after storage is read.
    val dialog = ui.dialog ?: if (data.loaded && !data.settings.setupDone) Dialog.Setup else null
    when (val d = dialog) {
        null -> Unit
        Dialog.Setup -> SetupDialog(data, a)
        is Dialog.ConfirmStart -> Confirm("Start workout?", "\"${d.name}\" starts now. Each set tap starts a ${data.settings.restSeconds}s rest timer.", "Start", a) { a.startWorkout(d.workoutId) }
        is Dialog.ConfirmAddSet -> {
            val name = ui.session?.items?.getOrNull(d.item)?.name.orEmpty()
            Confirm("Add one more set?", "$name gets one more set now and in the saved workout for next time.", "Add set", a) { a.addSet(d.item) }
        }
        Dialog.ConfirmFinish -> {
            val s = ui.session
            val text = if (s == null || s.setsDone == 0) "No sets logged: the workout is not saved to history." else
                "${s.setsDone} of ${s.setsTotal} sets logged. Save to history?"
            Confirm("Finish workout?", text, "Finish", a, a::finishSession)
        }
        Dialog.ConfirmDiscard -> Confirm("Discard workout?", "The sets logged in this workout are deleted.", "Discard", a, a::discardSession)
        is Dialog.ConfirmDeleteWorkout -> Confirm("Delete workout?", "\"${d.name}\" is deleted. History stays.", "Delete", a) { a.deleteWorkout(d.id) }
        is Dialog.ConfirmDeleteHistory -> Confirm("Delete workout log?", "\"${d.name}\" from ${d.whenText} and its sets are deleted from history.", "Delete", a) { a.deleteHistory(d.id) }
        Dialog.ConfirmNukeHistory -> Panel("Nuke history?", a) {
            Text(
                "Every logged workout (${data.history.size}) and its sets are deleted for good. Workouts, the exercise library and settings stay.",
                style = t.type.body, color = t.colors.text,
            )
            Text("// EXPORT IMPORTANT DATA FIRST: a backup can be imported again later.", style = t.type.data, color = t.colors.warning)
            Buttons(
                HudRowButton("Export", onClick = a::exportBackup),
                HudRowButton("Nuke", onClick = a::nukeHistory),
                HudRowButton("Back", onClick = { a.showDialog(null) }),
            )
        }
        is Dialog.ConfirmDeleteExercise -> Confirm("Delete exercise?", "\"${d.name}\" is removed from the library. Workouts and history keep it.", "Delete", a) { a.deleteLibraryEntry(d.key) }
        is Dialog.ExerciseActions -> Panel(d.name, a) {
            Text("Rename it, or remove it from the saved exercises. Workouts and history keep their copies.", style = t.type.body, color = t.colors.text)
            Buttons(
                HudRowButton("Rename", onClick = { a.showDialog(Dialog.RenameExercise(d.key, d.name)) }),
                HudRowButton("Remove", onClick = { a.showDialog(Dialog.ConfirmDeleteExercise(d.key, d.name)) }),
                HudRowButton("Back", onClick = { a.showDialog(null) }),
            )
        }
        is Dialog.RenameExercise -> RenameDialog(d, a)
        is Dialog.ConfirmImport -> Confirm("Import backup?", d.summary, "Import", a, a::confirmImport)
        is Dialog.Message -> Panel(d.title, a) {
            Text(d.text, style = t.type.body, color = t.colors.text)
            Buttons(HudRowButton("OK", onClick = { a.showDialog(null) }))
        }
        is Dialog.EditSet -> EditSetDialog(d, ui, data, a)
        is Dialog.CardioLog -> CardioLogDialog(d, data, a)
        is Dialog.ConfirmDeleteCardio -> Confirm("Delete cardio log?", "\"${d.label}\" is deleted from the cardio history.", "Delete", a) { a.deleteCardio(d.id) }
    }
}

@Composable
private fun RenameDialog(d: Dialog.RenameExercise, a: OniActions) {
    var name by remember(d) { mutableStateOf(d.name) }
    Panel("Rename exercise", a) {
        HudTextField(name, { name = it }, Modifier.fillMaxWidth(), label = "Name")
        Buttons(
            HudRowButton("Save", enabled = name.isNotBlank(), onClick = { a.renameLibraryEntry(d.key, name) }),
            HudRowButton("Back", onClick = { a.showDialog(null) }),
        )
    }
}

@Composable
private fun EditSetDialog(d: Dialog.EditSet, ui: OniUi, data: AppData, a: OniActions) {
    val item = ui.session?.items?.getOrNull(d.item) ?: return a.showDialog(null)
    val unit = data.settings.unit
    val logged = d.set?.let { item.logged.getOrNull(it) }
    var reps by remember(d) { mutableStateOf((logged?.reps ?: item.nextReps).toString()) }
    var weight by remember(d) { mutableStateOf(formatNumber(kgToUnit(logged?.weightKg ?: item.nextWeightKg, unit))) }
    val title = if (d.set != null) "${item.name} · set ${d.set + 1}" else "${item.name} · next set"
    Panel(title, a) {
        HudTextField(reps, { s -> reps = s.filter { it.isDigit() } }, Modifier.fillMaxWidth(), label = "Reps",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        HudTextField(weight, { s -> weight = s.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.') }, Modifier.fillMaxWidth(),
            label = "Weight ${unit.label}", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Buttons(
            HudRowButton("Save", enabled = reps.toIntOrNull() != null, onClick = {
                val r = reps.toInt()
                val kg = unitToKg(weight.toDoubleOrNull() ?: 0.0, unit)
                if (d.set != null) a.editLogged(d.item, d.set, r, kg) else a.setNext(d.item, r, kg)
                a.showDialog(null)
            }),
            HudRowButton("Back", onClick = { a.showDialog(null) }),
        )
    }
}

/** Log a cardio session or edit a logged one ([d] id); the form itself is [CardioLogForm]. */
@Composable
private fun CardioLogDialog(d: Dialog.CardioLog, data: AppData, a: OniActions) {
    val old = d.id?.let { id -> data.cardio.firstOrNull { it.id == id } }
    Panel(if (old == null) "Log cardio" else "Edit cardio", a, scroll = true) {
        CardioLogForm(old, data.settings.unit, a)
    }
}

/** First-launch setup: template, (joke) leg day, unit, muscle naming. Square chromekit controls. */
@Composable
fun SetupDialog(data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    // First launch: lbs, template Yes, Simple. A re-run starts from the current settings and does not reload the template.
    var c by remember {
        val st = data.settings
        mutableStateOf(if (!st.setupDone) SetupChoices() else SetupChoices(loadTemplate = false, unit = st.unit, naming = st.naming, complexity = st.complexity))
    }
    // Skip leg day? Both answers are "No"; either one just highlights.
    var legDay by remember { mutableStateOf(0) }
    ComposeDialog(onDismissRequest = { a.finishSetup(c) }, properties = DialogProperties(dismissOnClickOutside = false)) {
        Column(
            Modifier.fillMaxWidth().hudPanel().padding(t.spacing.l),
            verticalArrangement = Arrangement.spacedBy(t.spacing.m),
        ) {
            Text("// WELCOME", style = t.type.header, color = t.colors.red)
            SetupQuestion("Load default template workout?") {
                HudSegmentedButtons(listOf("No", "Yes"), if (c.loadTemplate) 1 else 0, { c = c.copy(loadTemplate = it == 1) })
            }
            SetupQuestion("Skip leg day?") {
                HudSegmentedButtons(listOf("No", "No"), legDay, { legDay = it })
            }
            SetupQuestion("Weight unit") {
                HudSegmentedButtons(listOf("lbs", "kg"), if (c.unit == WeightUnit.LB) 0 else 1, { c = c.copy(unit = if (it == 0) WeightUnit.LB else WeightUnit.KG) })
            }
            SetupQuestion("Muscle naming?") {
                HudSegmentedButtons(listOf("Scientific", "Gym Bro"), if (c.naming == MuscleNaming.SCIENTIFIC) 0 else 1, {
                    c = c.copy(naming = if (it == 0) MuscleNaming.SCIENTIFIC else MuscleNaming.GYM)
                })
            }
            SetupQuestion("Muscle complexity?") {
                HudSegmentedButtons(listOf("Simple", "Full"), if (c.complexity == MuscleComplexity.SIMPLE) 0 else 1, {
                    c = c.copy(complexity = if (it == 0) MuscleComplexity.SIMPLE else MuscleComplexity.FULL)
                })
            }
            Buttons(HudRowButton("Start", onClick = { a.finishSetup(c) }))
        }
    }
}

@Composable
private fun SetupQuestion(q: String, answer: @Composable () -> Unit) {
    val t = CybrTheme.tokens
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.s)) {
        Text(q.uppercase(), style = t.type.label, color = t.colors.text)
        answer()
    }
}

@Composable
private fun Confirm(title: String, text: String, ok: String, a: OniActions, onOk: () -> Unit) {
    val t = CybrTheme.tokens
    Panel(title, a) {
        Text(text, style = t.type.body, color = t.colors.text)
        Buttons(
            HudRowButton(ok, onClick = onOk),
            HudRowButton("Back", onClick = { a.showDialog(null) }),
        )
    }
}

@Composable
private fun Panel(title: String, a: OniActions, scroll: Boolean = false, content: @Composable () -> Unit) {
    val t = CybrTheme.tokens
    ComposeDialog(onDismissRequest = { a.showDialog(null) }) {
        Column(
            Modifier.fillMaxWidth().hudPanel().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(t.spacing.l),
            verticalArrangement = Arrangement.spacedBy(t.spacing.m),
        ) {
            Text("// ${title.uppercase()}", style = t.type.header, color = t.colors.red)
            content()
        }
    }
}

/** A row of in-window buttons; Back (never Cancel) closes the window. */
@Composable
private fun Buttons(vararg buttons: HudRowButton) {
    HudWindowButtonRow(buttons.toList())
}
