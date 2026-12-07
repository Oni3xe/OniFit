package com.oni3xe.oniganic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.oni3xe.chromekit.theme.CybrColors
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oni3xe.chromekit.HudListRow
import com.oni3xe.chromekit.HudWindowButton
import com.oni3xe.chromekit.HudHeader
import com.oni3xe.chromekit.PressPhase
import com.oni3xe.chromekit.hudPress
import com.oni3xe.chromekit.rememberHudPress
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.MuscleCatalog
import com.oni3xe.oniganic.data.MuscleNaming

/** Sub-screen header: just `// TITLE`. Actions sit in the kit dock (HudDock) at the foot of the screen. */
@Composable
fun Header(title: String) {
    val t = CybrTheme.tokens
    HudHeader(
        title = { Text("// ${title.uppercase()}", style = t.type.header, color = t.colors.red, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        status = {},
    )
}

/** Section label: `// LABEL` in muted caps. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val t = CybrTheme.tokens
    Text("// ${text.uppercase()}", style = t.type.label, color = t.colors.textMuted, modifier = modifier)
}

/** Accent colour of a group slot (the reference's green / orange / blue bars). */
@Composable
fun accentOf(g: BodyGroup): Color {
    val c = CybrTheme.tokens.colors
    return when (g) {
        BodyGroup.SHOULDERS -> c.cyan
        BodyGroup.CHEST -> c.gold
        BodyGroup.ARMS -> c.green
        BodyGroup.ABS -> c.cyan
        BodyGroup.LEGS -> c.gold
        BodyGroup.BACK -> c.green
    }
}

/**
 * The shared red -> yellow -> green gradient (Stats heatmap and Recovery): [h] 0 = red (neglected,
 * or just trained), 0.5 = yellow, 1 = green (most worked, or fully recovered).
 */
fun heatGradient(c: CybrColors, h: Float): Color {
    val x = h.coerceIn(0f, 1f)
    return if (x < 0.5f) lerp(c.warning, c.gold, x * 2f) else lerp(c.gold, c.green, (x - 0.5f) * 2f)
}

/**
 * Stacked rectangular slot with a coloured accent bar on its start edge (the body-map buttons).
 * [content] sits under the title (counts, a cooldown bar).
 */
@Composable
fun Slot(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit = {},
) {
    val t = CybrTheme.tokens
    val press = rememberHudPress()
    val pressed = press.phase == PressPhase.Pressed
    val frame = when {
        pressed -> t.colors.redBright
        selected -> t.colors.cyan
        else -> t.colors.redDim
    }
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.hudPress(press, pulseGlitch = true, onClick = onClick) else Modifier)
            .background(if (pressed) t.colors.redDeep else t.colors.scrim)
            .border(1.dp, frame),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(horizontal = t.spacing.m, vertical = t.spacing.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title.uppercase(), style = t.type.label, color = if (selected) t.colors.cyan else t.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            content()
        }
    }
}

/** Thin cooldown bar: [fraction] filled in [color] over red.deep. */
@Composable
fun CooldownBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val t = CybrTheme.tokens
    Box(
        modifier.fillMaxWidth().height(height).background(t.colors.redDeep).drawBehind {
            drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
        },
    )
}

/** `LABEL  [ - ]  value  [ + ]`; the value is tappable when [onValueClick] is set. */
@Composable
fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, onValueClick: (() -> Unit)? = null) {
    val t = CybrTheme.tokens
    val press = rememberHudPress()
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.s)) {
        Text(label.uppercase(), style = t.type.label, color = t.colors.textMuted, modifier = Modifier.widthIn(min = 44.dp))
        HudWindowButton("-", contentDescription = "$label minus", onClick = onMinus)
        Box(
            Modifier.widthIn(min = 64.dp).heightIn(min = 48.dp)
                .then(if (onValueClick != null) Modifier.hudPress(press, onClick = onValueClick) else Modifier)
                .semantics { contentDescription = "$label $value" },
            contentAlignment = Alignment.Center,
        ) {
            Text(value, style = t.type.title, color = t.colors.cyan, maxLines = 1, softWrap = false)
        }
        HudWindowButton("+", contentDescription = "$label plus", onClick = onPlus)
    }
}

