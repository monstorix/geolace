package io.github.monstorix.geolace

import io.github.monstorix.geolace.model.DrawingFrame
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.PngExporter
import io.github.monstorix.geolace.render.ShapeRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PngExporterTest {
    @Test
    fun viewportPngMatchesRequestedPixelSize() {
        val bytes = PngExporter.viewportBytes(
            shapes = listOf(
                GeoShape(
                    points = listOf(0f, 0f, 100f, 0f, 0f, 100f),
                    shapeType = ShapeType.POLYGON
                )
            ),
            bgColor = 0xFF607D8B.toInt(),
            width = 400,
            height = 300,
            centerX = 0f,
            centerY = 0f,
            halfHeight = 100f
        )
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals('P'.code.toByte(), bytes[1])
        assertEquals('N'.code.toByte(), bytes[2])
        assertEquals('G'.code.toByte(), bytes[3])
        fun bigEndianInt(offset: Int): Int =
            ((bytes[offset].toInt() and 0xFF) shl 24) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
        assertEquals(400, bigEndianInt(16))
        assertEquals(300, bigEndianInt(20))
    }

    @Test
    fun twoXViewportCaptureKeepsFullResolution() {
        assertEquals(2880 to 5566, ShapeRenderer.fittedSize(2880, 5566))
    }

    @Test
    fun oversizedCaptureScalesWithoutChangingAspect() {
        val (width, height) = ShapeRenderer.fittedSize(12000, 3000)
        assertTrue(width <= 8192)
        assertTrue(height <= 8192)
        assertEquals(4f, width.toFloat() / height, 0.01f)
    }

    @Test
    fun immutableFrameRendersThroughSharedExportPath() {
        val frame = DrawingFrame(
            shapes = listOf(
                GeoShape(
                    points = listOf(0f, 0f, 80f, 0f, 80f, 60f, 0f, 60f),
                    shapeType = ShapeType.POLYGON
                )
            ),
            bgColor = 0xFFFFFFFF.toInt(),
            widthPx = 320,
            heightPx = 240,
            centerX = 40f,
            centerY = 30f,
            halfHeight = 60f
        )
        assertEquals(2f, frame.pixelsPerWorld, 0.001f)
        val bytes = PngExporter.frameBytes(frame)
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals('P'.code.toByte(), bytes[1])
        assertEquals(320, ((bytes[16].toInt() and 0xFF) shl 24) or ((bytes[17].toInt() and 0xFF) shl 16) or ((bytes[18].toInt() and 0xFF) shl 8) or (bytes[19].toInt() and 0xFF))
        assertEquals(240, ((bytes[20].toInt() and 0xFF) shl 24) or ((bytes[21].toInt() and 0xFF) shl 16) or ((bytes[22].toInt() and 0xFF) shl 8) or (bytes[23].toInt() and 0xFF))
    }
}
