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

    /**
     * Returns the polyline between [startFraction] and [endFraction] of this contour's
     * length. Used by forward erase, which removes the leading part of a path first.
     */
    fun sliceRange(startFraction: Float, endFraction: Float): List<RevealPoint> {
        val f0 = if (startFraction.isFinite()) startFraction.coerceIn(0f, 1f) else 0f
        val f1 = if (endFraction.isFinite()) endFraction.coerceIn(0f, 1f) else 0f
        if (f0 >= f1 || points.isEmpty()) return emptyList()
        if (length <= EPSILON) return if (f0 <= 0f) points else emptyList()
        if (f0 <= 0f && f1 >= 1f) return points
        val startDistance = length * f0
        val endDistance = length * f1
        val result = ArrayList<RevealPoint>()
        fun append(point: RevealPoint) {
            if (result.isEmpty()) {
                result.add(point)
            } else {
                val last = result.last()
                if (hypot(point.x - last.x, point.y - last.y) > EPSILON) result.add(point)
            }
        }
        append(pointAtDistance(startDistance))
        for (i in points.indices) {
            val d = cumulative[i]
            if (d > startDistance + EPSILON && d < endDistance - EPSILON) append(points[i])
        }
        append(pointAtDistance(endDistance))
        return result
    }

    private fun pointAtDistance(distance: Float): RevealPoint {
        if (distance <= 0f) return points.first()
        if (distance >= length) return points.last()
        var lo = 0
        var hi = cumulative.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (cumulative[mid] <= distance) lo = mid else hi = mid - 1
        }
        if (cumulative[lo] >= distance || lo >= points.lastIndex) return points[lo]
        val next = lo + 1
        val segStart = cumulative[lo]
        val segLength = cumulative[next] - segStart
        if (segLength <= EPSILON) return points[lo]
        val t = ((distance - segStart) / segLength).coerceIn(0f, 1f)
        val a = points[lo]
        val b = points[next]
        return RevealPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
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

/**
 * Generated companion transform. The companion is always drawn at its final
 * transformed pose; with transition enabled it reveals after a short stagger in
 * place, so copies never fly across the canvas to a distant symmetric point.
 */
data class RevealCompanion(val spec: GeneratorSpec)

/** Delay (as a fraction of the element's eased progress) before the companion starts. */
internal const val COMPANION_REVEAL_DELAY = 0.30f

data class CompanionReveal(
    val traceFraction: Float,
    val fillAlpha: Float
)

/**
 * Companion reveal in its final position: it waits for [COMPANION_REVEAL_DELAY] of
 * the element progress, then traces/fades in over the remaining window using the
 * same trace/fill thresholds as regular elements.
 */
fun RevealElement.companionRevealAt(progress: Float): CompanionReveal? {
    if (companion == null) return null
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val delayed = ((p - COMPANION_REVEAL_DELAY) / (1f - COMPANION_REVEAL_DELAY))
        .coerceIn(0f, 1f)
    val trace = if (totalLength <= 0.0001f) {
        if (delayed > 0f) 1f else 0f
    } else {
        (delayed / RevealPlan.TRACE_END).coerceIn(0f, 1f)
    }
    val fill = if (filled) {
        ((delayed - RevealPlan.FILL_START) / (1f - RevealPlan.FILL_START)).coerceIn(0f, 1f)
    } else {
        0f
    }
    return CompanionReveal(traceFraction = trace, fillAlpha = fill)
}

/** Applies the full final generator transform to one point (mirror → rotate → scale → offset). */
internal fun transformCompanionPoint(
    point: RevealPoint,
    spec: GeneratorSpec
): RevealPoint {
    val mirroredX = if (spec.mirrorStyle and 1 != 0) -point.x else point.x
    val mirroredY = if (spec.mirrorStyle and 2 != 0) -point.y else point.y
    val radians = Math.toRadians(spec.rotation.toDouble())
    val cos = kotlin.math.cos(radians).toFloat()
    val sin = kotlin.math.sin(radians).toFloat()
    val rotatedX = mirroredX * cos - mirroredY * sin
    val rotatedY = mirroredX * sin + mirroredY * cos
    return RevealPoint(
        x = rotatedX * spec.scale + spec.offsetX,
        y = rotatedY * spec.scale + spec.offsetY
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

/**
 * Visible suffix after erasing the leading [erasedFraction] of the total trace length.
 * Forward erase uses this so the moving front travels in the same direction as draw.
 */
fun RevealElement.eraseSlices(erasedFraction: Float): List<List<RevealPoint>> {
    val f = if (erasedFraction.isFinite()) erasedFraction.coerceIn(0f, 1f) else 0f
    if (f >= 1f || contours.isEmpty()) return emptyList()
    if (f <= 0f) return contours.map { it.points }
    if (totalLength <= 0.0001f) return emptyList()
    val keepFrom = totalLength * f
    val result = ArrayList<List<RevealPoint>>(contours.size)
    var cursor = 0f
    for (contour in contours) {
        val start = cursor
        val end = cursor + contour.length
        cursor = end
        if (contour.length <= 0.0001f) continue
        val from = (keepFrom - start).coerceIn(0f, contour.length)
        if (from >= contour.length) continue
        val points = contour.sliceRange(from / contour.length, 1f)
        if (points.size >= 2) result.add(points)
    }
    return result
}

data class RevealWindow(val start: Float, val end: Float)

data class RevealElementState(
    val element: RevealElement,
    val complete: Boolean,
    val traceFraction: Float,
    val fillAlpha: Float,
    val progress: Float = 0f,
    /** True while this element is being erased from the start of its path. */
    val erasing: Boolean = false,
    /** Leading fraction removed by forward erase (0 = intact, 1 = fully erased). */
    val eraseFraction: Float = 0f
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
     * stay complete. Inside each element the leading part of its path is removed
     * first, so the erasing front moves in the same direction as the draw stroke.
     * Starts identical to the final draw frame and ends as background.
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
                    progress = 0f,
                    erasing = true,
                    eraseFraction = 1f
                )
                else -> {
                    val raw = ((q - window.start) / (window.end - window.start))
                        .coerceIn(0f, 1f)
                    val erased = easeFor(raw)
                    RevealElementState(
                        element = element,
                        complete = false,
                        traceFraction = 1f,
                        fillAlpha = if (element.filled) 1f - erased else 0f,
                        progress = 1f - erased,
                        erasing = true,
                        eraseFraction = erased
                    )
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
