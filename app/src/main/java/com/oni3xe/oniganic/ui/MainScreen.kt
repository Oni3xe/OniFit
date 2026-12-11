package com.oni3xe.oniganic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.oni3xe.chromekit.LocalReduceMotion
import com.oni3xe.chromekit.systemReduceMotion
import com.oni3xe.oniganic.data.Heatmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oni3xe.chromekit.Tokens
import com.oni3xe.chromekit.HudDockAction
import com.oni3xe.chromekit.HudEmptyState
import com.oni3xe.chromekit.HudGlitchHeader
import com.oni3xe.chromekit.HudList
import com.oni3xe.chromekit.HudListRow
import com.oni3xe.chromekit.HudMainDock
import com.oni3xe.chromekit.HudMoreItem
import androidx.compose.foundation.lazy.rememberLazyListState
import com.oni3xe.chromekit.HudNavTabs
import com.oni3xe.chromekit.HudRowTab
import com.oni3xe.chromekit.HudSegmentedButtons
import com.oni3xe.chromekit.HudSeparator
import com.oni3xe.chromekit.HudWindowButton
import com.oni3xe.chromekit.theme.ChromekitSettingsContent
import com.oni3xe.chromekit.theme.ChromekitThemeState
import com.oni3xe.chromekit.theme.rememberChromekitThemeState
import com.oni3xe.chromekit.hudPanel
import com.oni3xe.chromekit.rememberHudPress
import com.oni3xe.chromekit.hudPress
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ChromekitSection
import com.oni3xe.chromekit.theme.LocalButtonSize
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.MuscleComplexity
import com.oni3xe.oniganic.data.MuscleNaming
import com.oni3xe.oniganic.data.MuscleView
import com.oni3xe.oniganic.data.Recovery
import com.oni3xe.oniganic.data.SessionFull
import com.oni3xe.oniganic.data.Settings
import com.oni3xe.oniganic.data.WeightUnit
import com.oni3xe.oniganic.data.formatBig
import com.oni3xe.oniganic.data.formatNumber
import com.oni3xe.oniganic.data.formatWeight
import com.oni3xe.oniganic.data.kgToUnit
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.oni3xe.oniganic.data.BodyType
import com.oni3xe.oniganic.data.Insights
import kotlin.math.roundToInt
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.US)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

