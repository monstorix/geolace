package io.github.monstorix.geolace.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path as ComposePath
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Builds drawable paths for a [GeoShape]. X is right, Y is up (world coordinates). */
object ShapeRenderer {
    private const val ARC_SEGMENTS = 48
    private const val MAX_BITMAP_DIMENSION = 8192
    private const val MAX_BITMAP_PIXELS = 24_000_000L

    /**
     * Keeps the requested aspect ratio while staying inside bitmap limits.
     * A 2x viewport capture on a typical 1440x3200 phone fits at full size.
     */
    internal fun fittedSize(width: Int, height: Int): Pair<Int, Int> {
        val w0 = width.coerceAtLeast(1)
        val h0 = height.coerceAtLeast(1)
        var scale = 1.0
        if (w0 > MAX_BITMAP_DIMENSION) scale = minOf(scale, MAX_BITMAP_DIMENSION / w0.toDouble())
        if (h0 > MAX_BITMAP_DIMENSION) scale = minOf(scale, MAX_BITMAP_DIMENSION / h0.toDouble())
        val pixels = w0.toDouble() * h0
        if (pixels * scale * scale > MAX_BITMAP_PIXELS) {
            scale = minOf(scale, sqrt(MAX_BITMAP_PIXELS / pixels))
        }
        val w = (w0 * scale).roundToInt().coerceIn(1, MAX_BITMAP_DIMENSION)
        val h = (h0 * scale).roundToInt().coerceIn(1, MAX_BITMAP_DIMENSION)
        return w to h
    }

    fun androidPath(shape: GeoShape): AndroidPath {
        val path = AndroidPath()
        if (shape.shapeType == ShapeType.STROKE) {
            return shape.stroke?.let { InkRenderer.androidPath(it) } ?: path
        }
        for (variant in GeoMath.variants(shape)) {
            when (variant.shapeType) {
                ShapeType.CIRCLE -> {
                    val c = GeoMath.circle(variant) ?: continue
                    path.addCircle(c.first, c.second, c.third, AndroidPath.Direction.CW)
                }
                ShapeType.ARC -> {
                    val spec = GeoMath.arcSpec(variant) ?: continue
                    val pts = GeoMath.arcPoints(spec, ARC_SEGMENTS)
                    if (pts.isEmpty()) continue
                    path.moveTo(pts[0].first, pts[0].second)
                    for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                    // Original renderer fills circular segments (chord + arc).
                    path.close()
                }
                else -> {
                    val pts = GeoMath.points(variant)
                    if (pts.size < 3) continue
                    path.moveTo(pts[0].first, pts[0].second)
                    for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                    path.close()
                }
            }
        }
        return path
    }

    fun composePath(shape: GeoShape): ComposePath {
        val path = ComposePath()
        if (shape.shapeType == ShapeType.STROKE) {
            return shape.stroke?.let { InkRenderer.composePath(it) } ?: path
        }
        for (variant in GeoMath.variants(shape)) {
            when (variant.shapeType) {
                ShapeType.CIRCLE -> {
                    val c = GeoMath.circle(variant) ?: continue
                    path.addOval(Rect(c.first - c.third, c.second - c.third, c.first + c.third, c.second + c.third))
                }
                ShapeType.ARC -> {
                    val spec = GeoMath.arcSpec(variant) ?: continue
                    val pts = GeoMath.arcPoints(spec, ARC_SEGMENTS)
                    if (pts.isEmpty()) continue
                    path.moveTo(pts[0].first, pts[0].second)
                    for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                    path.close()
                }
                else -> {
                    val pts = GeoMath.points(variant)
                    if (pts.size < 3) continue
                    path.moveTo(pts[0].first, pts[0].second)
                    for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                    path.close()
                }
            }
        }
        return path
    }

    fun drawBitmap(
        shapes: List<GeoShape>,
        bgColor: Int,
        width: Int,
        height: Int,
        centerX: Float,
        centerY: Float,
        halfHeight: Float,
        minimumStrokePx: Float = 0f
    ): Bitmap {
        val (w, h) = fittedSize(width, height)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)
        val safeHalf = if (halfHeight > 0f) halfHeight else 100f
        val scale = h / (2f * safeHalf)
        canvas.save()
        canvas.translate(w / 2f, h / 2f)
        canvas.scale(scale, -scale)
        canvas.translate(-centerX, -centerY)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.FILL
        }
        val minimumStrokeWorld = if (
            minimumStrokePx.isFinite() && minimumStrokePx > 0f && scale > 0f
        ) minimumStrokePx / scale else 0f
        for (shape in shapes) {
            if (shape.deleted) continue
            drawPreparedShape(canvas, shape, androidPath(shape), paint, minimumStrokeWorld)
        }
        canvas.restore()
        return bitmap
    }

    /**
     * Draws one shape with a pre-built path. Shared by static bitmap export and
     * animation frames so the final animation frame matches the static drawing.
     */
    fun drawPreparedShape(
        canvas: Canvas,
        shape: GeoShape,
        path: AndroidPath,
        paint: Paint,
        minimumStrokeWorld: Float = 0f
    ) {
        if (shape.deleted) return
        if (shape.shapeType == ShapeType.STROKE) {
            shape.stroke?.let {
                InkRenderer.drawAndroidPath(canvas, path, it, minimumStrokeWorld)
            }
            return
        }
        paint.color = shape.color
        if (shape.fill) {
            paint.style = Paint.Style.FILL
            canvas.drawPath(path, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = maxOf(
                InkRules.clampThickness(shape.outlineThickness),
                minimumStrokeWorld
            )
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(path, paint)
        }
    }
}
