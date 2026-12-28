package io.github.monstorix.geolace

import androidx.compose.ui.graphics.Color
import io.github.monstorix.geolace.ui.CanvasContrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasContrastTest {
    private fun composite(background: Color, foreground: Color): Color = Color(
        red = background.red * (1f - foreground.alpha) + foreground.red * foreground.alpha,
        green = background.green * (1f - foreground.alpha) + foreground.green * foreground.alpha,
        blue = background.blue * (1f - foreground.alpha) + foreground.blue * foreground.alpha,
        alpha = 1f
    )

    @Test
    fun wcagLuminanceAndContrastMatchReferenceValues() {
        assertEquals(1f, CanvasContrast.relativeLuminance(Color.White), 0.001f)
        assertEquals(0f, CanvasContrast.relativeLuminance(Color.Black), 0.001f)
        assertEquals(21f, CanvasContrast.contrastRatio(Color.White, Color.Black), 0.05f)
    }

    @Test
    fun adaptiveMarkerKeepsReadableContrastOnEveryBackground() {
        val backgrounds = listOf(
            Color(0xFF808080), Color(0xFF607D8B), Color.White, Color.Black,
            Color(0xFFFFEB3B), Color(0xFF00C853), Color(0xFF7B1FA2), Color(0xFFB0BEC5)
        )
        for (background in backgrounds) {
            val marker = CanvasContrast.adaptiveColor(background, targetContrast = 3f, minAlpha = 0.4f)
            assertTrue("alpha must stay at or above the floor", marker.alpha >= 0.4f)
            val visible = composite(background, marker)
            val ratio = CanvasContrast.contrastRatio(background, visible)
            assertTrue("contrast $ratio too low on $background", ratio >= 2.98f)

            val strong = CanvasContrast.adaptiveColor(background, targetContrast = 4.5f, minAlpha = 0.45f)
            assertTrue("alpha must stay at or above the floor", strong.alpha >= 0.45f)
            val strongVisible = composite(background, strong)
            val strongRatio = CanvasContrast.contrastRatio(background, strongVisible)
            assertTrue("strong contrast $strongRatio too low on $background", strongRatio >= 4.45f)
        }
    }
}
