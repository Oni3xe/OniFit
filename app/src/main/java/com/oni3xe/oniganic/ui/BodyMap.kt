package com.oni3xe.oniganic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.oni3xe.chromekit.LocalReduceMotion
import com.oni3xe.chromekit.systemReduceMotion
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.RecoveryLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

/** One loop of the scan clock; yellow panels breathe once a loop. */
private const val CYCLE_MS = 5000

/** Early-recovery (red) panels glow brighter and dimmer on this slow cycle. */
internal const val PULSE_MS = 3000

/** Share of the loop the scan line takes to sweep the body; the rest is a pause. */
private const val SWEEP = 0.56f

/**
 * Draw-in: the outline traces over the first [OUTLINE_PART] (about 800 ms), then the leader lines
 * extend until [LEADERS_END]. The callout boxes are there (and usable) from the first frame.
 */
private const val DRAW_IN_MS = 1700
private const val OUTLINE_PART = 0.48f
private const val LEADERS_END = 0.78f

/** A short glitch (horizontal jolt + RGB split) roughly every 15 s while the map is live. */
private const val GLITCH_EVERY_MS = 15_000L
private const val GLITCH_JITTER_MS = 2_500
private const val GLITCH_MS = 200

/**
 * Fixed animation frame for screenshot tests (null = live clock). [phase] < 0 = no scan; [glitch] in
 * 0..1 = glitch progress; [pulse] in 0..1 = red glow phase (0.5 brightest, 0 dimmest), < 0 = static.
 */
internal class BodyFrame(val drawIn: Float, val phase: Float, val loop: Int = 0, val glitch: Float = 0f, val pulse: Float = -1f)

internal val LocalBodyFrame = staticCompositionLocalOf<BodyFrame?> { null }

/** How one panel is lit: [color] null = idle; [level] switches the fill to a recovery pulse. */
class PanelLook(val color: Color?, val level: RecoveryLevel? = null)

/** Body unit for the figure canvas: fill the height unless the half figure would be too wide. */
private fun bodyUnit(w: Float, h: Float) = min(h / 100f, w / Silhouette.HALF_WIDTH)

/** Slow glow 0..1 over one [PULSE_MS] cycle: a smooth cosine, dimmest at 0, brightest at 0.5. */
internal fun glow(q: Float): Float = 0.5f - 0.5f * cos(2f * PI.toFloat() * q)

/** Slow breath 0..1, one per loop. */
private fun breath(p: Float): Float = 0.5f - 0.5f * cos(2f * PI.toFloat() * p)

/** Fill alpha of a highlighted panel at loop phase [p] and red glow phase [q] (< 0 = static). */
internal fun fillAlpha(level: RecoveryLevel?, p: Float, q: Float = p): Float = when {
    level == null -> 0.22f
    level == RecoveryLevel.RED -> if (q < 0f) 0.34f else 0.14f + 0.40f * glow(q)
    p < 0f -> 0.34f
    level == RecoveryLevel.YELLOW -> 0.16f + 0.22f * breath(p)
    else -> 0.3f
}

/** Scan line y in body units at phase [p], or null between sweeps. */
private fun scanY(p: Float): Float? = if (p < 0f || p >= SWEEP) null else -4f + p / SWEEP * 108f

/** Horizontal jolt in px for glitch progress [g] (0 = none): a few alternating steps, strongest mid-way. */
private fun glitchShift(g: Float, amp: Float): Float {
    if (g <= 0f || g >= 1f) return 0f
    val step = (g * 5f).toInt()
    val sign = if (step % 2 == 0) 1f else -1f
    return sign * amp * sin(PI.toFloat() * g)
}

private const val LANE_GAP_DP = 9
private const val LANE_INSET_DP = 8

/**
 * Lane per leader (0 = leftmost, nearest the body) for lines that run level from [starts], drop in their
 * lane, then run level to [ends] at the boxes. Picks the order with the fewest crossings; ties go to
 * the order that keeps long drops on the outside, so the lines nest instead of weaving.
 */
