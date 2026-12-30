package io.github.monstorix.geolace.geometry

import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.generatorSpec
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** A path command in world space (X right, Y up). */
sealed interface StrokeCommand {
    data class MoveTo(val x: Float, val y: Float) : StrokeCommand
    data class LineTo(val x: Float, val y: Float) : StrokeCommand
    data class QuadTo(val cx: Float, val cy: Float, val x: Float, val y: Float) : StrokeCommand
    data class ArcTo(
        val x: Float,
        val y: Float,
        val rx: Float,
        val ry: Float,
        val largeArc: Boolean,
        val sweep: Boolean
    ) : StrokeCommand

    data object Close : StrokeCommand
}

/** One flattened contour (already including mirror variants). */
data class FlatStroke(val points: List<InkPoint>, val closed: Boolean)

/**
 * Pure geometry for point-defined strokes. It is shared by the Compose canvas,
 * Android bitmap rendering, SVG export, hit testing and bounds/fitting, so the
 * same path rules are used everywhere.
 */
object StrokeMath {
    private const val ARC_STEPS = 32
    private const val QUAD_STEPS = 16
    private const val EPS = 0.001f

    /** True SVG path commands for one stroke, including mirror variants. */
    fun commands(path: InkPath): List<StrokeCommand> {
        val out = ArrayList<StrokeCommand>()
        val spec = path.style.generatorSpec()
        appendVariant(path, 0, out)
        if (!spec.isActive) return out
        val mirrorOnly = spec.rotation == 0f && spec.scale == 1f &&
            spec.offsetX == 0f && spec.offsetY == 0f
        if (mirrorOnly) {
            appendVariant(path, spec.mirrorStyle, out)
        } else {
            appendGeneratedVariant(path, spec, out)
        }
        return out
    }

    private fun appendGeneratedVariant(
        path: InkPath,
        spec: GeneratorSpec,
        out: MutableList<StrokeCommand>
    ) {
        val base = ArrayList<StrokeCommand>()
        appendVariant(path, 0, base)
        if (GeneratorMath.isOrthogonalRotation(spec.rotation)) {
            appendTransformedCommands(base, spec, out)
            return
        }
        for (contour in flattenCommands(base)) {
            if (contour.points.isEmpty()) continue
            val first = GeneratorMath.transformPoint(contour.points[0], spec)
            out += StrokeCommand.MoveTo(first.x, first.y)
            for (i in 1 until contour.points.size) {
                val point = GeneratorMath.transformPoint(contour.points[i], spec)
                out += StrokeCommand.LineTo(point.x, point.y)
            }
            if (contour.closed) out += StrokeCommand.Close
        }
    }

    private fun appendTransformedCommands(
        base: List<StrokeCommand>,
        spec: GeneratorSpec,
        out: MutableList<StrokeCommand>
    ) {
        val swapAxes = GeneratorMath.swapsAxes(spec.rotation)
        val flipSweep = GeneratorMath.flipsOrientation(spec.mirrorStyle)
        for (command in base) {
            when (command) {
                is StrokeCommand.MoveTo -> {
                    val (x, y) = GeneratorMath.transformPoint(command.x, command.y, spec)
                    out += StrokeCommand.MoveTo(x, y)
                }
                is StrokeCommand.LineTo -> {
                    val (x, y) = GeneratorMath.transformPoint(command.x, command.y, spec)
                    out += StrokeCommand.LineTo(x, y)
                }
                is StrokeCommand.QuadTo -> {
                    val (cx, cy) = GeneratorMath.transformPoint(command.cx, command.cy, spec)
                    val (x, y) = GeneratorMath.transformPoint(command.x, command.y, spec)
                    out += StrokeCommand.QuadTo(cx, cy, x, y)
                }
                is StrokeCommand.ArcTo -> {
                    val (x, y) = GeneratorMath.transformPoint(command.x, command.y, spec)
                    val rx = (if (swapAxes) command.ry else command.rx) * spec.scale
                    val ry = (if (swapAxes) command.rx else command.ry) * spec.scale
                    out += StrokeCommand.ArcTo(
                        x = x,
                        y = y,
                        rx = rx,
                        ry = ry,
                        largeArc = command.largeArc,
                        sweep = command.sweep xor flipSweep
                    )
                }
                StrokeCommand.Close -> out += StrokeCommand.Close
            }
        }
    }

