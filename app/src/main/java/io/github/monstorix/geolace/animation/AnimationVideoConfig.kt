package io.github.monstorix.geolace.animation

import io.github.monstorix.geolace.geometry.Bounds
import kotlin.math.roundToInt

data class AnimationVideoSize(val width: Int, val height: Int)

/**
 * Pure video sizing/frame math shared by the exporter and JVM tests.
 * Defaults: 720px short side, long side capped at 1280px, 30 fps, even dimensions.
 */
object AnimationVideoConfig {
    const val FPS = 30
    const val SHORT_SIDE = 720
    const val MAX_LONG_SIDE = 1280

    fun sizeForAspect(
        aspect: Float,
        quality: AnimationVideoQuality = AnimationVideoQuality.HD_720
    ): AnimationVideoSize {
        val safe = if (aspect.isFinite() && aspect > 0f) aspect else 1f
        val shortSide = quality.shortSide.toFloat()
        val maxLong = quality.maxLongSide.toFloat()
        var width: Float
        var height: Float
        if (safe >= 1f) {
            height = shortSide
            width = height * safe
            if (width > maxLong) {
                width = maxLong
                height = width / safe
            }
        } else {
            width = shortSide
            height = width / safe
            if (height > maxLong) {
                height = maxLong
                width = height * safe
            }
        }
        return AnimationVideoSize(even(width), even(height))
    }

    fun sizeFor(
        bounds: Bounds,
        aspectPreset: AnimationAspect = AnimationAspect.ORIGINAL,
        quality: AnimationVideoQuality = AnimationVideoQuality.HD_720
    ): AnimationVideoSize {
        val aspect = aspectPreset.aspect
            ?: (bounds.width.coerceAtLeast(1f) / bounds.height.coerceAtLeast(1f))
        return sizeForAspect(aspect, quality)
    }

    fun frameCount(durationMs: Long, fps: Int = FPS): Int =
        ((durationMs.coerceAtLeast(1L) * fps) / 1000.0).roundToInt().coerceAtLeast(1)

    /** Progress for a 0-based frame index; the last frame is always complete (1f). */
    fun progressAt(frameIndex: Int, frameCount: Int): Float =
        if (frameCount <= 1) 1f else (frameIndex.toFloat() / (frameCount - 1).toFloat()).coerceIn(0f, 1f)

    private fun even(value: Float): Int {
        val rounded = value.roundToInt().coerceAtLeast(2)
        return if (rounded % 2 == 0) rounded else (rounded - 1).coerceAtLeast(2)
    }
}
