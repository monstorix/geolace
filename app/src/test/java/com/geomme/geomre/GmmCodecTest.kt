package com.geomme.geomre

import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.io.GmmFormatException
import com.geomme.geomre.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GmmCodecTest {
    private fun sampleText(): String {
        val local = File("src/main/res/raw/sample_meadow.gmm")
        val file = if (local.exists()) local else File("../app/src/main/res/raw/sample_meadow.gmm")
        assertTrue("sample GMM must be available at ${file.absolutePath}", file.exists())
        return file.readText()
    }

    @Test
    fun decodesShippedSample() {
        val drawing = GmmCodec.decode(sampleText())
        assertEquals(6, drawing.shapes.size)
        assertEquals(2, drawing.shapes.count { it.shapeType == ShapeType.ARC })
        assertEquals(3, drawing.shapes.count { it.shapeType == ShapeType.POLYGON })
        assertEquals(1, drawing.shapes.count { it.shapeType == ShapeType.CIRCLE })
        assertEquals(-725018, drawing.bgColor)
        assertEquals(-14136477, drawing.color)
        assertEquals(0, drawing.palette.hue)
        assertEquals(0, drawing.palette.scheme)
        assertEquals(true, drawing.palette.withNeutrals)
        assertEquals(-1f, drawing.zoom, 0.01f)
        assertEquals(3, drawing.version)
        assertEquals(1, drawing.ink.mirror)
        assertEquals(5, drawing.ink.strokes.size)
        val firstStroke = drawing.ink.strokes.first()
        assertEquals(8, firstStroke.points.size)
        assertEquals(1.8f, firstStroke.thickness, 0.001f)
        assertEquals(-14729930, firstStroke.color)
    }

    @Test
    fun roundTripPreservesGeometry() {
        val first = GmmCodec.decode(sampleText())
        val second = GmmCodec.decode(GmmCodec.encode(first))
        assertEquals(first.shapes.size, second.shapes.size)
        first.shapes.zip(second.shapes).forEach { (a, b) ->
            assertEquals(a.shapeType, b.shapeType)
            assertEquals(a.segmentFlag, b.segmentFlag)
            assertEquals(a.color, b.color)
            assertEquals(a.points.size, b.points.size)
            a.points.zip(b.points).forEach { (x, y) -> assertEquals(x, y, 0.001f) }
        }
        assertEquals(3, second.version)
        assertEquals(first.ink.mirror, second.ink.mirror)
        assertEquals(first.ink.strokes.size, second.ink.strokes.size)
        first.ink.strokes.zip(second.ink.strokes).forEach { (a, b) ->
            assertEquals(a.color, b.color)
            assertEquals(a.thickness, b.thickness, 0.001f)
            assertEquals(a.closed, b.closed)
            assertEquals(a.points.size, b.points.size)
            a.points.zip(b.points).forEach { (x, y) -> assertEquals(x, y, 0.001f) }
        }
        assertEquals(first.bgColor, second.bgColor)
        assertEquals(first.color, second.color)
        assertEquals(first.zoom, second.zoom, 0.01f)
        assertEquals(first.maxZoom, second.maxZoom, 0.01f)
        assertEquals(first.scale, second.scale, 0.001f)
    }

    @Test
    fun decodesLegacyPaletteKeysAndColorFilter() {
        val json = """
            {
              "center": [1.0, 2.0],
              "scale": 4.0,
              "surfaceChanged": true,
              "zoom": 10.0,
              "geoColorPalette": {"a": 3, "b": 5, "c": false},
              "colorFilter": {"a": [true, false, true]},
              "shapeArray": {"shapeArray": [
                {"points": [0,0,10,0,0,10], "SegmentFlag": 0, "color": -1,
                 "deleted": false, "shapeType": 0, "vertexFormat": 0}
              ]}
            }
        """.trimIndent()
        val drawing = GmmCodec.decode(json)
        assertEquals(3, drawing.palette.hue)
        assertEquals(5, drawing.palette.scheme)
        assertEquals(false, drawing.palette.withNeutrals)
        assertEquals(true, drawing.colorFilter[0])
        assertEquals(false, drawing.colorFilter[1])
        assertEquals(true, drawing.colorFilter[2])
        assertEquals(4f, drawing.center[0], 0.001f)
        assertEquals(8f, drawing.center[1], 0.001f)
        assertEquals(40f, drawing.zoom, 0.001f)
        assertEquals(1, drawing.shapes.size)
        assertEquals(2, drawing.version)
        assertTrue(drawing.ink.strokes.isEmpty())
    }

    @Test
    fun decodesInkAndNormalizesInvalidValues() {
        val json = """
            {
              "version": 3,
              "ink": {
                "mirror": 9,
                "strokes": [
                  {"points": [1, 2, 30, 40], "color": -1, "thickness": -3, "closed": true},
                  {"points": [1, 2, 3]},
                  {"points": [1, 2, 3, 4]},
                  "not a stroke"
                ]
              },
              "shapeArray": {"shapeArray": []}
            }
        """.trimIndent()
        val drawing = GmmCodec.decode(json)
        assertEquals(3, drawing.version)
        assertEquals(3, drawing.ink.mirror)
        assertEquals(2, drawing.ink.strokes.size)
        assertEquals(5f, drawing.ink.strokes[0].thickness, 0.001f)
        assertEquals(true, drawing.ink.strokes[0].closed)
        val encoded = GmmCodec.decode(GmmCodec.encode(drawing))
        assertEquals(2, encoded.ink.strokes.size)
        assertEquals(3, encoded.ink.mirror)
    }

    @Test
    fun recoversCircleFromLegacyVertices() {
        val vertices = ArrayList<Float>()
        // 104 vertices, 6 floats each; first and second ring use the oracle positions.
        repeat(104) { vertices.addAll(listOf(0f, 0f, 0f, 0f, 0f, 0f)) }
        vertices[0] = 100f
        vertices[1] = 200f
        vertices[6] = 150f
        vertices[7] = 200f
        val json = """
            {"shapeArray": {"shapeArray": [
              {"vertices": ${vertices.joinToString(prefix = "[", postfix = "]")},
               "segmentFlag": 0, "color": -1, "deleted": false,
               "shapeType": 1, "vertexFormat": 1}
            ]}}
        """.trimIndent()
        val drawing = GmmCodec.decode(json)
        assertEquals(1, drawing.shapes.size)
        assertEquals(listOf(100f, 200f, 150f, 200f), drawing.shapes[0].points)
    }

    @Test
    fun rejectsMalformedJson() {
        assertThrows(GmmFormatException::class.java) { GmmCodec.decode("not json") }
        assertThrows(GmmFormatException::class.java) { GmmCodec.decode("[1,2,3]") }
    }
}
