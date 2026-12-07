package com.oni3xe.oniganic.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.oni3xe.oniganic.data.BodyGroup
import com.oni3xe.oniganic.data.BodyType
import kotlin.math.abs
import kotlin.math.min

/**
 * Muscular average-male front half figure (about 7.5 heads tall). Body units: 100 = figure
 * height, x measured from the centre line. The [contour] and the muscle [parts] follow Oni3xe's
 * hand-drawn trace exactly (his outline and his panel borders, nothing added or removed). Panels
 * are cut to an inset of the contour so the gap along the edge matches the gaps between panels.
 */
/** One muscle panel; [group] null = neutral (head, hand, foot). [muscles] are the catalog muscles it glows for. */
class Part(val group: BodyGroup?, val name: String, val muscles: List<String>, val pts: FloatArray)

/** A drawable figure: outline, panels and leader-line anchors (body units). */
class Figure(val contour: List<Offset>, val parts: List<Part>, val anchors: Map<BodyGroup, Offset>)

object Silhouette {
    /** Half width in body units (the arm reaches x = 21.1). */
    const val HALF_WIDTH = 22f

    private fun pts(vararg v: Float) = (v.indices step 2).map { Offset(v[it], v[it + 1]) }

    /**
     * Oni3xe's hand-drawn outline, vectorised from his red trace (skeleton, 1 px Douglas-Peucker,
     * light JPEG-noise smoothing; one scale and offset). Clockwise from the crown; the last point
     * (crotch) closes back up the centre line.
     */
    val contour: List<Offset> = pts(
        0f, 0.31f, 2.47f, 0.75f, 3.65f, 1.29f, 4.08f, 1.63f, 4.44f, 2.17f, 4.81f, 3.24f, 5.04f, 4.75f, 5.04f, 6.14f,
        4.61f, 10.06f, 4.23f, 11.4f, 3.15f, 13.01f, 3.11f, 13.22f, 3.21f, 13.42f, 3.7f, 13.68f, 5.42f, 15.08f, 6.38f, 15.57f,
        8.1f, 16.14f, 10.09f, 16.63f, 12.45f, 17.56f, 13.09f, 17.49f, 14.81f, 18.16f, 15.88f, 18.96f, 16.47f, 19.61f, 17.19f, 20.57f,
        17.73f, 21.7f, 18.03f, 22.93f, 18.08f, 25.4f, 17.92f, 26.8f, 17.55f, 28.51f, 17.64f, 28.78f, 17.96f, 29.21f, 18.33f, 30.18f,
        18.85f, 32.22f, 19.05f, 33.4f, 18.78f, 37.31f, 18.56f, 39.25f, 18.46f, 39.62f, 18.61f, 40f, 18.48f, 40.43f, 19.54f, 42.57f,
        19.83f, 43.38f, 20.07f, 44.56f, 19.96f, 45.9f, 19.42f, 49.87f, 19.42f, 52.23f, 19.74f, 52.55f, 20.43f, 53.84f, 21f, 55.23f,
        21.09f, 55.83f, 21.03f, 56.79f, 20.7f, 58.13f, 19.64f, 61.08f, 19.1f, 61.78f, 18.32f, 61.96f, 18.24f, 61.57f, 18.35f, 60.82f,
        18.78f, 59.04f, 18.99f, 57.33f, 18.71f, 56.47f, 18.49f, 56.09f, 18.19f, 55.79f, 17.97f, 55.73f, 17.71f, 55.99f, 17.2f, 57.43f,
        16.93f, 57.9f, 16.79f, 57.96f, 16.65f, 57.91f, 16.4f, 57.33f, 16.36f, 56.68f, 16.53f, 55.66f, 17.11f, 52.93f, 17.31f, 52.55f,
        15.9f, 48.96f, 15.27f, 46.86f, 14.81f, 43.81f, 14.81f, 40.91f, 14.67f, 40.1f, 13.44f, 36.29f, 12.92f, 34.31f, 12.56f, 31.95f,
        12.6f, 30.12f, 12.45f, 29.7f, 12.49f, 29.27f, 12.34f, 29.19f, 11.91f, 29.86f, 11.6f, 30.71f, 11.48f, 31.79f, 11.05f, 34.1f,
        11.05f, 34.47f, 10.59f, 36.83f, 10.05f, 39.03f, 9.12f, 41.77f, 9.25f, 43.97f, 9.77f, 45.42f, 10.28f, 46.44f, 10.31f, 46.86f,
        10.52f, 47.08f, 10.75f, 47.67f, 11.88f, 51.32f, 12.23f, 53.84f, 12.23f, 57.22f, 12.02f, 59.85f, 11.01f, 66.18f, 10.65f, 67.41f,
        10.13f, 68.76f, 9.01f, 70.85f, 8.5f, 72.03f, 8.21f, 73.05f, 7.94f, 74.98f, 8.07f, 75.84f, 8.76f, 77.34f, 9.1f, 78.41f,
        9.77f, 81.69f, 9.77f, 82.71f, 8.99f, 86.46f, 8.28f, 88.61f, 7.11f, 91.56f, 6.98f, 92.9f, 7.21f, 93.92f, 7.49f, 94.46f,
        9.67f, 97.3f, 9.82f, 97.89f, 9.82f, 98.27f, 9.59f, 98.91f, 9.39f, 99.16f, 8.69f, 99.34f, 7.51f, 99.45f, 5.79f, 99.45f,
        3.93f, 99.22f, 3.67f, 98.75f, 3.54f, 98.1f, 3.76f, 96.12f, 4.19f, 93.76f, 4.24f, 92.95f, 4.13f, 90.65f, 3.92f, 89.25f,
        2.9f, 84.42f, 2.36f, 81.04f, 2.36f, 79.22f, 3f, 76.37f, 3.11f, 75.3f, 2.78f, 73.53f, 2.58f, 72.89f, 2.41f, 70.85f,
        1.93f, 68.59f, 1.61f, 66.29f, 1.72f, 62.53f, 1.61f, 61.08f, 1.61f, 58.78f, 1.5f, 57.6f, 1.05f, 55.56f, 0.47f, 54.22f,
        0.11f, 53.57f, 0f, 53.52f,
    )

    private fun cross(a: Offset, b: Offset) = a.x * b.y - a.y * b.x

    /** The contour moved inward by [d] body units (offset edges, re-intersected at each corner). */
    fun inset(contour: List<Offset>, d: Float): List<Offset> {
        val n = contour.size
        fun normal(i: Int): Offset {
            val e = contour[(i + 1) % n] - contour[i]
            val l = e.getDistance()
            return Offset(-e.y / l, e.x / l)
        }
        return List(n) { i ->
            val a = (i - 1 + n) % n
            val p0 = contour[a] + normal(a) * d
            val r = contour[i] - contour[a]
            val p1 = contour[i] + normal(i) * d
            val s = contour[(i + 1) % n] - contour[i]
            val den = cross(r, s)
            if (abs(den) < 1e-4f) p1 else p0 + r * (cross(p1 - p0, s) / den)
        }
    }