    private fun appendVariant(path: InkPath, variant: Int, out: MutableList<StrokeCommand>) {
        var prev: InkPoint? = null
        for (segment in path.segments) {
            val vertices = segment.vertices.map { InkRules.mirrorPoint(it, variant) }
            var skip = 0
            var i = 0
            while (i < vertices.size) {
                val vertex = vertices[i]
                if (i == 0 && (prev == null || !InkRules.samePoint(prev, vertex))) {
                    out += StrokeCommand.MoveTo(vertex.x, vertex.y)
                }
                when (segment.type) {
                    InkSegmentType.LINE -> out += StrokeCommand.LineTo(vertex.x, vertex.y)
                    InkSegmentType.ARC_C,
                    InkSegmentType.ARC_R,
                    InkSegmentType.ARC_C_FULL,
                    InkSegmentType.ARC_R_FULL -> {
                        val next = vertices.getOrNull(i + 1)
                        if (next != null) {
                            val dx = next.x - vertex.x
                            val dy = next.y - vertex.y
                            if (abs(dx) < EPS || abs(dy) < EPS) {
                                out += StrokeCommand.LineTo(next.x, next.y)
                            } else {
                                val (large, sweep) = arcFlags(segment.type, variant)
                                out += StrokeCommand.ArcTo(next.x, next.y, abs(dx), abs(dy), large, sweep)
                            }
                        }
                    }
                    InkSegmentType.BEZIER -> {
                        val control = vertices.getOrNull(i + 1)
                        val end = vertices.getOrNull(i + 2)
                        if (control != null && end != null) {
                            out += StrokeCommand.QuadTo(control.x, control.y, end.x, end.y)
                            skip = 1
                        }
                    }
                    InkSegmentType.CLOSE -> Unit
                }
                i += 1 + skip
            }
            if (segment.type == InkSegmentType.CLOSE) out += StrokeCommand.Close
            prev = vertices.lastOrNull()
        }
    }

    /**
     * Dotgrid's arc sweep rules are defined in a Y-down board. World space is Y-up,
     * so the sweep flag is flipped when converting. Mirror variants keep Dotgrid's
     * per-variant orientation behaviour.
     */
    private fun arcFlags(type: InkSegmentType, variant: Int): Pair<Boolean, Boolean> {
        val boardSweep = when (type) {
            InkSegmentType.ARC_C -> variant != 1 && variant != 2
            InkSegmentType.ARC_R -> variant == 1 || variant == 2
            InkSegmentType.ARC_C_FULL -> variant == 0
            InkSegmentType.ARC_R_FULL -> variant != 0
            else -> true
        }
        val large = type == InkSegmentType.ARC_C_FULL || type == InkSegmentType.ARC_R_FULL
        return large to !boardSweep
    }

    fun flat(path: InkPath): List<FlatStroke> {
        return flattenCommands(commands(path))
    }

    private fun flattenCommands(commands: List<StrokeCommand>): List<FlatStroke> {
        val contours = ArrayList<FlatStroke>()
        var current = ArrayList<InkPoint>()
        var closed = false
        fun flush() {
            if (current.isNotEmpty()) contours += FlatStroke(current.toList(), closed)
            current = ArrayList()
            closed = false
        }
        for (command in commands) {
            when (command) {
                is StrokeCommand.MoveTo -> {
                    flush()
                    current += InkPoint(command.x, command.y)
                }
                is StrokeCommand.LineTo -> {
                    if (current.isEmpty()) current += InkPoint(command.x, command.y)
                    else current += InkPoint(command.x, command.y)
                }
                is StrokeCommand.QuadTo -> {
                    val start = current.lastOrNull() ?: InkPoint(0f, 0f)
                    val end = InkPoint(command.x, command.y)
                    val control = InkPoint(command.cx, command.cy)
                    for (step in 1..QUAD_STEPS) {
                        val t = step / QUAD_STEPS.toFloat()
                        val u = 1f - t
                        current += InkPoint(
                            x = u * u * start.x + 2f * u * t * control.x + t * t * end.x,
                            y = u * u * start.y + 2f * u * t * control.y + t * t * end.y
                        )
                    }
                }
                is StrokeCommand.ArcTo -> {
                    val start = current.lastOrNull() ?: InkPoint(0f, 0f)
                    val end = InkPoint(command.x, command.y)
                    current.addAll(
                        arcSamples(start, end, command.rx, command.ry, command.largeArc, command.sweep)
                    )
                }
                StrokeCommand.Close -> closed = true
            }
        }
        flush()
        return contours
    }

    private fun arcSamples(
        start: InkPoint,
        end: InkPoint,
        rxIn: Float,
        ryIn: Float,
        largeArc: Boolean,
        sweep: Boolean
    ): List<InkPoint> {
        if (abs(start.x - end.x) < EPS && abs(start.y - end.y) < EPS) return emptyList()
        var rx = abs(rxIn.toDouble())
        var ry = abs(ryIn.toDouble())
        if (rx < 1e-6 || ry < 1e-6) return listOf(end)
        val dx = (start.x - end.x) / 2.0
        val dy = (start.y - end.y) / 2.0
        val lambda = dx * dx / (rx * rx) + dy * dy / (ry * ry)
        if (lambda > 1.0) {
            val scale = sqrt(lambda)
            rx *= scale
            ry *= scale
        }
        val sign = if (largeArc != sweep) 1.0 else -1.0
        val num = rx * rx * ry * ry - rx * rx * dy * dy - ry * ry * dx * dx
        val den = rx * rx * dy * dy + ry * ry * dx * dx
        val coefficient = if (den < 1e-12) 0.0 else sign * sqrt(max(0.0, num / den))
        val cxp = coefficient * rx * dy / ry
        val cyp = -coefficient * ry * dx / rx
        val cx = cxp + (start.x + end.x) / 2.0
        val cy = cyp + (start.y + end.y) / 2.0
        val theta1 = atan2((dy - cyp) / ry, (dx - cxp) / rx)
        val theta2 = atan2((-dy - cyp) / ry, (-dx - cxp) / rx)
        var delta = theta2 - theta1
        if (!sweep && delta > 0.0) delta -= 2.0 * Math.PI
        if (sweep && delta < 0.0) delta += 2.0 * Math.PI
        return (1..ARC_STEPS).map { step ->
            val theta = theta1 + delta * step / ARC_STEPS
            if (step == ARC_STEPS) end
            else InkPoint((cx + rx * cos(theta)).toFloat(), (cy + ry * sin(theta)).toFloat())
        }
    }

