package com.geomme.geomre.model

import com.geomme.geomre.geometry.Palettes

object ShapeType {
    const val POLYGON = 0
    const val CIRCLE = 1
    const val ARC = 2
}

object SegmentFlag {
    const val QUARTER_CLOCKWISE = 1
    const val QUARTER_COUNTERCLOCKWISE = -1
    const val HALF_CLOCKWISE = 2
    const val HALF_COUNTERCLOCKWISE = -2
}

const val DEFAULT_BACKGROUND = -1
const val DEFAULT_COLOR = -1499549

data class GeoShape(
    val points: List<Float>,
    val segmentFlag: Int = 0,
    val color: Int = DEFAULT_COLOR,
    val deleted: Boolean = false,
    val shapeType: Int = ShapeType.POLYGON,
    val vertexFormat: Int = 0
)

data class PalettePrefs(
    val hue: Int = Palettes.DEFAULT_HUE,
    val scheme: Int = Palettes.DEFAULT_SCHEME,
    val withNeutrals: Boolean = Palettes.DEFAULT_WITH_NEUTRALS
)

/**
 * In-memory representation of a .gmm file.
 *
 * [center] and [zoom] are in the same coordinate space as shape points ("fine" world units).
 * Legacy files store a coarse camera; the codec normalises those values on read and always
 * writes scale=1 / maxZoom=100000 so that the geometry and camera remain self-consistent.
 */
data class DrawingFile(
    val shapes: List<GeoShape> = emptyList(),
    val bgColor: Int = DEFAULT_BACKGROUND,
    val color: Int = DEFAULT_COLOR,
    val palette: PalettePrefs = PalettePrefs(),
    val colorFilter: List<Boolean> = Palettes.defaultColorFilter.toList(),
    val center: List<Float> = listOf(0f, 0f),
    val zoom: Float = -1f,
    val maxZoom: Float = 100000f,
    val scale: Float = 1f,
    val surfaceChanged: Boolean = true,
    val version: Int = 2
)

fun interface ShapeFilter {
    fun keep(shape: GeoShape): Boolean
}