    /**
     * Closed path through [p] (body units → canvas via [u], [top]) with corners softened by up
     * to [radius] units; points on the centre line stay sharp (the frame cut).
     */
    fun roundedPath(p: List<Offset>, u: Float, top: Float, radius: Float): Path = Path().apply {
        fun c(o: Offset) = Offset(o.x * u, top + o.y * u)
        val n = p.size
        for (i in 0 until n) {
            val v = p[i]
            val a = p[(i - 1 + n) % n]
            val b = p[(i + 1) % n]
            val la = (a - v).getDistance()
            val lb = (b - v).getDistance()
            val r = if (v.x < 0.05f) 0f else min(radius, min(la, lb) * 0.45f)
            if (r <= 0f || la < 1e-4f || lb < 1e-4f) {
                val o = c(v)
                if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                continue
            }
            val s = c(v + (a - v) * (r / la))
            val e = c(v + (b - v) * (r / lb))
            val o = c(v)
            if (i == 0) moveTo(s.x, s.y) else lineTo(s.x, s.y)
            quadraticTo(o.x, o.y, e.x, e.y)
        }
        close()
    }

    private fun part(g: BodyGroup?, n: String, muscles: List<String>, vararg p: Float) = Part(g, n, muscles, p)

    /**
     * Panels = the closed regions formed by his drawn borders plus the centre line, vectorised from
     * the same trace (each region grown onto the middle of his line, so neighbours share a border).
     */
    val parts: List<Part> = listOf(
        part(null, "head", emptyList(),
            0f, 0.31f, 0f, 16.65f, 4.44f, 16.97f, 4.47f, 16.76f, 3.88f, 15.58f, 3.11f, 13.17f, 4.23f, 11.4f, 4.61f, 10.06f,
            5.04f, 6.14f, 5.04f, 4.75f, 4.81f, 3.24f, 4.44f, 2.17f, 4.08f, 1.63f, 3.65f, 1.29f, 2.47f, 0.75f),
        part(BodyGroup.BACK, "trapezius", listOf("Trapezius"),
            3.28f, 13.61f, 3.35f, 14.08f, 3.88f, 15.69f, 4.5f, 16.91f, 4.61f, 17.01f, 9.82f, 17.68f, 12.07f, 17.83f, 12.32f, 17.68f,
            12.33f, 17.53f, 12.23f, 17.42f, 10.41f, 16.73f, 7.73f, 16.03f, 6.38f, 15.57f, 5.31f, 15f, 3.7f, 13.68f, 3.38f, 13.55f),
        part(BodyGroup.CHEST, "upper chest", listOf("Upper chest"),
            0f, 16.67f, 0f, 23.41f, 2.41f, 23.26f, 6.81f, 23.26f, 10.3f, 23.92f, 12.29f, 24.46f, 14.49f, 25.21f, 14.74f, 25.18f,
            13.39f, 21.38f, 12f, 18.27f, 12.06f, 17.89f, 12.01f, 17.79f, 8.69f, 17.57f, 4.08f, 16.93f),
        part(BodyGroup.SHOULDERS, "deltoid", listOf("Front deltoid", "Side deltoid", "Rear deltoid"),
            12.39f, 17.58f, 12.01f, 17.95f, 12f, 18.37f, 13.13f, 20.84f, 14.29f, 24.06f, 15.67f, 27.28f, 17.22f, 28.48f, 17.48f, 28.56f,
            17.68f, 27.92f, 18.03f, 26.1f, 18.08f, 23.53f, 17.88f, 22.18f, 17.45f, 21f, 16.98f, 20.25f, 16.1f, 19.18f, 15.02f, 18.29f,
            14.49f, 18f, 13.09f, 17.49f),
        part(BodyGroup.CHEST, "mid chest", listOf("Mid chest"),
            0f, 23.42f, 0f, 26.6f, 4f, 26.55f, 8f, 26.3f, 11f, 26f, 13.5f, 25.9f, 15.28f, 26.15f, 14.86f, 25.27f,
            12.39f, 24.46f, 10.41f, 23.92f, 6.92f, 23.26f, 2.31f, 23.26f),
        part(BodyGroup.CHEST, "lower chest", listOf("Lower chest"),
            0f, 26.6f, 0f, 29.85f, 1.56f, 30.02f, 5.04f, 30.12f, 6.71f, 29.91f, 8.53f, 29.09f, 10.3f, 27.99f, 11.16f, 27.64f,
            12.18f, 27.44f, 13.68f, 27.44f, 14.76f, 27.17f, 15.51f, 27.28f, 15.66f, 27.22f, 15.28f, 26.15f, 13.5f, 25.9f, 11f, 26f,
            8f, 26.3f, 4f, 26.55f),
        part(BodyGroup.ABS, "serratus", listOf("Obliques", "Latissimus dorsi"),
            13.56f, 27.45f, 12.07f, 27.44f, 10.73f, 27.74f, 9.71f, 28.26f, 8.42f, 29.09f, 6.99f, 29.81f, 7.04f, 30f, 7.4f, 30.23f,
            7.98f, 30.93f, 8.23f, 31.63f, 8.61f, 33.24f, 9.2f, 34.58f, 9.82f, 35.22f, 10.68f, 35.89f, 10.81f, 35.81f, 11.16f, 33.4f,
            11.48f, 31.79f, 11.48f, 31.36f, 11.72f, 30.34f, 12.2f, 29.32f, 13.05f, 28.14f, 13.54f, 27.76f, 13.63f, 27.55f),
        part(BodyGroup.ABS, "ab row 1", listOf("Rectus abdominis"),
            0f, 29.87f, 0f, 33.87f, 1.29f, 33.83f, 2.74f, 33.99f, 6.44f, 33.99f, 6.54f, 33.92f, 6.6f, 32.59f, 6.37f, 30f,
            4.24f, 30.12f),
        part(BodyGroup.ARMS, "biceps", listOf("Biceps"),
            15.13f, 27.17f, 14.65f, 27.17f, 13.69f, 27.43f, 13.41f, 27.82f, 12.96f, 28.14f, 12.54f, 28.78f, 12.45f, 29.53f, 12.6f, 30.12f,
            12.56f, 31.95f, 12.92f, 34.31f, 13.44f, 36.29f, 14.71f, 40.37f, 14.86f, 40.48f, 15.51f, 40.25f, 16.12f, 39.83f, 16.5f, 39.14f,
            17.35f, 35.97f, 18.03f, 32.54f, 18.03f, 31.63f, 17.6f, 29.32f, 17.61f, 28.73f, 16.26f, 27.64f, 15.77f, 27.33f),
        part(BodyGroup.ARMS, "triceps", listOf("Triceps"),
            17.71f, 28.9f, 17.6f, 29f, 17.6f, 29.43f, 17.92f, 30.93f, 18.03f, 32.43f, 17.35f, 35.87f, 16.5f, 39.03f, 16.11f, 39.78f,
            16.2f, 39.93f, 18.39f, 39.83f, 18.56f, 39.25f, 18.78f, 37.31f, 19.05f, 33.4f, 18.85f, 32.22f, 18.42f, 30.5f, 17.96f, 29.21f),
        part(BodyGroup.ABS, "ab row 2", listOf("Rectus abdominis"),
            0f, 33.89f, 0f, 38f, 1.93f, 37.8f, 3.76f, 37.85f, 6.41f, 38.25f, 6.55f, 35.76f, 6.51f, 34.02f, 2.84f, 33.99f,
            1.4f, 33.83f),
        part(BodyGroup.ABS, "ab row 3", listOf("Rectus abdominis"),
            0f, 38.02f, 0f, 42.13f, 1.5f, 42.14f, 3.06f, 42.04f, 5.2f, 42.3f, 5.55f, 42.27f, 6.19f, 40f, 6.43f, 38.39f,
            6.37f, 38.27f, 3.86f, 37.85f, 1.82f, 37.8f),
        part(BodyGroup.ABS, "oblique", listOf("Obliques"),
            6.87f, 29.86f, 6.4f, 29.97f, 6.55f, 31.47f, 6.6f, 33.45f, 6.49f, 37.21f, 6.33f, 39.14f, 5.76f, 41.55f, 4.21f, 46.54f,
            3.43f, 49.65f, 3.54f, 49.76f, 3.92f, 49.69f, 8.58f, 47.79f, 9.71f, 47.21f, 10.3f, 46.76f, 10.28f, 46.44f, 9.77f, 45.42f,
            9.25f, 43.97f, 9.12f, 41.77f, 10.16f, 38.66f, 10.59f, 36.83f, 10.72f, 35.92f, 9.2f, 34.47f, 8.61f, 33.13f, 8.23f, 31.52f,
            7.98f, 30.82f, 7.51f, 30.23f),
        part(BodyGroup.ARMS, "forearm inner", listOf("Forearms"),
            15.99f, 39.89f, 15.4f, 40.25f, 14.82f, 40.48f, 14.76f, 40.59f, 14.81f, 43.81f, 15.02f, 45.58f, 15.59f, 48.05f, 17.22f, 52.39f,
            17.45f, 52.73f, 17.92f, 52.77f, 18.04f, 52.7f, 18.08f, 52.55f, 17.97f, 50.41f, 17.97f, 46.76f, 18.14f, 44.99f, 18.14f, 43.65f,
            18.03f, 42.36f, 17.9f, 41.77f, 17.43f, 40.53f, 17.03f, 39.95f, 16.9f, 39.89f),
        part(BodyGroup.ARMS, "forearm outer", listOf("Forearms"),
            17.28f, 39.84f, 17.07f, 39.89f, 17.02f, 40f, 17.43f, 40.64f, 17.9f, 41.87f, 18.08f, 43.06f, 18.14f, 44.88f, 17.97f, 46.65f,
            17.97f, 50.51f, 18.04f, 52.7f, 18.3f, 52.77f, 19.05f, 52.63f, 19.41f, 52.44f, 19.42f, 49.87f, 19.96f, 45.9f, 20.07f, 44.56f,
            19.83f, 43.38f, 19.54f, 42.57f, 18.48f, 40.43f, 18.59f, 39.91f, 18.4f, 39.84f),
        part(BodyGroup.ABS, "ab row 4", listOf("Rectus abdominis", "Hip flexors"),
            5.46f, 42.31f, 3.17f, 42.04f, 0f, 42.15f, 0f, 52.1f, 1.93f, 51.7f, 2.79f, 51.05f, 3.17f, 50.46f, 3.51f, 49.44f,
            4.53f, 45.47f, 5.48f, 42.52f),
        part(null, "hand", emptyList(),
            19.53f, 52.4f, 18.94f, 52.63f, 18.19f, 52.77f, 17.28f, 52.71f, 17.16f, 52.78f, 16.36f, 56.68f, 16.4f, 57.33f, 16.59f, 57.81f,
            16.74f, 57.96f, 16.93f, 57.9f, 17.13f, 57.6f, 17.71f, 55.99f, 17.92f, 55.75f, 18.14f, 55.76f, 18.4f, 55.99f, 18.91f, 56.95f,
            18.99f, 57.76f, 18.74f, 59.26f, 18.35f, 60.82f, 18.24f, 61.78f, 18.36f, 61.97f, 19.1f, 61.78f, 19.64f, 61.08f, 20.7f, 58.13f,
            21.09f, 56.36f, 21.03f, 55.4f, 20.89f, 54.91f, 20.11f, 53.2f, 19.74f, 52.55f),
        part(BodyGroup.LEGS, "thigh centre strip", listOf("Quadriceps", "Hip flexors"),
            10.19f, 46.86f, 9.98f, 46.92f, 9.39f, 47.34f, 8.62f, 47.72f, 7.38f, 51f, 6.33f, 54.43f, 6.01f, 56.52f, 5.58f, 61.51f,
            5.74f, 66.72f, 5.69f, 67.84f, 5.58f, 68.33f, 5.58f, 71.33f, 5.47f, 71.98f, 5.54f, 72.07f, 6.43f, 72.07f, 6.58f, 71.81f,
            7.22f, 69.24f, 8.12f, 66.18f, 9.07f, 61.67f, 9.44f, 58.24f, 9.44f, 55.13f, 10.29f, 46.97f),
        part(BodyGroup.LEGS, "thigh inner", listOf("Quadriceps", "Adductors"),
            8.52f, 47.8f, 8.21f, 47.85f, 3.39f, 49.81f, 2.92f, 50.78f, 2.31f, 51.39f, 1.77f, 51.73f, 0f, 52.1f, 0f, 53.52f,
            0.11f, 53.57f, 0.47f, 54.22f, 1.05f, 55.56f, 1.5f, 57.6f, 1.61f, 58.78f, 1.61f, 61.08f, 1.72f, 62.53f, 1.61f, 66.29f,
            1.93f, 68.59f, 2.41f, 70.85f, 2.58f, 72.89f, 2.79f, 73.41f, 4.13f, 73.1f, 5.48f, 72.03f, 5.58f, 71.44f, 5.58f, 68.43f,
            5.69f, 67.95f, 5.74f, 66.82f, 5.58f, 61.62f, 6.01f, 56.63f, 6.43f, 54.11f, 7.38f, 51.1f, 8.56f, 47.99f),
        part(BodyGroup.LEGS, "thigh outer", listOf("Quadriceps", "Abductors"),
            10.36f, 46.97f, 10.25f, 47.08f, 9.87f, 51.43f, 9.44f, 55.02f, 9.44f, 58.13f, 9.12f, 61.24f, 8.12f, 66.07f, 7.22f, 69.13f,
            6.49f, 71.98f, 6.56f, 72.15f, 7.62f, 73.03f, 8.1f, 73.2f, 8.2f, 73.14f, 8.69f, 71.55f, 10.13f, 68.76f, 10.81f, 66.93f,
            11.27f, 64.89f, 12.02f, 59.85f, 12.23f, 57.22f, 12.23f, 53.84f, 12.13f, 52.77f, 11.88f, 51.32f, 10.75f, 47.67f, 10.52f, 47.08f),
        part(BodyGroup.LEGS, "knee", listOf("Quadriceps"),
            8.18f, 73.23f, 7.73f, 73.03f, 6.65f, 72.15f, 6.28f, 72.03f, 5.69f, 72.03f, 5.1f, 72.28f, 4.02f, 73.1f, 2.85f, 73.41f,
            2.79f, 73.69f, 3.11f, 75.3f, 3.11f, 75.73f, 2.82f, 77.27f, 3.43f, 77.39f, 6.33f, 77.39f, 7.4f, 77.34f, 8.55f, 77.15f,
            8.56f, 76.97f, 8.07f, 75.84f, 7.94f, 75.3f),
        part(BodyGroup.LEGS, "calf", listOf("Calves"),
            8.63f, 77.16f, 6.22f, 77.39f, 3.54f, 77.39f, 2.85f, 77.3f, 2.71f, 77.5f, 2.36f, 79.22f, 2.36f, 81.04f, 2.9f, 84.42f,
            3.92f, 89.25f, 4.13f, 90.65f, 4.19f, 92.69f, 4.3f, 93.1f, 6.94f, 93.03f, 7.11f, 91.56f, 8.28f, 88.61f, 8.99f, 86.46f,
            9.66f, 83.46f, 9.77f, 82.71f, 9.77f, 81.69f, 9.1f, 78.41f, 8.89f, 77.66f),
        part(null, "foot", emptyList(),
            6.92f, 93.04f, 4.35f, 93.12f, 4.21f, 93.22f, 3.54f, 98f, 3.67f, 98.75f, 3.93f, 99.22f, 5.79f, 99.45f, 7.51f, 99.45f,
            9.17f, 99.24f, 9.48f, 99.09f, 9.59f, 98.91f, 9.82f, 98.27f, 9.82f, 97.89f, 9.67f, 97.3f, 7.49f, 94.46f, 7.21f, 93.92f,
            7.04f, 93.17f),
    )

