package com.geomme.geomre.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path as ComposePath
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.ShapeType

/** Builds drawable paths for a [GeoShape]. X is right, Y is up (world coordinates). */
object ShapeRenderer {
    private const val ARC_SEGMENTS = 48

    fun androidPath(shape: GeoShape): AndroidPath {
        val path = AndroidPath()
        when (shape.shapeType) {
            ShapeType.CIRCLE -> {
                val c = GeoMath.circle(shape) ?: return path
                path.addCircle(c.first, c.second, c.third, AndroidPath.Direction.CW)
            }
            ShapeType.ARC -> {
                val spec = GeoMath.arcSpec(shape) ?: return path
                val pts = GeoMath.arcPoints(spec, ARC_SEGMENTS)
                if (pts.isEmpty()) return path
                path.moveTo(pts[0].first, pts[0].second)
                for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                // Original renderer fills circular sectors (centre + arc).
                path.lineTo(spec.centerX, spec.centerY)
                path.close()
            }
            else -> {
                val pts = GeoMath.points(shape)
                if (pts.size < 3) return path
                path.moveTo(pts[0].first, pts[0].second)
                for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                path.close()
            }
        }
        return path
    }

    fun composePath(shape: GeoShape): ComposePath {
        val path = ComposePath()
        when (shape.shapeType) {
            ShapeType.CIRCLE -> {
                val c = GeoMath.circle(shape) ?: return path
                path.addOval(Rect(c.first - c.third, c.second - c.third, c.first + c.third, c.second + c.third))
            }
            ShapeType.ARC -> {
                val spec = GeoMath.arcSpec(shape) ?: return path
                val pts = GeoMath.arcPoints(spec, ARC_SEGMENTS)
                if (pts.isEmpty()) return path
                path.moveTo(pts[0].first, pts[0].second)
                for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                path.lineTo(spec.centerX, spec.centerY)
                path.close()
            }
            else -> {
                val pts = GeoMath.points(shape)
                if (pts.size < 3) return path
                path.moveTo(pts[0].first, pts[0].second)
                for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                path.close()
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
        halfHeight: Float
    ): Bitmap {
        val w = width.coerceIn(1, 4096)
        val h = height.coerceIn(1, 4096)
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
        for (shape in shapes) {
            if (shape.deleted) continue
            paint.color = shape.color
            canvas.drawPath(androidPath(shape), paint)
        }
        canvas.restore()
        return bitmap
    }
}
