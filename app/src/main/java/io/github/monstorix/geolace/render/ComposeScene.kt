package io.github.monstorix.geolace.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.monstorix.geolace.geometry.Bounds
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.ShapeType

/**
 * Shared Compose drawing pipeline for editor canvases, read-only previews, thumbnails
 * and future animation frames. Paths and bounds are prepared once per shape list so
 * pan, zoom and selection redraws do not rebuild immutable geometry every frame.
 */
object ComposeScene {
    data class PreparedShape(
        val shape: GeoShape,
        val bounds: Bounds?,
        val path: Path
    )

    fun prepareShape(shape: GeoShape): PreparedShape = PreparedShape(
        shape = shape,
        bounds = GeoMath.bounds(listOf(shape)),
        path = ShapeRenderer.composePath(shape)
    )

    fun prepare(shapes: List<GeoShape>): List<PreparedShape> = shapes.map(::prepareShape)
}

/** Draws one [prepared] shape in the current world transform. */
fun DrawScope.drawPreparedShape(
    entry: ComposeScene.PreparedShape,
    pixelsPerWorld: Float
) {
    val shape = entry.shape
    if (shape.deleted) return
    val path = entry.path
    val stroke = shape.stroke
    if (shape.shapeType == ShapeType.STROKE && stroke != null) {
        val style = stroke.style
        val color = Color(style.color)
        if (InkRules.isFilled(stroke)) drawPath(path, color)
        drawPath(
            path,
            color,
            style = Stroke(
                width = InkRules.previewThickness(style.thickness, pixelsPerWorld),
                cap = InkRenderer.composeCap(style.lineCap),
                join = InkRenderer.composeJoin(style.lineJoin)
            )
        )
    } else {
        val color = Color(shape.color)
        if (shape.fill) {
            drawPath(path, color)
        } else {
            drawPath(
                path,
                color,
                style = Stroke(
                    width = InkRules.previewThickness(shape.outlineThickness, pixelsPerWorld),
                    cap = InkRenderer.composeCap(InkLineCap.ROUND),
                    join = InkRenderer.composeJoin(InkLineJoin.ROUND)
                )
            )
        }
    }
}

/** Draws [prepared] shapes in the current world transform. */
fun DrawScope.drawPreparedShapes(
    prepared: List<ComposeScene.PreparedShape>,
    pixelsPerWorld: Float
) {
    prepared.forEach { entry ->
        drawPreparedShape(entry, pixelsPerWorld)
    }
}