    /**
     * Female figure (Male/Female setting): the male trace re-proportioned (narrower shoulders and
     * waist, wider hips, slimmer arms, slimmer neck), same contour language, same panel logic and
     * muscle regions (three chest panels). [femaleBack] re-cuts trunk and thighs into back muscles.
     */
    val femaleContour: List<Offset> = pts(
        0f, 0.31f, 2.27f, 0.75f, 3.36f, 1.29f, 3.75f, 1.63f, 4.08f, 2.17f, 4.43f, 3.24f, 4.64f, 4.75f, 4.64f, 6.14f,
        4.24f, 10.06f, 3.89f, 11.4f, 3.35f, 12.21f, 2.71f, 13.01f, 2.63f, 13.22f, 2.68f, 13.42f, 3.03f, 13.68f, 3.24f, 13.96f,
        4.38f, 15.08f, 5.17f, 15.57f, 6.6f, 16.14f, 8.25f, 16.63f, 10.21f, 17.56f, 10.73f, 17.49f, 12.14f, 18.16f, 13.02f, 18.96f,
        13.51f, 19.61f, 14.1f, 20.57f, 14.54f, 21.7f, 14.78f, 22.93f, 14.83f, 25.4f, 14.78f, 25.87f, 14.55f, 26.8f, 13.98f, 28.51f,
        14f, 28.78f, 14.43f, 30.18f, 14.81f, 32.22f, 14.95f, 33.4f, 14.94f, 34.27f, 15.12f, 37.31f, 15.18f, 39.25f, 15.15f, 39.62f,
        15.3f, 40f, 15.25f, 40.43f, 16.26f, 42.57f, 16.55f, 43.38f, 16.86f, 44.56f, 16.93f, 45.9f, 16.98f, 49.87f, 17.22f, 52.23f,
        17.45f, 52.55f, 17.94f, 53.84f, 18.35f, 55.23f, 18.42f, 55.83f, 18.38f, 56.79f, 18.14f, 58.13f, 17.37f, 61.08f, 16.99f, 61.78f,
        16.42f, 61.96f, 16.37f, 61.57f, 16.45f, 60.82f, 16.76f, 59.04f, 16.91f, 57.33f, 16.71f, 56.47f, 16.55f, 56.09f, 16.33f, 55.79f,
        16.17f, 55.73f, 15.99f, 55.99f, 15.62f, 57.43f, 15.42f, 57.9f, 15.32f, 57.96f, 15.22f, 57.91f, 15.04f, 57.33f, 15.01f, 56.68f,
        15.14f, 55.66f, 15.55f, 52.93f, 15.7f, 52.55f, 15.44f, 51.75f, 14.34f, 48.96f, 13.66f, 46.86f, 12.99f, 43.81f, 12.66f, 40.91f,
        12.47f, 40.1f, 11.17f, 36.29f, 10.57f, 34.31f, 10.28f, 31.95f, 10.31f, 30.12f, 10.2f, 29.7f, 10.23f, 29.27f, 10.12f, 29.19f,
        9.77f, 29.86f, 9.53f, 30.71f, 9.45f, 31.79f, 9.14f, 34.1f, 9.14f, 34.47f, 8.82f, 36.83f, 8.46f, 39.03f, 7.98f, 40.99f,
        7.95f, 41.77f, 8.64f, 43.97f, 9.53f, 45.42f, 10.32f, 46.44f, 10.48f, 46.86f, 10.75f, 47.08f, 11.11f, 47.67f, 13.14f, 51.32f,
        13.31f, 51.74f, 13.44f, 52.16f, 13.7f, 53.84f, 13.7f, 56.8f, 13.68f, 57.22f, 13.27f, 59.85f, 12.31f, 63.81f, 11.65f, 66.18f,
        11.14f, 67.41f, 10.46f, 68.76f, 9.11f, 70.85f, 8.5f, 72.03f, 8.16f, 73.05f, 7.79f, 74.98f, 7.88f, 75.84f, 8.47f, 77.34f,
        8.74f, 78.41f, 9.2f, 81.69f, 9.15f, 82.71f, 8.25f, 86.46f, 7.51f, 88.61f, 6.4f, 91.56f, 6.28f, 92.9f, 6.49f, 93.92f,
        6.74f, 94.46f, 8.7f, 97.3f, 8.84f, 97.89f, 8.84f, 98.27f, 8.63f, 98.91f, 8.45f, 99.16f, 7.82f, 99.34f, 6.76f, 99.45f,
        5.21f, 99.45f, 3.54f, 99.22f, 3.3f, 98.75f, 3.19f, 98.1f, 3.38f, 96.12f, 3.77f, 93.76f, 3.82f, 92.95f, 3.72f, 90.65f,
        3.54f, 89.25f, 2.69f, 84.42f, 2.23f, 81.04f, 2.25f, 79.22f, 2.92f, 76.37f, 3.05f, 75.3f, 2.75f, 73.53f, 2.57f, 72.89f,
        2.44f, 70.85f, 2f, 68.59f, 1.7f, 66.29f, 1.87f, 62.53f, 1.77f, 61.08f, 1.79f, 58.78f, 1.67f, 57.6f, 1.18f, 55.56f,
        0.53f, 54.22f, 0.12f, 53.57f, 0f, 53.52f,
    )

