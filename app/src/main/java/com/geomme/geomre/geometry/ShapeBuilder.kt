package com.geomme.geomre.geometry

import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.ShapeType
import kotlin.math.abs

/**
 * Faithful port of the original Geomme shape builder (gl.objects.e).
 *
 * The legacy editor has one drawing mode: every tap appends a point to the current
 * outline. Tapping the previous point removes it, tapping the point two positions back
 * removes the last two points, collinear points are folded and self-intersections are
 * rejected. A closed outline becomes either a circle (two stored points: centre and a
 * radius point) or a polygon. With exactly two points, dragging away from either endpoint
 * selects an arc "step" of +/-1 (quarter) or +/-2 (half). [invalid] reports a rejected
 * self-intersection so a UI can flash the interaction.
 */
class ShapeBuilder {
    var points: List<Pair<Float, Float>> = emptyList()
        private set
    var closed: Boolean = false
        private set
    var arcStep: Int = 0
        private set
    var invalid: Boolean = false
        private set

    fun addPoint(x: Float, y: Float) {
        invalid = false
        val list = points.toMutableList()
        list.add(x to y)
        var e = list.size
        if (e > 1) {
            val last = list[e - 1]
            val prev = list[e - 2]
            if (prev.first == last.first && prev.second == last.second) {
                if (e == 2) {
                    clear()
                    return
                } else if (e == 3) {
                    closed = true
                } else {
                    list.removeAt(e - 1)
                    list.add(list[0])
                    e = list.size
                    if (selfIntersects(list)) {
                        list.removeAt(e - 1)
                    } else {
                        closed = true
                    }
                }
            } else if (e > 2) {
                val twoBack = list[e - 3]
                if (twoBack.first == last.first && twoBack.second == last.second) {
                    list.removeAt(e - 1)
                    list.removeAt(e - 2)
                    e = list.size
                } else if (collinear(list)) {
                    if (list[0].first == last.first && list[0].second == last.second) {
                        closed = true
                    } else if (selfIntersects(list)) {
                        list.removeAt(e - 1)
                        e = list.size
                    } else {
                        list.removeAt(e - 2)
                        e = list.size
                    }
                } else if (e > 3) {
                    if (selfIntersects(list)) {
                        list.removeAt(e - 1)
                        e = list.size
                    } else if (list[0].first == last.first && list[0].second == last.second) {
                        closed = true
                    }
                }
            }
        }
        points = list
    }

    /** Builds the shape for a closed outline (drops the trailing duplicate of the first point). */
    fun buildShape(color: Int): GeoShape? {
        if (!closed) return null
        val base = points.dropLast(1)
        return when {
            base.size == 2 -> GeoShape(
                points = flatten(base),
                segmentFlag = 0,
                color = color,
                shapeType = ShapeType.CIRCLE,
                vertexFormat = 1
            )
            base.size >= 3 -> GeoShape(
                points = flatten(base),
                segmentFlag = 0,
                color = color,
                shapeType = ShapeType.POLYGON,
                vertexFormat = 0
            )
            else -> null
        }
    }

    /** Builds an arc from the two pending points and the current drag step. */
    fun buildArcShape(color: Int): GeoShape? {
        if (points.size != 2 || arcStep == 0) return null
        return GeoShape(
            points = flatten(points),
            segmentFlag = arcStep,
            color = color,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
    }

    /** Polyline of the arc outline shown while dragging away from an endpoint. */
    fun previewArcOutline(): List<Pair<Float, Float>> {
        if (points.size != 2 || arcStep == 0) return emptyList()
        val shape = buildArcShape(0) ?: return emptyList()
        val spec = GeoMath.arcSpec(shape) ?: return emptyList()
        return GeoMath.arcPoints(spec, if (abs(arcStep) == 1) 24 else 48)
    }

    fun setArcStep(step: Int) {
        arcStep = step.coerceIn(-2, 2)
    }

    fun clear() {
        points = emptyList()
        closed = false
        arcStep = 0
        invalid = false
    }

    private fun flatten(list: List<Pair<Float, Float>>): List<Float> {
        val out = ArrayList<Float>(list.size * 2)
        for ((x, y) in list) {
            out.add(x)
            out.add(y)
        }
        return out
    }

    private fun collinear(list: List<Pair<Float, Float>>): Boolean {
        val e = list.size
        val ax = list[e - 2].first - list[e - 3].first
        val ay = list[e - 2].second - list[e - 3].second
        val bx = list[e - 1].first - list[e - 2].first
        val by = list[e - 1].second - list[e - 2].second
        val denom = (abs(ax) + abs(bx) + abs(ay) + abs(by)) / 4f
        if (denom == 0f) return false
        val cross = (by * ax) - (ay * bx)
        return abs(cross / denom) < 0.001f
    }

    private fun selfIntersects(list: List<Pair<Float, Float>>): Boolean {
        val e = list.size
        if (e < 4) return false
        for (i in 0 until e - 3) {
            if (segmentsIntersect(
                    list[e - 1], list[e - 2],
                    list[i], list[i + 1],
                    i == 0
                )
            ) {
                invalid = true
                return true
            }
        }
        return false
    }

    private fun segmentsIntersect(
        a: Pair<Float, Float>,
        b: Pair<Float, Float>,
        c: Pair<Float, Float>,
        d: Pair<Float, Float>,
        first: Boolean
    ): Boolean {
        val p1x = a.first
        val p1y = a.second
        val d1x = b.first - p1x
        val d1y = b.second - p1y
        val p2x = c.first
        val p2y = c.second
        val d2x = d.first - p2x
        val d2y = d.second - p2y
        val relx = p2x - p1x
        val rely = p2y - p1y
        val denom = (d1y * d2x) - (d1x * d2y)
        if (abs(denom) < 0.001f) return false
        val t = ((d1x * rely) - (d1y * relx)) / denom
        if (t > 1.001f || t < -0.001f) return false
        val u = ((relx * d2y) - (rely * d2x)) / (-denom)
        val sharedStartAllowed = first && abs(t) < 0.001f && abs(u) < 0.001f
        return !sharedStartAllowed && u < 1.001f && u > -0.001f
    }
}