internal fun leaderLanes(starts: List<Float>, ends: List<Float>): IntArray {
    val n = starts.size
    fun inside(y: Float, i: Int) = y > min(starts[i], ends[i]) && y < max(starts[i], ends[i])
    // Crossings of i's vertical with j's level runs when i sits in lane li and j in lane lj.
    fun cross(i: Int, li: Int, j: Int, lj: Int): Int =
        (if (li < lj && inside(starts[j], i)) 1 else 0) + (if (li > lj && inside(ends[j], i)) 1 else 0)
    var best = IntArray(n) { it }
    var bestScore = Long.MAX_VALUE
    val lane = IntArray(n)
    val used = BooleanArray(n)
    fun score(): Long {
        var c = 0L
        var spread = 0f
        for (i in 0 until n) {
            for (j in 0 until n) if (i != j) c += cross(i, lane[i], j, lane[j])
            // Long drops further from the boxes, short ones close to them.
            spread += kotlin.math.abs(starts[i] - ends[i]) * lane[i]
        }
        return c * 1_000_000_000L + spread.toLong()
    }
    fun place(k: Int) {
        if (k == n) { val sc = score(); if (sc < bestScore) { bestScore = sc; best = lane.copyOf() }; return }
        for (l in 0 until n) if (!used[l]) { used[l] = true; lane[k] = l; place(k + 1); used[l] = false }
    }
    place(0)
    return best
}

private fun Path.polyline(pts: List<Offset>, upTo: Float, lengths: FloatArray): Path {
    moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) {
        if (lengths[i] <= upTo) {
            lineTo(pts[i].x, pts[i].y)
        } else {
            val seg = lengths[i] - lengths[i - 1]
            val f = if (seg > 0f) (upTo - lengths[i - 1]) / seg else 0f
            lineTo(pts[i - 1].x + (pts[i].x - pts[i - 1].x) * f, pts[i - 1].y + (pts[i].y - pts[i - 1].y) * f)
            break
        }
    }
    return this
}

private fun lengthsOf(pts: List<Offset>): FloatArray {
    val l = FloatArray(pts.size)
    for (i in 1 until pts.size) {
        val dx = pts[i].x - pts[i - 1].x
        val dy = pts[i].y - pts[i - 1].y
        l[i] = l[i - 1] + sqrt(dx * dx + dy * dy)
    }
    return l
}

/**
 * The half figure. Its centre line sits on the start edge of the canvas, so the window frame line
 * cuts it in half. [lookOf] lights a panel (null = idle).
 */
