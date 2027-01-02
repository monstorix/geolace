package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealPlanTest {
    private fun polygon(
        points: List<Float> = listOf(0f, 0f, 30f, 0f, 30f, 40f),
        fill: Boolean = true,
        mirror: Int = 0
    ) = GeoShape(
        points = points,
        shapeType = ShapeType.POLYGON,
        color = 0xFF224466.toInt(),
        fill = fill,
        mirrorStyle = mirror
    )

    private fun stroke(closed: Boolean = false, fill: Boolean = false): GeoShape {
        val segments = buildList {
            add(InkSegment(InkSegmentType.LINE, listOf(InkPoint(0f, 0f), InkPoint(30f, 0f))))
            if (closed) {
                add(InkSegment(InkSegmentType.LINE, listOf(InkPoint(30f, 0f), InkPoint(0f, 30f))))
                add(InkSegment(InkSegmentType.CLOSE, emptyList()))
            }
        }
        return GeoShape(
            shapeType = ShapeType.STROKE,
            stroke = InkPath(
                segments = segments,
                style = InkStyle(color = 0xFFCC3344.toInt(), fill = fill, thickness = 12f)
            )
        )
    }

    @Test
    fun emptyOrDeletedDrawingHasNoPlan() {
        assertNull(RevealPlan.build(emptyList(), 0xFFFFFFFF.toInt()))
        assertNull(
            RevealPlan.build(
                listOf(polygon().copy(deleted = true)),
                0xFFFFFFFF.toInt()
            )
        )
    }

    @Test
    fun finalFrameIsCompleteAndBoundsComeFromGeometry() {
        val shapes = listOf(polygon(), stroke())
        val plan = RevealPlan.build(shapes, 0xFFF7F5F0.toInt())
        assertNotNull(plan)
        plan!!
        assertEquals(2, plan.elements.size)
        assertEquals(0xFFF7F5F0.toInt(), plan.bgColor)
        assertEquals(GeoMath.bounds(shapes), plan.bounds)

        val start = plan.frameAt(0f)
        assertTrue(start.none { it.complete })
        assertTrue(start.all { it.traceFraction == 0f && it.fillAlpha == 0f })

        val end = plan.frameAt(1f)
        assertTrue(end.all { it.complete && it.traceFraction == 1f })
        assertEquals(1f, end.first().fillAlpha, 0.001f)
        assertEquals(0f, end.last().fillAlpha, 0.001f)
    }

    @Test
    fun elementsFollowLayerOrderWithOverlappingWindows() {
        val plan = RevealPlan.build(
            listOf(polygon(), polygon(listOf(0f, 50f, 20f, 50f, 20f, 70f))),
            0xFFFFFFFF.toInt()
        )!!
        assertEquals(2, plan.elements.size)
        assertEquals(0f, plan.windows.first().start, 0.001f)
        assertEquals(RevealPlan.ACTIVE_END, plan.windows.last().end, 0.001f)
        assertTrue(plan.windows[1].start > plan.windows[0].start)
        assertTrue(plan.windows[1].start < plan.windows[0].end)

        val afterFirst = plan.frameAt(plan.windows[0].end + 0.001f)
        assertTrue(afterFirst[0].complete)
        assertFalse(afterFirst[1].complete)

        val trail = (1..9).map { plan.frameAt(it / 10f)[0].traceFraction }
        assertTrue(trail.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun simultaneousOrderSharesWindowAndRevealsTogether() {
        val shapes = listOf(
            polygon(),
            polygon(listOf(0f, 50f, 20f, 50f, 20f, 70f))
        )
        val sequential = RevealPlan.build(shapes, 0xFFFFFFFF.toInt())!!
        val together = RevealPlan.build(
            shapes,
            0xFFFFFFFF.toInt(),
            AnimationOrder.SIMULTANEOUS
        )!!
        assertTrue(sequential.windows[1].start > sequential.windows[0].start)
        assertEquals(0f, together.windows[0].start, 0.001f)
        assertEquals(RevealPlan.ACTIVE_END, together.windows[0].end, 0.001f)
        assertEquals(together.windows[0], together.windows[1])
        val mid = together.frameAt(0.4f)
        assertTrue(mid[0].traceFraction > 0f)
        assertEquals(mid[0].traceFraction, mid[1].traceFraction, 0.001f)
        assertTrue(together.frameAt(RevealPlan.ACTIVE_END).all { it.complete })
    }

    @Test
    fun generatorTransitionKeepsBaseContoursAndExposesCompanionSpec() {
        val generated = polygon(mirror = 1).copy(generatorRotation = 90f, generatorScale = 0.5f)
        val staticPlan = RevealPlan.build(listOf(generated), 0xFFFFFFFF.toInt())!!
        val transitionPlan = RevealPlan.build(
            listOf(generated),
            0xFFFFFFFF.toInt(),
            generatorTransition = true
        )!!
        assertEquals(2, staticPlan.elements.single().contours.size)
        assertNull(staticPlan.elements.single().companion)
        val element = transitionPlan.elements.single()
        assertEquals(1, element.contours.size)
        val companion = element.companion
        assertNotNull(companion)
        assertEquals(1, companion!!.spec.mirrorStyle)
        assertEquals(90f, companion.spec.rotation, 0.001f)
        assertEquals(0.5f, companion.spec.scale, 0.001f)
        val finalPoint = transformCompanionPoint(RevealPoint(20f, 10f), companion.spec)
        assertEquals(-5f, finalPoint.x, 0.001f)
        assertEquals(-10f, finalPoint.y, 0.001f)
        val delayed = element.companionRevealAt(0f)!!
        assertEquals(0f, delayed.traceFraction, 0.001f)
        assertEquals(0f, delayed.fillAlpha, 0.001f)
        val waiting = element.companionRevealAt(0.25f)!!
        assertEquals(0f, waiting.traceFraction, 0.001f)
        val early = element.companionRevealAt(0.5f)!!
        assertTrue(early.traceFraction > 0f && early.traceFraction < 1f)
        val late = element.companionRevealAt(0.9f)!!
        assertTrue(late.fillAlpha > 0f)
        val done = element.companionRevealAt(1f)!!
        assertEquals(1f, done.traceFraction, 0.001f)
        assertEquals(1f, done.fillAlpha, 0.001f)
        val mid = transitionPlan.frameAt(0.5f).single()
        assertTrue(mid.progress > 0f)
        assertFalse(mid.complete)
        assertTrue(transitionPlan.frameAt(1f).single().complete)
    }

    @Test
    fun tempoPresetsChangeWindowsAndEasing() {
        val shapes = listOf(
            polygon(),
            polygon(listOf(0f, 50f, 20f, 50f, 20f, 70f))
        )
        val gentle = RevealPlan.build(shapes, 0xFFFFFFFF.toInt(), tempo = AnimationTempo.GENTLE)!!
        val standard = RevealPlan.build(shapes, 0xFFFFFFFF.toInt(), tempo = AnimationTempo.STANDARD)!!
        val crisp = RevealPlan.build(shapes, 0xFFFFFFFF.toInt(), tempo = AnimationTempo.CRISP)!!
        assertEquals(0.93f, gentle.windows.last().end, 0.001f)
        assertEquals(RevealPlan.ACTIVE_END, standard.windows.last().end, 0.001f)
        assertEquals(0.88f, crisp.windows.last().end, 0.001f)
        assertTrue(crisp.windows[1].start < standard.windows[1].start)
        assertTrue(gentle.windows[1].start > standard.windows[1].start)
        val gentleTrace = gentle.frameAt(0.1f)[0].traceFraction
        val standardTrace = standard.frameAt(0.1f)[0].traceFraction
        val crispTrace = crisp.frameAt(0.1f)[0].traceFraction
        assertTrue(gentleTrace < standardTrace)
        assertTrue(standardTrace < crispTrace)
        assertTrue(gentle.frameAt(1f).all { it.complete })
        assertTrue(crisp.frameAt(1f).all { it.complete })
    }

    @Test
    fun eraseFrameRunsForwardOrderAndEndsAsBackground() {
        val plan = RevealPlan.build(
            listOf(polygon(), polygon(listOf(0f, 50f, 20f, 50f, 20f, 70f))),
            0xFFFFFFFF.toInt()
        )!!
        val start = plan.eraseFrameAt(0f)
        assertTrue(start.all { it.complete })
        val mid = plan.eraseFrameAt(0.5f)
        assertTrue(mid[0].erasing)
        assertTrue(mid[0].eraseFraction > 0f && mid[0].eraseFraction < 1f)
        val late = plan.eraseFrameAt(0.75f)
        assertEquals(1f, late[0].eraseFraction, 0.001f)
        assertTrue(late[1].erasing)
        assertTrue(late[1].eraseFraction > 0f && late[1].eraseFraction < 1f)
        val end = plan.eraseFrameAt(1f)
        assertTrue(end.all { it.erasing && it.eraseFraction == 1f })
        val reverse = plan.statesAt(RevealPhase.REVERSE, 0.25f)
        val direct = plan.frameAt(0.75f)
        assertEquals(direct.map { it.traceFraction }, reverse.map { it.traceFraction })
    }

    @Test
    fun forwardEraseRemovesLeadingPathInDrawingDirection() {
        val plan = RevealPlan.build(listOf(polygon()), 0xFFFFFFFF.toInt())!!
        val element = plan.elements.single()
        val full = element.contours.single().points
        val quarter = element.eraseSlices(0.25f)
        val half = element.eraseSlices(0.5f)
        assertEquals(1, quarter.size)
        assertEquals(30f, quarter.single().first().x, 0.01f)
        assertEquals(0f, quarter.single().first().y, 0.01f)
        assertEquals(30f, half.single().first().x, 0.01f)
        assertEquals(30f, half.single().first().y, 0.01f)
        assertEquals(full.last().x, half.single().last().x, 0.01f)
        assertEquals(full.last().y, half.single().last().y, 0.01f)
        assertTrue(element.eraseSlices(1f).isEmpty())
        assertEquals(full, element.eraseSlices(0f).single())
    }

    @Test
    fun closedPolygonContourHasPerimeterLengthAndSlicesMonotonically() {
        val plan = RevealPlan.build(listOf(polygon()), 0xFFFFFFFF.toInt())!!
        val contour = plan.elements.single().contours.single()
        assertEquals(120f, contour.length, 0.01f)
        assertEquals(4, contour.points.size)

        assertTrue(contour.slice(0f).isEmpty())
        val half = contour.slice(0.5f)
        assertTrue(half.size >= 3)
        assertEquals(30f, half.last().x, 0.01f)
        assertEquals(30f, half.last().y, 0.01f)
        val full = contour.slice(1f)
        assertEquals(contour.points.size, full.size)
        val longer = contour.slice(0.8f)
        val shorter = contour.slice(0.2f)
        assertTrue(longer.size >= shorter.size)
    }

    @Test
    fun circleArcAndGeneratorVariantsProduceContours() {
        val circle = GeoShape(
            points = listOf(0f, 0f, 50f, 0f),
            shapeType = ShapeType.CIRCLE,
            fill = false
        )
        val arc = GeoShape(
            points = listOf(0f, 0f, 30f, 0f),
            shapeType = ShapeType.ARC,
            segmentFlag = 1,
            fill = false
        )
        val plan = RevealPlan.build(listOf(circle, arc), 0xFFFFFFFF.toInt())!!
        assertTrue(plan.elements[0].contours.single().length > 300f)
        assertTrue(plan.elements[1].contours.single().length > 40f)

        val mirrored = RevealPlan.build(
            listOf(polygon(mirror = 1)),
            0xFFFFFFFF.toInt()
        )!!
        assertEquals(2, mirrored.elements.single().contours.size)
    }

    @Test
    fun strokesTraceFlattenedPathAndDetectClosedFill() {
        val open = RevealPlan.build(listOf(stroke()), 0xFFFFFFFF.toInt())!!
        val openElement = open.elements.single()
        assertFalse(openElement.filled)
        assertEquals(30f, openElement.totalLength, 0.05f)
        assertEquals(0f, open.frameAt(0.5f).single().fillAlpha, 0.001f)

        val closedFilled = RevealPlan.build(
            listOf(stroke(closed = true, fill = true)),
            0xFFFFFFFF.toInt()
        )!!
        val filledElement = closedFilled.elements.single()
        assertTrue(filledElement.filled)
        val window = closedFilled.windows.single()
        val late = closedFilled.frameAt(window.start + (window.end - window.start) * 0.95f).single()
        assertTrue(late.fillAlpha > 0f)
    }

    @Test
    fun degenerateZeroLengthShapeDoesNotCrash() {
        val degenerate = polygon(listOf(10f, 10f, 10f, 10f, 10f, 10f))
        val plan = RevealPlan.build(listOf(degenerate), 0xFFFFFFFF.toInt())
        assertNotNull(plan)
        val mid = plan!!.frameAt(0.5f).single()
        assertTrue(mid.traceFraction == 1f)
        assertFalse(mid.complete)
        assertTrue(plan.frameAt(1f).single().complete)
    }
}
