package com.oni3xe.oniganic

import com.oni3xe.oniganic.ui.leaderLanes
import org.junit.Assert.assertEquals
import org.junit.Test

class LeaderLanesTest {
    /** Orthogonal leaders: level at start y to lane x, vertical to end y, level to the boxes at x = 100. */
    private fun crossings(starts: List<Float>, ends: List<Float>, lanes: IntArray): Int {
        var c = 0
        for (i in starts.indices) for (j in starts.indices) if (i != j) {
            val lo = minOf(starts[i], ends[i]); val hi = maxOf(starts[i], ends[i])
            if (lanes[i] < lanes[j] && starts[j] > lo && starts[j] < hi) c++
            if (lanes[i] > lanes[j] && ends[j] > lo && ends[j] < hi) c++
        }
        return c
    }

    @Test fun recoveryLayoutHasOwnLanesAndNoCrossings() {
        // Back, shoulders, chest, arms, abs, legs: anchors on the figure vs slot title rows.
        val starts = listOf(160f, 218f, 242f, 320f, 348f, 570f)
        val ends = listOf(72f, 236f, 400f, 564f, 728f, 892f)
        val lanes = leaderLanes(starts, ends)
        assertEquals(starts.indices.toSet(), lanes.toSet())
        assertEquals(0, crossings(starts, ends, lanes))
    }

    @Test fun statsLayoutWithBackGoingDownHasNoCrossings() {
        val starts = listOf(290f, 330f, 343f, 390f, 405f, 538f)
        val ends = listOf(242f, 338f, 435f, 531f, 627f, 724f)
        assertEquals(0, crossings(starts, ends, leaderLanes(starts, ends)))
    }
}
