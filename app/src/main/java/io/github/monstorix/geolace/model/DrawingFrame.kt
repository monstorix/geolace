package io.github.monstorix.geolace.model

/**
 * Immutable description of one rendered viewport frame.
 *
 * The editor draws live state and the camera capture renders a single frame; future
 * animation or timeline export can interpolate shapes and feed a sequence of these
 * frames to the same renderer without touching the editor state holder.
 */
data class DrawingFrame(
    val shapes: List<GeoShape>,
    val bgColor: Int,
    val widthPx: Int,
    val heightPx: Int,
    val centerX: Float,
    val centerY: Float,
    val halfHeight: Float
) {
    val pixelsPerWorld: Float
        get() {
            val safeHeight = heightPx.coerceAtLeast(1)
            val safeHalf = if (halfHeight > 0f) halfHeight else 100f
            return safeHeight / (2f * safeHalf)
        }
}