    val femaleFront: List<Part> = listOf(
        part(null, "head", emptyList(),
            0f, 0.31f, 0f, 16.65f, 3.64f, 16.97f, 3.66f, 16.76f, 3.14f, 15.58f, 2.74f, 14.13f, 2.64f, 13.17f, 3.63f, 11.84f,
            3.89f, 11.4f, 4.24f, 10.06f, 4.64f, 6.14f, 4.64f, 4.75f, 4.43f, 3.24f, 4.08f, 2.17f, 3.75f, 1.63f, 3.36f, 1.29f,
            2.27f, 0.75f),
        part(BodyGroup.BACK, "trapezius", listOf("Trapezius"),
            2.7f, 13.61f, 2.68f, 14.08f, 3.15f, 15.69f, 3.69f, 16.91f, 3.78f, 17.01f, 8.05f, 17.68f, 9.9f, 17.83f, 10.1f, 17.68f,
            10.11f, 17.53f, 10.03f, 17.42f, 8.52f, 16.73f, 6.29f, 16.03f, 5.17f, 15.57f, 4.28f, 15f, 3.28f, 14.01f, 3.03f, 13.68f,
            2.8f, 13.55f),
        part(BodyGroup.CHEST, "upper chest", listOf("Upper chest"),
            0f, 16.67f, 0f, 23.41f, 1.98f, 23.26f, 5.58f, 23.26f, 8.45f, 23.92f, 10.08f, 24.46f, 11.88f, 25.21f, 12.09f, 25.18f,
            10.98f, 21.38f, 9.84f, 18.27f, 9.89f, 17.89f, 9.85f, 17.79f, 7.13f, 17.57f, 3.34f, 16.93f),
        part(BodyGroup.SHOULDERS, "deltoid", listOf("Front deltoid", "Side deltoid", "Rear deltoid"),
            10.16f, 17.58f, 9.85f, 17.95f, 9.84f, 18.37f, 10.77f, 20.84f, 11.72f, 24.06f, 12.36f, 25.9f, 12.72f, 27.28f, 13.74f, 28.48f,
            13.92f, 28.56f, 14.18f, 27.92f, 14.77f, 26.1f, 14.83f, 23.53f, 14.66f, 22.18f, 14.31f, 21f, 13.92f, 20.25f, 13.2f, 19.18f,
            12.32f, 18.29f, 11.88f, 18f, 10.73f, 17.49f),
        part(BodyGroup.CHEST, "mid chest", listOf("Mid chest"),
            0f, 23.42f, 0f, 26.6f, 3.28f, 26.55f, 6.56f, 26.3f, 9.02f, 26f, 11.07f, 25.9f, 12.53f, 26.15f, 12.19f, 25.27f,
            10.16f, 24.46f, 8.54f, 23.92f, 5.67f, 23.26f, 1.89f, 23.26f),
        part(BodyGroup.CHEST, "lower chest", listOf("Lower chest"),
            0f, 26.6f, 0f, 29.85f, 1.28f, 30.02f, 4.13f, 30.12f, 5.5f, 29.91f, 6.99f, 29.09f, 8.45f, 27.99f, 9.15f, 27.64f,
            9.99f, 27.44f, 11.22f, 27.44f, 12.1f, 27.17f, 12.72f, 27.28f, 12.84f, 27.22f, 12.53f, 26.15f, 11.07f, 25.9f, 9.02f, 26f,
            6.56f, 26.3f, 3.28f, 26.55f),
        part(BodyGroup.ABS, "serratus", listOf("Obliques", "Latissimus dorsi"),
            11.12f, 27.45f, 9.9f, 27.44f, 8.8f, 27.74f, 7.96f, 28.26f, 6.9f, 29.09f, 5.73f, 29.81f, 5.77f, 30f, 6.07f, 30.23f,
            6.56f, 30.93f, 6.77f, 31.63f, 7.11f, 33.24f, 7.61f, 34.58f, 8.14f, 35.22f, 8.86f, 35.89f, 8.97f, 35.81f, 9.21f, 33.4f,
            9.45f, 31.79f, 9.44f, 31.36f, 9.62f, 30.34f, 10f, 29.32f, 10.7f, 28.14f, 11.1f, 27.76f, 11.18f, 27.55f),
        part(BodyGroup.ABS, "ab row 1", listOf("Rectus abdominis"),
            0f, 29.87f, 0f, 33.87f, 1.07f, 33.83f, 2.27f, 33.99f, 5.32f, 33.99f, 5.41f, 33.92f, 5.44f, 32.59f, 5.22f, 30f,
            3.48f, 30.12f),
        part(BodyGroup.ARMS, "biceps", listOf("Biceps"),
            12.3f, 27.17f, 11.93f, 27.17f, 11.17f, 27.43f, 10.94f, 27.82f, 10.59f, 28.14f, 10.27f, 28.78f, 10.2f, 29.53f, 10.31f, 30.12f,
            10.28f, 31.95f, 10.57f, 34.31f, 11.17f, 36.29f, 12.53f, 40.37f, 12.65f, 40.48f, 13.1f, 40.25f, 13.49f, 39.83f, 13.69f, 39.14f,
            13.94f, 35.97f, 14f, 34.25f, 14.22f, 32.54f, 14.22f, 31.63f, 13.91f, 29.32f, 13.99f, 28.73f, 13.13f, 27.64f, 12.79f, 27.33f),
        part(BodyGroup.ARMS, "triceps", listOf("Triceps"),
            14.03f, 28.9f, 13.94f, 29f, 13.91f, 29.43f, 14.14f, 30.93f, 14.22f, 32.43f, 14.01f, 33.9f, 13.93f, 35.87f, 13.67f, 39.03f,
            13.48f, 39.78f, 13.56f, 39.93f, 15.12f, 39.83f, 15.18f, 39.25f, 15.12f, 37.31f, 14.92f, 33.96f, 14.95f, 33.4f, 14.81f, 32.22f,
            14.5f, 30.5f, 14.17f, 29.21f),
        part(BodyGroup.ABS, "ab row 2", listOf("Rectus abdominis"),
            0f, 33.89f, 0f, 38f, 1.62f, 37.8f, 3.15f, 37.85f, 5.38f, 38.25f, 5.43f, 35.76f, 5.38f, 34.02f, 2.35f, 33.99f,
            1.16f, 33.83f),
        part(BodyGroup.ABS, "ab row 3", listOf("Rectus abdominis"),
            0f, 38.02f, 0f, 42.13f, 1.32f, 42.14f, 2.69f, 42.04f, 4.61f, 42.3f, 4.92f, 42.27f, 5.01f, 41.14f, 5.24f, 40f,
            5.4f, 38.39f, 5.34f, 38.27f, 3.23f, 37.85f, 1.52f, 37.8f),
        part(BodyGroup.ABS, "oblique", listOf("Obliques"),
            5.63f, 29.86f, 5.25f, 29.97f, 5.39f, 31.47f, 5.45f, 33.45f, 5.42f, 37.21f, 5.33f, 39.14f, 5.02f, 40.95f, 4.93f, 42.05f,
            4.59f, 44.54f, 3.68f, 49.65f, 3.81f, 49.76f, 4.21f, 49.69f, 8.89f, 47.79f, 9.94f, 47.21f, 10.44f, 46.76f, 10.32f, 46.44f,
            9.53f, 45.42f, 8.64f, 43.97f, 7.95f, 41.77f, 8.04f, 40.73f, 8.54f, 38.66f, 8.82f, 36.83f, 8.9f, 35.92f, 7.61f, 34.47f,
            7.11f, 33.13f, 6.77f, 31.52f, 6.55f, 30.82f, 6.16f, 30.23f),
        part(BodyGroup.ARMS, "forearm inner", listOf("Forearms"),
            13.4f, 39.89f, 13.02f, 40.25f, 12.62f, 40.48f, 12.59f, 40.59f, 12.99f, 43.81f, 13.34f, 45.58f, 14.02f, 48.05f, 15.49f, 51.91f,
            15.63f, 52.39f, 15.8f, 52.73f, 16.14f, 52.77f, 16.22f, 52.7f, 16.25f, 52.55f, 16.23f, 52.02f, 16f, 50.41f, 15.59f, 46.76f,
            15.52f, 44.99f, 15.37f, 43.65f, 15.14f, 42.36f, 14.99f, 41.77f, 14.51f, 40.53f, 14.16f, 39.95f, 14.06f, 39.89f),
        part(BodyGroup.ARMS, "forearm outer", listOf("Forearms"),
            14.32f, 39.84f, 14.18f, 39.89f, 14.16f, 40f, 14.52f, 40.64f, 15f, 41.87f, 15.26f, 43.06f, 15.5f, 44.88f, 15.58f, 46.65f,
            16.15f, 51.61f, 16.22f, 52.7f, 16.41f, 52.77f, 16.95f, 52.63f, 17.21f, 52.44f, 17.2f, 51.93f, 16.98f, 49.87f, 16.93f, 45.9f,
            16.86f, 44.56f, 16.55f, 43.38f, 16.26f, 42.57f, 15.25f, 40.43f, 15.28f, 39.91f, 15.13f, 39.84f),
        part(BodyGroup.ABS, "ab row 4", listOf("Rectus abdominis", "Hip flexors"),
            4.84f, 42.31f, 2.79f, 42.04f, 0f, 42.15f, 0f, 52.1f, 2.15f, 51.7f, 3.07f, 51.05f, 3.45f, 50.46f, 3.75f, 49.44f,
            4.23f, 46.96f, 4.89f, 42.52f),
        part(null, "hand", emptyList(),
            17.3f, 52.4f, 16.87f, 52.63f, 16.33f, 52.77f, 15.68f, 52.71f, 15.59f, 52.78f, 15.01f, 56.68f, 15.04f, 57.33f, 15.18f, 57.81f,
            15.29f, 57.96f, 15.42f, 57.9f, 15.57f, 57.6f, 15.99f, 55.99f, 16.14f, 55.75f, 16.29f, 55.76f, 16.48f, 55.99f, 16.85f, 56.95f,
            16.91f, 57.76f, 16.73f, 59.26f, 16.45f, 60.82f, 16.37f, 61.78f, 16.45f, 61.97f, 16.99f, 61.78f, 17.37f, 61.08f, 18.14f, 58.13f,
            18.42f, 56.36f, 18.38f, 55.4f, 18.27f, 54.91f, 17.71f, 53.2f, 17.45f, 52.55f),
        part(BodyGroup.LEGS, "thigh centre strip", listOf("Quadriceps", "Hip flexors"),
            10.35f, 46.86f, 10.16f, 46.92f, 9.64f, 47.34f, 8.92f, 47.72f, 8.12f, 51f, 7.93f, 51.98f, 7.09f, 54.43f, 6.73f, 56.52f,
            6.11f, 61.51f, 6.11f, 64.11f, 6.04f, 66.72f, 5.93f, 67.84f, 5.78f, 68.33f, 5.62f, 71.33f, 5.47f, 71.98f, 5.54f, 72.07f,
            6.43f, 72.07f, 6.59f, 71.81f, 7.42f, 69.24f, 8.59f, 66.18f, 9.92f, 61.67f, 10.51f, 58.24f, 10.56f, 57.2f, 10.57f, 55.13f,
            10.93f, 52.07f, 10.49f, 46.97f),
        part(BodyGroup.LEGS, "thigh inner", listOf("Quadriceps", "Adductors"),
            8.83f, 47.8f, 8.51f, 47.85f, 3.65f, 49.81f, 3.2f, 50.78f, 2.56f, 51.39f, 1.97f, 51.73f, 0f, 52.1f, 0f, 53.52f,
            0.12f, 53.57f, 0.53f, 54.22f, 1.18f, 55.56f, 1.67f, 57.6f, 1.79f, 58.78f, 1.77f, 61.08f, 1.87f, 62.53f, 1.7f, 66.29f,
            2f, 68.59f, 2.44f, 70.85f, 2.57f, 72.89f, 2.77f, 73.41f, 4.1f, 73.1f, 5.48f, 72.03f, 5.61f, 71.44f, 5.78f, 68.43f,
            5.92f, 67.95f, 6.04f, 66.82f, 6.1f, 64.22f, 6.1f, 61.62f, 6.73f, 56.63f, 7.2f, 54.11f, 7.91f, 52.1f, 8.9f, 47.99f),
        part(BodyGroup.LEGS, "thigh outer", listOf("Quadriceps", "Abductors"),
            10.56f, 46.97f, 10.47f, 47.08f, 10.97f, 51.94f, 10.57f, 55.02f, 10.57f, 57.09f, 10.51f, 58.13f, 9.99f, 61.24f, 9.25f, 63.92f,
            8.6f, 66.07f, 7.43f, 69.13f, 6.49f, 71.98f, 6.55f, 72.15f, 7.57f, 73.03f, 8.04f, 73.2f, 8.14f, 73.14f, 8.73f, 71.55f,
            10.46f, 68.76f, 11.36f, 66.93f, 12.07f, 64.89f, 12.34f, 63.88f, 13.27f, 59.85f, 13.68f, 57.22f, 13.7f, 53.84f, 13.59f, 52.77f,
            13.45f, 52.05f, 13.14f, 51.32f, 11.11f, 47.67f, 10.75f, 47.08f),
        part(BodyGroup.LEGS, "knee", listOf("Quadriceps"),
            8.12f, 73.23f, 7.68f, 73.03f, 6.64f, 72.15f, 6.28f, 72.03f, 5.69f, 72.03f, 5.09f, 72.28f, 3.99f, 73.1f, 2.82f, 73.41f,
            2.76f, 73.69f, 3.05f, 75.3f, 3.04f, 75.73f, 2.73f, 77.27f, 3.31f, 77.39f, 6.12f, 77.39f, 7.15f, 77.34f, 8.27f, 77.15f,
            8.29f, 76.97f, 7.88f, 75.84f, 7.78f, 75.3f),
        part(BodyGroup.LEGS, "calf", listOf("Calves"),
            8.35f, 77.16f, 6.01f, 77.39f, 3.42f, 77.39f, 2.76f, 77.3f, 2.62f, 77.5f, 2.25f, 79.22f, 2.23f, 81.04f, 2.69f, 84.42f,
            3.54f, 89.25f, 3.72f, 90.65f, 3.77f, 92.69f, 3.87f, 93.1f, 6.25f, 93.03f, 6.4f, 91.56f, 7.51f, 88.61f, 8.25f, 86.46f,
            9.01f, 83.46f, 9.15f, 82.71f, 9.2f, 81.69f, 8.74f, 78.41f, 8.58f, 77.66f),
        part(null, "foot", emptyList(),
            6.23f, 93.04f, 3.91f, 93.12f, 3.79f, 93.22f, 3.19f, 98f, 3.3f, 98.75f, 3.54f, 99.22f, 5.21f, 99.45f, 6.76f, 99.45f,
            8.25f, 99.24f, 8.53f, 99.09f, 8.63f, 98.91f, 8.84f, 98.27f, 8.84f, 97.89f, 8.7f, 97.3f, 6.74f, 94.46f, 6.49f, 93.92f,
            6.34f, 93.17f),
    )

