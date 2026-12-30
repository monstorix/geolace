package io.github.monstorix.geolace

import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.StrokeMath
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.render.InkRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRendererTest {
    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        InkSegment(InkSegmentType.LINE, listOf(InkPoint(x1, y1), InkPoint(x2, y2)))

    @Test
    fun svgCommandsFollowDotGridPathRules() {
        val bezier = InkSegment(
            InkSegmentType.BEZIER,
            listOf(
                InkPoint(15f, 15f),
                InkPoint(30f, 30f),
                InkPoint(45f, 15f),
                InkPoint(60f, 30f),
                InkPoint(75f, 15f)
            )
        )
        val path = InkPath(segments = listOf(bezier))
        assertEquals(
            "M 15 15 Q 30 30 45 15 Q 60 30 75 15",
            InkRenderer.svgPathData(path)
        )
    }

    @Test
    fun closeAppendsZAndMirroringAddsOneReflectedCopy() {
        val closed = InkPath(
            segments = listOf(
                line(15f, 15f, 30f, 15f),
                InkSegment(InkSegmentType.CLOSE, emptyList())
            )
        )
        val closedPath = InkRenderer.svgPathData(closed)
        assertTrue(closedPath.contains("Z"))
        assertTrue(closedPath.startsWith("M 15 15"))

        val mirrored = InkPath(
            segments = listOf(line(15f, 15f, 30f, 15f)),
            style = InkStyle(mirrorStyle = 3)
        )
        assertEquals(listOf(0, 3), InkRules.variants(3))
        val path = InkRenderer.svgPathData(mirrored)
        assertEquals(2, path.split("M ").size - 1)
        assertTrue(path.contains("15 15"))
        assertTrue(path.contains("-15 -15"))
    }

    @Test
    fun arcsUseDotGridFlagsAndFlipSweepForWorldCoordinates() {
        val arc = InkSegment(
            InkSegmentType.ARC_C,
            listOf(InkPoint(15f, 15f), InkPoint(30f, 30f))
        )
        val normal = InkPath(segments = listOf(arc))
        assertTrue(InkRenderer.svgPathData(normal).contains("A 15 15 0 0 0 30 30"))

        val reflected = InkPath(
            segments = listOf(arc),
            style = InkStyle(mirrorStyle = 1)
        )
        val reflectedPath = InkRenderer.svgPathData(reflected)
        assertTrue(reflectedPath.contains("A 15 15 0 0 1 -30 30"))

        val flat = InkSegment(
            InkSegmentType.ARC_C,
            listOf(InkPoint(15f, 15f), InkPoint(30f, 15f))
        )
        val degeneratePath = InkRenderer.svgPathData(InkPath(segments = listOf(flat)))
        assertTrue(degeneratePath.contains("L 30 15"))
        assertFalse(degeneratePath.contains("A "))
    }

    @Test
    fun boundsIncludeStrokeThicknessAndMirrors() {
        val path = InkPath(
            segments = listOf(
                InkSegment(
                    InkSegmentType.LINE,
                    listOf(InkPoint(-75f, 0f), InkPoint(-60f, 0f))
                )
            ),
            style = InkStyle(thickness = 10f, mirrorStyle = 1)
        )
        val bounds = StrokeMath.bounds(path)!!
        assertEquals(-80f, bounds.minX, 0.001f)
        assertEquals(80f, bounds.maxX, 0.001f)
        assertEquals(-5f, bounds.minY, 0.001f)
        assertEquals(5f, bounds.maxY, 0.001f)
    }

    @Test
    fun hitTestingFindsMirroredGeometryAndFilledAreas() {
        val path = InkPath(
            segments = listOf(
                InkSegment(
                    InkSegmentType.LINE,
                    listOf(InkPoint(15f, 0f), InkPoint(30f, 0f))
                )
            ),
            style = InkStyle(thickness = 10f, mirrorStyle = 1)
        )
        assertTrue(StrokeMath.hitTest(path, 20f, 4f, 0.5f))
        assertFalse(StrokeMath.hitTest(path, 20f, 8f, 0.5f))
        assertTrue(StrokeMath.hitTest(path, -20f, 0f, 0.5f))
        assertFalse(StrokeMath.hitTest(path, 0f, 0f, 0.5f))

        val filled = InkPath(
            segments = listOf(
                InkSegment(
                    InkSegmentType.LINE,
                    listOf(InkPoint(0f, 0f), InkPoint(30f, 0f), InkPoint(0f, 30f))
                ),
                InkSegment(InkSegmentType.CLOSE, emptyList())
            ),
            style = InkStyle(thickness = 2f, fill = true)
        )
        assertTrue(StrokeMath.hitTest(filled, 5f, 5f, 0f))
        assertFalse(StrokeMath.hitTest(filled, 25f, 25f, 0f))
    }

    @Test
    fun generatorRotatesScalesAndOffsetsStrokeCompanion() {
        val path = InkPath(
            segments = listOf(line(0f, 0f, 10f, 0f)),
            style = InkStyle(
                thickness = 2f,
                generatorRotation = 90f,
                generatorScale = 2f,
                generatorOffsetX = 5f,
                generatorOffsetY = -3f
            )
        )
        val svg = InkRenderer.svgPathData(path)
        assertEquals(2, svg.split("M ").size - 1)
        assertTrue(svg.contains("M 5 -3"))
        assertTrue(svg.contains("L 5 17"))
        val bounds = StrokeMath.bounds(path)!!
        assertEquals(-1f, bounds.minX, 0.001f)
        assertEquals(11f, bounds.maxX, 0.001f)
        assertEquals(-4f, bounds.minY, 0.001f)
        assertEquals(18f, bounds.maxY, 0.001f)
        assertTrue(StrokeMath.hitTest(path, 5f, 0f, 0f))
        assertTrue(StrokeMath.hitTest(path, 0f, 0f, 0f))
    }
}
