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

    fun sizeForAspect(aspect: Float): AnimationVideoSize {
        val safe = if (aspect.isFinite() && aspect > 0f) aspect else 1f
        var width: Float
        var height: Float
        if (safe >= 1f) {
            height = SHORT_SIDE.toFloat()
            width = height * safe
            if (width > MAX_LONG_SIDE) {
                width = MAX_LONG_SIDE.toFloat()
                height = width / safe
            }
        } else {
            width = SHORT_SIDE.toFloat()
            height = width / safe
            if (height > MAX_LONG_SIDE) {
                height = MAX_LONG_SIDE.toFloat()
                width = height * safe
            }
        }
        return AnimationVideoSize(even(width), even(height))
    }

    fun sizeFor(bounds: Bounds): AnimationVideoSize =
        sizeForAspect(bounds.width.coerceAtLeast(1f) / bounds.height.coerceAtLeast(1f))

    fun sizeFor(bounds: Bounds, aspectPreset: AnimationAspect): AnimationVideoSize =
        aspectPreset.aspect?.let(::sizeForAspect) ?: sizeFor(bounds)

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