    val femaleBack: List<Part> = listOf(
        part(null, "head", emptyList(),
            0f, 0.31f, 0f, 16.65f, 3.64f, 16.97f, 3.66f, 16.76f, 3.14f, 15.58f, 2.74f, 14.13f, 2.64f, 13.17f, 3.63f, 11.84f,
            3.89f, 11.4f, 4.24f, 10.06f, 4.64f, 6.14f, 4.64f, 4.75f, 4.43f, 3.24f, 4.08f, 2.17f, 3.75f, 1.63f, 3.36f, 1.29f,
            2.27f, 0.75f),
        part(BodyGroup.SHOULDERS, "rear delt", listOf("Rear deltoid", "Side deltoid"),
            10.16f, 17.58f, 9.85f, 17.95f, 9.84f, 18.37f, 10.77f, 20.84f, 11.72f, 24.06f, 12.36f, 25.9f, 12.72f, 27.28f, 13.74f, 28.48f,
            13.92f, 28.56f, 14.18f, 27.92f, 14.77f, 26.1f, 14.83f, 23.53f, 14.66f, 22.18f, 14.31f, 21f, 13.92f, 20.25f, 13.2f, 19.18f,
            12.32f, 18.29f, 11.88f, 18f, 10.73f, 17.49f),
        part(BodyGroup.ARMS, "triceps long", listOf("Triceps"),
            12.3f, 27.17f, 11.93f, 27.17f, 11.17f, 27.43f, 10.94f, 27.82f, 10.59f, 28.14f, 10.27f, 28.78f, 10.2f, 29.53f, 10.31f, 30.12f,
            10.28f, 31.95f, 10.57f, 34.31f, 11.17f, 36.29f, 12.53f, 40.37f, 12.65f, 40.48f, 13.1f, 40.25f, 13.49f, 39.83f, 13.69f, 39.14f,
            13.94f, 35.97f, 14f, 34.25f, 14.22f, 32.54f, 14.22f, 31.63f, 13.91f, 29.32f, 13.99f, 28.73f, 13.13f, 27.64f, 12.79f, 27.33f),
        part(BodyGroup.ARMS, "triceps", listOf("Triceps"),
            14.03f, 28.9f, 13.94f, 29f, 13.91f, 29.43f, 14.14f, 30.93f, 14.22f, 32.43f, 14.01f, 33.9f, 13.93f, 35.87f, 13.67f, 39.03f,
            13.48f, 39.78f, 13.56f, 39.93f, 15.12f, 39.83f, 15.18f, 39.25f, 15.12f, 37.31f, 14.92f, 33.96f, 14.95f, 33.4f, 14.81f, 32.22f,
            14.5f, 30.5f, 14.17f, 29.21f),
        part(BodyGroup.ARMS, "forearm inner", listOf("Forearms"),
            13.4f, 39.89f, 13.02f, 40.25f, 12.62f, 40.48f, 12.59f, 40.59f, 12.99f, 43.81f, 13.34f, 45.58f, 14.02f, 48.05f, 15.49f, 51.91f,
            15.63f, 52.39f, 15.8f, 52.73f, 16.14f, 52.77f, 16.22f, 52.7f, 16.25f, 52.55f, 16.23f, 52.02f, 16f, 50.41f, 15.59f, 46.76f,
            15.52f, 44.99f, 15.37f, 43.65f, 15.14f, 42.36f, 14.99f, 41.77f, 14.51f, 40.53f, 14.16f, 39.95f, 14.06f, 39.89f),
        part(BodyGroup.ARMS, "forearm outer", listOf("Forearms"),
            14.32f, 39.84f, 14.18f, 39.89f, 14.16f, 40f, 14.52f, 40.64f, 15f, 41.87f, 15.26f, 43.06f, 15.5f, 44.88f, 15.58f, 46.65f,
            16.15f, 51.61f, 16.22f, 52.7f, 16.41f, 52.77f, 16.95f, 52.63f, 17.21f, 52.44f, 17.2f, 51.93f, 16.98f, 49.87f, 16.93f, 45.9f,
            16.86f, 44.56f, 16.55f, 43.38f, 16.26f, 42.57f, 15.25f, 40.43f, 15.28f, 39.91f, 15.13f, 39.84f),
        part(null, "hand", emptyList(),
            17.3f, 52.4f, 16.87f, 52.63f, 16.33f, 52.77f, 15.68f, 52.71f, 15.59f, 52.78f, 15.01f, 56.68f, 15.04f, 57.33f, 15.18f, 57.81f,
            15.29f, 57.96f, 15.42f, 57.9f, 15.57f, 57.6f, 15.99f, 55.99f, 16.14f, 55.75f, 16.29f, 55.76f, 16.48f, 55.99f, 16.85f, 56.95f,
            16.91f, 57.76f, 16.73f, 59.26f, 16.45f, 60.82f, 16.37f, 61.78f, 16.45f, 61.97f, 16.99f, 61.78f, 17.37f, 61.08f, 18.14f, 58.13f,
            18.42f, 56.36f, 18.38f, 55.4f, 18.27f, 54.91f, 17.71f, 53.2f, 17.45f, 52.55f),
        part(BodyGroup.LEGS, "knee back", listOf("Hamstrings"),
            8.12f, 73.23f, 7.68f, 73.03f, 6.64f, 72.15f, 6.28f, 72.03f, 5.69f, 72.03f, 5.09f, 72.28f, 3.99f, 73.1f, 2.82f, 73.41f,
            2.76f, 73.69f, 3.05f, 75.3f, 3.04f, 75.73f, 2.73f, 77.27f, 3.31f, 77.39f, 6.12f, 77.39f, 7.15f, 77.34f, 8.27f, 77.15f,
            8.29f, 76.97f, 7.88f, 75.84f, 7.78f, 75.3f),
        part(BodyGroup.LEGS, "calf", listOf("Calves"),
            8.35f, 77.16f, 6.01f, 77.39f, 3.42f, 77.39f, 2.76f, 77.3f, 2.62f, 77.5f, 2.25f, 79.22f, 2.23f, 81.04f, 2.69f, 84.42f,
            3.54f, 89.25f, 3.72f, 90.65f, 3.77f, 92.69f, 3.87f, 93.1f, 6.25f, 93.03f, 6.4f, 91.56f, 7.51f, 88.61f, 8.25f, 86.46f,
            9.01f, 83.46f, 9.15f, 82.71f, 9.2f, 81.69f, 8.74f, 78.41f, 8.58f, 77.66f),
        part(null, "foot", emptyList(),
            6.23f, 93.04f, 3.91f, 93.12f, 3.79f, 93.22f, 3.19f, 98f, 3.3f, 98.75f, 3.54f, 99.22f, 5.21f, 99.45f, 6.76f, 99.45f,
            8.25f, 99.24f, 8.53f, 99.09f, 8.63f, 98.91f, 8.84f, 98.27f, 8.84f, 97.89f, 8.7f, 97.3f, 6.74f, 94.46f, 6.49f, 93.92f,
            6.34f, 93.17f),
        part(BodyGroup.BACK, "traps", listOf("Trapezius"),
            2.87f, 27.5f, 8.2f, 21f, 10.43f, 19.87f, 9.84f, 18.28f, 9.9f, 17.85f, 10.1f, 17.68f, 10.11f, 17.53f, 10.03f, 17.42f,
            8.52f, 16.73f, 6.29f, 16.03f, 5.17f, 15.57f, 4.28f, 15f, 3.28f, 14.01f, 3.03f, 13.68f, 2.8f, 13.55f, 2.7f, 13.61f,
            2.68f, 14.08f, 3.15f, 15.69f, 3.66f, 16.86f, 3.65f, 16.95f, 0f, 16.67f, 0f, 31.5f),
        part(BodyGroup.BACK, "lats", listOf("Latissimus dorsi", "Rhomboids"),
            8.2f, 21f, 2.87f, 27.5f, 2.97f, 33f, 4.2f, 38.5f, 7.08f, 41f, 7.96f, 41.63f, 7.97f, 41.13f, 8.54f, 38.66f,
            8.82f, 36.83f, 9.45f, 31.79f, 9.44f, 31.36f, 9.62f, 30.33f, 10.01f, 29.31f, 10.7f, 28.14f, 11.1f, 27.76f, 11.2f, 27.45f,
            12.1f, 27.17f, 12.72f, 27.28f, 12.84f, 27.22f, 12.53f, 26.15f, 12.19f, 25.27f, 12.09f, 25.2f, 10.98f, 21.38f, 10.43f, 19.87f),
        part(BodyGroup.BACK, "lower back", listOf("Erector spinae"),
            4.2f, 38.5f, 2.97f, 33f, 2.87f, 27.5f, 0f, 31.5f, 0f, 50f, 11.27f, 47.97f, 10.75f, 47.08f, 10.4f, 46.89f,
            10.44f, 46.76f, 10.32f, 46.44f, 9.53f, 45.42f, 8.64f, 43.97f, 7.96f, 41.79f, 7.96f, 41.63f, 7.08f, 41f),
        part(BodyGroup.LEGS, "glutes", listOf("Glutes", "Abductors"),
            0f, 50f, 0f, 53.52f, 0.13f, 53.59f, 0.52f, 54.22f, 1.18f, 55.56f, 1.7f, 57.88f, 8.85f, 59.5f, 13.4f, 58.99f,
            13.68f, 57.22f, 13.7f, 56.66f, 13.7f, 53.84f, 13.59f, 52.77f, 13.45f, 52.04f, 13.14f, 51.32f, 11.27f, 47.97f),
        part(BodyGroup.LEGS, "hamstring inner", listOf("Hamstrings", "Adductors"),
            8.3f, 59.4f, 1.7f, 57.89f, 1.87f, 62.53f, 1.7f, 66.29f, 2f, 68.59f, 2.44f, 70.86f, 2.57f, 72.89f, 2.77f, 73.41f,
            4.1f, 73.1f, 5.46f, 72.05f, 6.48f, 72.06f, 6.74f, 72.31f, 7.8f, 64.05f),
        part(BodyGroup.LEGS, "hamstring outer", listOf("Hamstrings"),
            8.85f, 59.5f, 8.3f, 59.4f, 7.8f, 64.05f, 6.74f, 72.31f, 7.57f, 73.03f, 8.04f, 73.2f, 8.14f, 73.14f, 8.73f, 71.55f,
            10.46f, 68.76f, 11.36f, 66.93f, 12.07f, 64.89f, 12.34f, 63.88f, 13.27f, 59.85f, 13.4f, 58.99f),
    )

