package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.geometry.Bounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationVideoConfigTest {
    @Test
    fun sizesKeepShortSide720AndCapLongSide1280WithEvenDimensions() {
        assertEquals(AnimationVideoSize(1280, 720), AnimationVideoConfig.sizeForAspect(16f / 9f))
        assertEquals(AnimationVideoSize(720, 720), AnimationVideoConfig.sizeForAspect(1f))
        assertEquals(AnimationVideoSize(720, 1280), AnimationVideoConfig.sizeForAspect(9f / 16f))
        assertEquals(AnimationVideoSize(960, 720), AnimationVideoConfig.sizeForAspect(4f / 3f))
        assertEquals(AnimationVideoSize(1280, 320), AnimationVideoConfig.sizeForAspect(4f))
        assertEquals(AnimationVideoSize(320, 1280), AnimationVideoConfig.sizeForAspect(0.25f))
    }

    @Test
    fun oddAspectStillProducesEvenDimensions() {
        val size = AnimationVideoConfig.sizeForAspect(1.7777f)
        assertEquals(0, size.width % 2)
        assertEquals(0, size.height % 2)
        assertTrue(size.width <= AnimationVideoConfig.MAX_LONG_SIDE)
        assertTrue(size.height <= AnimationVideoConfig.MAX_LONG_SIDE)
    }

    @Test
    fun boundsAndInvalidAspectFallbackSafely() {
        val size = AnimationVideoConfig.sizeFor(Bounds(0f, 0f, 300f, 100f))
        assertEquals(AnimationVideoSize(1280, 426), size)
        assertEquals(AnimationVideoSize(720, 720), AnimationVideoConfig.sizeForAspect(Float.NaN))
        assertEquals(AnimationVideoSize(720, 720), AnimationVideoConfig.sizeForAspect(0f))
        assertEquals(AnimationVideoSize(720, 720), AnimationVideoConfig.sizeForAspect(-3f))
    }

    @Test
    fun aspectPresetsOverrideBoundsAspectForExport() {
        val wideBounds = Bounds(0f, 0f, 300f, 100f)
        assertEquals(AnimationVideoSize(1280, 720), AnimationVideoConfig.sizeFor(wideBounds, AnimationAspect.LANDSCAPE))
        assertEquals(AnimationVideoSize(720, 720), AnimationVideoConfig.sizeFor(wideBounds, AnimationAspect.SQUARE))
        assertEquals(AnimationVideoSize(720, 1280), AnimationVideoConfig.sizeFor(wideBounds, AnimationAspect.PORTRAIT))
        assertEquals(AnimationVideoSize(1280, 426), AnimationVideoConfig.sizeFor(wideBounds, AnimationAspect.ORIGINAL))
    }

    @Test
    fun qualityPresetScalesShortSideAndLongCap() {
        val bounds = Bounds(0f, 0f, 160f, 90f)
        assertEquals(
            AnimationVideoSize(1280, 720),
            AnimationVideoConfig.sizeFor(bounds, AnimationAspect.ORIGINAL, AnimationVideoQuality.HD_720)
        )
        assertEquals(
            AnimationVideoSize(1920, 1080),
            AnimationVideoConfig.sizeFor(bounds, AnimationAspect.ORIGINAL, AnimationVideoQuality.FHD_1080)
        )
        assertEquals(
            AnimationVideoSize(1080, 1080),
            AnimationVideoConfig.sizeFor(bounds, AnimationAspect.SQUARE, AnimationVideoQuality.FHD_1080)
        )
        assertEquals(
            AnimationVideoSize(1080, 1920),
            AnimationVideoConfig.sizeFor(bounds, AnimationAspect.PORTRAIT, AnimationVideoQuality.FHD_1080)
        )
        assertEquals(60, AnimationVideoConfig.frameCount(1000L, 60))
    }

    @Test
    fun frameCountAndProgressCoverStartAndCompleteEnd() {
        assertEquals(90, AnimationVideoConfig.frameCount(3000L))
        assertEquals(45, AnimationVideoConfig.frameCount(1500L))
        assertEquals(240, AnimationVideoConfig.frameCount(8000L))
        assertEquals(1, AnimationVideoConfig.frameCount(0L))
        assertEquals(0f, AnimationVideoConfig.progressAt(0, 90), 0.0001f)
        assertEquals(1f, AnimationVideoConfig.progressAt(89, 90), 0.0001f)
        assertEquals(1f, AnimationVideoConfig.progressAt(0, 1), 0.0001f)
        val mid = AnimationVideoConfig.progressAt(30, 90)
        assertTrue(mid > 0.33f && mid < 0.35f)
    }
}
