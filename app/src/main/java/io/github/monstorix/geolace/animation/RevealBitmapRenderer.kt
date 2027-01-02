package io.github.monstorix.geolace.animation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkPath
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
    minimumStrokePx: Float = 1.2f,
    private val backgroundColor: Int = plan.bgColor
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

    fun render(bitmap: Bitmap, progress: Float, phase: RevealPhase = RevealPhase.DRAW) {
        val canvas = Canvas(bitmap)
        draw(canvas, progress, phase)
    }

    fun draw(canvas: Canvas, progress: Float, phase: RevealPhase = RevealPhase.DRAW) {
        canvas.drawColor(backgroundColor)
        val camera = fit ?: return
        if (width <= 0 || height <= 0 || scale <= 0f) return
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, -scale)
        canvas.translate(-camera.first, -camera.second)
        val states = plan.statesAt(phase, progress)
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
        val companion = element.companion
        val basePath = if (companion == null) {
            fullPath
        } else {
            buildContourPath(element.contours.map { it.points }, null)
        }
        val companionPath = companion?.let {
            buildContourPath(element.contours.map { it.points }, it)
        }
        if (state.erasing) {
            drawForwardErase(canvas, state, basePath, companionPath)
            return
        }

        val baseColor = if (isStroke) stroke!!.style.color else shape.color
        if (element.filled && state.fillAlpha > 0f) {
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(baseColor, state.fillAlpha)
            canvas.drawPath(basePath, paint)
        }
        if (state.traceFraction > 0f) {
            val baseTrace = if (state.traceFraction >= 1f) {
                basePath
            } else {
                buildContourPath(element.traceSlices(state.traceFraction), null)
            }
            drawTracePath(canvas, baseTrace, shape, stroke, isStroke)
        }
        if (companion != null && companionPath != null) {
            val reveal = element.companionRevealAt(state.progress) ?: return
            if (element.filled && reveal.fillAlpha > 0f) {
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(baseColor, reveal.fillAlpha)
                canvas.drawPath(companionPath, paint)
            }
            if (reveal.traceFraction > 0f) {
                val companionTrace = if (reveal.traceFraction >= 1f) {
                    companionPath
                } else {
                    buildContourPath(element.traceSlices(reveal.traceFraction), companion)
                }
                drawTracePath(canvas, companionTrace, shape, stroke, isStroke)
            }
        }
    }

    private fun drawForwardErase(
        canvas: Canvas,
        state: RevealElementState,
        basePath: AndroidPath,
        companionPath: AndroidPath?
    ) {
        val element = state.element
        val shape = element.shape
        val stroke = shape.stroke
        val isStroke = shape.shapeType == ShapeType.STROKE && stroke != null
        val erased = state.eraseFraction.coerceIn(0f, 1f)
        if (erased >= 1f) return
        if (element.filled) {
            val baseColor = if (isStroke) stroke!!.style.color else shape.color
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(baseColor, 1f - erased)
            canvas.drawPath(basePath, paint)
            if (companionPath != null) canvas.drawPath(companionPath, paint)
        }
        val slices = element.eraseSlices(erased)
        val baseSuffix = buildContourPath(slices, null)
        drawTracePath(canvas, baseSuffix, shape, stroke, isStroke)
        if (element.companion != null && companionPath != null) {
            val companionSuffix = buildContourPath(slices, element.companion)
            drawTracePath(canvas, companionSuffix, shape, stroke, isStroke)
        }
    }

    private fun drawTracePath(
        canvas: Canvas,
        path: AndroidPath,
        shape: GeoShape,
        stroke: InkPath?,
        isStroke: Boolean
    ) {
        if (isStroke && stroke != null) {
            val style = stroke.style
            paint.style = Paint.Style.STROKE
            paint.color = style.color
            paint.strokeWidth = maxOf(
                InkRules.clampThickness(style.thickness),
                minimumStrokeWorld
            )
            paint.strokeCap = InkRenderer.androidCap(style.lineCap)
            paint.strokeJoin = InkRenderer.androidJoin(style.lineJoin)
            canvas.drawPath(path, paint)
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
            canvas.drawPath(path, paint)
        }
    }

    private fun buildContourPath(
        contours: List<List<RevealPoint>>,
        companion: RevealCompanion?
    ): AndroidPath {
        val path = AndroidPath()
        for (points in contours) {
            if (points.size < 2) continue
            val first = if (companion == null) points[0] else {
                transformCompanionPoint(points[0], companion.spec)
            }
            path.moveTo(first.x, first.y)
            for (i in 1 until points.size) {
                val point = if (companion == null) points[i] else {
                    transformCompanionPoint(points[i], companion.spec)
                }
                path.lineTo(point.x, point.y)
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