    /** Leader-line anchors. */
    val anchors: Map<BodyGroup, Offset> = mapOf(
        BodyGroup.BACK to Offset(6.96f, 16.33f),
        BodyGroup.SHOULDERS to Offset(15.55f, 22.53f),
        BodyGroup.CHEST to Offset(6.2f, 25f),
        BodyGroup.ARMS to Offset(15.25f, 33.05f),
        BodyGroup.ABS to Offset(3.27f, 35.94f),
        BodyGroup.LEGS to Offset(7.62f, 59.06f),
    )

    val male = Figure(contour, parts, anchors)
    val femaleFrontFigure = Figure(
        femaleContour, femaleFront,
        mapOf(
            BodyGroup.BACK to Offset(5.69f, 16.33f), BodyGroup.SHOULDERS to Offset(12.73f, 22.51f), BodyGroup.CHEST to Offset(5.07f, 24.96f),
            BodyGroup.ARMS to Offset(12.33f, 33.02f), BodyGroup.ABS to Offset(2.71f, 35.95f), BodyGroup.LEGS to Offset(8.31f, 58.96f),
        ),
    )
    val femaleBackFigure = Figure(
        femaleContour, femaleBack,
        mapOf(
            BodyGroup.BACK to Offset(4.04f, 21.26f), BodyGroup.SHOULDERS to Offset(13.36f, 22.52f),
            BodyGroup.ARMS to Offset(13.02f, 33.03f), BodyGroup.LEGS to Offset(6.86f, 53.86f),
        ),
    )

    /** Slot order top to bottom; follows the anchor heights so leader lines never cross. */
    val slotOrder = listOf(BodyGroup.BACK, BodyGroup.SHOULDERS, BodyGroup.CHEST, BodyGroup.ARMS, BodyGroup.ABS, BodyGroup.LEGS)
}

/** The figure for the Male/Female setting; [back] = rear view (female only; the male trace is front only). */
fun figureFor(body: BodyType, back: Boolean = false): Figure = when {
    body == BodyType.FEMALE && back -> Silhouette.femaleBackFigure
    body == BodyType.FEMALE -> Silhouette.femaleFrontFigure
    else -> Silhouette.male
}
