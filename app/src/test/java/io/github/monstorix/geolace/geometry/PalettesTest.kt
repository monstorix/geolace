package io.github.monstorix.geolace.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PalettesTest {
    @Test
    fun allGroupsContainUniqueColors() {
        val all = Palettes.groups.flatMap { it.toList() }
        assertEquals(104, all.size)
        assertEquals(all.size, all.toSet().size)
        assertEquals(13, Palettes.groupNames.size)
    }

    @Test
    fun defaultFilterHasUniqueColors() {
        val colors = Palettes.filteredGroups(Palettes.defaultColorFilter.toList())
        assertTrue(colors.isNotEmpty())
        assertEquals(colors.size, colors.toSet().size)
        assertEquals(56, colors.size)
    }

    @Test
    fun schemeColorsAreDeduplicatedForEveryCombination() {
        for (scheme in 0 until 8) {
            for (hue in Palettes.wheelColors.indices) {
                for (neutrals in listOf(false, true)) {
                    val colors = Palettes.shadeColors(scheme, hue, neutrals)
                    assertTrue(colors.isNotEmpty())
                    assertEquals(colors.size, colors.toSet().size)
                }
            }
        }
    }

    @Test
    fun tonalScaleProducesDistinctFinalColors() {
        for (hue in 0..360 step 30) {
            val scale = Palettes.tonalScale(hue.toFloat(), 0.8f)
            assertEquals(8, scale.size)
            assertEquals(scale.size, scale.toSet().size)
        }
        assertEquals(2, Palettes.tonalScale(20f, 0.5f, steps = 1).size)
    }

    @Test
    fun fusedPaletteDefaultsToTonesAndKeepsLegacySchemes() {
        assertEquals(Palettes.TONES_SCHEME, Palettes.DEFAULT_SCHEME)
        assertEquals(Palettes.groups[0].toList(), Palettes.schemeColors(Palettes.TONES_SCHEME, 0, true))
        val legacy = Palettes.schemeColors(0, 0, true)
        assertTrue(legacy.isNotEmpty())
        assertTrue(legacy.any { it !in Palettes.groups[0].toList() })
        assertEquals(
            Palettes.groups.last().toList(),
            Palettes.schemeColors(0, Palettes.groups.lastIndex, true)
        )
    }
}
