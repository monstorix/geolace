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

/** A freehand polyline. Points are interleaved x/y pairs in fine world units. */
data class InkStroke(
    val points: List<Float> = emptyList(),
    val color: Int = DEFAULT_COLOR,
    val thickness: Float = 5f,
    val closed: Boolean = false
)

/** Freehand layer plus optional mirror copy axes. Bit 0 mirrors X, bit 1 mirrors Y. */
data class InkState(
    val strokes: List<InkStroke> = emptyList(),
    val mirror: Int = 0
) {
    companion object {
        const val MIRROR_NONE = 0
        const val MIRROR_X = 1
        const val MIRROR_Y = 2
        const val MIRROR_XY = 3
    }
}

/**
 * In-memory representation of a .gmm file.
 *
 * [center] and [zoom] are in the same coordinate space as shape points ("fine" world units).
 * Files are written in version 3, which keeps the version 2 shape/palette fields and adds an
 * [ink] layer. Older files without ink decode with an empty layer.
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
    val version: Int = 3,
    val ink: InkState = InkState()
)

fun interface ShapeFilter {
    fun keep(shape: GeoShape): Boolean
}
