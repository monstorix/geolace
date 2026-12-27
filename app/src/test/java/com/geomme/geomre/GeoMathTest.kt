package com.geomme.geomre

import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.geometry.Bounds
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.SegmentFlag
import com.geomme.geomre.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class GeoMathTest {
    @Test
    fun quarterArcClockwise() {
        val shape = GeoShape(
            points = listOf(1f, 0f, 0f, 1f),
            segmentFlag = SegmentFlag.QUARTER_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        val spec = GeoMath.arcSpec(shape)
        assertNotNull(spec)
        spec!!
        assertEquals(0f, spec.centerX, 0.0001f)
        assertEquals(0f, spec.centerY, 0.0001f)
        assertEquals(1f, spec.radius, 0.0001f)
        assertEquals(0.0, spec.startDeg, 0.0001)
        assertEquals(90.0, spec.sweepDeg, 0.0001)
        val pts = GeoMath.arcPoints(spec, 16)
        assertEquals(17, pts.size)
        val end = pts.last()
        assertEquals(0f, end.first, 0.001f)
        assertEquals(1f, end.second, 0.001f)
    }

    @Test
    fun quarterArcCounterClockwise() {
        val shape = GeoShape(
            points = listOf(1f, 0f, 0f, -1f),
            segmentFlag = SegmentFlag.QUARTER_COUNTERCLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        val spec = GeoMath.arcSpec(shape)!!
        assertEquals(0f, spec.centerX, 0.0001f)
        assertEquals(0f, spec.centerY, 0.0001f)
        assertEquals(-90.0, spec.sweepDeg, 0.0001)
    }

    @Test
    fun halfArcUsesChordMidpointAsCentre() {
        val shape = GeoShape(
            points = listOf(1f, 0f, -1f, 0f),
            segmentFlag = SegmentFlag.HALF_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        val spec = GeoMath.arcSpec(shape)!!
        assertEquals(0f, spec.centerX, 0.0001f)
        assertEquals(0f, spec.centerY, 0.0001f)
        assertEquals(1f, spec.radius, 0.0001f)
        assertEquals(180.0, spec.sweepDeg, 0.0001)
        val pts = GeoMath.arcPoints(spec, 16)
        val end = pts.last()
        assertEquals(-1f, end.first, 0.001f)
        assertEquals(0f, end.second, 0.001f)
    }

    @Test
    fun halfArcBulgeDirectionMatchesLegacyFlagSign() {
        val clockwise = GeoShape(
            points = listOf(-1f, 0f, 1f, 0f),
            segmentFlag = SegmentFlag.HALF_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        // Shape 4 of the chick sample (the eggshell) uses flag +2 and must hang
        // below its horizontal chord, matching the original triangle-fan fill.
        assertTrue(GeoMath.shapeContains(clockwise, 0f, -0.5f))
        assertFalse(GeoMath.shapeContains(clockwise, 0f, 0.5f))

        val counterClockwise = GeoShape(
            points = listOf(-1f, 0f, 1f, 0f),
            segmentFlag = SegmentFlag.HALF_COUNTERCLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        assertTrue(GeoMath.shapeContains(counterClockwise, 0f, 0.5f))
        assertFalse(GeoMath.shapeContains(counterClockwise, 0f, -0.5f))
    }

    @Test
    fun circleAndPolygonContainment() {
        val circle = GeoShape(
            points = listOf(0f, 0f, 10f, 0f),
            shapeType = ShapeType.CIRCLE,
            vertexFormat = 1
        )
        val c = GeoMath.circle(circle)!!
        assertEquals(0f, c.first, 0.001f)
        assertEquals(10f, c.third, 0.001f)
        assertTrue(GeoMath.shapeContains(circle, 5f, 0f))
        assertFalse(GeoMath.shapeContains(circle, 11f, 0f))

        val triangle = GeoShape(
            points = listOf(0f, 0f, 10f, 0f, 0f, 10f),
            shapeType = ShapeType.POLYGON
        )
        assertTrue(GeoMath.shapeContains(triangle, 1f, 1f))
        assertFalse(GeoMath.shapeContains(triangle, 8f, 8f))
        assertTrue(GeoMath.pointInPolygon(triangle.points, 2f, 2f))

        val segment = GeoShape(
            points = listOf(1f, 0f, 0f, 1f),
            segmentFlag = SegmentFlag.QUARTER_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        // The fill is the circular segment outside the chord x + y = 1.
        assertTrue(GeoMath.shapeContains(segment, 0.7f, 0.7f))
        assertFalse(GeoMath.shapeContains(segment, 0.2f, 0.2f))
        assertFalse(GeoMath.shapeContains(segment, -0.5f, 0.5f))
    }

    @Test
    fun boundsAndFitCamera() {
        val shapes = listOf(
            GeoShape(points = listOf(0f, 0f, 10f, 0f, 0f, 10f), shapeType = ShapeType.POLYGON),
            GeoShape(points = listOf(100f, 100f, 110f, 100f), shapeType = ShapeType.CIRCLE, vertexFormat = 1)
        )
        val bounds = GeoMath.bounds(shapes)!!
        assertEquals(0f, bounds.minX, 0.001f)
        assertEquals(110f, bounds.maxX, 0.001f)
        assertEquals(0f, bounds.minY, 0.001f)
        assertEquals(110f, bounds.maxY, 0.001f)
        assertEquals(55f, bounds.centerX, 0.001f)
        assertEquals(55f, bounds.centerY, 0.001f)
        // A wide shape should be fitted using width / aspect, with a 15% margin.
        val fat = Bounds(0f, 0f, 200f, 100f)
        val fit = GeoMath.fitCamera(fat, 2f)
        assertEquals(100f, fit.first, 0.001f)
        assertEquals(50f, fit.second, 0.001f)
        assertEquals(57.5f, fit.third, 0.001f)
    }

    @Test
    fun nonArcShapesHaveNoArcSpec() {
        assertNull(
            GeoMath.arcSpec(
                GeoShape(points = listOf(0f, 0f, 1f, 0f, 0f, 1f), shapeType = ShapeType.POLYGON)
            )
        )
    }
}