/** Muscle label style for everything below [OniContent] (Gym Bro by default). */
val LocalMuscleNaming = staticCompositionLocalOf { MuscleNaming.GYM }

/** Display label of a stored muscle name in the current naming. */
@Composable
fun muscleLabel(name: String): String = MuscleCatalog.label(name, LocalMuscleNaming.current)

/** "Main + secondary" in the current naming. */
@Composable
fun musclePair(main: String, secondary: String?): String = muscleLabel(main) + (secondary?.let { " + " + muscleLabel(it) } ?: "")

/**
 * Square stop slider: a track with [options] as stops, the selected one marked by a square thumb.
 * Tap or drag to a stop.
 */
@Composable
fun StopSlider(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val t = CybrTheme.tokens
    val n = options.size
    fun at(x: Float, w: Float) = if (n <= 1 || w <= 0f) 0 else ((x / w) * (n - 1)).roundToInt().coerceIn(0, n - 1)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .semantics { contentDescription = "Full recovery time ${options.getOrNull(selected).orEmpty()}" }
                .pointerInput(n) { detectTapGestures { onSelect(at(it.x, size.width.toFloat())) } }
                .pointerInput(n) { detectHorizontalDragGestures { change, _ -> onSelect(at(change.position.x, size.width.toFloat())) } }
                .drawBehind {
                    val pad = 8.dp.toPx()
                    val w = size.width - pad * 2
                    val cy = size.height / 2
                    drawLine(t.colors.redDim, Offset(pad, cy), Offset(pad + w, cy), strokeWidth = 2.dp.toPx())
                    val x = pad + if (n <= 1) 0f else w * selected / (n - 1)
                    drawLine(t.colors.cyan, Offset(pad, cy), Offset(x, cy), strokeWidth = 2.dp.toPx())
                    for (i in 0 until n) {
                        val sx = pad + if (n <= 1) 0f else w * i / (n - 1)
                        val s = 6.dp.toPx()
                        drawRect(if (i <= selected) t.colors.cyan else t.colors.redDim, Offset(sx - s / 2, cy - s / 2), Size(s, s))
                    }
                    val k = 14.dp.toPx()
                    drawRect(t.colors.cyanDeep, Offset(x - k / 2, cy - k / 2), Size(k, k))
                    drawRect(t.colors.cyan, Offset(x - k / 2, cy - k / 2), Size(k, k), style = Stroke(2.dp.toPx()))
                },
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, o ->
                Text(
                    o.uppercase(), style = t.type.label, color = if (i == selected) t.colors.cyan else t.colors.textMuted,
                    textAlign = when (i) { 0 -> TextAlign.Start; n - 1 -> TextAlign.End; else -> TextAlign.Center },
                    modifier = Modifier.weight(1f).clickable { onSelect(i) },
                )
            }
        }
    }
}



/**
 * Selectable in-window buttons (muscle and body-part pickers) in two fixed columns; each button fills its
 * cell (`fillCell`) so both columns line up (buttons never wrap or flow).
 */
@Composable
fun ChoiceGrid(options: List<String>, selected: String?, label: @Composable (String) -> String = { muscleLabel(it) }, onSelect: (String) -> Unit) {
    val t = CybrTheme.tokens
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.s)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.s)) {
                row.forEach { o ->
                    HudWindowButton(label(o), Modifier.weight(1f), selected = o.equals(selected, ignoreCase = true), fillCell = true) { onSelect(o) }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** Leading mark of an exercise row ([HudListRow] `leading`): a small square in its body group's accent, as on the body map. */
@Composable
fun GroupMark(group: String) {
    val g = BodyGroup.parse(group)
    Box(Modifier.size(10.dp).background(if (g != null) accentOf(g) else CybrTheme.tokens.colors.textMuted))
}
