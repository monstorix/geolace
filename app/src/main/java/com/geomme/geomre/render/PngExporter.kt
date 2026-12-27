package com.geomme.geomre.render

import android.graphics.Bitmap
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.model.GeoShape
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PngExporter {
    fun bytes(shapes: List<GeoShape>, bgColor: Int): ByteArray {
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
        return try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