fun formatDay(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = DAY.format(Instant.ofEpochMilli(ms).atZone(zone)).uppercase()
private val SHORT_DAY = DateTimeFormatter.ofPattern("dd MMM", Locale.US)
fun formatShortDay(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = SHORT_DAY.format(Instant.ofEpochMilli(ms).atZone(zone)).uppercase()
fun formatTime(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = TIME.format(Instant.ofEpochMilli(ms).atZone(zone))
fun formatDuration(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(0)
    return if (m >= 60) "${m / 60}H ${m % 60}M" else "${m}M"
}

/**
 * Main page (layout standard v2): header, the tab row (page tabs, then the kit's Settings tab at the
 * far right), the tab body, and the main dock `[ START ] [ CREATE ] [ MORE ]` (Resume replaces Start
 * while a workout runs).
 */
@Composable
fun MainScreen(ui: OniUi, data: AppData, now: Long, a: OniActions, theme: ChromekitThemeState?) {
    val t = CybrTheme.tokens
    Column(Modifier.fillMaxSize()) {
        val status = ui.session?.let { "LIVE ${it.setsDone}/${it.setsTotal}" } ?: "${data.workouts.size} WORKOUTS"
        HudGlitchHeader(title = "// ONIFIT", status = status) {
            // The kit measures the labels and picks the tab mode (full SETTINGS tab or the 3-bar icon).
            HudNavTabs(
                tabs = Tab.pages.map { tab -> HudRowTab(tab.short, tab.label, selected = ui.tab == tab) { a.selectTab(tab) } },
                settingsSelected = ui.tab == Tab.SETTINGS,
                onSettings = { a.selectTab(Tab.SETTINGS) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Tokens.Layout.ACTION_GUTTER_DP.dp, vertical = t.spacing.s),
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (ui.tab) {
                Tab.HISTORY -> HistoryTab(data, ui.expanded, a)
                Tab.STATS -> StatsTab(ui, data, a)
                Tab.RECOVERY -> RecoveryTab(ui, data, now, a)
                Tab.CARDIO -> CardioTab(data, now, a)
                Tab.SETTINGS -> SettingsTab(data, a, theme)
            }
        }
        val start = if (ui.session != null) {
            HudDockAction("Resume", t.colors.green, { a.open(Screen.Session) }, contentDescription = "Resume ${ui.session.workoutName}")
        } else {
            HudDockAction("Start", t.colors.green, { a.open(Screen.StartList) }, contentDescription = "Start workout")
        }
        HudMainDock(
            primary = HudDockAction("Create", t.colors.green, a::newWorkout, contentDescription = "Create workout"),
            moreItems = moreItems(data, a),
            secondary = start,
        )
    }
}

// ---------------------------------------------------------------------------------------- history

@Composable
fun HistoryTab(data: AppData, expanded: Set<Long>, a: OniActions) {
    val t = CybrTheme.tokens
    if (data.history.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(t.spacing.gutter)) { HudEmptyState("// NO WORKOUTS LOGGED YET") }
        return
    }
    val unit = data.settings.unit
    Column(Modifier.fillMaxSize()) {
        Text(
            "// TAP TO OPEN · LONG-PRESS TO DELETE", style = t.type.data, color = t.colors.textMuted,
            modifier = Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s),
        )
        HudList(data.history, Modifier.weight(1f), key = { it.session.id }, state = rememberLazyListState(), scrollbar = true) { s ->
            val vol = s.sets.sumOf { it.reps * it.weightKg }
            val dur = (s.session.finishedAt ?: s.session.startedAt) - s.session.startedAt
            Column(Modifier.fillMaxWidth()) {
                HudListRow(
                    title = s.session.workoutName,
                    subtitle = "${formatDay(s.session.startedAt)} ${formatTime(s.session.startedAt)} · ${formatDuration(dur)}",
                    modifier = Modifier.testTag("history-${s.session.id}"),
                    subtitleEllipsis = true,
                    trailing = {
                        Text(
                            "${s.sets.size} SETS\n${formatBig(kgToUnit(vol, unit))} ${unit.label.uppercase()}",
                            style = t.type.data, color = t.colors.cyan, textAlign = TextAlign.End, maxLines = 2, softWrap = false,
                        )
                    },
                    onLongClick = {
                        a.showDialog(Dialog.ConfirmDeleteHistory(s.session.id, s.session.workoutName, "${formatDay(s.session.startedAt)} ${formatTime(s.session.startedAt)}"))
                    },
                    onClick = { a.toggleExpanded(s.session.id) },
                )
                if (s.session.id in expanded) SessionDetail(s, unit)
            }
        }
    }
}

@Composable
private fun SessionDetail(s: SessionFull, unit: WeightUnit) {
    val t = CybrTheme.tokens
    // The opened row's sets, unboxed under the row (lists never draw boxes).
    Column(
        Modifier.fillMaxWidth().padding(start = t.spacing.gutter * 2, end = t.spacing.gutter, bottom = t.spacing.m),
        verticalArrangement = Arrangement.spacedBy(t.spacing.s),
    ) {
        s.sets.groupBy { it.exerciseName }.forEach { (name, sets) ->
            Text(name.uppercase(), style = t.type.label, color = t.colors.red)
            Text(
                sets.sortedBy { it.setIndex }.joinToString("   ") { "${it.reps}×${formatNumber(kgToUnit(it.weightKg, unit))}" } + " ${unit.label}",
                style = t.type.data, color = t.colors.cyan,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------ stats

@Composable
fun StatsTab(ui: OniUi, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HudWindowButton(
            if (ui.heatmapOpen) "Hide Heatmap" else "Show Heatmap",
            Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s),
            selected = ui.heatmapOpen, onClick = a::toggleHeatmap,
        )
        val reduce = systemReduceMotion() || LocalReduceMotion.current
        AnimatedVisibility(
            ui.heatmapOpen,
            enter = if (reduce) EnterTransition.None else expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = if (reduce) ExitTransition.None else shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) { HeatmapPanel(ui, data, a) }
        StatsBody(data)
    }
}

/** Heat colour: red (neglected) -> yellow -> green (most worked). */
@Composable
private fun heatColor(h: Float): Color = heatGradient(CybrTheme.tokens.colors, h)

/** Full body coloured by relative reps per muscle, with share-of-reps leaders for the six groups. */
@Composable
private fun HeatmapPanel(ui: OniUi, data: AppData, a: OniActions) {
    val t = CybrTheme.tokens
    val st = data.settings
    val cx = st.complexity
    val map = remember(data.history, cx) { Heatmap.compute(data.history.flatMap { it.sets }, cx) }
    val rear = st.body == BodyType.FEMALE && ui.heatRear
    val muscleColors = map.heat.mapValues { heatColor(it.value) }.mapKeys { it.key.lowercase() }
    val cold = heatColor(0f)
    val groupColors = BodyGroup.entries.associateWith { heatColor(map.groupHeat[it] ?: 0f) }
    Column(Modifier.fillMaxWidth().padding(bottom = t.spacing.m)) {
        if (st.body == BodyType.FEMALE) {
            CompositionLocalProvider(LocalButtonSize provides ButtonSize.Compact) {
                HudSegmentedButtons(listOf("Front", "Back"), if (rear) 1 else 0, { a.setHeatRear(it == 1) }, Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s))
            }
        }
        if (map.empty) {
            Text("// NO DATA", style = t.type.data, color = t.colors.red.copy(alpha = 0.62f), modifier = Modifier.padding(horizontal = t.spacing.gutter))
        }
        BodyMap(
            colorOf = { g -> if (map.empty) null else groupColors[g] },
            figure = figureFor(st.body, rear),
            height = 480.dp,
            // A panel takes the heat of its most worked mapped muscle; neutral panels stay idle.
            lookOf = { part ->
                if (map.empty || part.muscles.isEmpty()) null
                else MuscleView.panelRows(part.muscles, cx).maxByOrNull { map.heatOf(it) }?.let { m -> PanelLook(muscleColors[m.lowercase()] ?: cold) }
            },
        ) { g ->
            // Framed readout per group: heat-coloured stripe, share of all reps, rep count, and a
            // thin share bar (full width = the most worked group).
            val heat = if (map.empty) t.colors.textMuted else groupColors.getValue(g)
            val top = BodyGroup.entries.maxOf { map.sharePct(it) }.coerceAtLeast(1)
            Slot(g.label, heat) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (map.empty) "--%" else "${map.sharePct(g)}%", style = t.type.title, color = heat, maxLines = 1)
                    Text("${map.repsByGroup[g] ?: 0} REPS", style = t.type.data, color = t.colors.textMuted, maxLines = 1)
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(t.colors.redDeep)) {
                    Box(Modifier.fillMaxWidth(map.sharePct(g) / top.toFloat()).fillMaxHeight().background(heat))
                }
            }
        }
    }
}