    /** Bounds including half of the stroke width. */
    fun bounds(path: InkPath): Bounds? {
        val contours = flat(path)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var any = false
        for (contour in contours) {
            for (point in contour.points) {
                any = true
                minX = minOf(minX, point.x)
                minY = minOf(minY, point.y)
                maxX = maxOf(maxX, point.x)
                maxY = maxOf(maxY, point.y)
            }
        }
        if (!any) return null
        val pad = InkRules.clampThickness(path.style.thickness) / 2f
        return Bounds(minX - pad, minY - pad, maxX + pad, maxY + pad)
    }

    /** Hit test against the visible stroke (optionally fill) of one stroke object. */
    fun hitTest(path: InkPath, x: Float, y: Float, tolerance: Float = 0f): Boolean {
        val contours = flat(path)
        if (contours.isEmpty()) return false
        val halfWidth = InkRules.clampThickness(path.style.thickness) / 2f + tolerance
        for (contour in contours) {
            val points = contour.points
            if (points.isEmpty()) continue
            if (InkRules.isFilled(path) && contour.closed && points.size >= 3 &&
                pointInPolygon(points, x, y)
            ) {
                return true
            }
            for (i in 0 until points.size - 1) {
                if (distanceToSegment(x, y, points[i], points[i + 1]) <= halfWidth) return true
            }
            if (contour.closed && points.size >= 2 &&
                distanceToSegment(x, y, points.last(), points.first()) <= halfWidth
            ) {
                return true
            }
            if (points.size == 1) {
                val point = points[0]
                if (kotlin.math.hypot((x - point.x).toDouble(), (y - point.y).toDouble()) <= halfWidth) return true
            }
        }
        return false
    }

    private fun pointInPolygon(points: List<InkPoint>, x: Float, y: Float): Boolean {
        var inside = false
        var j = points.lastIndex
        for (i in points.indices) {
            val xi = points[i].x
            val yi = points[i].y
            val xj = points[j].x
            val yj = points[j].y
            val crosses = (yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi
            if (crosses) inside = !inside
            j = i
        }
        return inside
    }

    private fun distanceToSegment(x: Float, y: Float, a: InkPoint, b: InkPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lengthSq = dx * dx + dy * dy
        if (lengthSq < 1e-9f) {
            return kotlin.math.hypot((x - a.x).toDouble(), (y - a.y).toDouble()).toFloat()
        }
        val t = (((x - a.x) * dx + (y - a.y) * dy) / lengthSq).coerceIn(0f, 1f)
        val px = a.x + t * dx
        val py = a.y + t * dy
        return kotlin.math.hypot((x - px).toDouble(), (y - py).toDouble()).toFloat()
    }

    fun svgPathData(path: InkPath): String {
        val sb = StringBuilder()
        fun num(value: Float): String {
            val v = if (abs(value) < 1e-4f) 0f else value
            return if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()
        }
        for (command in commands(path)) {
            when (command) {
                is StrokeCommand.MoveTo -> sb.append("M ").append(num(command.x)).append(" ").append(num(command.y)).append(" ")
                is StrokeCommand.LineTo -> sb.append("L ").append(num(command.x)).append(" ").append(num(command.y)).append(" ")
                is StrokeCommand.QuadTo -> sb.append("Q ").append(num(command.cx)).append(" ").append(num(command.cy))
                    .append(" ").append(num(command.x)).append(" ").append(num(command.y)).append(" ")
                is StrokeCommand.ArcTo -> sb.append("A ").append(num(command.rx)).append(" ").append(num(command.ry))
                    .append(" 0 ").append(if (command.largeArc) 1 else 0).append(" ")
                    .append(if (command.sweep) 1 else 0).append(" ")
                    .append(num(command.x)).append(" ").append(num(command.y)).append(" ")
                StrokeCommand.Close -> sb.append("Z ")
            }
        }
        return sb.toString().trim()
    }

    fun previewPath(type: InkSegmentType, pending: List<InkPoint>, style: InkStyle): InkPath? =
        InkRules.makePath(type, pending, style)
}
