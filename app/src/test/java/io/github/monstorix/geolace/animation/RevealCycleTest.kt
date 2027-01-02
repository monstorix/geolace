package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealCycleTest {
    @Test
    fun noneAndForwardHaveSingleDrawPhaseWithDifferentLooping() {
        val none = RevealCycle(3000L, AnimationLoopMode.NONE)
        val forward = RevealCycle(3000L, AnimationLoopMode.FORWARD)
        assertEquals(listOf(RevealPhase.DRAW), none.phases)
        assertEquals(listOf(RevealPhase.DRAW), forward.phases)
        assertEquals(3000L, none.totalDurationMs)
        assertEquals(3000L, forward.totalDurationMs)
        assertFalse(none.isLooping())
        assertTrue(forward.isLooping())
        assertEquals(1f, none.sampleAt(3000L).phaseProgress, 0.0001f)
        assertEquals(0f, forward.sampleLooped(3000L).phaseProgress, 0.0001f)
    }

    @Test
    fun pingPongAlternatesForwardAndReverse() {
        val cycle = RevealCycle(2000L, AnimationLoopMode.PING_PONG)
        assertEquals(listOf(RevealPhase.DRAW, RevealPhase.REVERSE), cycle.phases)
        assertEquals(4000L, cycle.totalDurationMs)
        val first = cycle.sampleAt(0L)
        assertEquals(RevealPhase.DRAW, first.phase)
        assertEquals(0f, first.phaseProgress, 0.0001f)
        val quarter = cycle.sampleAt(1000L)
        assertEquals(RevealPhase.DRAW, quarter.phase)
        assertEquals(0.5f, quarter.phaseProgress, 0.001f)
        val boundary = cycle.sampleAt(2000L)
        assertEquals(RevealPhase.REVERSE, boundary.phase)
        assertEquals(0f, boundary.phaseProgress, 0.0001f)
        val threeQuarter = cycle.sampleAt(3000L)
        assertEquals(RevealPhase.REVERSE, threeQuarter.phase)
        assertEquals(0.5f, threeQuarter.phaseProgress, 0.001f)
        val end = cycle.sampleAt(4000L)
        assertEquals(RevealPhase.REVERSE, end.phase)
        assertEquals(1f, end.phaseProgress, 0.0001f)
        assertEquals(RevealPhase.DRAW, cycle.sampleLooped(4000L).phase)
        assertEquals(0f, cycle.sampleLooped(4000L).phaseProgress, 0.0001f)
    }

    @Test
    fun pingPongReversePhaseRendersDescendingTimeline() {
        val plan = RevealPlan.build(
            listOf(
                GeoShape(
                    points = listOf(0f, 0f, 80f, 0f, 80f, 60f),
                    shapeType = ShapeType.POLYGON,
                    color = 0xFF2E7D6E.toInt(),
                    fill = true
                )
            ),
            0xFFFFFFFF.toInt()
        )!!
        val cycle = RevealCycle(2000L, AnimationLoopMode.PING_PONG)
        val reverseStart = cycle.sampleAt(2000L)
        assertEquals(RevealPhase.REVERSE, reverseStart.phase)
        val fullExpected = plan.frameAt(1f)
        val fullActual = plan.statesAt(reverseStart.phase, reverseStart.phaseProgress)
        assertEquals(fullExpected.map { it.complete }, fullActual.map { it.complete })

        val reverseQuarter = cycle.sampleAt(2500L)
        val expected = plan.frameAt(0.75f)
        val actual = plan.statesAt(reverseQuarter.phase, reverseQuarter.phaseProgress)
        assertEquals(expected.map { it.traceFraction }, actual.map { it.traceFraction })
        assertEquals(expected.map { it.fillAlpha }, actual.map { it.fillAlpha })

        val reverseEnd = cycle.sampleAt(4000L)
        val emptyActual = plan.statesAt(reverseEnd.phase, reverseEnd.phaseProgress)
        assertEquals(0f, emptyActual.single().traceFraction, 0.0001f)
        assertEquals(0f, emptyActual.single().fillAlpha, 0.0001f)
    }

    @Test
    fun forwardEraseDrawsThenErasesInForwardPhase() {
        val cycle = RevealCycle(1500L, AnimationLoopMode.FORWARD_ERASE)
        assertEquals(listOf(RevealPhase.DRAW, RevealPhase.ERASE), cycle.phases)
        assertEquals(3000L, cycle.totalDurationMs)
        val drawEnd = cycle.sampleAt(1500L)
        assertEquals(RevealPhase.ERASE, drawEnd.phase)
        assertEquals(0f, drawEnd.phaseProgress, 0.0001f)
        val eraseMid = cycle.sampleAt(2250L)
        assertEquals(RevealPhase.ERASE, eraseMid.phase)
        assertEquals(0.5f, eraseMid.phaseProgress, 0.001f)
        assertEquals(0.5f, eraseMid.phaseProgress, 0.001f)
        val eraseEnd = cycle.sampleAt(3000L)
        assertEquals(RevealPhase.ERASE, eraseEnd.phase)
        assertEquals(1f, eraseEnd.phaseProgress, 0.0001f)
        assertEquals(0f, cycle.sampleLooped(3000L).phaseProgress, 0.0001f)
    }
}
