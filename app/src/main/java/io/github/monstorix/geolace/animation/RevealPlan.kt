package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.geometry.Bounds
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.StrokeMath
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.model.generatorSpec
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

/** Generated companion transform that can be animated from identity to its final spec. */
data class RevealCompanion(val spec: GeneratorSpec)

/**
 * Transforms a point by the generator spec interpolated from identity at [progress]=0
 * to the full final transform at [progress]=1. Mirrors interpolate through zero scale
 * so flips animate smoothly instead of popping.
 */
internal fun transformCompanionPoint(
    point: RevealPoint,
    spec: GeneratorSpec,
    progress: Float
): RevealPoint {
    val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val mx = if (spec.mirrorStyle and 1 != 0) 1f - 2f * t else 1f
    val my = if (spec.mirrorStyle and 2 != 0) 1f - 2f * t else 1f
    val mirroredX = point.x * mx
    val mirroredY = point.y * my
    val radians = Math.toRadians(spec.rotation.toDouble() * t)
    val cos = kotlin.math.cos(radians).toFloat()
    val sin = kotlin.math.sin(radians).toFloat()
    val rotatedX = mirroredX * cos - mirroredY * sin
    val rotatedY = mirroredX * sin + mirroredY * cos
    val scale = 1f + (spec.scale - 1f) * t
    return RevealPoint(
        x = rotatedX * scale + spec.offsetX * t,
        y = rotatedY * scale + spec.offsetY * t
    )
}

