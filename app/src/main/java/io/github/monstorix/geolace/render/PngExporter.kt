package io.github.monstorix.geolace.render

import android.graphics.Bitmap
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.model.DrawingFrame
import io.github.monstorix.geolace.model.GeoShape
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PngExporter {
    fun bytes(
        shapes: List<GeoShape>,
        bgColor: Int
    ): ByteArray {
        val bounds = GeoMath.bounds(shapes)
        val width: Int
        val height: Int
        val cx: Float
        val cy: Float
        val halfHeight: Float
        if (bounds == null) {
            width = 1024
            height = 1024
            cx = 0f
            cy = 0f
            halfHeight = 100f
        } else {
            val safeW = max(bounds.width, 1f)
            val safeH = max(bounds.height, 1f)
            val aspect = (safeW / safeH).coerceIn(0.25f, 4f)
            width = 1600
            height = (width / aspect).roundToInt().coerceIn(400, 2400)
            val fit = GeoMath.fitCamera(bounds, width.toFloat() / height)
            cx = fit.first
            cy = fit.second
            halfHeight = fit.third
        }
        val bitmap = ShapeRenderer.drawBitmap(shapes, bgColor, width, height, cx, cy, halfHeight)
        return compress(bitmap)
    }

    /** Renders exactly the supplied viewport, used by the 2x camera capture. */
    fun viewportBytes(
        shapes: List<GeoShape>,
        bgColor: Int,
        width: Int,
        height: Int,
        centerX: Float,
        centerY: Float,
        halfHeight: Float,
        minimumStrokePx: Float = 1.2f
    ): ByteArray {
        val bitmap = ShapeRenderer.drawBitmap(
            shapes,
            bgColor,
            width,
            height,
            centerX,
            centerY,
            halfHeight,
            minimumStrokePx
        )
        return compress(bitmap)
    }

    /** Renders an immutable [DrawingFrame]; shared by camera capture and future animation frames. */
    fun frameBytes(frame: DrawingFrame, minimumStrokePx: Float = 1.2f): ByteArray =
        viewportBytes(
            shapes = frame.shapes,
            bgColor = frame.bgColor,
            width = frame.widthPx,
            height = frame.heightPx,
            centerX = frame.centerX,
            centerY = frame.centerY,
            halfHeight = frame.halfHeight,
            minimumStrokePx = minimumStrokePx
        )

    private fun compress(bitmap: Bitmap): ByteArray = try {
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
