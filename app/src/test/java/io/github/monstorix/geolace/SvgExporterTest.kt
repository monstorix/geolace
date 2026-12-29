package io.github.monstorix.geolace

import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.io.SvgExporter
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.SegmentFlag
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

class SvgExporterTest {
    @Test
    fun exportsWellFormedSvgWithAllShapeTypes() {
        val shapes = listOf(
            GeoShape(
                points = listOf(0f, 0f, 10f, 0f),
                shapeType = ShapeType.CIRCLE,
                vertexFormat = 1,
                color = 0xFF0000
            ),
            GeoShape(
                points = listOf(10f, 0f, 0f, 10f),
                segmentFlag = SegmentFlag.QUARTER_CLOCKWISE,
                shapeType = ShapeType.ARC,
                vertexFormat = 1,
                color = 0x00FF00
            ),
            GeoShape(
                points = listOf(0f, 0f, 20f, 0f, 20f, 20f),
                shapeType = ShapeType.POLYGON,
                color = 0x0000FF
            )
        )
        val svg = SvgExporter.export(shapes, 0xFF112233.toInt())
        assertTrue(svg.contains("<circle"))
        assertTrue(svg.contains("<path"))
        assertTrue(svg.contains("<polygon"))
        assertTrue(svg.contains("fill=\"#112233\""))
        assertTrue(svg.contains("scale(1,-1)"))
        assertTrue(svg.contains("fill=\"#0000FF\""))
        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        builder.parse(InputSource(StringReader(svg)))
    }

    @Test
    fun exportsShippedSample() {
        val local = File("src/main/res/raw/sample_meadow.gmm")
        val file = if (local.exists()) local else File("../app/src/main/res/raw/sample_meadow.gmm")
        val drawing = GmmCodec.decode(file.readText())
        val svg = SvgExporter.export(drawing.shapes, drawing.bgColor)
        assertTrue(svg.contains("<circle"))
        assertTrue(svg.contains("<polygon"))
        assertTrue(svg.split("<path").size - 1 >= 5)
        assertTrue(svg.contains("fill=\"none\""))
        assertTrue(svg.contains("stroke-linecap=\"round\""))
        assertTrue(svg.contains("<path"))
        assertTrue(svg.contains(" A "))
        assertTrue(svg.contains("Q "))
        assertTrue(svg.contains("Z"))
        DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(InputSource(StringReader(svg)))
    }

    @Test
    fun exportsMirroredGeometryAsBothCopies() {
        val polygon = GeoShape(
            points = listOf(2f, 1f, 6f, 1f, 2f, 4f),
            shapeType = ShapeType.POLYGON,
            color = 0xFF336699.toInt(),
            mirrorStyle = 1
        )
        val svg = SvgExporter.export(listOf(polygon), 0xFFFFFFFF.toInt())
        assertEquals(2, svg.split("<polygon").size - 1)
        assertTrue(svg.contains("-2.0") || svg.contains("-2"))
    }

    @Test
    fun exportsWideStrokeWithCapJoinAndFill() {
        val style = InkStyle(
            thickness = 500f,
            lineCap = InkLineCap.SQUARE,
            lineJoin = InkLineJoin.BEVEL,
            color = 0xFF112233.toInt(),
            fill = false
        )
        val stroke = InkPath(
            segments = listOf(
                InkSegment(
                    InkSegmentType.LINE,
                    listOf(InkPoint(0f, 0f), InkPoint(30f, 0f))
                ),
                InkSegment(InkSegmentType.CLOSE, emptyList())
            ),
            style = style
        )
        val shape = GeoShape(
            color = style.color,
            shapeType = ShapeType.STROKE,
            stroke = stroke
        )
        val svg = SvgExporter.export(listOf(shape), 0xFFFFFFFF.toInt())
        assertTrue(svg.contains("stroke-width=\"500\""))
        assertTrue(svg.contains("stroke-linecap=\"square\""))
        assertTrue(svg.contains("stroke-linejoin=\"bevel\""))
        assertTrue(svg.contains("fill=\"none\""))
    }

    @Test
    fun exportsFilledClosedStrokeAndUnfilledGeometry() {
        val style = InkStyle(
            thickness = 500f,
            lineCap = InkLineCap.SQUARE,
            lineJoin = InkLineJoin.BEVEL,
            color = 0xFF112233.toInt(),
            fill = true
        )
        val stroke = InkPath(
            segments = listOf(
                InkSegment(
                    InkSegmentType.LINE,
                    listOf(InkPoint(0f, 0f), InkPoint(30f, 0f))
                ),
                InkSegment(InkSegmentType.CLOSE, emptyList())
            ),
            style = style
        )
        val filled = GeoShape(
            color = style.color,
            shapeType = ShapeType.STROKE,
            stroke = stroke
        )
        val outline = GeoShape(
            points = listOf(0f, 0f, 20f, 0f, 20f, 20f),
            shapeType = ShapeType.POLYGON,
            color = 0xFF336699.toInt(),
            fill = false,
            outlineThickness = 40f
        )
        val svg = SvgExporter.export(listOf(filled, outline), 0xFFFFFFFF.toInt())
        assertTrue(svg.contains("fill=\"#112233\""))
        assertTrue(svg.contains("<polygon"))
        assertTrue(svg.contains("fill=\"none\""))
        assertTrue(svg.contains("stroke=\"#336699\""))
        assertTrue(svg.contains("stroke-width=\"40\""))
        assertTrue(svg.contains("stroke-linecap=\"round\""))
        assertTrue(svg.contains("stroke-linejoin=\"round\""))
        DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(InputSource(StringReader(svg)))
    }
}