@Composable
private fun StatsBody(data: AppData) {
    val t = CybrTheme.tokens
    val s = data.stats
    if (s == null || s.workouts == 0) {
        Box(Modifier.fillMaxWidth().padding(t.spacing.gutter)) { HudEmptyState("// FINISH A WORKOUT TO SEE STATS") }
        return
    }
    val unit = data.settings.unit
    val g = Modifier.padding(horizontal = t.spacing.gutter)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.m)) {
        // Totals as a separator list (no tiles): label left, value right.
        Column(Modifier.fillMaxWidth()) {
            HudSeparator()
            StatRow("Workouts", s.workouts.toString(), t.colors.cyan)
            StatRow("Streak · best ${s.bestStreakDays}D", "${s.currentStreakDays}D", t.colors.green)
            StatRow("Total reps", formatBig(s.totalReps.toDouble()), t.colors.cyan)
            StatRow("Total sets", formatBig(s.totalSets.toDouble()), t.colors.cyan)
            StatRow("Total volume (reps × weight)", "${formatBig(kgToUnit(s.totalVolumeKg, unit))} ${unit.label.uppercase()}", t.colors.gold)
        }

        SectionLabel("Max weight · muscle group", g)
        val top = s.maxByGroup.maxOfOrNull { it.second.weightKg }?.takeIf { it > 0 } ?: 1.0
        s.maxByGroup.forEach { (grp, lift) ->
            Column(g, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(grp.label.uppercase(), style = t.type.label, color = t.colors.text, modifier = Modifier.weight(1f))
                    Text("${formatWeight(lift.weightKg, unit)} × ${lift.reps}", style = t.type.data, color = t.colors.cyan)
                }
                CooldownBar((lift.weightKg / top).toFloat(), accentOf(grp), height = 4.dp)
                Text(lift.name.uppercase(), style = t.type.data, color = t.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        SectionLabel("Max weight · exercise", g)
        Column(Modifier.fillMaxWidth()) {
            HudSeparator()
            s.maxByExercise.forEach { lift ->
                HudListRow(lift.name, trailing = {
                    Text("${formatWeight(lift.weightKg, unit)} × ${lift.reps}", style = t.type.data, color = t.colors.cyan, maxLines = 1, softWrap = false)
                })
                HudSeparator()
            }
        }

        SectionLabel("Sets per muscle group", g)
        val maxSets = (s.setsByGroup.values.maxOrNull() ?: 1).coerceAtLeast(1)
        BodyGroup.entries.forEach { grp ->
            val n = s.setsByGroup[grp] ?: 0
            Row(g, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.m)) {
                Text(grp.label.uppercase(), style = t.type.label, color = t.colors.text, modifier = Modifier.weight(0.35f))
                CooldownBar(n.toFloat() / maxSets, accentOf(grp), Modifier.weight(0.5f), height = 4.dp)
                Text(n.toString(), style = t.type.data, color = t.colors.cyan, modifier = Modifier.weight(0.15f))
            }
        }
        Box(Modifier.padding(bottom = t.spacing.l))
    }
}

