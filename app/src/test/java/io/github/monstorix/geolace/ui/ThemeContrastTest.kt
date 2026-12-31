package io.github.monstorix.geolace.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun assertContrast(
        label: String,
        foreground: Color,
        background: Color,
        minimum: Float = 4.5f
    ) {
        val ratio = CanvasContrast.contrastRatio(foreground, background)
        assertTrue(
            "$label contrast $ratio is below $minimum",
            ratio >= minimum
        )
    }

    private fun assertScheme(name: String, scheme: ColorScheme) {
        assertContrast("$name onBackground/background", scheme.onBackground, scheme.background)
        assertContrast("$name onSurface/surface", scheme.onSurface, scheme.surface)
        assertContrast("$name primary/surface", scheme.primary, scheme.surface)
        assertContrast("$name onPrimary/primary", scheme.onPrimary, scheme.primary)
        assertContrast("$name secondary/surface", scheme.secondary, scheme.surface)
        assertContrast("$name onSecondary/secondary", scheme.onSecondary, scheme.secondary)
        assertContrast("$name tertiary/surface", scheme.tertiary, scheme.surface)
        assertContrast("$name onTertiary/tertiary", scheme.onTertiary, scheme.tertiary)
        assertContrast(
            "$name onPrimaryContainer/primaryContainer",
            scheme.onPrimaryContainer,
            scheme.primaryContainer
        )
        assertContrast(
            "$name onSecondaryContainer/secondaryContainer",
            scheme.onSecondaryContainer,
            scheme.secondaryContainer
        )
        assertContrast(
            "$name onTertiaryContainer/tertiaryContainer",
            scheme.onTertiaryContainer,
            scheme.tertiaryContainer
        )
        assertContrast(
            "$name onSurfaceVariant/surfaceVariant",
            scheme.onSurfaceVariant,
            scheme.surfaceVariant
        )
        assertContrast(
            "$name onSurfaceVariant/surfaceContainerHigh",
            scheme.onSurfaceVariant,
            scheme.surfaceContainerHigh
        )
        assertContrast("$name outline/surface", scheme.outline, scheme.surface, 3f)
    }

    @Test
    fun brandSchemesMeetTextAndControlContrastTargets() {
        assertScheme("light", LightColors)
        assertScheme("dark", DarkColors)
    }

    @Test
    fun adaptiveCanvasOverlaysMeetNonTextContrast() {
        val backgrounds = listOf(
            Color.White,
            Color.Black,
            Color(0xFF607D8B),
            Color(0xFFE5A63A),
            Color(0xFF284B63)
        )
        backgrounds.forEach { background ->
            val overlay = CanvasContrast.adaptiveColor(background, targetContrast = 3f)
            val blended = Color(
                red = background.red * (1f - overlay.alpha) + overlay.red * overlay.alpha,
                green = background.green * (1f - overlay.alpha) + overlay.green * overlay.alpha,
                blue = background.blue * (1f - overlay.alpha) + overlay.blue * overlay.alpha,
                alpha = 1f
            )
            assertContrast(
                "adaptive overlay on $background",
                blended,
                background,
                3f
            )
        }
    }
}
