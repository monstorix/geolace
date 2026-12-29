package io.github.monstorix.geolace

import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRulesTest {
    @Test
    fun commitRulesMatchSegmentRequirements() {
        assertTrue(InkRules.canCommit(InkSegmentType.CLOSE, emptyList()))
        assertFalse(
            InkRules.canCommit(
                InkSegmentType.BEZIER,
                listOf(InkPoint(15f, 15f), InkPoint(30f, 15f))
            )
        )
        assertTrue(
            InkRules.canCommit(
                InkSegmentType.BEZIER,
                listOf(InkPoint(15f, 15f), InkPoint(30f, 30f), InkPoint(45f, 15f))
            )
        )
        assertTrue(
            InkRules.canCommit(
                InkSegmentType.LINE,
                listOf(InkPoint(15f, 15f), InkPoint(30f, 15f))
            )
        )
    }

    @Test
    fun makePathBuildsPointDefinedSegmentsAndRejectsInvalidInput() {
        val line = InkRules.makePath(
            InkSegmentType.LINE,
            listOf(InkPoint(15f, 15f), InkPoint(30f, 15f), InkPoint(45f, 15f)),
            InkStyle()
        )
        assertNotNull(line)
        assertEquals(1, line!!.segments.size)
        assertEquals(3, line.segments[0].vertices.size)

        val bezier = InkRules.makePath(
            InkSegmentType.BEZIER,
            listOf(InkPoint(15f, 15f), InkPoint(30f, 30f), InkPoint(45f, 15f)),
            InkStyle()
        )
        assertNotNull(bezier)
        assertEquals(3, bezier!!.segments[0].vertices.size)

        assertNull(InkRules.makePath(InkSegmentType.CLOSE, emptyList(), InkStyle()))
        assertNull(
            InkRules.makePath(
                InkSegmentType.LINE,
                listOf(InkPoint(15f, 15f)),
                InkStyle()
            )
        )
        assertFalse(
            InkRules.isValidSegment(
                InkSegment(InkSegmentType.CLOSE, listOf(InkPoint(0f, 0f)))
            )
        )
        assertTrue(
            InkRules.isValidSegment(
                InkSegment(
                    InkSegmentType.BEZIER,
                    listOf(
                        InkPoint(0f, 0f), InkPoint(15f, 15f), InkPoint(30f, 0f),
                        InkPoint(45f, 15f), InkPoint(60f, 0f), InkPoint(75f, 15f),
                        InkPoint(90f, 0f), InkPoint(105f, 15f), InkPoint(120f, 0f)
                    )
                )
            )
        )
        assertFalse(
            InkRules.isValidSegment(
                InkSegment(
                    InkSegmentType.BEZIER,
                    listOf(
                        InkPoint(0f, 0f), InkPoint(15f, 15f),
                        InkPoint(30f, 0f), InkPoint(45f, 15f)
                    )
                )
            )
        )
    }

    @Test
    fun snapMirrorAndThicknessUseWorldCoordinates() {
        assertEquals(InkPoint(0f, 0f), InkRules.snap(0f, 0f, 15f))
        assertEquals(InkPoint(15f, 15f), InkRules.snap(16f, 14f, 15f))
        assertEquals(InkPoint(-300f, 150f), InkRules.snap(-293f, 143f, 15f))
        assertEquals(listOf(0, 3), InkRules.variants(3))
        assertEquals(listOf(0), InkRules.variants(0))
        assertEquals(InkPoint(-15f, -30f), InkRules.mirrorPoint(InkPoint(15f, 30f), 3))
        assertEquals(15f, InkRules.clampThickness(-3f), 0.001f)
        assertEquals(15f, InkRules.clampThickness(0f), 0.001f)
        assertEquals(200f, InkRules.clampThickness(200f), 0.001f)
        assertEquals(InkRules.MAX_INK_THICKNESS, InkRules.clampThickness(1_000_000f), 0.001f)
        assertEquals(100f, InkRules.thicknessLimit(20f), 0.001f)
        assertEquals(200f, InkRules.thicknessLimit(100f), 0.001f)
        assertEquals(400f, InkRules.thicknessLimit(200f), 0.001f)
        assertEquals(2f, InkRules.previewThickness(2f, 1f), 0.001f)
        assertEquals(12f, InkRules.previewThickness(2f, 0.1f), 0.001f)
        assertEquals(2f, InkRules.previewThickness(2f, 0f), 0.001f)
        assertTrue(InkRules.samePoint(InkPoint(1f, 2f), InkPoint(1.0005f, 2f)))
    }

    @Test
    fun closedPathFillIsExplicitAndOpenPathsNeverFill() {
        val points = listOf(
            InkPoint(0f, 0f), InkPoint(15f, 0f), InkPoint(15f, 15f)
        )
        val open = InkRules.makePath(
            InkSegmentType.LINE,
            points,
            InkStyle(fill = true)
        )!!
        assertFalse(open.style.fill)
        assertFalse(InkRules.isClosed(open))
        assertFalse(InkRules.isFilled(open))

        val outline = InkRules.makePath(
            InkSegmentType.LINE,
            points,
            InkStyle(fill = false),
            closed = true
        )!!
        assertTrue(InkRules.isClosed(outline))
        assertFalse(outline.style.fill)
        assertFalse(InkRules.isFilled(outline))

        val filled = InkRules.makePath(
            InkSegmentType.LINE,
            points,
            InkStyle(fill = true),
            closed = true
        )!!
        assertTrue(InkRules.isClosed(filled))
        assertTrue(filled.style.fill)
        assertTrue(InkRules.isFilled(filled))

        val legacyOpenFilled = InkPath(
            listOf(InkSegment(InkSegmentType.LINE, points)),
            InkStyle(fill = true)
        )
        val normalizedLegacy = InkRules.normalizeClosedFill(legacyOpenFilled)
        assertTrue(InkRules.isClosed(normalizedLegacy))
        assertTrue(InkRules.isFilled(normalizedLegacy))

        val normalizedOutline = InkRules.normalizeClosedFill(outline)
        assertEquals(outline, normalizedOutline)
    }
}
