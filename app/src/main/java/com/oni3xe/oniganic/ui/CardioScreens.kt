package com.oni3xe.oniganic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.oni3xe.chromekit.HudEmptyState
import com.oni3xe.chromekit.HudList
import com.oni3xe.chromekit.HudListRow
import com.oni3xe.chromekit.HudRowButton
import com.oni3xe.chromekit.HudSegmentedButtons
import com.oni3xe.chromekit.HudTextField
import com.oni3xe.chromekit.HudSeparator
import com.oni3xe.chromekit.HudWindowButton
import com.oni3xe.chromekit.HudWindowButtonRow
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.Cardio
import com.oni3xe.oniganic.data.CardioSession
import com.oni3xe.oniganic.data.CardioTotals
import com.oni3xe.oniganic.data.CardioType
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.formatBig
import java.time.LocalDate

/** Cardio tab: log button, totals (last 7 days, all time) and the history list, newest first. */
@Composable
fun CardioTab(data: AppData, now: Long, a: OniActions) {
    val t = CybrTheme.tokens
    val unit = data.settings.unit
    Column(Modifier.fillMaxSize()) {
        HudWindowButton(
            "Log cardio", Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s).testTag("cardio-log"),
            onClick = { a.showDialog(Dialog.CardioLog()) },
        )
        if (data.cardio.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(t.spacing.gutter)) { HudEmptyState("// NO CARDIO LOGGED YET") }
            return
        }
        Column(Modifier.fillMaxWidth()) {
            TotalsRow("Last 7 days", Cardio.lastWeek(data.cardio, now), unit, "cardio-week")
            HudSeparator()
            TotalsRow("All time", Cardio.totals(data.cardio), unit, "cardio-all")
            Text(
                byTypeSummary(Cardio.byType(data.cardio), unit), style = t.type.data, color = t.colors.textMuted,
                modifier = Modifier.padding(horizontal = t.spacing.gutter).padding(bottom = t.spacing.s).testTag("cardio-by-type"),
            )
            HudSeparator()
        }
        Text(
            "// TAP TO EDIT · LONG-PRESS TO DELETE", style = t.type.data, color = t.colors.textMuted,
            modifier = Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s),
        )
        HudList(data.cardio, Modifier.weight(1f), key = { it.id }, state = rememberLazyListState(), scrollbar = true) { c ->
            CardioRow(c, unit, a)
        }
    }
}

@Composable
private fun TotalsRow(label: String, tot: CardioTotals, unit: WeightUnit, tag: String) {
    val t = CybrTheme.tokens
    val pace = tot.paceSecPerKm?.let { Cardio.formatPace(tot.distanceM, tot.durationSec, unit) } ?: "--"
    HudListRow(
        title = label,
        subtitle = "${tot.sessions} SESSIONS · ${Cardio.formatDuration(tot.durationSec)} · ${formatBig(tot.calories.toDouble())} KCAL",
        modifier = Modifier.testTag(tag),
        subtitleEllipsis = true,
        trailing = {
            Text(
                "${Cardio.formatDistance(tot.distanceM, unit).uppercase()}\n$pace".uppercase(),
                style = t.type.data, color = t.colors.cyan, textAlign = TextAlign.End, maxLines = 2, softWrap = false,
            )
        },
    )
}

/** Per-type totals on one line: "RUN 2 · 11 KM   BIKE 1 · 24.5 KM". */
fun byTypeSummary(m: Map<CardioType, CardioTotals>, unit: WeightUnit): String =
    m.entries.joinToString("   ") { (type, tot) ->
        buildString {
            append(type.label.uppercase()).append(' ').append(tot.sessions)
            if (tot.distanceM > 0) append(" · ").append(Cardio.formatDistance(tot.distanceM, unit).uppercase())
        }
    }

/** One-line description of a session for lists and the delete prompt. */
fun cardioSummary(c: CardioSession, unit: WeightUnit): String = buildString {
    append(Cardio.formatDuration(c.durationSec.toLong()))
    if (c.distanceM > 0) append(" · ").append(Cardio.formatDistance(c.distanceM, unit))
    if (c.calories > 0) append(" · ${c.calories} KCAL")
}