/** One totals row of the Stats tab: the label as the row title, the value on the right. */
@Composable
private fun StatRow(label: String, value: String, color: Color) {
    val t = CybrTheme.tokens
    HudListRow(label, trailing = { Text(value, style = t.type.title, color = color, maxLines = 1, softWrap = false) })
    HudSeparator()
}

// --------------------------------------------------------------------------------------- recovery

@Composable
fun RecoveryTab(ui: OniUi, data: AppData, now: Long, a: OniActions) {
    val t = CybrTheme.tokens
    val minute = now / 60_000
    val st = data.settings
    val groups = remember(data.history, st.complexity, st.recoveryHours, minute) {
        Recovery.compute(data.history.flatMap { it.sets }, now, st.fullRecoveryMs, st.complexity)
    }
    val rec = groups.associateBy { it.group }
    val byMuscle = remember(groups) { Recovery.byMuscle(groups) }
    val rear = st.body == BodyType.FEMALE && ui.rearView
    val figure = figureFor(st.body, rear)
    // Recovery follows the heatmap gradient: just trained = red, half way = yellow, recovered = green.
    val colors = t.colors
    val grad = { f: Float -> heatGradient(colors, f) }
    val focus = ui.openGroups.firstOrNull()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (st.body == BodyType.FEMALE) {
            CompositionLocalProvider(LocalButtonSize provides ButtonSize.Compact) {
                HudSegmentedButtons(
                    listOf("Front", "Back"), if (rear) 1 else 0, { a.setRearView(it == 1) },
                    Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.s),
                )
            }
        }
        BodyMap(
            colorOf = { g -> rec[g]?.let { grad(it.fraction) } },
            figure = figure,
            // A panel glows in the colour of its least recovered muscle; untrained and fully recovered
            // muscles sit at the green (ready) end of the gradient.
            lookOf = { part ->
                MuscleView.panelRows(part.muscles, st.complexity).mapNotNull { byMuscle[it.lowercase()] }.minByOrNull { it.fraction }
                    ?.let { PanelLook(grad(it.fraction), it.level) }
            },
        ) { g ->
            val r = rec[g]
            Slot("${g.label}  +", grad(r?.fraction ?: 1f), onClick = { a.toggleGroup(g) }) {
                PercentBar(r?.fraction ?: 1f, grad(r?.fraction ?: 1f), 6.dp)
            }
        }
        val info = remember(groups, data.history, data.workouts, minute) { Insights.compute(groups, data.history, data.workouts, now) }
        TerminalInfo(info, Modifier.padding(horizontal = t.spacing.gutter, vertical = t.spacing.m))
    }
    // One open category at a time: the rest of the tab dims under a scrim and the category's
    // muscles show in a focused panel on top. Tap the scrim or the panel header to close.
    val r = focus?.let { rec[it] }
    if (focus != null && r != null) {
        Box(
            Modifier.fillMaxSize().background(t.colors.bg.copy(alpha = 0.86f))
                .hudPress(rememberHudPress(), role = null) { a.toggleGroup(focus) },
        )
        Column(
            Modifier.fillMaxWidth().padding(t.spacing.gutter).hudPanel().padding(t.spacing.m),
            verticalArrangement = Arrangement.spacedBy(t.spacing.s),
        ) {
            Slot("${focus.label}  −", grad(r.fraction), selected = true, onClick = { a.toggleGroup(focus) }) {
                PercentBar(r.fraction, grad(r.fraction), 6.dp)
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(horizontal = t.spacing.s),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                r.muscles.forEach { m ->
                    Text(
                        muscleLabel(m.muscle).uppercase(), style = t.type.data,
                        color = if (m.lastTrainedAt != null) t.colors.text else t.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    PercentBar(m.fraction, grad(m.fraction), 3.dp)
                }
            }
        }
    }
    }
}

