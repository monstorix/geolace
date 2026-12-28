package io.github.monstorix.geolace

import io.github.monstorix.geolace.geometry.ShapeBuilder
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBuilderTest {
    @Test
    fun duplicateSecondPointClearsSinglePendingPoint() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(0f, 0f)
        assertTrue(builder.points.isEmpty())
        assertFalse(builder.closed)
    }

    @Test
    fun duplicatePointClosesTwoPointCircle() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        builder.addPoint(10f, 0f)
        assertTrue(builder.closed)
        val shape = builder.buildShape(0xFFFF0000.toInt())
        assertNotNull(shape)
        assertEquals(ShapeType.CIRCLE, shape!!.shapeType)
        assertEquals(listOf(0f, 0f, 10f, 0f), shape.points)
    }

    @Test
    fun tappingFirstPointClosesPolygon() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        builder.addPoint(10f, 10f)
        builder.addPoint(0f, 0f)
        assertTrue(builder.closed)
        val shape = builder.buildShape(-1)!!
        assertEquals(ShapeType.POLYGON, shape.shapeType)
        assertEquals(listOf(0f, 0f, 10f, 0f, 10f, 10f), shape.points)
    }

    @Test
    fun tappingPointTwoBackRemovesLastTwoPoints() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        builder.addPoint(10f, 10f)
        builder.addPoint(10f, 0f)
        assertEquals(listOf(0f to 0f, 10f to 0f), builder.points)
        assertFalse(builder.closed)
    }

    @Test
    fun collinearPointIsFolded() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(5f, 0f)
        builder.addPoint(10f, 0f)
        assertEquals(listOf(0f to 0f, 10f to 0f), builder.points)
    }

    @Test
    fun selfIntersectionRejectsNewPoint() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        builder.addPoint(0f, 10f)
        builder.addPoint(10f, -5f)
        assertTrue(builder.invalid)
        assertEquals(listOf(0f to 0f, 10f to 0f, 0f to 10f), builder.points)
    }

    @Test
    fun arcStepBuildsArcAndPreviewPolyline() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        assertTrue(builder.previewArcOutline().isEmpty())
        builder.setArcStep(1)
        val preview = builder.previewArcOutline()
        assertEquals(25, preview.size)
        assertEquals(0f, preview.first().first, 0.01f)
        assertEquals(0f, preview.first().second, 0.01f)
        assertEquals(10f, preview.last().first, 0.01f)
        assertEquals(0f, preview.last().second, 0.01f)
        val shape = builder.buildArcShape(-1)!!
        assertEquals(ShapeType.ARC, shape.shapeType)
        assertEquals(1, shape.segmentFlag)
        assertEquals(listOf(0f, 0f, 10f, 0f), shape.points)
    }

    @Test
    fun halfArcPreviewHasFortyNinePoints() {
        val builder = ShapeBuilder()
        builder.addPoint(0f, 0f)
        builder.addPoint(10f, 0f)
        builder.setArcStep(-2)
        builder.setArcStep(5)
        assertEquals(2, builder.arcStep)
        assertEquals(49, builder.previewArcOutline().size)
        builder.clear()
        assertTrue(builder.points.isEmpty())
        assertEquals(0, builder.arcStep)
        assertNull(builder.buildArcShape(-1))
    }
}
