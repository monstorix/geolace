package io.github.monstorix.geolace.io

import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.InkRenderer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Writes the drawing as SVG shapes plus its point-defined stroke paths. */
object SvgExporter {
    fun export(
        shapes: List<GeoShape>,
        bgColor: Int
    ): String {
        val visible = shapes.filter {
            !it.deleted && (it.shapeType == ShapeType.STROKE || it.points.size >= 2)
        }
        val bounds = GeoMath.bounds(visible)
            ?: io.github.monstorix.geolace.geometry.Bounds(-100f, -100f, 100f, 100f)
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
        sb.append("  <title>Geolace drawing</title>\n")
        sb.append("  <rect x=\"0\" y=\"0\" width=\"").append(fmt(vbW)).append("\" height=\"")
            .append(fmt(vbH)).append("\" fill=\"").append(hex(bgColor)).append("\"/>\n")
        sb.append("  <g transform=\"translate(").append(fmt(pad - bounds.minX)).append(",")
            .append(fmt(pad + bounds.maxY)).append(") scale(1,-1)\">\n")
        for (shape in visible) {
            if (shape.shapeType == ShapeType.STROKE) {
                val stroke = shape.stroke ?: continue
                val closedStroke = InkRules.normalizeClosedFill(stroke)
                val d = InkRenderer.svgPathData(closedStroke).trim()
                if (d.isEmpty()) continue
                val strokeFill =
                    if (InkRules.isFilled(closedStroke)) hex(stroke.style.color) else "none"
                val width = InkRules.clampThickness(stroke.style.thickness)
                sb.append("    <path d=\"").append(d).append("\" fill=\"").append(strokeFill)
                    .append("\" stroke=\"").append(hex(stroke.style.color))
                    .append("\" stroke-width=\"").append(fmt(width))
                    .append("\" stroke-linecap=\"").append(stroke.style.lineCap.key)
                    .append("\" stroke-linejoin=\"").append(stroke.style.lineJoin.key).append("\"/>\n")
                continue
            }
            val fill = hex(shape.color)
            val outlineAttributes = if (shape.fill) {
                " fill=\"$fill\""
            } else {
                " fill=\"none\" stroke=\"$fill\" stroke-width=\"" +
                    fmt(InkRules.clampThickness(shape.outlineThickness)) +
                    "\" stroke-linecap=\"round\" stroke-linejoin=\"round\""
            }
            for (variant in GeoMath.variants(shape)) {
                when (variant.shapeType) {
                    ShapeType.CIRCLE -> {
                        val c = GeoMath.circle(variant) ?: continue
                        sb.append("    <circle cx=\"").append(fmt(c.first)).append("\" cy=\"")
                            .append(fmt(c.second)).append("\" r=\"").append(fmt(c.third))
                            .append("\"").append(outlineAttributes).append("/>\n")
                    }
                    ShapeType.ARC -> {
                        val spec = GeoMath.arcSpec(variant) ?: continue
                        val ax = variant.points[0]
                        val ay = variant.points[1]
                        val bx = variant.points[2]
                        val by = variant.points[3]
                        val sweepFlag = if (spec.sweepDeg >= 0.0) 1 else 0
                        sb.append("    <path d=\"M ").append(fmt(ax)).append(" ").append(fmt(ay))
                            .append(" A ").append(fmt(spec.radius)).append(" ").append(fmt(spec.radius))
                            .append(" 0 0 ").append(sweepFlag).append(" ").append(fmt(bx)).append(" ")
                            .append(fmt(by)).append(" Z\"").append(outlineAttributes)
                            .append("/>\n")
                    }
                    else -> {
                        if (variant.points.size < 6) continue
                        sb.append("    <polygon points=\"")
                        var i = 0
                        while (i + 1 < variant.points.size) {
                            if (i > 0) sb.append(' ')
                            sb.append(fmt(variant.points[i])).append(',').append(fmt(variant.points[i + 1]))
                            i += 2
                        }
                        sb.append("\"").append(outlineAttributes).append("/>\n")
                    }
                }
            }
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