/** One top-level drawing object and its traced contours. */
data class RevealElement(
    val shape: GeoShape,
    val contours: List<RevealContour>,
    val totalLength: Float,
    /** Whether the object has a filled region that fades in near the end of its window. */
    val filled: Boolean,
    /** When set, the companion transform animates from identity to its final spec. */
    val companion: RevealCompanion? = null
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
    val fillAlpha: Float,
    val progress: Float = 0f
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
    val bgColor: Int,
    val tempo: AnimationTempo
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
                    fillAlpha = if (element.filled) 1f else 0f,
                    progress = 1f
                )
                p <= window.start -> RevealElementState(
                    element = element,
                    complete = false,
                    traceFraction = 0f,
                    fillAlpha = 0f,
                    progress = 0f
                )
                else -> {
                    val raw = ((p - window.start) / (window.end - window.start))
                        .coerceIn(0f, 1f)
                    val eased = easeFor(raw)
                    revealState(element, eased)
                }
            }
        }
    }

    /** Samples the timeline for one phase ([RevealPhase.DRAW/REVERSE/ERASE]). */
    fun statesAt(phase: RevealPhase, phaseProgress: Float): List<RevealElementState> = when (phase) {
        RevealPhase.DRAW -> frameAt(phaseProgress)
        RevealPhase.REVERSE -> frameAt(1f - phaseProgress.coerceIn(0f, 1f))
        RevealPhase.ERASE -> eraseFrameAt(phaseProgress)
    }

    /**
     * Forward-order erase: earlier elements disappear first while later elements
     * stay complete. Starts identical to the final draw frame and ends as background.
     */
    fun eraseFrameAt(progress: Float): List<RevealElementState> {
        val q = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return elements.mapIndexed { index, element ->
            val window = windows[index]
            when {
                q <= window.start -> RevealElementState(
                    element = element,
                    complete = true,
                    traceFraction = 1f,
                    fillAlpha = if (element.filled) 1f else 0f,
                    progress = 1f
                )
                q >= window.end -> RevealElementState(
                    element = element,
                    complete = false,
                    traceFraction = 0f,
                    fillAlpha = 0f,
                    progress = 0f
                )
                else -> {
                    val raw = ((q - window.start) / (window.end - window.start))
                        .coerceIn(0f, 1f)
                    val remaining = 1f - easeFor(raw)
                    revealState(element, remaining)
                }
            }
        }
    }

    private fun revealState(element: RevealElement, eased: Float): RevealElementState {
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
        return RevealElementState(
            element = element,
            complete = false,
            traceFraction = trace,
            fillAlpha = fill,
            progress = eased
        )
    }

    private fun easeFor(raw: Float): Float = when (tempo) {
        AnimationTempo.GENTLE -> easeInOutCubic(raw)
        AnimationTempo.STANDARD -> easeOutCubic(raw)
        AnimationTempo.CRISP -> easeOutQuart(raw)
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
            order: AnimationOrder = AnimationOrder.SEQUENTIAL,
            tempo: AnimationTempo = AnimationTempo.STANDARD,
            generatorTransition: Boolean = false
        ): RevealPlan? {
            val visible = shapes.filter { !it.deleted }
            if (visible.isEmpty()) return null
            val bounds = GeoMath.bounds(visible) ?: return null
            val elements = visible.mapNotNull { shape ->
                buildElement(shape, generatorTransition)
            }
            if (elements.isEmpty()) return null
            val n = elements.size
            val activeEnd = activeEndFor(tempo)
            val overlap = overlapFor(tempo)
            val windows = when (order) {
                AnimationOrder.SIMULTANEOUS -> List(n) { RevealWindow(0f, activeEnd) }
                AnimationOrder.SEQUENTIAL -> {
                    val span = if (n == 1) {
                        activeEnd
                    } else {
                        (activeEnd / n * (1f + overlap)).coerceAtMost(activeEnd)
                    }
                    val step = if (n == 1) 0f else (activeEnd - span) / (n - 1)
                    List(n) { index ->
                        val start = if (n == 1) 0f else index * step
                        RevealWindow(start, (start + span).coerceAtMost(activeEnd))
                    }
                }
            }
            return RevealPlan(elements, windows, bounds, bgColor, tempo)
        }

        private fun activeEndFor(tempo: AnimationTempo): Float = when (tempo) {
            AnimationTempo.GENTLE -> 0.93f
            AnimationTempo.STANDARD -> ACTIVE_END
            AnimationTempo.CRISP -> 0.88f
        }

        private fun overlapFor(tempo: AnimationTempo): Float = when (tempo) {
            AnimationTempo.GENTLE -> 0.10f
            AnimationTempo.STANDARD -> WINDOW_OVERLAP
            AnimationTempo.CRISP -> 0.42f
        }

        private fun buildElement(shape: GeoShape, generatorTransition: Boolean): RevealElement? {
            var workingShape = shape
            var companion: RevealCompanion? = null
            if (generatorTransition) {
                val spec = if (shape.shapeType == ShapeType.STROKE) {
                    shape.stroke?.style?.generatorSpec()
                } else {
                    shape.generatorSpec()
                }
                if (spec != null && spec.isActive) {
                    workingShape = if (shape.shapeType == ShapeType.STROKE) {
                        val stroke = shape.stroke
                        if (stroke != null) {
                            shape.copy(
                                stroke = stroke.copy(
                                    style = stroke.style.copy(
                                        mirrorStyle = 0,
                                        generatorRotation = 0f,
                                        generatorScale = 1f,
                                        generatorOffsetX = 0f,
                                        generatorOffsetY = 0f
                                    )
                                )
                            )
                        } else {
                            shape
                        }
                    } else {
                        shape.copy(
                            mirrorStyle = 0,
                            generatorRotation = 0f,
                            generatorScale = 1f,
                            generatorOffsetX = 0f,
                            generatorOffsetY = 0f
                        )
                    }
                    companion = RevealCompanion(spec)
                }
            }
            val contours = if (workingShape.shapeType == ShapeType.STROKE) {
                strokeContours(workingShape)
            } else {
                geometryContours(workingShape)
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
                filled = filled,
                companion = companion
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

        private fun easeInOutCubic(t: Float): Float =
            if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f

        private fun easeOutQuart(t: Float): Float {
            val u = 1f - t
            return 1f - u * u * u * u
        }
    }
}
