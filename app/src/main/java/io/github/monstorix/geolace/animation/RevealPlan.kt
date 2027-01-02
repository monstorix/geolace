package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.geometry.Bounds
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.StrokeMath
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import kotlin.math.hypot

/** A point in world space used by the reveal timeline. */
data class RevealPoint(val x: Float, val y: Float)

/**
 * One polyline traced by the animation. Closed shapes repeat their first point at
 * the end so the closing segment participates in the length budget.
 */
data class RevealContour(
    val points: List<RevealPoint>,
    private val cumulative: FloatArray
) {
    val length: Float get() = cumulative.lastOrNull() ?: 0f

    /** Returns the polyline from its start up to [fraction] (0..1) of its length. */
    fun slice(fraction: Float): List<RevealPoint> {
        val f = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        if (f <= 0f || points.isEmpty()) return emptyList()
        if (f >= 1f || length <= EPSILON) return points
        val target = length * f
        var lo = 0
        var hi = cumulative.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (cumulative[mid] <= target) lo = mid else hi = mid - 1
        }
        val result = ArrayList<RevealPoint>(lo + 2)
        for (i in 0..lo) result.add(points[i])
        val next = lo + 1
        if (next < points.size) {
            val segStart = cumulative[lo]
            val segLength = cumulative[next] - segStart
            if (segLength > EPSILON) {
                val t = ((target - segStart) / segLength).coerceIn(0f, 1f)
                val a = points[lo]
                val b = points[next]
                val end = RevealPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
                if (hypot(end.x - a.x, end.y - a.y) > EPSILON) result.add(end)
            }
        }
        return result
    }

    companion object {
        private const val EPSILON = 0.0001f

        fun of(points: List<RevealPoint>): RevealContour {
            val cumulative = FloatArray(points.size)
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                cumulative[i] = cumulative[i - 1] + hypot(b.x - a.x, b.y - a.y)
            }
            return RevealContour(points, cumulative)
        }
    }
}

/** One top-level drawing object and its traced contours. */
data class RevealElement(
    val shape: GeoShape,
    val contours: List<RevealContour>,
    val totalLength: Float,
    /** Whether the object has a filled region that fades in near the end of its window. */
    val filled: Boolean
)

/** Width of the temporary growth pen for filled geometry, in screen pixels. */
internal const val REVEAL_TRACE_PEN_PX = 2.5f

/**
 * Splits [fraction] of the element total trace length across its contours in order.
 * Shared by Compose preview and Android video frame rendering.
 */
fun RevealElement.traceSlices(fraction: Float): List<List<RevealPoint>> {
    val f = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    if (f <= 0f || totalLength <= 0.0001f || contours.isEmpty()) return emptyList()
    var remaining = totalLength * f
    val result = ArrayList<List<RevealPoint>>(contours.size)
    for (contour in contours) {
        if (remaining <= 0f) break
        if (contour.length <= 0.0001f) continue
        val take = if (remaining >= contour.length) 1f else remaining / contour.length
        val sliced = contour.slice(take)
        if (sliced.isNotEmpty()) result.add(sliced)
        remaining -= contour.length
    }
    return result
}

data class RevealWindow(val start: Float, val end: Float)

data class RevealElementState(
    val element: RevealElement,
    val complete: Boolean,
    val traceFraction: Float,
    val fillAlpha: Float
)

/**
 * Deterministic, platform-independent description of the reveal animation for one
 * drawing. The editor preview and any future video exporter call [frameAt] with the
 * same plan, so the preview and final render share one source of truth.
 */
