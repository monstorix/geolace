package com.geomme.geomre.render

import android.graphics.Path as AndroidPath
import androidx.compose.ui.graphics.Path as ComposePath
import com.geomme.geomre.geometry.Bounds
import com.geomme.geomre.model.InkState
import com.geomme.geomre.model.InkStroke
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Builds paths, bounds and hit-testing for freehand ink strokes and their mirror copies. */
object InkRenderer {
    /**
     * Returns the stroke's own points plus any X/Y mirror copies selected by [mirror].
     * Mirror axes pass through the world origin; both axes are negated around that point.
     */
    fun pointVariants(stroke: InkStroke, mirror: Int): List<List<Float>> {
        if (stroke.points.size < 4 || stroke.points.size % 2 != 0) return emptyList()
        val xFlags = if (mirror and InkState.MIRROR_X != 0) listOf(1f, -1f) else listOf(1f)
        val yFlags = if (mirror and InkState.MIRROR_Y != 0) listOf(1f, -1f) else listOf(1f)
        val result = ArrayList<List<Float>>(xFlags.size * yFlags.size)
        for (sy in yFlags) {
            for (sx in xFlags) {
                val pts = ArrayList<Float>(stroke.points.size)
                var i = 0
                while (i + 1 < stroke.points.size) {
                    pts.add(stroke.points[i] * sx)
                    pts.add(stroke.points[i + 1] * sy)
                    i += 2
                }
                result.add(pts)
            }
        }
        return result
    }

    fun androidPath(stroke: InkStroke, mirror: Int): AndroidPath {
        val path = AndroidPath()
        for (pts in pointVariants(stroke, mirror)) {
            path.moveTo(pts[0], pts[1])
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(pts[i], pts[i + 1])
                i += 2
            }
            if (stroke.closed) path.close()
        }
        return path
    }

    fun androidPath(ink: InkState): AndroidPath {
        val path = AndroidPath()
        ink.strokes.forEach { stroke ->
            for (pts in pointVariants(stroke, ink.mirror)) {
                path.moveTo(pts[0], pts[1])
                var i = 2
                while (i + 1 < pts.size) {
                    path.lineTo(pts[i], pts[i + 1])
                    i += 2
                }
                if (stroke.closed) path.close()
            }
        }
        return path
    }

    fun composePath(stroke: InkStroke, mirror: Int): ComposePath {
        val path = ComposePath()
        for (pts in pointVariants(stroke, mirror)) {
            path.moveTo(pts[0], pts[1])
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(pts[i], pts[i + 1])
                i += 2
            }
            if (stroke.closed) path.close()
        }
        return path
    }

    fun composePath(ink: InkState): ComposePath {
        val path = ComposePath()
        ink.strokes.forEach { stroke ->
            for (pts in pointVariants(stroke, ink.mirror)) {
                path.moveTo(pts[0], pts[1])
                var i = 2
                while (i + 1 < pts.size) {
                    path.lineTo(pts[i], pts[i + 1])
                    i += 2
                }
                if (stroke.closed) path.close()
            }
        }
        return path
    }

    fun bounds(ink: InkState): Bounds? {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var any = false
        fun include(x: Float, y: Float, pad: Float) {
            minX = min(minX, x - pad)
            minY = min(minY, y - pad)
            maxX = max(maxX, x + pad)
            maxY = max(maxY, y + pad)
            any = true
        }
        ink.strokes.forEach { stroke ->
            val pad = if (stroke.thickness.isFinite()) max(stroke.thickness / 2f, 0f) else 0f
            for (pts in pointVariants(stroke, ink.mirror)) {
                var i = 0
                while (i + 1 < pts.size) {
                    include(pts[i], pts[i + 1], pad)
                    i += 2
                }
            }
        }
        return if (any) Bounds(minX, minY, maxX, maxY) else null
    }

    /** Returns the index of the topmost stroke touched by (x, y), or null. */
    fun hitTest(ink: InkState, x: Float, y: Float, tolerance: Float): Int? {
        for (index in ink.strokes.indices.reversed()) {
            val stroke = ink.strokes[index]
            val radius = tolerance + (if (stroke.thickness.isFinite()) max(stroke.thickness / 2f, 0f) else 0f)
            for (pts in pointVariants(stroke, ink.mirror)) {
                if (polylineContains(pts, stroke.closed, x, y, radius)) return index
            }
        }
        return null
    }

    private fun polylineContains(
        points: List<Float>,
        closed: Boolean,
        x: Float,
        y: Float,
        radius: Float
    ): Boolean {
        val count = points.size / 2
        if (count == 1) return hypot(points[0] - x, points[1] - y) <= radius
        val segments = if (closed && count > 2) count else count - 1
        for (s in 0 until segments) {
            val a = s * 2
            val b = ((s + 1) % count) * 2
            if (distanceToSegment(x, y, points[a], points[a + 1], points[b], points[b + 1]) <= radius) {
                return true
            }
        }
        return false
    }

    private fun distanceToSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSq = dx * dx + dy * dy
        if (lengthSq <= 0.000001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSq).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}
