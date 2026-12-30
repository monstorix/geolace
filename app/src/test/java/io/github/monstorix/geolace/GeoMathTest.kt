package io.github.monstorix.geolace

import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.Bounds
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.SegmentFlag
import io.github.monstorix.geolace.model.ShapeType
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
    fun halfArcBulgeDirectionFollowsFlagSign() {
        val clockwise = GeoShape(
            points = listOf(-1f, 0f, 1f, 0f),
            segmentFlag = SegmentFlag.HALF_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1
        )
        // A half arc with flag +2 must hang below its horizontal chord,
        // matching the renderer's circular-segment fill.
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

    @Test
    fun mirrorGeometryCreatesTwinAndIncludesItInHitTestsAndBounds() {
        val polygon = GeoShape(
            points = listOf(2f, 1f, 6f, 1f, 2f, 4f),
            shapeType = ShapeType.POLYGON,
            mirrorStyle = 1
        )
        val variants = GeoMath.variants(polygon)
        assertEquals(2, variants.size)
        assertEquals(-2f, variants[1].points[0], 0.001f)
        assertEquals(1f, variants[1].points[1], 0.001f)
        assertEquals(-6f, variants[1].points[2], 0.001f)
        assertEquals(0, variants[1].mirrorStyle)
        assertTrue(GeoMath.shapeContains(polygon, 3f, 2f))
        assertTrue(GeoMath.shapeContains(polygon, -3f, 2f))
        assertFalse(GeoMath.shapeContains(polygon, 5f, 3f))
        val bounds = GeoMath.bounds(listOf(polygon))!!
        assertEquals(-6f, bounds.minX, 0.001f)
        assertEquals(6f, bounds.maxX, 0.001f)
    }

    @Test
    fun mirrorGeometryFlipsArcSweepAndSupportsBothAxes() {
        val arc = GeoShape(
            points = listOf(1f, 0f, 0f, 1f),
            segmentFlag = SegmentFlag.QUARTER_CLOCKWISE,
            shapeType = ShapeType.ARC,
            vertexFormat = 1,
            mirrorStyle = 1
        )
        assertTrue(GeoMath.shapeContains(arc, 0.6f, 0.6f))
        assertTrue(GeoMath.shapeContains(arc, -0.6f, 0.6f))
        assertFalse(GeoMath.shapeContains(arc, -0.2f, 0.2f))
        val mirrored = GeoMath.mirrorShape(arc, 1)
        assertEquals(-SegmentFlag.QUARTER_CLOCKWISE, mirrored.segmentFlag)
        assertEquals(-1f, mirrored.points[0], 0.001f)
        val arcBounds = GeoMath.bounds(listOf(arc))!!
        assertEquals(-1f, arcBounds.minX, 0.001f)
        assertEquals(1f, arcBounds.maxX, 0.001f)

        val circle = GeoShape(
            points = listOf(3f, 4f, 4f, 4f),
            shapeType = ShapeType.CIRCLE,
            vertexFormat = 1,
            mirrorStyle = 2
        )
        assertTrue(GeoMath.shapeContains(circle, 3f, 4f))
        assertTrue(GeoMath.shapeContains(circle, 3f, -4f))
        assertFalse(GeoMath.shapeContains(circle, -3f, 4f))

        val both = circle.copy(mirrorStyle = 3)
        assertEquals(2, GeoMath.variants(both).size)
        assertTrue(GeoMath.shapeContains(both, -3f, -4f))
        assertFalse(GeoMath.shapeContains(both, 3f, -4f))
    }

    @Test
    fun wireframeGeometryHitsOutlineOnlyAndPadsBounds() {
        val polygon = GeoShape(
            points = listOf(0f, 0f, 10f, 0f, 10f, 10f, 0f, 10f),
            shapeType = ShapeType.POLYGON,
            fill = false,
            outlineThickness = 4f
        )
        assertFalse(GeoMath.shapeContains(polygon, 5f, 5f))
        assertTrue(GeoMath.shapeContains(polygon, 1f, 5f))
        assertFalse(GeoMath.shapeContains(polygon, 3f, 5f))
        assertTrue(GeoMath.shapeContains(polygon, 3f, 5f, tolerance = 2f))
        val bounds = GeoMath.bounds(listOf(polygon))!!
        assertEquals(-2f, bounds.minX, 0.001f)
        assertEquals(12f, bounds.maxX, 0.001f)
        assertEquals(-2f, bounds.minY, 0.001f)
        assertEquals(12f, bounds.maxY, 0.001f)

        val circle = GeoShape(
            points = listOf(0f, 0f, 10f, 0f),
            shapeType = ShapeType.CIRCLE,
            vertexFormat = 1,
            fill = false,
            outlineThickness = 2f
        )
        assertFalse(GeoMath.shapeContains(circle, 0f, 0f))
        assertTrue(GeoMath.shapeContains(circle, 9f, 0f))
        assertFalse(GeoMath.shapeContains(circle, 8.5f, 0f))
        assertTrue(GeoMath.shapeContains(circle, 8.5f, 0f, tolerance = 0.5f))
    }

    @Test
    fun generatorCreatesRotatedScaledAndOffsetGeometryTwin() {
        val polygon = GeoShape(
            points = listOf(1f, 0f, 1f, 1f, 0f, 1f),
            shapeType = ShapeType.POLYGON,
            generatorRotation = 90f,
            generatorScale = 2f,
            generatorOffsetX = 5f,
            generatorOffsetY = -3f
        )
        val variants = GeoMath.variants(polygon)
        assertEquals(2, variants.size)
        assertEquals(0, variants[1].mirrorStyle)
        assertEquals(0f, variants[1].generatorRotation, 0.001f)
        assertEquals(listOf(5f, -1f, 3f, -1f, 3f, -3f), variants[1].points)
        assertTrue(GeoMath.shapeContains(polygon, 0.5f, 0.7f))
        assertTrue(GeoMath.shapeContains(polygon, 3.5f, -1.5f))
        assertFalse(GeoMath.shapeContains(polygon, -1f, -1f))
        val bounds = GeoMath.bounds(listOf(polygon))!!
        assertEquals(0f, bounds.minX, 0.001f)
        assertEquals(5f, bounds.maxX, 0.001f)
        assertEquals(-3f, bounds.minY, 0.001f)
        assertEquals(1f, bounds.maxY, 0.001f)
    }
}