/** Cooldown bar with the recovery percentage on its right. */
@Composable
private fun PercentBar(fraction: Float, color: Color, height: Dp) {
    val t = CybrTheme.tokens
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.s)) {
        CooldownBar(fraction, color, Modifier.weight(1f), height = height)
        Text(
            "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%", style = t.type.data, color = t.colors.text,
            textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 34.dp),
        )
    }
}

/** Terminal-style readout lines in the dim main colour. */
@Composable
private fun TerminalInfo(i: Insights, modifier: Modifier = Modifier) {
    val t = CybrTheme.tokens
    val dim = t.colors.red.copy(alpha = 0.62f)
    val lines = listOf(
        "AVG LOAD" to "${i.avgLoadPct}%",
        "TIME RECOVERING" to (i.sinceLastMs?.let { Insights.span(it) } ?: "NO WORKOUT YET"),
        "READY GROUPS" to "${i.readyGroups}/${i.totalGroups}",
        "NEXT SESSION" to (i.nextSession?.uppercase() ?: "NO TEMPLATE"),
        "WEEK VOLUME" to "${i.weekSets} SETS",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lines.forEach { (k, v) ->
            Text("// ${k.padEnd(15)} : $v", style = t.type.data, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// --------------------------------------------------------------------------------------- settings

/**
 * The Settings tab: the kit's Settings page (THEME first: launcher sync, theme picker, glass, shadow),
 * then OniFit's own sections. [theme] is the app's theme state (null in tests: a local one).
 */
@Composable
fun SettingsTab(data: AppData, a: OniActions, theme: ChromekitThemeState?) {
    val t = CybrTheme.tokens
    val s = data.settings
    ChromekitSettingsContent(state = theme ?: rememberChromekitThemeState(), modifier = Modifier.fillMaxSize().testTag("settings"), appOptions = {
        ChromekitSection("Workout") {
            SectionLabel("Weight unit")
            HudSegmentedButtons(WeightUnit.entries.map { it.label }, WeightUnit.entries.indexOf(s.unit), { a.updateSettings(s.copy(unit = WeightUnit.entries[it])) })
            SectionLabel("Rest timer")
            val choices = Settings.REST_CHOICES
            HudSegmentedButtons(
                choices.map { "${it}s" }, choices.indexOf(s.restSeconds).coerceAtLeast(0),
                { a.updateSettings(s.copy(restSeconds = choices[it])) },
            )
        }
        ChromekitSection("Muscles") {
            SectionLabel("Muscle naming")
            HudSegmentedButtons(MuscleNaming.entries.map { it.label }, MuscleNaming.entries.indexOf(s.naming), { a.updateSettings(s.copy(naming = MuscleNaming.entries[it])) })
            SectionLabel("Muscle complexity")
            HudSegmentedButtons(MuscleComplexity.entries.map { it.label }, MuscleComplexity.entries.indexOf(s.complexity), { a.updateSettings(s.copy(complexity = MuscleComplexity.entries[it])) })
            SectionLabel("Body")
            HudSegmentedButtons(BodyType.entries.map { it.label }, BodyType.entries.indexOf(s.body), { a.updateSettings(s.copy(body = BodyType.entries[it])) })
        }
        ChromekitSection("Recovery") {
            SectionLabel("Full recovery time")
            StopSlider(Settings.RECOVERY_CHOICES.map { "${it}h" }, Settings.RECOVERY_CHOICES.indexOf(s.recoveryHours).coerceAtLeast(0)) {
                a.updateSettings(s.copy(recoveryHours = Settings.RECOVERY_CHOICES[it]))
            }
        }
        ChromekitSection("Setup") {
            Text("Run the first-launch questions again (template, unit, naming, complexity).", style = t.type.body, color = t.colors.text)
            HudWindowButton("Run setup", onClick = { a.showDialog(Dialog.Setup) })
        }
        Box(Modifier.padding(bottom = t.spacing.l))
    })
}

// ------------------------------------------------------------------------------------------- more

/**
 * The kit's More menu on the main dock (the far-right MORE opens it above the dock): exercise
 * library, backup export and import, and nuke history (which still asks first).
 */
fun moreItems(data: AppData, a: OniActions): List<HudMoreItem> = listOf(
    HudMoreItem("Library", { a.open(Screen.Library) }, contentDescription = "Exercise library, ${data.library.size} saved"),
    HudMoreItem("Export", a::exportBackup, contentDescription = "Export backup to a JSON file"),
    HudMoreItem("Import", a::importBackup, contentDescription = "Import backup from a JSON file, replaces data"),
    HudMoreItem("Nuke history", { a.showDialog(Dialog.ConfirmNukeHistory) }, contentDescription = "Nuke history, delete all ${data.history.size} logged workouts"),
)
