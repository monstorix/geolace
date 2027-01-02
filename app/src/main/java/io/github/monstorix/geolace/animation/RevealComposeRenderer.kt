package io.github.monstorix.geolace.animation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.ComposeScene
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.drawPreparedShape

private const val TRACE_PEN_PX = 2.5f
private const val MIN_CONTOUR_LENGTH = 0.0001f

/**
 * Draws one reveal frame in a [DrawScope] using the same prepared shape paths as the
 * static editor/export renderer. The final state delegates to [drawPreparedShape], so
 * progress 1 matches the normal drawing exactly.
 */
fun DrawScope.drawRevealFrame(
    plan: RevealPlan,
    progress: Float,
    prepared: List<ComposeScene.PreparedShape>
) {
    val bounds = plan.bounds ?: return
    if (size.width <= 0f || size.height <= 0f) return
    val aspect = size.width / size.height
    val fit = GeoMath.fitCamera(bounds, aspect)
    val pixelsPerWorld = size.height / (2f * fit.third)
    if (!pixelsPerWorld.isFinite() || pixelsPerWorld <= 0f) return
    val states = plan.frameAt(progress)
    translate(left = size.width / 2f, top = size.height / 2f) {
        scale(scaleX = pixelsPerWorld, scaleY = -pixelsPerWorld, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            translate(left = -fit.first, top = -fit.second) {
                states.forEachIndexed { index, state ->
                    val entry = prepared.getOrNull(index) ?: return@forEachIndexed
                    if (state.complete) {
                        drawPreparedShape(entry, pixelsPerWorld)
                    } else {
                        drawRevealElement(state, entry, pixelsPerWorld)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawRevealElement(
    state: RevealElementState,
    entry: ComposeScene.PreparedShape,
    pixelsPerWorld: Float
) {
    val element = state.element
    val shape = element.shape
    val stroke = shape.stroke
    val isStroke = shape.shapeType == ShapeType.STROKE && stroke != null

    if (element.filled && state.fillAlpha > 0f) {
        val baseColor = if (isStroke) Color(stroke!!.style.color) else Color(shape.color)
        drawPath(
            path = entry.path,
            color = baseColor.copy(
                alpha = (baseColor.alpha * state.fillAlpha.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            )
        )
    }
    if (state.traceFraction <= 0f) return
    val tracePath = if (state.traceFraction >= 1f) {
        entry.path
    } else {
        buildTracePath(element, state.traceFraction)
    }

    if (isStroke) {
        val style = stroke!!.style
        drawPath(
            path = tracePath,
            color = Color(style.color),
            style = Stroke(
                width = InkRules.previewThickness(style.thickness, pixelsPerWorld),
                cap = InkRenderer.composeCap(style.lineCap),
                join = InkRenderer.composeJoin(style.lineJoin)
            )
        )
    } else {
        val color = Color(shape.color)
        val width = if (shape.fill) {
            TRACE_PEN_PX / pixelsPerWorld
        } else {
            InkRules.previewThickness(shape.outlineThickness, pixelsPerWorld)
        }
        drawPath(
            path = tracePath,
            color = color,
            style = Stroke(
                width = width,
                cap = InkRenderer.composeCap(InkLineCap.ROUND),
                join = InkRenderer.composeJoin(InkLineJoin.ROUND)
            )
        )
    }
}

private fun buildTracePath(element: RevealElement, fraction: Float): Path {
    val path = Path()
    if (element.totalLength <= MIN_CONTOUR_LENGTH) return path
    var remaining = element.totalLength * fraction.coerceIn(0f, 1f)
    for (contour in element.contours) {
        if (remaining <= 0f) break
        if (contour.length <= MIN_CONTOUR_LENGTH) continue
        val take = if (remaining >= contour.length) 1f else remaining / contour.length
        val points = contour.slice(take)
        if (points.size >= 2) {
            path.moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        }
        remaining -= contour.length
    }
    return path
}

/** Stable bounds aspect helper for sizing the preview canvas. */
internal fun revealAspect(plan: RevealPlan): Float {
    val bounds = plan.bounds ?: return 1f
    val width = bounds.width
    val height = bounds.height
    if (width <= 0f || height <= 0f) return 1f
    return (width / height).coerceIn(0.2f, 5f)
}
