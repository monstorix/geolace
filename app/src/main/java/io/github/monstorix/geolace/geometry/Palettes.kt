package io.github.monstorix.geolace.geometry

/**
 * Geolace's colour library.
 *
 * Twelve hue families are generated procedurally from hand-picked hue anchors so the
 * palette stays compact in source while still offering light-to-deep shades. A graphite
 * ramp supplies neutral drawing colours.
 */
object Palettes {
    private data class Family(val name: String, val hue: Float, val saturation: Float, val value: Float)

    private val families = listOf(
        Family("Coral", 8f, 0.78f, 0.98f),
        Family("Rose", 338f, 0.70f, 0.96f),
        Family("Orchid", 300f, 0.60f, 0.96f),
        Family("Violet", 266f, 0.58f, 0.96f),
        Family("Indigo", 232f, 0.62f, 0.96f),
        Family("Ocean", 205f, 0.70f, 0.96f),
        Family("Sky", 190f, 0.66f, 0.97f),
        Family("Lagoon", 174f, 0.64f, 0.94f),
        Family("Jade", 148f, 0.60f, 0.92f),
        Family("Fern", 118f, 0.56f, 0.90f),
        Family("Gold", 44f, 0.76f, 0.98f),
        Family("Apricot", 27f, 0.78f, 0.98f)
    )

    private const val SHADES_PER_FAMILY = 8
    private const val NEUTRAL_SHADES = 8

    val groupNames: List<String> = families.map { it.name } + "Graphite"

    val groups: List<IntArray> = families.map { family ->
        IntArray(SHADES_PER_FAMILY) { index ->
            val t = index / (SHADES_PER_FAMILY - 1f)
            val saturation = family.saturation * (0.28f + 0.72f * t)
            val value = family.value - 0.66f * t
            hsvToArgb(family.hue, saturation.coerceIn(0f, 1f), value.coerceIn(0.08f, 1f))
        }
    } + listOf(
        IntArray(NEUTRAL_SHADES) { index ->
            val value = 0.97f - 0.85f * (index / (NEUTRAL_SHADES - 1f))
            hsvToArgb(210f, 0.035f, value.coerceIn(0.08f, 1f))
        }
    )

    val defaultColorFilter: BooleanArray = BooleanArray(groupNames.size) { index ->
        index in setOf(0, 2, 5, 7, 8, 10, 12)
    }

    /** Vivid anchors for the hue wheel, one per family. */
    val wheelColors: IntArray = IntArray(families.size) { index ->
        val family = families[index]
        hsvToArgb(family.hue, (family.saturation * 0.88f).coerceIn(0f, 1f), (family.value * 0.92f).coerceIn(0.1f, 1f))
    }

    /**
     * A light-to-deep tonal ramp for the custom colour picker. It keeps the
     * chosen hue while varying saturation and brightness like a Material tonal
     * palette, so every swatch in the result is an applicable final colour.
     */
    fun tonalScale(hue: Float, saturation: Float, steps: Int = 8): List<Int> {
        val count = steps.coerceAtLeast(2)
        return List(count) { index ->
            val t = index / (count - 1f)
            val sat = (saturation * (0.45f + 0.55f * t)).coerceIn(0f, 1f)
            val value = (0.14f + 0.84f * t).coerceIn(0f, 1f)
            hsvToArgb(hue, sat, value)
        }
    }

    /** The hue families' shade ramps (the graphite ramp is excluded). */
    val hueRamps: List<IntArray> = groups.dropLast(1)

    val schemeNames = listOf(
        "Open hues",
        "Analogous",
        "Monochrome",
        "Complement",
        "Split complement",
        "Rectangle",
        "Triad",
        "Square"
    )
    const val DEFAULT_HUE = 0
    /** The family's own tonal ramp, used as the default standard-palette view. */
    const val TONES_SCHEME = 8
    const val DEFAULT_SCHEME = TONES_SCHEME
    const val DEFAULT_WITH_NEUTRALS = true

    /** Colours currently enabled by the group filter, without duplicates. */
    fun filteredGroups(filter: List<Boolean>): List<Int> =
        groups.flatMapIndexed { index, colors ->
            if (filter.getOrElse(index) { false }) colors.toList() else emptyList()
        }.distinct()

    /** Scheme colours without duplicates (some schemes repeat base hues by design). */
    fun shadeColors(scheme: Int, hue: Int, withNeutrals: Boolean): List<Int> =
        shades(scheme, hue, withNeutrals).distinct()

    /**
     * Fused palette colours: scheme 8 shows the selected family's tonal ramp,
     * while 0..7 preserve the old hue-scheme generator.
     */
    fun schemeColors(scheme: Int, hue: Int, withNeutrals: Boolean): List<Int> {
        val familyIndex = Math.floorMod(hue, groups.size)
        if (scheme == TONES_SCHEME || familyIndex == groups.lastIndex) {
            return groups[familyIndex].toList()
        }
        return shadeColors(scheme, hue, withNeutrals)
    }

    fun shades(scheme: Int, hue: Int, withNeutrals: Boolean): List<Int> {
        val familyIndex = Math.floorMod(hue, wheelColors.size)
        val family = families[familyIndex]
        val baseHue = family.hue
        val baseSat = (family.saturation * 0.88f).coerceIn(0f, 1f)
        val baseValue = (family.value * 0.92f).coerceIn(0.1f, 1f)
        val angles: IntArray = when (Math.floorMod(scheme, 8)) {
            0 -> IntArray(12) { it * 30 }
            1 -> intArrayOf(0, 15, 30, -15, -30, 45, -45, 60, -60, 75, -75, 90)
            2 -> IntArray(12) { 0 }
            3 -> intArrayOf(0, 180, 0, 180, 0, 180, 0, 180, 0, 180, 0, 180)
            4 -> intArrayOf(0, 150, 210, 0, 150, 210, 0, 150, 210, 0, 150, 210)
            5 -> intArrayOf(0, 60, 180, 240, 0, 60, 180, 240, 0, 60, 180, 240)
            6 -> intArrayOf(0, 120, 240, 0, 120, 240, 0, 120, 240, 0, 120, 240)
            else -> intArrayOf(0, 90, 180, 270, 0, 90, 180, 270, 0, 90, 180, 270)
        }
        val result = ArrayList<Int>(15)
        var i = 0
        for (offset in angles) {
            val h = (baseHue + offset + 360f) % 360f
            val value = if (i % 2 == 0) baseValue else (baseValue * 0.82f).coerceAtLeast(0.25f)
            val sat = if (i % 2 == 0) baseSat else (baseSat * 0.85f).coerceAtLeast(0.15f)
            result.add(hsvToArgb(h, sat, value))
            i++
        }
        if (withNeutrals) {
            for (n in 0..2) {
                result.add(hsvToArgb(0f, 0f, 0.2f + n * 0.3f))
            }
        }
        return result
    }

    /** Pure-Kotlin HSV to opaque ARGB, so palette generation works outside Android. */
    private fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f / 60f
        val sector = h.toInt()
        val f = h - sector
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val p = v * (1f - s)
        val q = v * (1f - s * f)
        val t = v * (1f - s * (1f - f))
        val r: Float
        val g: Float
        val b: Float
        when (sector) {
            0 -> { r = v; g = t; b = p }
            1 -> { r = q; g = v; b = p }
            2 -> { r = p; g = v; b = t }
            3 -> { r = p; g = q; b = v }
            4 -> { r = t; g = p; b = v }
            else -> { r = v; g = p; b = q }
        }
        fun channel(x: Float): Int = (x.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