class RevealPlan private constructor(
    val elements: List<RevealElement>,
    val windows: List<RevealWindow>,
    val bounds: Bounds?,
    val bgColor: Int
) {
    /**
     * [progress] is 0..1 over the whole timeline. The last 10% holds the finished
     * drawing; multiple objects overlap their windows slightly for a continuous flow.
     */
    fun frameAt(progress: Float): List<RevealElementState> {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return elements.mapIndexed { index, element ->
            val window = windows[index]
            when {
                p >= window.end -> RevealElementState(
                    element = element,
                    complete = true,
                    traceFraction = 1f,
                    fillAlpha = if (element.filled) 1f else 0f
                )
                p <= window.start -> RevealElementState(
                    element = element,
                    complete = false,
                    traceFraction = 0f,
                    fillAlpha = 0f
                )
                else -> {
                    val raw = ((p - window.start) / (window.end - window.start))
                        .coerceIn(0f, 1f)
                    val eased = easeOutCubic(raw)
                    val trace = if (element.totalLength <= MIN_LENGTH) {
                        if (eased > 0f) 1f else 0f
                    } else {
                        (eased / TRACE_END).coerceIn(0f, 1f)
                    }
                    val fill = if (element.filled) {
                        ((eased - FILL_START) / (1f - FILL_START)).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    RevealElementState(
                        element = element,
                        complete = false,
                        traceFraction = trace,
                        fillAlpha = fill
                    )
                }
            }
        }
    }

    companion object {
        const val ACTIVE_END = 0.90f
        const val WINDOW_OVERLAP = 0.25f
        const val TRACE_END = 0.78f
        const val FILL_START = 0.60f
        private const val MIN_LENGTH = 0.0001f
        private const val CIRCLE_SEGMENTS = 64
        private const val ARC_SEGMENTS = 48

        fun build(
            shapes: List<GeoShape>,
            bgColor: Int,
            order: AnimationOrder = AnimationOrder.SEQUENTIAL
        ): RevealPlan? {
            val visible = shapes.filter { !it.deleted }
            if (visible.isEmpty()) return null
            val bounds = GeoMath.bounds(visible) ?: return null
            val elements = visible.mapNotNull { shape ->
                buildElement(shape)
            }
            if (elements.isEmpty()) return null
            val n = elements.size
            val windows = when (order) {
                AnimationOrder.SIMULTANEOUS -> List(n) { RevealWindow(0f, ACTIVE_END) }
                AnimationOrder.SEQUENTIAL -> {
                    val span = if (n == 1) {
                        ACTIVE_END
                    } else {
                        (ACTIVE_END / n * (1f + WINDOW_OVERLAP)).coerceAtMost(ACTIVE_END)
                    }
                    val step = if (n == 1) 0f else (ACTIVE_END - span) / (n - 1)
                    List(n) { index ->
                        val start = if (n == 1) 0f else index * step
                        RevealWindow(start, (start + span).coerceAtMost(ACTIVE_END))
                    }
                }
            }
            return RevealPlan(elements, windows, bounds, bgColor)
        }

        private fun buildElement(shape: GeoShape): RevealElement? {
            val contours = if (shape.shapeType == ShapeType.STROKE) {
                strokeContours(shape)
            } else {
                geometryContours(shape)
            }
            val totalLength = contours.sumOf { it.length.toDouble() }.toFloat()
            val filled = if (shape.shapeType == ShapeType.STROKE) {
                shape.stroke?.let { InkRules.isFilled(it) } ?: false
            } else {
                shape.fill
            }
            if (contours.isEmpty() && !hasStaticContent(shape)) return null
            return RevealElement(
                shape = shape,
                contours = contours,
                totalLength = totalLength,
                filled = filled
            )
        }

        private fun hasStaticContent(shape: GeoShape): Boolean =
            shape.shapeType != ShapeType.STROKE && shape.points.isNotEmpty()

        private fun geometryContours(shape: GeoShape): List<RevealContour> {
            val result = ArrayList<RevealContour>()
            for (variant in GeoMath.variants(shape)) {
                val points: List<RevealPoint> = when (variant.shapeType) {
                    ShapeType.CIRCLE -> {
                        val c = GeoMath.circle(variant) ?: continue
                        val cx = c.first
                        val cy = c.second
                        val r = c.third
                        List(CIRCLE_SEGMENTS + 1) { index ->
                            val angle = Math.PI * 2.0 * index / CIRCLE_SEGMENTS
                            RevealPoint(
                                (cx + r * kotlin.math.cos(angle)).toFloat(),
                                (cy + r * kotlin.math.sin(angle)).toFloat()
                            )
                        }
                    }
                    ShapeType.ARC -> {
                        val spec = GeoMath.arcSpec(variant) ?: continue
                        val sampled = GeoMath.arcPoints(spec, ARC_SEGMENTS)
                            .map { RevealPoint(it.first, it.second) }
                        if (sampled.size < 2) continue
                        closePolyline(sampled)
                    }
                    else -> {
                        val raw = GeoMath.points(variant).map { RevealPoint(it.first, it.second) }
                        if (raw.size < 3) continue
                        closePolyline(raw)
                    }
                }
                if (points.size >= 2) result.add(RevealContour.of(points))
            }
            return result
        }

        private fun strokeContours(shape: GeoShape): List<RevealContour> {
            val path = shape.stroke ?: return emptyList()
            val result = ArrayList<RevealContour>()
            for (flat in StrokeMath.flat(path)) {
                val points = flat.points.map { RevealPoint(it.x, it.y) }
                if (points.isEmpty()) continue
                val contourPoints = if (flat.closed && points.size >= 2) {
                    closePolyline(points)
                } else {
                    points
                }
                if (contourPoints.size >= 2) result.add(RevealContour.of(contourPoints))
            }
            return result
        }

        private fun closePolyline(points: List<RevealPoint>): List<RevealPoint> {
            if (points.size < 2) return points
            val first = points.first()
            val last = points.last()
            if (hypot(first.x - last.x, first.y - last.y) <= MIN_LENGTH) return points
            return points + first
        }

        private fun easeOutCubic(t: Float): Float {
            val u = 1f - t
            return 1f - u * u * u
        }
    }
}