@Composable
private fun CardioRow(c: CardioSession, unit: WeightUnit, a: OniActions) {
    val t = CybrTheme.tokens
    val day = "${formatDay(c.startedAt)} ${formatTime(c.startedAt)}"
    Column(Modifier.fillMaxWidth()) {
        HudListRow(
            title = c.kind.label,
            subtitle = if (c.notes.isBlank()) day else "$day · ${c.notes.lineSequence().first()}",
            modifier = Modifier.testTag("cardio-${c.id}"),
            subtitleEllipsis = true,
            trailing = {
                Text(
                    "${Cardio.formatDuration(c.durationSec.toLong())}\n${Cardio.formatPace(c.distanceM, c.durationSec.toLong(), unit)}".uppercase(),
                    style = t.type.data, color = t.colors.cyan, textAlign = TextAlign.End, maxLines = 2, softWrap = false,
                )
            },
            onLongClick = { a.showDialog(Dialog.ConfirmDeleteCardio(c.id, deleteLabel(c))) },
            onClick = { a.showDialog(Dialog.CardioLog(c.id)) },
        )
        Text(
            cardioSummary(c, unit), style = t.type.data, color = t.colors.textMuted,
            modifier = Modifier.padding(horizontal = t.spacing.gutter).padding(bottom = t.spacing.s),
        )
    }
}

/**
 * The cardio form: type, time, distance, calories, date and notes, with the live pace or the first
 * validation error. New when [old] is null, otherwise prefilled and with a Delete button. [today] and
 * [clock] are injectable for tests.
 */
@Composable
fun CardioLogForm(
    old: CardioSession?,
    unit: WeightUnit,
    a: OniActions,
    today: LocalDate = LocalDate.now(),
    clock: () -> Long = System::currentTimeMillis,
) {
    val t = CybrTheme.tokens
    var type by remember { mutableStateOf(old?.kind ?: CardioType.RUN) }
    var duration by remember { mutableStateOf(old?.let { Cardio.durationField(it.durationSec) } ?: "") }
    var distance by remember { mutableStateOf(old?.let { Cardio.distanceField(it.distanceM, unit) } ?: "") }
    var calories by remember { mutableStateOf(old?.calories?.takeIf { it > 0 }?.toString() ?: "") }
    var date by remember { mutableStateOf((old?.let { Cardio.dayOf(it.startedAt) } ?: today).toString()) }
    var notes by remember { mutableStateOf(old?.notes ?: "") }
    val check = Cardio.check(duration, distance, calories, date, unit, today)
    val input = check.input
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.m)) {
        HudSegmentedButtons(CardioType.entries.map { it.label }, CardioType.entries.indexOf(type), { type = CardioType.entries[it] })
        HudTextField(
            duration, { s -> duration = s.filter { it.isDigit() || it == ':' }.take(10) }, Modifier.fillMaxWidth().testTag("cardio-time"),
            label = "Time", placeholder = "mm:ss", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        HudTextField(
            distance, { s -> distance = s.filter { it.isDigit() || it == '.' || it == ',' }.take(10) }, Modifier.fillMaxWidth().testTag("cardio-distance"),
            label = "Dist ${Cardio.distanceLabel(unit)}", placeholder = "optional", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        HudTextField(
            calories, { s -> calories = s.filter { it.isDigit() }.take(6) }, Modifier.fillMaxWidth().testTag("cardio-kcal"),
            label = "Kcal", placeholder = "optional", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        HudTextField(date, { date = it.take(10) }, Modifier.fillMaxWidth().testTag("cardio-date"), label = "Date", placeholder = "yyyy-mm-dd")
        HudTextField(notes, { notes = it.take(Cardio.MAX_NOTES) }, Modifier.fillMaxWidth().testTag("cardio-notes"), label = "Notes", placeholder = "optional")
        when {
            input != null && input.distanceM > 0 -> Text(
                "// AVG PACE ${Cardio.formatPace(input.distanceM, input.durationSec.toLong(), unit).uppercase()}",
                style = t.type.data, color = t.colors.cyan,
            )
            // No error before anything is typed: an empty new form is not "wrong" yet.
            input == null && duration.isNotBlank() -> Text("// ${check.error.orEmpty().uppercase()}", style = t.type.data, color = t.colors.red)
        }
        val save = HudRowButton("Save", enabled = input != null, onClick = {
            input?.let { i ->
                val now = clock()
                if (old == null) a.logCardio(type, Cardio.startedAtFor(i.date, now), i.durationSec, i.distanceM, i.calories, notes)
                else a.updateCardio(old.id, type, Cardio.startedAtForEdit(i.date, old.startedAt, now), i.durationSec, i.distanceM, i.calories, notes)
            }
        })
        val back = HudRowButton("Back", onClick = { a.showDialog(null) })
        HudWindowButtonRow(
            if (old == null) listOf(save, back)
            else listOf(save, HudRowButton("Delete", onClick = { a.showDialog(Dialog.ConfirmDeleteCardio(old.id, deleteLabel(old))) }), back),
        )
    }
}

/** "Run MON 07 DEC" for the delete prompt. */
fun deleteLabel(c: CardioSession): String = "${c.kind.label} ${formatDay(c.startedAt)}"
