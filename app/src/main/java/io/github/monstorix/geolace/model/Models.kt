package io.github.monstorix.geolace.model

import io.github.monstorix.geolace.geometry.Palettes

object ShapeType {
    const val POLYGON = 0
    const val CIRCLE = 1
    const val ARC = 2

    /** A point-defined stroke path. It shares the drawing's world lattice with filled shapes. */
    const val STROKE = 3
}

object SegmentFlag {
    const val QUARTER_CLOCKWISE = 1
    const val QUARTER_COUNTERCLOCKWISE = -1
    const val HALF_CLOCKWISE = 2
    const val HALF_COUNTERCLOCKWISE = -2
}

const val DEFAULT_BACKGROUND = -1
const val DEFAULT_COLOR = -1499549

/**
 * A single object in the drawing's world space.
 *
 * Filled shapes use [points] (polygon/circle/arc). [ShapeType.STROKE] objects carry
 * their point-defined path in [stroke]; both kinds live in the same list, share the
 * same lattice and take part in the same pick/erase/undo/reorder flow.
 */
data class GeoShape(
    val points: List<Float> = emptyList(),
    val segmentFlag: Int = 0,
    val color: Int = DEFAULT_COLOR,
    val deleted: Boolean = false,
    val shapeType: Int = ShapeType.POLYGON,
    val vertexFormat: Int = 0,
    val stroke: InkPath? = null,
    /** For filled geometry: 0 none, 1 mirror X, 2 mirror Y, 3 mirror both axes. */
    val mirrorStyle: Int = 0,
    /** Point-built geometry is filled by default; false draws its outline only. */
    val fill: Boolean = true,
    /** Outline width for unfilled geometry, shared with the point-stroke width control. */
    val outlineThickness: Float = DEFAULT_INK_THICKNESS
)

data class PalettePrefs(
    val hue: Int = Palettes.DEFAULT_HUE,
    val scheme: Int = Palettes.DEFAULT_SCHEME,
    val withNeutrals: Boolean = Palettes.DEFAULT_WITH_NEUTRALS
)

/** Path primitives shared by the point-based stroke tool (line, arcs, curve, close). */
enum class InkSegmentType(val key: String, val minVertices: Int) {
    LINE("line", 2),
    ARC_C("arc_c", 2),
    ARC_R("arc_r", 2),
    ARC_C_FULL("arc_c_full", 2),
    ARC_R_FULL("arc_r_full", 2),
    BEZIER("bezier", 3),
    CLOSE("close", 0);

    companion object {
        fun fromKey(key: String): InkSegmentType? = entries.firstOrNull { it.key == key }
    }
}

enum class InkLineCap(val key: String) {
    BUTT("butt"),
    ROUND("round"),
    SQUARE("square");

    companion object {
        fun fromKey(key: String): InkLineCap? = entries.firstOrNull { it.key == key }
    }
}

enum class InkLineJoin(val key: String) {
    MITER("miter"),
    ROUND("round"),
    BEVEL("bevel");

    companion object {
        fun fromKey(key: String): InkLineJoin? = entries.firstOrNull { it.key == key }
    }
}

/** A point in the drawing's world coordinate space (X right, Y up), on the shared lattice. */
data class InkPoint(val x: Float = 0f, val y: Float = 0f)

/** One point-defined path segment; its vertices live on the drawing's shared lattice. */
data class InkSegment(
    val type: InkSegmentType = InkSegmentType.LINE,
    val vertices: List<InkPoint> = emptyList()
)

/** Stroke and fill style for one point-defined stroke object. */
data class InkStyle(
    val thickness: Float = DEFAULT_INK_THICKNESS,
    val lineCap: InkLineCap = InkLineCap.ROUND,
    val lineJoin: InkLineJoin = InkLineJoin.ROUND,
    val color: Int = DEFAULT_COLOR,
    val fill: Boolean = false,
    val mirrorStyle: Int = 0
) {
    companion object {
        const val MIRROR_NONE = 0
        const val MIRROR_X = 1
        const val MIRROR_Y = 2
        const val MIRROR_XY = 3
    }
}

/** One stroke object: a list of typed segments rendered with a single shared style. */
data class InkPath(
    val segments: List<InkSegment> = emptyList(),
    val style: InkStyle = InkStyle()
)

/** Lattice base unit in world space. The visible grid is always a multiple of this value. */
const val DEFAULT_INK_GRID = 15f
const val DEFAULT_INK_THICKNESS = 15f
const val DEFAULT_INK_WIDTH = 600f
const val DEFAULT_INK_HEIGHT = 300f
const val INK_LAYER_COUNT = 3
val INK_LAYER_COLORS: IntArray = intArrayOf(
    0xFF284B63.toInt(),
    0xFFC8862D.toInt(),
    0xFF2E6B63.toInt()
)

/**
 * In-memory representation of a .gmm file.
 *
 * [center] and [zoom] are in the same coordinate space as shape points ("fine" world units).
 * Version 5 puts stroke objects into [shapes] as [ShapeType.STROKE] entries, so filled
 * geometry and point-defined line work share one list, one lattice and one editing model.
 * Older files still decode: version 2 geometry, version 4 board/layer ink (converted to
 * world-space stroke shapes), while the removed version 3 freehand ink is ignored.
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
    val version: Int = 5
)

fun interface ShapeFilter {
    fun keep(shape: GeoShape): Boolean
}
