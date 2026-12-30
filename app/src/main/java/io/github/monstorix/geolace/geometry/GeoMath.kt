package io.github.monstorix.geolace.geometry

import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.model.generatorSpec
import io.github.monstorix.geolace.model.withGenerator
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class ArcSpec(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val startDeg: Double,
    val sweepDeg: Double
)

data class Bounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
    val centerX: Float get() = (minX + maxX) / 2f
    val centerY: Float get() = (minY + maxY) / 2f
}

object GeoMath {
    /**
     * Computes the circle supporting an arc. Points are the two chord endpoints and the
     * flag uses the SegmentFlag convention (quarter = +/-1, half = +/-2).
     * The returned sweep describes traversal from point 0 to point 1 in world coordinates
     * (Y up). Arcs are filled as circular segments: the region between the chord and the
     * arc, not the sector through the supporting circle's centre.
     */
    fun arcSpec(shape: GeoShape): ArcSpec? {
        val p = shape.points
        if (shape.shapeType != ShapeType.ARC || p.size < 4) return null
        val ax = p[0]; val ay = p[1]; val bx = p[2]; val by = p[3]
        val flag = shape.segmentFlag
        if (abs(flag) != 1 && abs(flag) != 2) return null
        if (abs(flag) == 1) {
            val cx: Float
            val cy: Float
            if (flag > 0) {
                cy = (-ax + ay + bx + by) / 2f
                cx = (ax + ay + bx - by) / 2f
            } else {
                cy = (ax + ay - bx + by) / 2f
                cx = (ax - ay + bx + by) / 2f
            }
            val r = hypot(ax - cx, ay - cy)
            if (r <= 0.0001f) return null
            return ArcSpec(
                cx, cy, r,
                Math.toDegrees(atan2(ay - cy, ax - cx).toDouble()),
                if (flag > 0) 90.0 else -90.0
            )
        } else {
            val cx = (ax + bx) / 2f
            val cy = (ay + by) / 2f
            val r = hypot(ax - cx, ay - cy)
            if (r <= 0.0001f) return null
            return ArcSpec(
                cx, cy, r,
                Math.toDegrees(atan2(ay - cy, ax - cx).toDouble()),
                if (flag > 0) 180.0 else -180.0
            )
        }
    }

    fun arcPoints(spec: ArcSpec, segments: Int = 48): List<Pair<Float, Float>> {
        val result = ArrayList<Pair<Float, Float>>(segments + 1)
        val start = Math.toRadians(spec.startDeg)
        val sweep = Math.toRadians(spec.sweepDeg)
        for (i in 0..segments) {
            val a = start + sweep * i / segments
            result.add(
                (spec.centerX + spec.radius * cos(a)).toFloat() to
                    (spec.centerY + spec.radius * sin(a)).toFloat()
            )
        }
        return result
    }

    fun points(shape: GeoShape): List<Pair<Float, Float>> {
        val result = ArrayList<Pair<Float, Float>>(shape.points.size / 2)
        var i = 0
        while (i + 1 < shape.points.size) {
            result.add(shape.points[i] to shape.points[i + 1])
            i += 2
        }
        return result
    }

    fun circle(shape: GeoShape): Triple<Float, Float, Float>? {
        if (shape.points.size < 4) return null
        val cx = shape.points[0]
        val cy = shape.points[1]
        val r = hypot(shape.points[2] - cx, shape.points[3] - cy)
        if (r <= 0.0001f) return null
        return Triple(cx, cy, r)
    }

    /**
     * Mirrors a filled shape across the origin axes. Stroke paths carry their own
     * mirror style in [io.github.monstorix.geolace.model.InkStyle], so this returns them unchanged.
     * A single-axis mirror reverses an arc's sweep flag.
     */
    fun mirrorShape(shape: GeoShape, mirrorStyle: Int): GeoShape {
        val style = mirrorStyle.coerceIn(0, 3)
        if (style == 0) return shape
        return transformShape(shape, GeneratorSpec(mirrorStyle = style))
    }

