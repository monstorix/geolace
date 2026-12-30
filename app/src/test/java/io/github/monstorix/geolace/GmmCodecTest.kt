package io.github.monstorix.geolace

import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.io.GmmFormatException
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(10, drawing.shapes.size)
        assertEquals(2, drawing.shapes.count { it.shapeType == ShapeType.ARC })
        assertEquals(3, drawing.shapes.count { it.shapeType == ShapeType.POLYGON })
        assertEquals(1, drawing.shapes.count { it.shapeType == ShapeType.CIRCLE })
        assertEquals(4, drawing.shapes.count { it.shapeType == ShapeType.STROKE })
        assertEquals(-725018, drawing.bgColor)
        assertEquals(-14136477, drawing.color)
        assertEquals(0, drawing.palette.hue)
        assertEquals(0, drawing.palette.scheme)
        assertEquals(true, drawing.palette.withNeutrals)
        assertEquals(-1f, drawing.zoom, 0.01f)
        assertEquals(5, drawing.version)
        val strokes = drawing.shapes.filter { it.shapeType == ShapeType.STROKE }
        val bottom = strokes[0]
        val bottomPath = bottom.stroke!!
        assertEquals(2, bottomPath.segments.size)
        assertEquals(InkSegmentType.LINE, bottomPath.segments[0].type)
        assertEquals(3, bottomPath.segments[0].vertices.size)
        assertEquals(InkSegmentType.CLOSE, bottomPath.segments[1].type)
        assertEquals(0, bottomPath.segments[1].vertices.size)
        assertEquals(true, bottomPath.style.fill)
        assertEquals(0, bottomPath.style.mirrorStyle)
        assertEquals(2.0f, bottomPath.style.thickness, 0.001f)
        val middlePath = strokes[1].stroke!!
        assertEquals(2, middlePath.segments.size)
        assertEquals(InkSegmentType.BEZIER, middlePath.segments[0].type)
        assertEquals(5, middlePath.segments[0].vertices.size)
        assertEquals(InkSegmentType.ARC_R, middlePath.segments[1].type)
        assertEquals(1, middlePath.style.mirrorStyle)
        assertEquals(3.5f, middlePath.style.thickness, 0.001f)
        val boatPath = strokes[2].stroke!!
        assertEquals(2, boatPath.segments.size)
        assertEquals(InkSegmentType.LINE, boatPath.segments[0].type)
        assertEquals(4, boatPath.segments[0].vertices.size)
        assertEquals(InkSegmentType.LINE, boatPath.segments[1].type)
        assertEquals(2, boatPath.segments[1].vertices.size)
        assertEquals(4f, boatPath.style.thickness, 0.001f)
        assertEquals(0, boatPath.style.mirrorStyle)
        val ripplePath = strokes[3].stroke!!
        assertEquals(2, ripplePath.segments.size)
        assertEquals(InkSegmentType.LINE, ripplePath.segments[0].type)
        assertEquals(5, ripplePath.segments[0].vertices.size)
        assertEquals(InkSegmentType.LINE, ripplePath.segments[1].type)
        assertEquals(5, ripplePath.segments[1].vertices.size)
        assertEquals(2.5f, ripplePath.style.thickness, 0.001f)
        assertEquals(0, ripplePath.style.mirrorStyle)
        assertEquals(0xFFE5A63A.toInt(), ripplePath.style.color)
        assertEquals(InkLineCap.ROUND, ripplePath.style.lineCap)
        assertEquals(InkLineJoin.ROUND, ripplePath.style.lineJoin)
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
            assertEquals(a.mirrorStyle, b.mirrorStyle)
            assertEquals(a.fill, b.fill)
            assertEquals(a.outlineThickness, b.outlineThickness, 0.001f)
            assertEquals(a.points.size, b.points.size)
            a.points.zip(b.points).forEach { (x, y) -> assertEquals(x, y, 0.001f) }
            val sa = a.stroke
            val sb = b.stroke
            assertEquals(sa != null, sb != null)
            if (sa != null && sb != null) {
                assertEquals(sa.style.color, sb.style.color)
                assertEquals(sa.style.thickness, sb.style.thickness, 0.001f)
                assertEquals(sa.style.lineCap, sb.style.lineCap)
                assertEquals(sa.style.lineJoin, sb.style.lineJoin)
                assertEquals(sa.style.fill, sb.style.fill)
                assertEquals(sa.style.mirrorStyle, sb.style.mirrorStyle)
                assertEquals(sa.segments.size, sb.segments.size)
                sa.segments.zip(sb.segments).forEach { (segA, segB) ->
                    assertEquals(segA.type, segB.type)
                    assertEquals(segA.vertices.size, segB.vertices.size)
                    segA.vertices.zip(segB.vertices).forEach { (pa, pb) ->
                        assertEquals(pa.x, pb.x, 0.001f)
                        assertEquals(pa.y, pb.y, 0.001f)
                    }
                }
            }
        }
        assertEquals(5, second.version)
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
        assertTrue(drawing.shapes.none { it.shapeType == ShapeType.STROKE })
    }

    @Test
    fun decodesUnifiedStrokeAndNormalizesInvalidValues() {
        val json = """
            {
              "version": 5,
              "shapeArray": {"shapeArray": [
                {"shapeType": 3, "color": -1, "stroke": {
                  "style": {"thickness": -3, "color": 0, "mirrorStyle": 9,
                             "lineCap": "bad", "lineJoin": "bad"},
                  "segments": [
                    {"type": "line", "vertices": [[1, 2], [9999, 9999]]},
                    {"type": "bezier", "vertices": [[1, 2], [3, 4]]},
                    "not a segment",
                    {"type": "arc_c_full", "vertices": [[15, 15], [30, 30]]}
                  ]
                }}
              ]}
            }
        """.trimIndent()
        val drawing = GmmCodec.decode(json)
        assertEquals(5, drawing.version)
        val stroke = drawing.shapes.single().stroke!!
        assertEquals(2, stroke.segments.size)
        assertEquals(InkSegmentType.LINE, stroke.segments[0].type)
        assertEquals(9999f, stroke.segments[0].vertices[1].x, 0.001f)
        assertEquals(9999f, stroke.segments[0].vertices[1].y, 0.001f)
        assertEquals(InkSegmentType.ARC_C_FULL, stroke.segments[1].type)
        assertEquals(15f, stroke.style.thickness, 0.001f)
        assertEquals(-1, stroke.style.color)
        assertEquals(3, stroke.style.mirrorStyle)
        assertEquals(InkLineCap.ROUND, stroke.style.lineCap)
        assertEquals(InkLineJoin.ROUND, stroke.style.lineJoin)
        val encoded = GmmCodec.decode(GmmCodec.encode(drawing))
        assertEquals(2, encoded.shapes.single().stroke!!.segments.size)
        assertEquals(3, encoded.shapes.single().stroke!!.style.mirrorStyle)
        assertEquals(15f, encoded.shapes.single().stroke!!.style.thickness, 0.001f)
    }

    @Test
    fun migratesVersion4BoardInkIntoWorldSpaceStrokes() {
        val json = """
            {
              "version": 4,
              "ink": {
                "width": 600, "height": 300, "grid": 15,
                "layers": [
                  {"style": {"thickness": 10, "color": -14136477, "mirrorStyle": 1,
                             "lineCap": "round", "lineJoin": "round", "fill": false},
                   "segments": [{"type": "line", "vertices": [[15, 15], [135, 15]]}]},
                  {"segments": []},
                  {"segments": []}
                ]
              },
              "shapeArray": {"shapeArray": []}
            }
        """.trimIndent()
        val drawing = GmmCodec.decode(json)
        assertEquals(5, drawing.version)
        val stroke = drawing.shapes.single().stroke!!
        assertEquals(1, stroke.segments.size)
        assertEquals(-285f, stroke.segments[0].vertices[0].x, 0.001f)
        assertEquals(135f, stroke.segments[0].vertices[0].y, 0.001f)
        assertEquals(-165f, stroke.segments[0].vertices[1].x, 0.001f)
        assertEquals(135f, stroke.segments[0].vertices[1].y, 0.001f)
        assertEquals(1, stroke.style.mirrorStyle)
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

    @Test
    fun geometryMirrorRoundTripsAndLegacyGeometryDefaultsToNone() {
        val source = GmmCodec.decode(sampleText())
        val base = source.shapes.first { it.shapeType == ShapeType.POLYGON }
        val mirrored = base.copy(mirrorStyle = 2)
        val encoded = GmmCodec.encode(source.copy(shapes = listOf(mirrored)))
        val decoded = GmmCodec.decode(encoded)
        assertEquals(1, decoded.shapes.size)
        assertEquals(2, decoded.shapes.single().mirrorStyle)
        assertEquals(mirrored.points, decoded.shapes.single().points)
        assertTrue(source.shapes.filter { it.shapeType != ShapeType.STROKE }.all { it.mirrorStyle == 0 })
    }

    @Test
    fun geometryFillOutlineAndClosedStrokeFillRoundTrip() {
        val source = GmmCodec.decode(sampleText())
        val base = source.shapes.first { it.shapeType == ShapeType.POLYGON }
        val wireframe = base.copy(fill = false, outlineThickness = 40f)
        val stroke = GeoShape(
            color = 0xFF112233.toInt(),
            shapeType = ShapeType.STROKE,
            stroke = InkPath(
                segments = listOf(
                    InkSegment(
                        InkSegmentType.LINE,
                        listOf(InkPoint(0f, 0f), InkPoint(30f, 0f))
                    ),
                    InkSegment(InkSegmentType.CLOSE, emptyList())
                ),
                style = InkStyle(fill = false, thickness = 8f)
            )
        )
        val encoded = GmmCodec.encode(
            DrawingFile(shapes = listOf(wireframe, stroke), bgColor = -1)
        )
        val decoded = GmmCodec.decode(encoded)
        val decodedWireframe = decoded.shapes[0]
        assertFalse(decodedWireframe.fill)
        assertEquals(40f, decodedWireframe.outlineThickness, 0.001f)
        val decodedStroke = decoded.shapes[1].stroke!!
        assertTrue(decodedStroke.segments.any { it.type == InkSegmentType.CLOSE })
        assertFalse(decodedStroke.style.fill)

        val legacy = GmmCodec.decode(
            """{"shapeArray":{"shapeArray":[
                {"points":[0,0,10,0,0,10],"color":-1,"shapeType":0}
            ]}}"""
        ).shapes.single()
        assertTrue(legacy.fill)
        assertEquals(15f, legacy.outlineThickness, 0.001f)
    }

    @Test
    fun generatorFieldsRoundTripForGeometryAndStrokes() {
        val source = GmmCodec.decode(sampleText())
        val base = source.shapes.first { it.shapeType != ShapeType.STROKE }
        val strokeShape = source.shapes.first { it.shapeType == ShapeType.STROKE }
        val transformedGeo = base.copy(
            generatorRotation = 37f,
            generatorScale = 2.5f,
            generatorOffsetX = 45f,
            generatorOffsetY = -30f
        )
        val transformedStroke = strokeShape.copy(
            stroke = strokeShape.stroke!!.copy(
                style = strokeShape.stroke!!.style.copy(
                    generatorRotation = 135f,
                    generatorScale = 0.5f,
                    generatorOffsetX = -12f,
                    generatorOffsetY = 8f
                )
            )
        )
        val decoded = GmmCodec.decode(
            GmmCodec.encode(source.copy(shapes = listOf(transformedGeo, transformedStroke)))
        )
        val geo = decoded.shapes.first { it.shapeType != ShapeType.STROKE }
        assertEquals(37f, geo.generatorRotation, 0.001f)
        assertEquals(2.5f, geo.generatorScale, 0.001f)
        assertEquals(45f, geo.generatorOffsetX, 0.001f)
        assertEquals(-30f, geo.generatorOffsetY, 0.001f)
        val stroke = decoded.shapes.first { it.shapeType == ShapeType.STROKE }.stroke!!.style
        assertEquals(135f, stroke.generatorRotation, 0.001f)
        assertEquals(0.5f, stroke.generatorScale, 0.001f)
        assertEquals(-12f, stroke.generatorOffsetX, 0.001f)
        assertEquals(8f, stroke.generatorOffsetY, 0.001f)
    }
}
