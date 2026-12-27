package com.geomme.geomre.geometry

/** Material colour tables reused from the original Geomme APK. Values are ARGB ints. */
object Palettes {
    val groupNames = listOf("Red", "Pink", "Purple", "Deep purple", "Indigo", "Blue", "Light blue", "Cyan", "Teal", "Green", "Light green", "Lime", "Yellow", "Amber", "Orange", "Deep orange", "Brown", "Blue grey", "Grey")

    val groups: List<IntArray> = listOf(
        intArrayOf(-5138, -12846, -1074534, -1739917, -1092784, -769226, -1754827, -2937041, -3790808, -4776932),
        intArrayOf(-203540, -476208, -749647, -1023342, -1294214, -1499549, -2614432, -4056997, -5434281, -7860657),
        intArrayOf(-793099, -1982745, -3238952, -4560696, -5552196, -6543440, -7461718, -8708190, -9823334, -11922292),
        intArrayOf(-1185802, -3029783, -5005861, -6982195, -8497214, -10011977, -10603087, -11457112, -12245088, -13558894),
        intArrayOf(-1512714, -3814679, -6313766, -8812853, -10720320, -12627531, -13022805, -13615201, -14142061, -15064194),
        intArrayOf(-1838339, -4464901, -7288071, -10177034, -12409355, -14575885, -14776091, -15108398, -15374912, -15906911),
        intArrayOf(-1968642, -4987396, -8268550, -11549705, -14043402, -16537100, -16540699, -16611119, -16615491, -16689253),
        intArrayOf(-2033670, -5051406, -8331542, -11677471, -14235942, -16728876, -16732991, -16738393, -16743537, -16752540),
        intArrayOf(-2034959, -5054501, -8336444, -11684180, -14244198, -16738680, -16742021, -16746133, -16750244, -16757440),
        intArrayOf(-1509911, -3610935, -5908825, -8271996, -10044566, -11751600, -12345273, -13070788, -13730510, -14983648),
        intArrayOf(-919319, -2298424, -3808859, -5319295, -6501275, -7617718, -8604862, -9920712, -11171025, -13407970),
        intArrayOf(-394265, -985917, -1642852, -2300043, -2825897, -3285959, -4142541, -5262293, -6382300, -8227049),
        intArrayOf(-537, -1596, -2659, -3722, -4520, -5317, -141259, -278483, -415707, -688361),
        intArrayOf(-1823, -4941, -8062, -10929, -13784, -16121, -19712, -24576, -28928, -37120),
        intArrayOf(-3104, -8014, -13184, -18611, -22746, -26624, -291840, -689152, -1086464, -1683200),
        intArrayOf(-267801, -13124, -21615, -30107, -36797, -43230, -765666, -1684967, -2604267, -4246004),
        intArrayOf(-1053719, -2634552, -4412764, -6190977, -7508381, -8825528, -9614271, -10665929, -11652050, -12703965),
        intArrayOf(-1249295, -3155748, -5194043, -7297874, -8875876, -10453621, -11243910, -12232092, -13154481, -14273992),
        intArrayOf(-1, -328966, -657931, -1118482, -2039584, -4342339, -6381922, -9079435, -10395295, -12434878, -14606047, -16777216),
    )

    val defaultColorFilter: BooleanArray = booleanArrayOf(true, true, true, false, false, true, false, false, false, true, false, false, true, false, true, false, false, false, true)

    /** The 12 base hues available on the original colour wheel. */
    val wheelColors: IntArray = intArrayOf(-769226, -43230, -26624, -16121, -5317, -7617718, -11751600, -16738680, -12627531, -10011977, -6543440, -1499549)