    /** Applies the full generated companion transform and clears the copied generator. */
    fun transformShape(shape: GeoShape, spec: GeneratorSpec): GeoShape {
        if (shape.shapeType == ShapeType.STROKE) return shape
        val normalized = spec.normalized()
        if (!normalized.isActive) return shape
        val points = ArrayList<Float>(shape.points.size)
        for (i in shape.points.indices step 2) {
            if (i + 1 >= shape.points.size) break
            val (x, y) = GeneratorMath.transformPoint(
                shape.points[i],
                shape.points[i + 1],
                normalized
            )
            points.add(x)
            points.add(y)
        }
        if (shape.shapeType == ShapeType.ARC && !GeneratorMath.isOrthogonalRotation(normalized.rotation)) {
            val arc = arcSpec(shape) ?: return shape
            val sampled = ArrayList<Float>(49 * 2)
            for ((x, y) in arcPoints(arc, 48)) {
                val (tx, ty) = GeneratorMath.transformPoint(x, y, normalized)
                sampled.add(tx)
                sampled.add(ty)
            }
            return shape.copy(
                points = sampled,
                segmentFlag = 0,
                shapeType = ShapeType.POLYGON,
                vertexFormat = 0
            ).withGenerator(GeneratorSpec())
        }
        val flag = if (shape.shapeType == ShapeType.ARC &&
            GeneratorMath.flipsOrientation(normalized.mirrorStyle)
        ) {
            -shape.segmentFlag
        } else {
            shape.segmentFlag
        }
        return shape.copy(points = points, segmentFlag = flag)
            .withGenerator(GeneratorSpec())
    }

    /**
     * All visible copies of a shape: the authored shape plus, for filled geometry,
     * its single mirrored copy when [GeoShape.mirrorStyle] is non-zero.
     */
    fun variants(shape: GeoShape): List<GeoShape> {
        if (shape.shapeType == ShapeType.STROKE) return listOf(shape)
        val spec = shape.generatorSpec()
        if (!spec.isActive) return listOf(shape)
        return listOf(shape, transformShape(shape, spec))
    }

    /**
     * Applies an object-level rigid transform around [pivotX], [pivotY] to one shape,
     * including its generated companion. Rotation is in degrees counter-clockwise in
     * world space; flips are applied before rotation.
     */
    fun transformObject(
        shape: GeoShape,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        pivotX: Float,
        pivotY: Float
    ): GeoShape {
        val radians = Math.toRadians(rotationDegrees.toDouble())
        val cos = cos(radians).toFloat()
        val sin = sin(radians).toFloat()
        val fx = if (flipHorizontal) -1f else 1f
        val fy = if (flipVertical) -1f else 1f
        val r00 = cos * fx
        val r01 = -sin * fy
        val r10 = sin * fx
        val r11 = cos * fy
        val det = r00 * r11 - r01 * r10
        val swapsAxes = abs(r01) > 0.5f || abs(r10) > 0.5f
        val dx = pivotX - (r00 * pivotX + r01 * pivotY)
        val dy = pivotY - (r10 * pivotX + r11 * pivotY)

        fun mapPoint(x: Float, y: Float): Pair<Float, Float> {
            val ox = x - pivotX
            val oy = y - pivotY
            return (r00 * ox + r01 * oy + pivotX) to (r10 * ox + r11 * oy + pivotY)
        }

        fun transformGenerator(spec: GeneratorSpec): GeneratorSpec {
            val normalized = spec.normalized()
            if (!normalized.isActive) return GeneratorSpec()
            var mirror = normalized.mirrorStyle
            if (swapsAxes) {
                val swapX = (mirror and 1) shl 1
                val swapY = (mirror and 2) shr 1
                mirror = swapX or swapY
            }
            val newRotation = if (det < 0f) {
                GeneratorSpec.normalizeRotation(-normalized.rotation)
            } else {
                normalized.rotation
            }
            val invX = r00 * dx + r10 * dy
            val invY = r01 * dx + r11 * dy
            val zeroOffset = GeneratorSpec(
                mirrorStyle = normalized.mirrorStyle,
                rotation = normalized.rotation,
                scale = normalized.scale
            )
            val mapped = GeneratorMath.transformPoint(invX, invY, zeroOffset)
            val linearDx = r00 * mapped.first + r01 * mapped.second
            val linearDy = r10 * mapped.first + r11 * mapped.second
            val rotatedOffsetX = r00 * normalized.offsetX + r01 * normalized.offsetY
            val rotatedOffsetY = r10 * normalized.offsetX + r11 * normalized.offsetY
            return GeneratorSpec(
                mirrorStyle = mirror,
                rotation = newRotation,
                scale = normalized.scale,
                offsetX = dx + rotatedOffsetX - linearDx,
                offsetY = dy + rotatedOffsetY - linearDy
            ).normalized()
        }

        if (shape.shapeType == ShapeType.STROKE) {
            val stroke = shape.stroke ?: return shape
            val flipsOrientation = det < 0f
            val segments = stroke.segments.map { segment ->
                val type = if (flipsOrientation) {
                    when (segment.type) {
                        InkSegmentType.ARC_C -> InkSegmentType.ARC_R
                        InkSegmentType.ARC_R -> InkSegmentType.ARC_C
                        InkSegmentType.ARC_C_FULL -> InkSegmentType.ARC_R_FULL
                        InkSegmentType.ARC_R_FULL -> InkSegmentType.ARC_C_FULL
                        else -> segment.type
                    }
                } else {
                    segment.type
                }
                segment.copy(
                    type = type,
                    vertices = segment.vertices.map { vertex ->
                        val (x, y) = mapPoint(vertex.x, vertex.y)
                        InkPoint(x, y)
                    }
                )
            }
            val newStyle = stroke.style.withGenerator(transformGenerator(stroke.style.generatorSpec()))
            return shape.copy(stroke = stroke.copy(segments = segments, style = newStyle))
        }

        val mappedPoints = ArrayList<Float>(shape.points.size)
        var i = 0
        while (i + 1 < shape.points.size) {
            val (x, y) = mapPoint(shape.points[i], shape.points[i + 1])
            mappedPoints.add(x)
            mappedPoints.add(y)
            i += 2
        }
        var mappedShape = shape.copy(points = mappedPoints)
        if (shape.shapeType == ShapeType.ARC) {
            if (!GeneratorMath.isOrthogonalRotation(rotationDegrees)) {
                val arc = arcSpec(shape)
                if (arc != null) {
                    val sampled = ArrayList<Float>(49 * 2)
                    for ((x, y) in arcPoints(arc, 48)) {
                        val (tx, ty) = mapPoint(x, y)
                        sampled.add(tx)
                        sampled.add(ty)
                    }
                    mappedShape = shape.copy(
                        points = sampled,
                        segmentFlag = 0,
                        shapeType = ShapeType.POLYGON,
                        vertexFormat = 0
                    )
                }
            } else if (det < 0f) {
                mappedShape = mappedShape.copy(segmentFlag = -shape.segmentFlag)
            }
        }
        mappedShape = mappedShape.withGenerator(
            transformGenerator(shape.generatorSpec())
        )
        return mappedShape
    }

