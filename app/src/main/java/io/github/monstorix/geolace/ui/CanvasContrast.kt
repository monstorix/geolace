package io.github.monstorix.geolace.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * WCAG contrast helpers for canvas overlays such as lattice dots and vertex markers.
 * Overlays pick a higher-contrast ink (white or black) and binary-search the lowest
 * alpha that still keeps [targetContrast] above the paint underneath.
 */
object CanvasContrast {
    private fun linear(channel: Float): Float =
        if (channel <= 0.04045f) {
            channel / 12.92f
        } else {
            ((channel + 0.055f) / 1.055f).pow(2.4f)
        }

    fun relativeLuminance(color: Color): Float =
        0.2126f * linear(color.red) +
            0.7152f * linear(color.green) +
            0.0722f * linear(color.blue)

    fun contrastRatio(first: Color, second: Color): Float {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
    }

    private fun blend(background: Color, foreground: Color, alpha: Float): Color = Color(
        red = background.red * (1f - alpha) + foreground.red * alpha,
        green = background.green * (1f - alpha) + foreground.green * alpha,
        blue = background.blue * (1f - alpha) + foreground.blue * alpha,
        alpha = 1f
    )

    fun adaptiveColor(
        background: Color,
        targetContrast: Float = 3f,
        minAlpha: Float = 0.35f
    ): Color {
        val bg = background.copy(alpha = 1f)
        val white = Color.White
        val black = Color.Black
        val base = if (contrastRatio(bg, white) >= contrastRatio(bg, black)) white else black
        // The canvas quantizes the packed alpha channel, so aim slightly above the
        // requested ratio to keep the rendered marker at or above the WCAG target.
        val usableTarget = (targetContrast.coerceAtLeast(1f) + 0.05f)
        val maximum = contrastRatio(bg, base)
        if (maximum < usableTarget) return base.copy(alpha = 1f)
        var low = 0f
        var high = 1f
        repeat(16) {
            val mid = (low + high) / 2f
            if (contrastRatio(bg, blend(bg, base, mid)) >= usableTarget) high = mid else low = mid
        }
        return base.copy(alpha = high.coerceIn(minAlpha.coerceIn(0f, 1f), 1f))
    }
}
