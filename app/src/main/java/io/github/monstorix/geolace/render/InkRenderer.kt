package io.github.monstorix.geolace.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap as ComposeCap
import androidx.compose.ui.graphics.StrokeJoin as ComposeJoin
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.StrokeMath
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle

/**
 * Platform adapters for point-defined strokes. All path rules and bounds come from
 * StrokeMath; this object only converts the same contours to Compose/Android paths
 * and SVG data.
 */
object InkRenderer {
    fun composePath(path: InkPath): ComposePath {
        val compose = ComposePath()
        for (contour in StrokeMath.flat(path)) {
            val points = contour.points
            if (points.isEmpty()) continue
            compose.moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) compose.lineTo(points[i].x, points[i].y)
            if (contour.closed) compose.close()
        }
        return compose
    }

    fun androidPath(path: InkPath): Path {
        val result = Path()
        for (contour in StrokeMath.flat(path)) {
            val points = contour.points
            if (points.isEmpty()) continue
            result.moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) result.lineTo(points[i].x, points[i].y)
            if (contour.closed) result.close()
        }
        return result
    }

    fun composePreview(type: InkSegmentType, pending: List<InkPoint>, style: InkStyle): ComposePath {
        val path = StrokeMath.previewPath(type, pending, style) ?: return ComposePath()
        return composePath(path)
    }

    fun svgPathData(path: InkPath): String = StrokeMath.svgPathData(path)

    fun composeCap(cap: InkLineCap): ComposeCap = when (cap) {
        InkLineCap.BUTT -> ComposeCap.Butt
        InkLineCap.ROUND -> ComposeCap.Round
        InkLineCap.SQUARE -> ComposeCap.Square
    }

    fun composeJoin(join: InkLineJoin): ComposeJoin = when (join) {
        InkLineJoin.MITER -> ComposeJoin.Miter
        InkLineJoin.ROUND -> ComposeJoin.Round
        InkLineJoin.BEVEL -> ComposeJoin.Bevel
    }

    fun androidCap(cap: InkLineCap): Paint.Cap = when (cap) {
        InkLineCap.BUTT -> Paint.Cap.BUTT
        InkLineCap.ROUND -> Paint.Cap.ROUND
        InkLineCap.SQUARE -> Paint.Cap.SQUARE
    }

    fun androidJoin(join: InkLineJoin): Paint.Join = when (join) {
        InkLineJoin.MITER -> Paint.Join.MITER
        InkLineJoin.ROUND -> Paint.Join.ROUND
        InkLineJoin.BEVEL -> Paint.Join.BEVEL
    }

    fun drawAndroid(canvas: Canvas, path: InkPath, minimumStrokeWorld: Float = 0f) {
        if (path.segments.isEmpty()) return
        drawAndroidPath(canvas, androidPath(path), path, minimumStrokeWorld)
    }

    /** Draws a stroke using an already-built Android path (shared by static and animated renderers). */
    fun drawAndroidPath(
        canvas: Canvas,
        androidPath: Path,
        path: InkPath,
        minimumStrokeWorld: Float = 0f
    ) {
        if (path.segments.isEmpty()) return
        val style = path.style
        if (InkRules.isFilled(path)) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                this.style = Paint.Style.FILL
                color = style.color
            }
            canvas.drawPath(androidPath, fillPaint)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            this.style = Paint.Style.STROKE
            color = style.color
            strokeWidth = maxOf(
                InkRules.clampThickness(style.thickness),
                if (minimumStrokeWorld.isFinite() && minimumStrokeWorld > 0f) minimumStrokeWorld else 0f
            )
            strokeCap = androidCap(style.lineCap)
            strokeJoin = androidJoin(style.lineJoin)
        }
        canvas.drawPath(androidPath, strokePaint)
    }

    fun composeColor(color: Int): Color = Color(color)
}