    fun shapeContains(shape: GeoShape, x: Float, y: Float, tolerance: Float = 0f): Boolean {
        if (shape.deleted) return false
        if (shape.shapeType == ShapeType.STROKE) {
            return shape.stroke?.let { StrokeMath.hitTest(it, x, y, tolerance) } ?: false
        }
        return if (shape.fill) {
            variants(shape).any { containsSingle(it, x, y) }
        } else {
            variants(shape).any { containsOutline(it, x, y, tolerance) }
        }
    }

    private fun containsOutline(shape: GeoShape, x: Float, y: Float, tolerance: Float): Boolean {
        val halfWidth = InkRules.clampThickness(shape.outlineThickness) / 2f + tolerance
        return when (shape.shapeType) {
            ShapeType.CIRCLE -> {
                val c = circle(shape) ?: return false
                val distance = hypot(
                    (x - c.first).toDouble(),
                    (y - c.second).toDouble()
                ).toFloat()
                abs(distance - c.third) <= halfWidth
            }
            ShapeType.ARC -> {
                val spec = arcSpec(shape) ?: return false
                val points = arcPoints(spec, 48)
                outlineContains(points, x, y, halfWidth)
            }
            else -> outlineContains(points(shape), x, y, halfWidth)
        }
    }

    private fun outlineContains(
        points: List<Pair<Float, Float>>,
        x: Float,
        y: Float,
        halfWidth: Float
    ): Boolean {
        if (points.size < 2) return false
        var previous = points.last()
        for (point in points) {
            if (distanceToSegment(x, y, previous, point) <= halfWidth) return true
            previous = point
        }
        return false
    }

    private fun distanceToSegment(
        x: Float,
        y: Float,
        a: Pair<Float, Float>,
        b: Pair<Float, Float>
    ): Float {
        val dx = b.first - a.first
        val dy = b.second - a.second
        val lengthSq = dx * dx + dy * dy
        if (lengthSq < 1e-9f) return hypot((x - a.first).toDouble(), (y - a.second).toDouble()).toFloat()
        val t = (((x - a.first) * dx + (y - a.second) * dy) / lengthSq).coerceIn(0f, 1f)
        val px = a.first + t * dx
        val py = a.second + t * dy
        return hypot((x - px).toDouble(), (y - py).toDouble()).toFloat()
    }

