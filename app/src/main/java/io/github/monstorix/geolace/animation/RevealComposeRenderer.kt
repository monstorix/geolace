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

/**
 * Draws one reveal frame in a [DrawScope] using the same prepared shape paths as the
 * static editor/export renderer. The final state delegates to [drawPreparedShape], so
 * progress 1 matches the normal drawing exactly.
 */
fun DrawScope.drawRevealFrame(
    plan: RevealPlan,
    progress: Float,
    prepared: List<ComposeScene.PreparedShape>,
    phase: RevealPhase = RevealPhase.DRAW
) {
    val bounds = plan.bounds ?: return
    if (size.width <= 0f || size.height <= 0f) return
    val aspect = size.width / size.height
    val fit = GeoMath.fitCamera(bounds, aspect)
    val pixelsPerWorld = size.height / (2f * fit.third)
    if (!pixelsPerWorld.isFinite() || pixelsPerWorld <= 0f) return
    val states = plan.statesAt(phase, progress)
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
    val companion = element.companion
    val basePath = if (companion == null) {
        entry.path
    } else {
        buildRevealPath(element.contours.map { it.points }, null)
    }
    val companionPath = companion?.let { comp ->
        buildRevealPath(element.contours.map { it.points }, comp)
    }
    val baseColor = if (isStroke) Color(stroke!!.style.color) else Color(shape.color)

    if (state.erasing) {
        drawForwardErase(
            state = state,
            shape = shape,
            stroke = stroke,
            isStroke = isStroke,
            companion = companion,
            basePath = basePath,
            companionPath = companionPath,
            baseColor = baseColor,
            pixelsPerWorld = pixelsPerWorld
        )
        return
    }

    if (element.filled && state.fillAlpha > 0f) {
        val fillColor = baseColor.copy(
            alpha = (baseColor.alpha * state.fillAlpha.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        )
        drawPath(path = basePath, color = fillColor)
    }
    if (state.traceFraction > 0f) {
        val baseTrace = if (state.traceFraction >= 1f) {
            basePath
        } else {
            buildRevealPath(element.traceSlices(state.traceFraction), null)
        }
        drawTracePath(baseTrace, shape, stroke, isStroke, pixelsPerWorld)
    }
    if (companion != null && companionPath != null) {
        val reveal = element.companionRevealAt(state.progress) ?: return
        if (element.filled && reveal.fillAlpha > 0f) {
            val fillColor = baseColor.copy(
                alpha = (baseColor.alpha * reveal.fillAlpha.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            )
            drawPath(path = companionPath, color = fillColor)
        }
        if (reveal.traceFraction > 0f) {
            val companionTrace = if (reveal.traceFraction >= 1f) {
                companionPath
            } else {
                buildRevealPath(element.traceSlices(reveal.traceFraction), companion)
            }
            drawTracePath(companionTrace, shape, stroke, isStroke, pixelsPerWorld)
        }
    }
}

private fun DrawScope.drawForwardErase(
    state: RevealElementState,
    shape: io.github.monstorix.geolace.model.GeoShape,
    stroke: io.github.monstorix.geolace.model.InkPath?,
    isStroke: Boolean,
    companion: RevealCompanion?,
    basePath: Path,
    companionPath: Path?,
    baseColor: Color,
    pixelsPerWorld: Float
) {
    val erased = state.eraseFraction.coerceIn(0f, 1f)
    if (erased >= 1f) return
    if (state.element.filled) {
        val fillColor = baseColor.copy(
            alpha = (baseColor.alpha * (1f - erased)).coerceIn(0f, 1f)
        )
        if (fillColor.alpha > 0f) {
            drawPath(path = basePath, color = fillColor)
            if (companionPath != null) drawPath(path = companionPath, color = fillColor)
        }
    }
    val slices = state.element.eraseSlices(erased)
    val baseSuffix = buildRevealPath(slices, null)
    drawTracePath(baseSuffix, shape, stroke, isStroke, pixelsPerWorld)
    if (companion != null && companionPath != null) {
        val companionSuffix = buildRevealPath(slices, companion)
        drawTracePath(companionSuffix, shape, stroke, isStroke, pixelsPerWorld)
    }
}

private fun DrawScope.drawTracePath(
    path: Path,
    shape: io.github.monstorix.geolace.model.GeoShape,
    stroke: io.github.monstorix.geolace.model.InkPath?,
    isStroke: Boolean,
    pixelsPerWorld: Float
) {
    if (isStroke && stroke != null) {
        val style = stroke.style
        drawPath(
            path = path,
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
            REVEAL_TRACE_PEN_PX / pixelsPerWorld
        } else {
            InkRules.previewThickness(shape.outlineThickness, pixelsPerWorld)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = width,
                cap = InkRenderer.composeCap(InkLineCap.ROUND),
                join = InkRenderer.composeJoin(InkLineJoin.ROUND)
            )
        )
    }
}

private fun buildRevealPath(
    contours: List<List<RevealPoint>>,
    companion: RevealCompanion?
): Path {
    val path = Path()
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

/** Stable bounds aspect helper for sizing the preview canvas. */
internal fun revealAspect(plan: RevealPlan): Float {
    val bounds = plan.bounds ?: return 1f
    val width = bounds.width
    val height = bounds.height
    if (width <= 0f || height <= 0f) return 1f
    return (width / height).coerceIn(0.2f, 5f)
}
