package ir.farsibazi.core

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

data class Point(val x: Float, val y: Float)

/**
 * Geometry of the letter circle. All lengths share one unit (dp for capacity, px for drawing).
 * [tile] is the visible diameter; [hitRadius] never exceeds half the distance between
 * neighbours, so touch areas cannot overlap.
 */
data class CircleLayout(val centers: List<Point>, val tile: Float, val hitRadius: Float) {

    fun slotAt(x: Float, y: Float): Int? {
        var best: Int? = null
        var bestDistance = hitRadius * hitRadius
        centers.forEachIndexed { i, p ->
            val d = (p.x - x) * (p.x - x) + (p.y - y) * (p.y - y)
            if (d <= bestDistance) { best = i; bestDistance = d }
        }
        return best
    }

    companion object {
        const val MIN_TOUCH_DP = 48f
        const val MAX_TILE_DP = 68f
        /** Comfort limit: above this the circle is tiring to read even on large screens. */
        const val MAX_TILES = 14

        fun capacity(diameterDp: Float): Int {
            val radius = (diameterDp - MIN_TOUCH_DP) / 2f
            if (radius <= MIN_TOUCH_DP / 2f) return 0
            val n = floor(PI / asin((MIN_TOUCH_DP / 2f / radius).toDouble())).toInt()
            return min(n, MAX_TILES)
        }

        /** Slot 0 is at 12 o'clock, then clockwise. */
        fun of(width: Float, height: Float, count: Int, density: Float = 1f): CircleLayout {
            val side = min(width, height)
            var tile = MAX_TILE_DP * density
            var radius = (side - tile) / 2f
            fun chord() = if (count < 2) Float.MAX_VALUE else (2 * radius * sin(PI / count)).toFloat()
            while (tile > MIN_TOUCH_DP * density && chord() < tile + 4 * density) {
                tile -= density
                radius = (side - tile) / 2f
            }
            val centers = List(count) { i ->
                val a = -PI / 2 + 2 * PI * i / count
                Point((width / 2 + radius * cos(a)).toFloat(), (height / 2 + radius * sin(a)).toFloat())
            }
            return CircleLayout(centers, tile, min(tile / 2f, chord() / 2f))
        }
    }
}
