package io.github.monstorix.geolace.geometry

import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.InkPoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure math shared by filled geometry and point strokes for generated companion
 * transforms. Mirroring is applied first across the world axes, then rotation around
 * the world origin, uniform scale, and finally translation.
 */
object GeneratorMath {
    private const val EPS = 1e-4f

    fun transformPoint(point: InkPoint, spec: GeneratorSpec): InkPoint {
        val (x, y) = transformPoint(point.x, point.y, spec)
        return InkPoint(x, y)
    }

    fun transformPoint(x: Float, y: Float, spec: GeneratorSpec): Pair<Float, Float> {
        val normalized = spec.normalized()
        val mirroredX = if (normalized.mirrorStyle and 1 != 0) -x else x
        val mirroredY = if (normalized.mirrorStyle and 2 != 0) -y else y
        val radians = Math.toRadians(normalized.rotation.toDouble())
        val cos = cos(radians).toFloat()
        val sin = sin(radians).toFloat()
        val rotatedX = mirroredX * cos - mirroredY * sin
        val rotatedY = mirroredX * sin + mirroredY * cos
        return (rotatedX * normalized.scale + normalized.offsetX) to
            (rotatedY * normalized.scale + normalized.offsetY)
    }

    fun isOrthogonalRotation(rotation: Float): Boolean {
        val normalized = GeneratorSpec.normalizeRotation(rotation)
        val remainder = normalized % 90f
        return remainder < EPS || 90f - remainder < EPS
    }

    fun swapsAxes(rotation: Float): Boolean {
        val quarterTurns = (GeneratorSpec.normalizeRotation(rotation) / 90f).roundToInt() % 2
        return abs(quarterTurns) == 1
    }

    /** A single-axis mirror reverses orientation; a two-axis mirror keeps it. */
    fun flipsOrientation(mirrorStyle: Int): Boolean = mirrorStyle == 1 || mirrorStyle == 2
}
