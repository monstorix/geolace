package com.geomme.geomre

import com.geomme.geomre.model.InkState
import com.geomme.geomre.model.InkStroke
import com.geomme.geomre.render.InkRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRendererTest {
    private val stroke = InkStroke(
        points = listOf(2f, 1f, 6f, 1f, 6f, 4f),
        color = 0xFF1F3D36.toInt(),
        thickness = 2f,
        closed = false
    )

    @Test
    fun mirrorFlagsProduceTheExpectedPointVariants() {
        val original = InkRenderer.pointVariants(stroke, InkState.MIRROR_NONE)
        assertEquals(1, original.size)
        assertEquals(stroke.points, original[0])

        val horizontal = InkRenderer.pointVariants(stroke, InkState.MIRROR_X)
        assertEquals(2, horizontal.size)
        assertEquals(listOf(-2f, 1f, -6f, 1f, -6f, 4f), horizontal[1])

        val both = InkRenderer.pointVariants(stroke, InkState.MIRROR_XY)
        assertEquals(4, both.size)
        assertTrue(both.contains(listOf(2f, -1f, 6f, -1f, 6f, -4f)))
        assertTrue(both.contains(listOf(-2f, -1f, -6f, -1f, -6f, -4f)))

        assertTrue(InkRenderer.pointVariants(InkStroke(points = listOf(1f, 2f)), 3).isEmpty())
        assertTrue(InkRenderer.pointVariants(InkStroke(points = listOf(1f, 2f, 3f)), 3).isEmpty())
    }

    @Test
    fun boundsIncludeThicknessPaddingAndMirrors() {
        val ink = InkState(strokes = listOf(stroke), mirror = InkState.MIRROR_XY)
        val bounds = InkRenderer.bounds(ink)!!
        assertEquals(-7f, bounds.minX, 0.0001f)
        assertEquals(-5f, bounds.minY, 0.0001f)
        assertEquals(7f, bounds.maxX, 0.0001f)
        assertEquals(5f, bounds.maxY, 0.0001f)
    }

    @Test
    fun hitTestingFindsOriginalAndMirroredStrokes() {
        val ink = InkState(strokes = listOf(stroke), mirror = InkState.MIRROR_X)
        assertEquals(0, InkRenderer.hitTest(ink, 4f, 1.5f, 0.5f))
        assertEquals(0, InkRenderer.hitTest(ink, -4f, 1.5f, 0.5f))
        assertEquals(null, InkRenderer.hitTest(ink, 4f, 5f, 0.5f))
        assertFalse(InkRenderer.hitTest(ink, 0f, 0f, 0.5f) != null)
        assertFalse(InkRenderer.hitTest(InkState(), 0f, 0f, 0.5f) != null)
    }
}
