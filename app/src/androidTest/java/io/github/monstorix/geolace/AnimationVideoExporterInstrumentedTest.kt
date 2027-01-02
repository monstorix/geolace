package io.github.monstorix.geolace

import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.monstorix.geolace.animation.AnimationAspect
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationVideoConfig
import io.github.monstorix.geolace.animation.AnimationVideoExporter
import io.github.monstorix.geolace.animation.RevealPlan
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.ShapeType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AnimationVideoExporterInstrumentedTest {
    @Test
    fun exportsSilentH264Mp4WithExpectedSizeDurationAndProgress() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val shapes = listOf(
            GeoShape(
                points = listOf(0f, 0f, 120f, 0f, 120f, 80f, 0f, 80f),
                shapeType = ShapeType.POLYGON,
                color = 0xFF2E7D6E.toInt(),
                fill = true
            ),
            GeoShape(
                shapeType = ShapeType.STROKE,
                stroke = InkPath(
                    segments = listOf(
                        InkSegment(
                            InkSegmentType.LINE,
                            listOf(InkPoint(10f, 50f), InkPoint(110f, 50f))
                        )
                    ),
                    style = InkStyle(color = 0xFFB44A3A.toInt(), thickness = 8f)
                )
            )
        )
        val plan = RevealPlan.build(shapes, 0xFFF7F5F0.toInt())
        assertNotNull(plan)
        val bounds = plan!!.bounds!!
        val expectedSize = AnimationVideoConfig.sizeFor(bounds)
        val output = File(context.cacheDir, "animation-export-test.mp4")
        if (output.exists()) output.delete()

        val progress = ArrayList<Int>()
        val result = runBlocking {
            AnimationVideoExporter.encode(plan, 1500L, output) { done, total ->
                synchronized(progress) {
                    if (progress.isEmpty() || progress.last() != done) progress.add(done)
                }
                assertEquals(total, AnimationVideoConfig.frameCount(1500L))
            }
        }
        assertTrue(result.exists())
        assertTrue("Video too small: ${result.length()}", result.length() > 1000)
        synchronized(progress) {
            assertTrue(progress.isNotEmpty())
            assertEquals(AnimationVideoConfig.frameCount(1500L), progress.last())
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(output.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            assertEquals(expectedSize.width, width)
            assertEquals(expectedSize.height, height)
            assertNotNull(duration)
            assertTrue("Unexpected duration: $duration", duration!! in 1300L..1800L)
            assertTrue("Expected silent video, hasAudio=$hasAudio", hasAudio == null || hasAudio == "no")
        } finally {
            retriever.release()
            output.delete()
        }
    }

    @Test
    fun exportsSquareFrameWithSimultaneousOrder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val shapes = listOf(
            GeoShape(
                points = listOf(0f, 0f, 120f, 0f, 120f, 80f, 0f, 80f),
                shapeType = ShapeType.POLYGON,
                color = 0xFF2E7D6E.toInt(),
                fill = true
            ),
            GeoShape(
                points = listOf(0f, 90f, 40f, 90f, 40f, 130f),
                shapeType = ShapeType.POLYGON,
                color = 0xFFB44A3A.toInt(),
                fill = true
            )
        )
        val plan = RevealPlan.build(shapes, 0xFFF7F5F0.toInt(), AnimationOrder.SIMULTANEOUS)
        assertNotNull(plan)
        val output = File(context.cacheDir, "animation-export-square-test.mp4")
        if (output.exists()) output.delete()
        val result = runBlocking {
            AnimationVideoExporter.encode(
                plan = plan!!,
                durationMs = 500L,
                outputFile = output,
                aspect = AnimationAspect.SQUARE
            )
        }
        assertTrue(result.exists() && result.length() > 1000)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(output.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            assertEquals(720, width)
            assertEquals(720, height)
        } finally {
            retriever.release()
            output.delete()
        }
    }
}
