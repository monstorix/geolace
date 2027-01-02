package io.github.monstorix.geolace.animation

import android.graphics.Bitmap
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.ShapeRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RevealBitmapRendererTest {
    private val shapes = listOf(
        GeoShape(
            points = listOf(0f, 0f, 120f, 0f, 120f, 80f, 0f, 80f),
            shapeType = ShapeType.POLYGON,
            color = 0xFF2E7D6E.toInt(),
            fill = true
        ),
        GeoShape(
            points = listOf(20f, 100f, 100f, 100f, 100f, 140f, 20f, 140f),
            shapeType = ShapeType.POLYGON,
            color = 0xFFB44A3A.toInt(),
            fill = false,
            outlineThickness = 10f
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
                style = InkStyle(color = 0xFF24586A.toInt(), thickness = 8f)
            )
        )
    )
    private val background = 0xFFF7F5F0.toInt()

    @Test
    fun completeFrameMatchesStaticBitmapRenderer() {
        val plan = RevealPlan.build(shapes, background)
        assertNotNull(plan)
        val bounds = GeoMath.bounds(shapes)!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val renderer = RevealFrameRenderer(plan!!, size.width, size.height)
        val actual = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        renderer.render(actual, 1f)

        val fit = GeoMath.fitCamera(bounds, size.width.toFloat() / size.height)
        val expected = ShapeRenderer.drawBitmap(
            shapes = shapes,
            bgColor = background,
            width = size.width,
            height = size.height,
            centerX = fit.first,
            centerY = fit.second,
            halfHeight = fit.third,
            minimumStrokePx = 1.2f
        )
        assertEquals(size.width, actual.width)
        assertEquals(size.height, actual.height)
        assertTrue("Final animation frame must match static rendering", actual.sameAs(expected))
        actual.recycle()
        expected.recycle()
    }

    @Test
    fun startFrameIsBackgroundAndMiddleFrameShowsPartialDrawing() {
        val plan = RevealPlan.build(shapes, background)!!
        val bounds = GeoMath.bounds(shapes)!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val renderer = RevealFrameRenderer(plan, size.width, size.height)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)

        renderer.render(bitmap, 0f)
        val pixels = IntArray(size.width * size.height)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue("Progress 0 should be only background", pixels.all { it == background })

        renderer.render(bitmap, 0.35f)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue("Mid frame should draw some content", pixels.any { it != background })
        bitmap.recycle()
    }

    @Test
    fun generatorTransitionFinalFrameStillMatchesStaticRendering() {
        val generated = listOf(
            shapes.first().copy(
                mirrorStyle = 1,
                generatorRotation = 45f,
                generatorScale = 0.6f,
                generatorOffsetX = 30f,
                generatorOffsetY = -20f
            )
        )
        val plan = RevealPlan.build(generated, background, generatorTransition = true)!!
        val bounds = GeoMath.bounds(generated)!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val renderer = RevealFrameRenderer(plan, size.width, size.height)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        renderer.render(bitmap, 1f)
        val fit = GeoMath.fitCamera(bounds, size.width.toFloat() / size.height)
        val expected = ShapeRenderer.drawBitmap(
            generated,
            background,
            size.width,
            size.height,
            fit.first,
            fit.second,
            fit.third,
            1.2f
        )
        assertTrue(bitmap.sameAs(expected))
        renderer.render(bitmap, 0.45f)
        val pixels = IntArray(size.width * size.height)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue(pixels.any { it != background })
        bitmap.recycle()
        expected.recycle()
    }

    @Test
    fun erasePhaseStartMatchesStaticFinalFrameAndEndIsBackground() {
        val plan = RevealPlan.build(shapes, background)!!
        val bounds = GeoMath.bounds(shapes)!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val renderer = RevealFrameRenderer(plan, size.width, size.height)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        renderer.render(bitmap, 0f, RevealPhase.ERASE)
        val fit = GeoMath.fitCamera(bounds, size.width.toFloat() / size.height)
        val expected = ShapeRenderer.drawBitmap(
            shapes, background, size.width, size.height,
            fit.first, fit.second, fit.third, 1.2f
        )
        assertTrue(bitmap.sameAs(expected))
        renderer.render(bitmap, 1f, RevealPhase.ERASE)
        val pixels = IntArray(size.width * size.height)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue(pixels.all { it == background })
        bitmap.recycle()
        expected.recycle()
    }

    @Test
    fun companionRevealsAtItsFinalPoseWithoutFlyingDuringEarlyProgress() {
        val shape = GeoShape(
            points = listOf(20f, 0f, 80f, 0f, 20f, 60f),
            shapeType = ShapeType.POLYGON,
            color = 0xFF2E7D6E.toInt(),
            fill = true,
            mirrorStyle = 1
        )
        val plan = RevealPlan.build(
            listOf(shape),
            background,
            generatorTransition = true
        )!!
        val bounds = GeoMath.bounds(listOf(shape))!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val renderer = RevealFrameRenderer(plan, size.width, size.height)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size.width * size.height)
        val centerX = size.width / 2

        // Companion is delayed: at 0.1 only the base (right half) is being drawn.
        renderer.render(bitmap, 0.1f)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue(pixels.indices.any { i -> i % size.width < centerX && pixels[i] != background } == false)
        assertTrue(pixels.indices.any { i -> i % size.width > centerX && pixels[i] != background })

        // Later the companion is fully revealed on the left at its final mirrored pose.
        renderer.render(bitmap, 0.55f)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue(pixels.indices.any { i -> i % size.width < centerX && pixels[i] != background })
        bitmap.recycle()
    }

    @Test
    fun customBackgroundOverridesPlanBackground() {
        val plan = RevealPlan.build(shapes, background)!!
        val bounds = GeoMath.bounds(shapes)!!
        val size = AnimationVideoConfig.sizeFor(bounds)
        val custom = 0xFF101820.toInt()
        val renderer = RevealFrameRenderer(plan, size.width, size.height, backgroundColor = custom)
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        renderer.render(bitmap, 0f)
        val pixels = IntArray(size.width * size.height)
        bitmap.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        assertTrue(pixels.all { it == custom })
        bitmap.recycle()
    }

    @Test
    fun emptyPlanDoesNotProduceRenderer() {
        assertEquals(null, RevealPlan.build(emptyList(), background))
        assertFalse(RevealPlan.build(listOf(shapes.first().copy(deleted = true)), background) != null)
    }
}
