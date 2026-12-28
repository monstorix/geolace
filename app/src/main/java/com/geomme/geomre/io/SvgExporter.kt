package com.geomme.geomre.io

import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.InkState
import com.geomme.geomre.model.ShapeType
import com.geomme.geomre.render.InkRenderer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Writes the drawing as an SVG, including filled shapes and freehand ink strokes. */
object SvgExporter {
    fun export(
        shapes: List<GeoShape>,
        bgColor: Int,
        ink: InkState = InkState()
    ): String {
        val visible = shapes.filter { !it.deleted && it.points.size >= 2 }
        val bounds = GeoMath.union(GeoMath.bounds(visible), InkRenderer.bounds(ink))
            ?: com.geomme.geomre.geometry.Bounds(-100f, -100f, 100f, 100f)
        val pad = max(max(bounds.width, bounds.height) * 0.08f, 1f)
        val vbW = bounds.width + 2f * pad
        val vbH = bounds.height + 2f * pad
        val sb = StringBuilder(visible.size * 96 + 256)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append(
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " +
                fmt(vbW) + " " + fmt(vbH) + "\" width=\"" + fmt(vbW) + "\" height=\"" +
                fmt(vbH) + "\">\n"
        )
        sb.append("  <title>GeommeRE drawing</title>\n")
        sb.append("  <rect x=\"0\" y=\"0\" width=\"").append(fmt(vbW)).append("\" height=\"")
            .append(fmt(vbH)).append("\" fill=\"").append(hex(bgColor)).append("\"/>\n")
        sb.append("  <g transform=\"translate(").append(fmt(pad - bounds.minX)).append(",")
            .append(fmt(pad + bounds.maxY)).append(") scale(1,-1)\">\n")
        for (shape in visible) {
            val fill = hex(shape.color)
            when (shape.shapeType) {
                ShapeType.CIRCLE -> {
                    val c = GeoMath.circle(shape) ?: continue
                    sb.append("    <circle cx=\"").append(fmt(c.first)).append("\" cy=\"")
                        .append(fmt(c.second)).append("\" r=\"").append(fmt(c.third))
                        .append("\" fill=\"").append(fill).append("\"/>\n")
                }
                ShapeType.ARC -> {
                    val spec = GeoMath.arcSpec(shape) ?: continue
                    val ax = shape.points[0]
                    val ay = shape.points[1]
                    val bx = shape.points[2]
                    val by = shape.points[3]
                    val sweepFlag = if (spec.sweepDeg >= 0.0) 1 else 0
                    sb.append("    <path d=\"M ").append(fmt(ax)).append(" ").append(fmt(ay))
                        .append(" A ").append(fmt(spec.radius)).append(" ").append(fmt(spec.radius))
                        .append(" 0 0 ").append(sweepFlag).append(" ").append(fmt(bx)).append(" ")
                        .append(fmt(by)).append(" Z\" fill=\"").append(fill)
                        .append("\"/>\n")
                }
                else -> {
                    if (shape.points.size < 6) continue
                    sb.append("    <polygon points=\"")
                    var i = 0
                    while (i + 1 < shape.points.size) {
                        if (i > 0) sb.append(' ')
                        sb.append(fmt(shape.points[i])).append(',').append(fmt(shape.points[i + 1]))
                        i += 2
                    }
                    sb.append("\" fill=\"").append(fill).append("\"/>\n")
                }
            }
        }
        for (stroke in ink.strokes) {
            if (stroke.points.size < 4 || stroke.points.size % 2 != 0) continue
            val variants = InkRenderer.pointVariants(stroke, ink.mirror)
            if (variants.isEmpty()) continue
            val d = StringBuilder()
            variants.forEach { pts ->
                if (d.isNotEmpty()) d.append(' ')
                d.append("M ").append(fmt(pts[0])).append(' ').append(fmt(pts[1]))
                var i = 2
                while (i + 1 < pts.size) {
                    d.append(" L ").append(fmt(pts[i])).append(' ').append(fmt(pts[i + 1]))
                    i += 2
                }
                if (stroke.closed) d.append(" Z")
            }
            val width = if (stroke.thickness.isFinite() && stroke.thickness > 0f) stroke.thickness else 5f
            sb.append("    <path d=\"").append(d).append("\" fill=\"none\" stroke=\"")
                .append(hex(stroke.color)).append("\" stroke-width=\"").append(fmt(width))
                .append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>\n")
        }
        sb.append("  </g>\n</svg>\n")
        return sb.toString()
    }

    private fun fmt(v: Float): String {
        if (v.isNaN() || v.isInfinite()) return "0"
        val s = String.format(Locale.US, "%.2f", v)
        return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
    }

    private fun hex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
}
