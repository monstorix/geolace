package io.github.monstorix.geolace.animation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.ShapeRenderer
import kotlin.math.roundToInt

/**
 * Android Canvas renderer for reveal frames, used by video export. Paths are
 * prepared once for the plan; complete elements go through the same
 * [ShapeRenderer.drawPreparedShape] path as static bitmaps so the last frame
 * matches a normal export.
 */
class RevealFrameRenderer(
    private val plan: RevealPlan,
    val width: Int,
    val height: Int,
    minimumStrokePx: Float = 1.2f
) {
    private val fit = plan.bounds?.let { GeoMath.fitCamera(it, width.toFloat() / height) }
    private val scale: Float = fit?.let { height / (2f * it.third) } ?: 1f
    private val preparedPaths: List<AndroidPath> = plan.elements.map {
        ShapeRenderer.androidPath(it.shape)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val minimumStrokeWorld =
        if (minimumStrokePx.isFinite() && minimumStrokePx > 0f && scale > 0f) {
            minimumStrokePx / scale
        } else {
            0f
        }

    fun render(bitmap: Bitmap, progress: Float) {
        val canvas = Canvas(bitmap)
        draw(canvas, progress)
    }

    fun draw(canvas: Canvas, progress: Float) {
        canvas.drawColor(plan.bgColor)
        val camera = fit ?: return
        if (width <= 0 || height <= 0 || scale <= 0f) return
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, -scale)
        canvas.translate(-camera.first, -camera.second)
        val states = plan.frameAt(progress)
        states.forEachIndexed { index, state ->
            val path = preparedPaths.getOrNull(index) ?: return@forEachIndexed
            if (state.complete) {
                ShapeRenderer.drawPreparedShape(
                    canvas = canvas,
                    shape = state.element.shape,
                    path = path,
                    paint = paint,
                    minimumStrokeWorld = minimumStrokeWorld
                )
            } else {
                drawPartial(canvas, state, path)
            }
        }
        canvas.restore()
    }

    private fun drawPartial(
        canvas: Canvas,
        state: RevealElementState,
        fullPath: AndroidPath
    ) {
        val element = state.element
        val shape = element.shape
        val stroke = shape.stroke
        val isStroke = shape.shapeType == ShapeType.STROKE && stroke != null

        if (element.filled && state.fillAlpha > 0f) {
            val baseColor = if (isStroke) stroke!!.style.color else shape.color
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(baseColor, state.fillAlpha)
            canvas.drawPath(fullPath, paint)
        }
        if (state.traceFraction <= 0f) return
        val tracePath = if (state.traceFraction >= 1f) {
            fullPath
        } else {
            buildTracePath(element, state.traceFraction)
        }
        if (isStroke) {
            val style = stroke!!.style
            paint.style = Paint.Style.STROKE
            paint.color = style.color
            paint.strokeWidth = maxOf(
                InkRules.clampThickness(style.thickness),
                minimumStrokeWorld
            )
            paint.strokeCap = InkRenderer.androidCap(style.lineCap)
            paint.strokeJoin = InkRenderer.androidJoin(style.lineJoin)
            canvas.drawPath(tracePath, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.color = shape.color
            paint.strokeWidth = if (shape.fill) {
                REVEAL_TRACE_PEN_PX / scale
            } else {
                maxOf(InkRules.clampThickness(shape.outlineThickness), minimumStrokeWorld)
            }
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(tracePath, paint)
        }
    }

    private fun buildTracePath(element: RevealElement, fraction: Float): AndroidPath {
        val path = AndroidPath()
        for (points in element.traceSlices(fraction)) {
            if (points.size < 2) continue
            path.moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        }
        return path
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val baseAlpha = (color ushr 24) and 0xFF
        val a = (baseAlpha * alpha.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (a shl 24)
    }
}
