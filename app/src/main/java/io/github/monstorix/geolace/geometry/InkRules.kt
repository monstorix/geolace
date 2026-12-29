package io.github.monstorix.geolace.geometry

import io.github.monstorix.geolace.model.DEFAULT_INK_THICKNESS
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure rules for point-defined stroke paths. A stroke is a peer of filled shapes:
 * its vertices live on the same world lattice as polygon/circle/arc points.
 */
object InkRules {
    val BEZIER_VERTEX_COUNTS = setOf(3, 5, 7, 9)
    const val MAX_INK_THICKNESS = 200_000f
    const val MIN_THICKNESS_LIMIT = 100f
    const val MIN_PREVIEW_STROKE_PX = 1.2f

    fun isValidSegment(segment: InkSegment): Boolean {
        val vertices = segment.vertices
        return when (segment.type) {
            InkSegmentType.CLOSE -> vertices.isEmpty()
            InkSegmentType.BEZIER -> vertices.size in BEZIER_VERTEX_COUNTS && vertices.all(::isFinite)
            else -> vertices.size >= segment.type.minVertices && vertices.all(::isFinite)
        }
    }

    fun isValidPath(path: InkPath): Boolean =
        path.segments.isNotEmpty() && path.segments.all(::isValidSegment) &&
            path.segments.any { it.type != InkSegmentType.CLOSE }

    /** Whether pending vertices form a complete segment of [type]. */
    fun canCommit(type: InkSegmentType, pending: List<InkPoint>): Boolean = when (type) {
        InkSegmentType.CLOSE -> pending.isEmpty()
        InkSegmentType.BEZIER -> pending.size in BEZIER_VERTEX_COUNTS && pending.all(::isFinite)
        else -> pending.size >= type.minVertices && pending.all(::isFinite)
    }

    /**
     * Build a one-segment path; returns null when pending points do not form a valid segment.
     * Open paths never carry a fill; a closed path preserves the caller's fill choice so
     * closed outlines and closed filled regions use the same point tool.
     */
    fun makePath(
        type: InkSegmentType,
        pending: List<InkPoint>,
        style: InkStyle,
        closed: Boolean = false
    ): InkPath? {
        if (!canCommit(type, pending)) return null
        if (type == InkSegmentType.CLOSE) return null
        val segment = InkSegment(type, pending.toList())
        if (!isValidSegment(segment)) return null
        val segments = if (closed) {
            listOf(segment, InkSegment(InkSegmentType.CLOSE, emptyList()))
        } else {
            listOf(segment)
        }
        return InkPath(segments, style.copy(fill = closed && style.fill))
    }

    /** Build a multi-segment path (used by samples and migration). */
    fun makePath(segments: List<InkSegment>, style: InkStyle): InkPath? {
        val path = InkPath(segments.toList(), style)
        return if (isValidPath(path)) normalizeClosedFill(path) else null
    }

    /** A path is closed when it contains a CLOSE segment. */
    fun isClosed(path: InkPath): Boolean =
        path.segments.any { it.type == InkSegmentType.CLOSE }

    /** A closed path is filled only when its style asks for fill. */
    fun isFilled(path: InkPath): Boolean = path.style.fill && isClosed(path)

    /**
     * Legacy repair: older v5 files could carry `fill: true` on an open path. Add the
     * missing CLOSE segment during migration so those drawings keep their previous
     * filled appearance. Closed paths keep their explicit fill flag, which allows both
     * filled regions and closed wireframes.
     */
    fun normalizeClosedFill(path: InkPath): InkPath {
        val closed = isClosed(path)
        val segments = if (path.style.fill && !closed) {
            path.segments + InkSegment(InkSegmentType.CLOSE, emptyList())
        } else {
            path.segments
        }
        return InkPath(segments, path.style)
    }

    /** Mirror across the world origin axes; bits: 1 = X, 2 = Y. */
    fun mirrorPoint(point: InkPoint, mirrorStyle: Int): InkPoint = InkPoint(
        x = if (mirrorStyle and 1 != 0) -point.x else point.x,
        y = if (mirrorStyle and 2 != 0) -point.y else point.y
    )

    /** Base path plus exactly one mirrored copy for mirror styles 1..3, matching Dotgrid. */
    fun variants(mirrorStyle: Int): List<Int> =
        if (mirrorStyle in 1..3) listOf(0, mirrorStyle) else listOf(0)

    /** Snap a world point to the shared lattice. */
    fun snap(x: Float, y: Float, spacing: Float): InkPoint {
        val grid = if (spacing.isFinite() && spacing > 0f) spacing else 15f
        return InkPoint(
            x = (x / grid).roundToInt() * grid,
            y = (y / grid).roundToInt() * grid
        )
    }

    fun clampThickness(thickness: Float): Float =
        if (thickness.isFinite() && thickness > 0f) {
            thickness.coerceIn(1f, MAX_INK_THICKNESS)
        } else {
            DEFAULT_INK_THICKNESS
        }

    /**
     * Largest width worth exposing for a viewport. Wide strokes stay practical when
     * zoomed far out, while a typical view still starts with the familiar 100 limit.
     */
    fun thicknessLimit(halfHeight: Float): Float {
        val safeHalf = if (halfHeight.isFinite() && halfHeight > 0f) halfHeight else 100f
        return maxOf(MIN_THICKNESS_LIMIT, 2f * safeHalf).coerceAtMost(MAX_INK_THICKNESS)
    }

    /**
     * World-space stroke width used for on-screen previews. It is identical to the
     * stored thickness except for very thin (or far-zoomed-out) strokes, which keep
     * a minimum [minimumPx] so they do not vanish from the screen.
     */
    fun previewThickness(
        thickness: Float,
        pixelsPerWorld: Float,
        minimumPx: Float = MIN_PREVIEW_STROKE_PX
    ): Float {
        val clamped = clampThickness(thickness)
        if (!pixelsPerWorld.isFinite() || pixelsPerWorld <= 0f ||
            !minimumPx.isFinite() || minimumPx <= 0f
        ) return clamped
        return maxOf(clamped, minimumPx / pixelsPerWorld)
    }

    private fun isFinite(point: InkPoint): Boolean = point.x.isFinite() && point.y.isFinite()

    fun samePoint(a: InkPoint, b: InkPoint, epsilon: Float = 1e-3f): Boolean =
        abs(a.x - b.x) <= epsilon && abs(a.y - b.y) <= epsilon
}