@Composable
internal fun BodyCanvas(
    figure: Figure,
    lookOf: (Part) -> PanelLook?,
    drawIn: () -> Float,
    phase: () -> Float,
    glitch: () -> Float,
    animated: Boolean,
    modifier: Modifier = Modifier,
    ticks: Boolean = true,
    pulse: () -> Float = { -1f },
) {
    val c = CybrTheme.tokens.colors
    val looks = figure.parts.map { lookOf(it) }
    key(figure) {
        Spacer(
            modifier.clipToBounds()
                // Offscreen so the gaps between panels can be cleared to whatever is behind the map.
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .semantics { contentDescription = "Body map" }
                .testTag(if (animated) "body-animated" else "body-static")
                .drawWithCache {
                    val u = bodyUnit(size.width, size.height)
                    val top = (size.height - 100f * u) / 2f
                    val gap = 3.2.dp.toPx()
                    val edgeW = 1.dp.toPx()
                    // Contour, and the inset the panels are cut to: half a gap in, so with the gap
                    // cleared along it the edge gap matches the gaps between panels.
                    val full = Silhouette.roundedPath(figure.contour, u, top, 0.25f)
                    val inner = Silhouette.roundedPath(Silhouette.inset(figure.contour, gap / 2f / u), u, top, 0.25f)
                    val measure = PathMeasure().apply { setPath(full, false) }
                    val total = measure.length
                    fun pathOf(a: FloatArray) = Path().apply {
                        moveTo(a[0] * u, top + a[1] * u)
                        for (i in 2 until a.size step 2) lineTo(a[i] * u, top + a[i + 1] * u)
                        close()
                    }
                    val raw = figure.parts.map { pathOf(it.pts) }
                    val panels = raw.map { Path.combine(PathOperation.Intersect, it, inner) }
                    val bounds = panels.map { it.getBounds() }
                    val sw = 1.dp.toPx()
                    val tick = 8.dp.toPx()
                    onDrawBehind {
                        // Faint horizontal ticks behind the figure.
                        if (ticks) {
                            var y = 0f
                            while (y < size.height) {
                                drawLine(c.redDeep, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += tick
                            }
                        }
                        val d = drawIn()
                        val p = phase()
                        val q = pulse()
                        val jolt = glitchShift(glitch(), 3.dp.toPx())
                        val traced = (d / OUTLINE_PART).coerceIn(0f, 1f)
                        val fill = ((traced - 0.8f) / 0.2f).coerceIn(0f, 1f)
                        val scan = if (d >= 1f) scanY(p) else null
                        translate(left = jolt) {
                            if (fill > 0f) {
                                // Panels: fill plus an inner edge glow (accent when lit, dim cyan idle).
                                panels.forEachIndexed { i, path ->
                                    val look = looks[i]
                                    val col = look?.color
                                    val a = if (col != null) fillAlpha(look.level, p, q) * fill else 0.07f * fill
                                    val base = col ?: c.cyan
                                    val b = bounds[i]
                                    // Sculpted: lit from above, darker toward the lower edge.
                                    val body = Brush.verticalGradient(
                                        0f to base.copy(alpha = min(1f, a * 1.45f)), 1f to base.copy(alpha = a * 0.55f),
                                        startY = b.top, endY = b.bottom,
                                    )
                                    val edge = (col ?: c.cyanDim).copy(alpha = (if (col != null) 0.95f else 0.7f) * fill)
                                    clipPath(path) {
                                        drawPath(path, body)
                                        drawPath(path, edge, style = Stroke(gap + edgeW * 2f, join = StrokeJoin.Round))
                                    }
                                }
                                if (scan != null) {
                                    // Each panel brightens in a band trailing the line as it passes.
                                    val sy = top + scan * u
                                    panels.forEachIndexed { i, path ->
                                        if (figure.parts[i].group == null) return@forEachIndexed
                                        val col = looks[i]?.color ?: c.cyan
                                        clipPath(path) {
                                            drawRect(
                                                Brush.verticalGradient(
                                                    0f to Color.Transparent, 0.85f to col.copy(alpha = 0.38f), 1f to Color.Transparent,
                                                    startY = sy - 8f * u, endY = sy + 1f * u,
                                                ),
                                                topLeft = Offset(0f, sy - 8f * u), size = Size(size.width, 9f * u),
                                            )
                                        }
                                    }
                                }
                                // Negative space between panels and inside the outline.
                                clipPath(inner) {
                                    raw.forEach { drawPath(it, Color.Black, style = Stroke(gap), blendMode = BlendMode.Clear) }
                                }
                                drawPath(inner, Color.Black, style = Stroke(gap, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
                            }
                            // One clean contour line with a soft halo; traces itself during the draw-in.
                            val line = if (traced >= 1f) full else Path().also { measure.getSegment(0f, total * traced, it, true) }
                            if (jolt != 0f) {
                                // RGB split while glitching: red and cyan ghosts either side of the line.
                                translate(left = jolt * 1.5f) { drawPath(line, c.red.copy(alpha = 0.55f), style = Stroke(sw * 1.3f)) }
                                translate(left = -jolt * 1.5f) { drawPath(line, c.cyanBright.copy(alpha = 0.45f), style = Stroke(sw * 1.3f)) }
                            }
                            drawPath(line, c.cyan.copy(alpha = 0.14f), style = Stroke(sw * 4f, join = StrokeJoin.Round, cap = StrokeCap.Round))
                            drawPath(line, c.cyan, style = Stroke(sw * 1.3f, join = StrokeJoin.Round, cap = StrokeCap.Round))
                        }
                        if (scan != null) {
                            val sy = top + scan * u
                            drawLine(c.cyan.copy(alpha = 0.12f), Offset(0f, sy), Offset(size.width, sy), sw * 6f)
                            drawLine(c.cyan.copy(alpha = 0.3f), Offset(0f, sy), Offset(size.width, sy), sw * 2.5f)
                            drawLine(c.cyanBright, Offset(0f, sy), Offset(size.width, sy), sw)
                        }
                        // The frame line through the centre of the figure.
                        drawLine(c.red, Offset(sw / 2, 0f), Offset(sw / 2, size.height), strokeWidth = sw * 2)
                    }
                },
        )
    }
}

/**
 * Body map layout: the half figure on the start edge, a column of slots on the end, and thin
 * leader lines from each group's anchor to its slot. The slot column may grow (expanded slots);
 * the figure keeps [height].
 * Motion: the outline traces itself on open, then the leader lines extend; once the figure is
 * fully drawn the scan line starts from the top and sweeps down every loop; panels with a
 * recovery level pulse; a short glitch about every 15 s. One infinite transition, only while the
 * map is on screen and the app is started; static when the system animator scale is 0 or reduce
 * motion is on.
 */
@Composable
fun BodyMap(
    colorOf: (BodyGroup) -> Color?,
    modifier: Modifier = Modifier,
    height: Dp = 480.dp,
    figure: Figure = Silhouette.male,
    /** Per-panel look; default lights each panel in its group colour. */
    lookOf: ((Part) -> PanelLook?)? = null,
    slot: @Composable (BodyGroup) -> Unit,
) {
    val t = CybrTheme.tokens
    val root = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val slots = remember { mutableStateMapOf<BodyGroup, Rect>() }
    val lineColors = BodyGroup.entries.associateWith { colorOf(it) ?: t.colors.cyanDim }
    val forced = LocalBodyFrame.current
    val reduce = systemReduceMotion() || LocalReduceMotion.current
    val animated = forced != null || !reduce
    val live = forced == null && !reduce
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var onScreen by remember { mutableStateOf(true) }
    val drawIn = remember { Animatable(if (live) 0f else 1f) }
    var drawn by remember { mutableStateOf(!live) }
    LaunchedEffect(live) {
        if (live) drawIn.animateTo(1f, tween(DRAW_IN_MS, easing = LinearEasing)) else drawIn.snapTo(1f)
        drawn = true
    }
    // The scan clock only starts once the figure is fully drawn, so the first sweep starts at the top.
    val running = live && drawn && onScreen && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val clock: State<Float> = if (running) {
        rememberInfiniteTransition("body").animateFloat(0f, 1f, infiniteRepeatable(tween(CYCLE_MS, easing = LinearEasing)), "phase")
    } else {
        remember { mutableFloatStateOf(-1f) }
    }
    val pulseClock: State<Float> = if (running) {
        rememberInfiniteTransition("pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing)), "pulse")
    } else {
        remember { mutableFloatStateOf(-1f) }
    }
    val glitch = remember { Animatable(0f) }
    LaunchedEffect(running) {
        if (!running) { glitch.snapTo(0f); return@LaunchedEffect }
        while (true) {
            delay(GLITCH_EVERY_MS + kotlin.random.Random.nextInt(-GLITCH_JITTER_MS, GLITCH_JITTER_MS))
            glitch.snapTo(0f)
            glitch.animateTo(1f, tween(GLITCH_MS, easing = LinearEasing))
            glitch.snapTo(0f)
        }
    }
    val drawInOf = { forced?.drawIn ?: drawIn.value }
    val phaseOf = { forced?.phase ?: clock.value }
    val glitchOf = { forced?.glitch ?: glitch.value }
    val pulseOf = { forced?.pulse ?: pulseClock.value }
    val look: (Part) -> PanelLook? = lookOf ?: { p -> p.group?.let { g -> colorOf(g)?.let { PanelLook(it) } } }
    Box(
        modifier.fillMaxWidth().wrapContentHeight().onGloballyPositioned {
            root.value = it
            onScreen = it.boundsInWindow().height > 0f
        },
    ) {
        Row(Modifier.fillMaxWidth()) {
            BodyCanvas(figure, look, drawInOf, phaseOf, glitchOf, animated, Modifier.height(height).weight(0.36f), pulse = pulseOf)
            Column(
                Modifier.weight(0.64f).heightIn(min = height)
                    .padding(start = t.spacing.xl, end = t.spacing.gutter, top = t.spacing.s, bottom = t.spacing.s),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Silhouette.slotOrder.forEach { g ->
                    Box(
                        // A minimum gap between boxes even when they fill the column.
                        Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .onGloballyPositioned { c ->
                            val r = root.value ?: return@onGloballyPositioned
                            if (!r.isAttached || !c.isAttached) return@onGloballyPositioned
                            val o = r.localPositionOf(c, Offset.Zero)
                            slots[g] = Rect(o, Size(c.size.width.toFloat(), c.size.height.toFloat()))
                        },
                    ) { slot(g) }
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val bodyW = size.width * 0.36f
            val bodyH = height.toPx()
            val u = bodyUnit(bodyW, bodyH)
            val top = (bodyH - 100f * u) / 2f
            val sw = 1.dp.toPx()
            val dot = 3.dp.toPx()
            val d = drawInOf()
            val reach = ((d - OUTLINE_PART) / (LEADERS_END - OUTLINE_PART)).coerceIn(0f, 1f)
            if (reach <= 0f) return@Canvas
            class Leader(val start: Offset, val end: Offset, val col: Color)
            val leaders = Silhouette.slotOrder.mapNotNull { g ->
                val a = figure.anchors[g] ?: return@mapNotNull null
                val r = slots[g] ?: return@mapNotNull null
                val col = lineColors[g] ?: return@mapNotNull null
                // To the slot's title row (expanded slots grow downward).
                Leader(Offset(a.x * u, top + a.y * u), Offset(r.left, r.top + min(r.height / 2f, 26.dp.toPx())), col)
            }
            if (leaders.isEmpty()) return@Canvas
            // Each line runs level out of the body, drops in its own vertical lane near the boxes, then runs
            // level into its box. Lanes are evenly spaced and ordered so no two lines cross.
            val figRight = min(bodyW - 2.dp.toPx(), Silhouette.HALF_WIDTH * u + 4.dp.toPx())
            val boxX = leaders.minOf { it.end.x }
            val laneOf = leaderLanes(leaders.map { it.start.y }, leaders.map { it.end.y })
            val n = leaders.size
            val right = boxX - LANE_INSET_DP.dp.toPx()
            val left = max(figRight + 6.dp.toPx(), leaders.maxOf { it.start.x } + 4.dp.toPx())
            val gap = if (n < 2) 0f else min(LANE_GAP_DP.dp.toPx(), max(0f, right - left) / (n - 1))
            leaders.forEachIndexed { i, ld ->
                val x = right - (n - 1 - laneOf[i]) * gap
                drawRect(ld.col, Offset(ld.start.x - dot / 2, ld.start.y - dot / 2), Size(dot, dot))
                val pts = listOf(ld.start, Offset(x, ld.start.y), Offset(x, ld.end.y), ld.end)
                val l = lengthsOf(pts)
                drawPath(Path().polyline(pts, l.last() * reach, l), ld.col, style = Stroke(sw))
            }
        }
    }
}