    private fun containsSingle(shape: GeoShape, x: Float, y: Float): Boolean {
        return when (shape.shapeType) {
            ShapeType.CIRCLE -> {
                val c = circle(shape) ?: return false
                val dx = x - c.first
                val dy = y - c.second
                dx * dx + dy * dy <= c.third * c.third
            }
            ShapeType.ARC -> {
                val spec = arcSpec(shape) ?: return false
                // Circular segment: chord from the last arc point back to the first.
                val arc = arcPoints(spec, 48)
                val poly = ArrayList<Float>(arc.size * 2)
                for ((px, py) in arc) {
                    poly.add(px)
                    poly.add(py)
                }
                pointInPolygon(poly, x, y)
            }
            else -> pointInPolygon(shape.points, x, y)
        }
    }

    fun pointInPolygon(points: List<Float>, x: Float, y: Float): Boolean {
        if (points.size < 6) return false
        var inside = false
        var j = points.size - 2
        var i = 0
        while (i + 1 < points.size) {
            val xi = points[i]
            val yi = points[i + 1]
            val xj = points[j]
            val yj = points[j + 1]
            val crosses = (yi > y) != (yj > y) &&
                x < (xj - xi) * (y - yi) / (yj - yi) + xi
            if (crosses) inside = !inside
            j = i
            i += 2
        }
        return inside
    }

    fun bounds(shapes: List<GeoShape>, includeDeleted: Boolean = false): Bounds? {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        fun include(px: Float, py: Float) {
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }
        var any = false
        var outlinePad = 0f
        for (shape in shapes) {
            if (!includeDeleted && shape.deleted) continue
            if (shape.shapeType == ShapeType.STROKE) {
                val sb = shape.stroke?.let { StrokeMath.bounds(it) } ?: continue
                any = true
                include(sb.minX, sb.minY)
                include(sb.maxX, sb.maxY)
                continue
            }
            if (shape.points.isEmpty()) continue
            if (!shape.fill) {
                outlinePad = max(outlinePad, InkRules.clampThickness(shape.outlineThickness) / 2f)
            }
            any = true
            for (variant in variants(shape)) {
                when (variant.shapeType) {
                    ShapeType.CIRCLE -> {
                        val c = circle(variant) ?: continue
                        include(c.first - c.third, c.second - c.third)
                        include(c.first + c.third, c.second + c.third)
                    }
                    ShapeType.ARC -> {
                        val spec = arcSpec(variant) ?: continue
                        for ((px, py) in arcPoints(spec, 32)) include(px, py)
                    }
                    else -> for ((px, py) in points(variant)) include(px, py)
                }
            }
        }
        if (!any) return null
        return Bounds(minX - outlinePad, minY - outlinePad, maxX + outlinePad, maxY + outlinePad)
    }

    fun union(first: Bounds?, second: Bounds?): Bounds? {
        if (first == null) return second
        if (second == null) return first
        return Bounds(
            min(first.minX, second.minX),
            min(first.minY, second.minY),
            max(first.maxX, second.maxX),
            max(first.maxY, second.maxY)
        )
    }

    /** Camera that shows all shapes with a small margin. Returns (centerX, centerY, halfHeight). */
    fun fitCamera(bounds: Bounds, aspect: Float): Triple<Float, Float, Float> {
        val safeAspect = if (aspect > 0.01f) aspect else 1f
        val halfH = max(bounds.height / 2f, bounds.width / (2f * safeAspect))
        return Triple(bounds.centerX, bounds.centerY, max(halfH * 1.15f, 10f))
    }

    fun round(value: Float, digits: Int = 3): String {
        val p = Math.pow(10.0, digits.toDouble())
        val v = (Math.round(value * p) / p).toFloat()
        return if (v == v.toLong().toFloat()) v.toLong().toString() else v.toString()
    }

    fun samePoint(a: Pair<Float, Float>, b: Pair<Float, Float>, eps: Float): Boolean =
        hypot(a.first - b.first, a.second - b.second) <= eps

    fun clamp(v: Float, lo: Float, hi: Float) = min(max(v, lo), hi)
}