    /** The original 12 hue ramps (10 shades each). */
    val hueRamps: List<IntArray> = listOf(
        intArrayOf(-5138, -12846, -1074534, -1739917, -1092784, -769226, -1754827, -2937041, -3790808, -4776932),
        intArrayOf(-267801, -13124, -21615, -30107, -36797, -43230, -765666, -1684967, -2604267, -4246004),
        intArrayOf(-3104, -8014, -13184, -18611, -22746, -26624, -291840, -689152, -1086464, -1683200),
        intArrayOf(-1823, -4941, -8062, -10929, -13784, -16121, -19712, -24576, -28928, -37120),
        intArrayOf(-537, -1596, -2659, -3722, -4520, -5317, -141259, -278483, -415707, -688361),
        intArrayOf(-919319, -2298424, -3808859, -5319295, -6501275, -7617718, -8604862, -9920712, -11171025, -13407970),
        intArrayOf(-1509911, -3610935, -5908825, -8271996, -10044566, -11751600, -12345273, -13070788, -13730510, -14983648),
        intArrayOf(-2034959, -5054501, -8336444, -11684180, -14244198, -16738680, -16742021, -16746133, -16750244, -16757440),
        intArrayOf(-1512714, -3814679, -6313766, -8812853, -10720320, -12627531, -13022805, -13615201, -14142061, -15064194),
        intArrayOf(-1185802, -3029783, -5005861, -6982195, -8497214, -10011977, -10603087, -11457112, -12245088, -13558894),
        intArrayOf(-793099, -1982745, -3238952, -4560696, -5552196, -6543440, -7461718, -8708190, -9823334, -11922292),
        intArrayOf(-203540, -476208, -749647, -1023342, -1294214, -1499549, -2614432, -4056997, -5434281, -7860657),
    )

    val schemeNames = listOf("All colors", "Analogous", "Monochromatic", "Complementary", "Split complementary", "Rectangle", "Triadic", "Square")
    const val DEFAULT_HUE = 0
    const val DEFAULT_SCHEME = 7
    const val DEFAULT_WITH_NEUTRALS = true

    /**
     * Colours currently enabled by the group filter. The original grid only ever showed
     * unique colours; distinguishing again here also protects imported filters.
     */
    fun filteredGroups(filter: List<Boolean>): List<Int> =
        groups.flatMapIndexed { index, colors ->
            if (filter.getOrElse(index) { false }) colors.toList() else emptyList()
        }.distinct()

    /** Scheme colours without duplicates (e.g. Square/Complementary reuse base hues). */
    fun shadeColors(scheme: Int, hue: Int, withNeutrals: Boolean): List<Int> =
        shades(scheme, hue, withNeutrals).distinct()

    fun shades(scheme: Int, hue: Int, withNeutrals: Boolean): List<Int> {
        val base = wheelColors[Math.floorMod(hue, wheelColors.size)]
        val angles: IntArray = when (Math.floorMod(scheme, 8)) {
            0 -> intArrayOf(0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330)
            1 -> intArrayOf(0, 15, 30, -15, -30, 45, -45, 60, -60, 75, -75, 90)
            2 -> IntArray(12) { 0 }
            3 -> intArrayOf(0, 180, 0, 180, 0, 180, 0, 180, 0, 180, 0, 180)
            4 -> intArrayOf(0, 150, 210, 0, 150, 210, 0, 150, 210, 0, 150, 210)
            5 -> intArrayOf(0, 60, 180, 240, 0, 60, 180, 240, 0, 60, 180, 240)
            6 -> intArrayOf(0, 120, 240, 0, 120, 240, 0, 120, 240, 0, 120, 240)
            else -> intArrayOf(0, 90, 180, 270, 0, 90, 180, 270, 0, 90, 180, 270)
        }
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base, hsv)
        val result = ArrayList<Int>(15)
        var i = 0
        for (offset in angles) {
            val h = (hsv[0] + offset + 360f) % 360f
            val value = if (i % 2 == 0) hsv[2] else (hsv[2] * 0.82f).coerceAtLeast(0.25f)
            val sat = if (i % 2 == 0) hsv[1] else (hsv[1] * 0.85f).coerceAtLeast(0.15f)
            result.add(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, value)))
            i++
        }
        if (withNeutrals) {
            for (n in 0..2) result.add(android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, 0.2f + n * 0.3f)))
        }
        return result
    }
}
