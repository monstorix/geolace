package com.geomme.geomre.render

import android.graphics.Bitmap
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.InkState
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PngExporter {
    fun bytes(
        shapes: List<GeoShape>,
        bgColor: Int,
        ink: InkState = InkState()
    ): ByteArray {
        val bounds = GeoMath.union(GeoMath.bounds(shapes), InkRenderer.bounds(ink))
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
        val bitmap = ShapeRenderer.drawBitmap(shapes, bgColor, width, height, cx, cy, halfHeight, ink)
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
        ink: InkState = InkState()
    ): ByteArray {
        val bitmap = ShapeRenderer.drawBitmap(
            shapes,
            bgColor,
            width,
            height,
            centerX,
            centerY,
            halfHeight,
            ink
        )
        return compress(bitmap)
    }

    private fun compress(bitmap: Bitmap): ByteArray = try {
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
