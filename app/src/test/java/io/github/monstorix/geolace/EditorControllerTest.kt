package io.github.monstorix.geolace

import android.content.Context
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.ui.EditorController
import io.github.monstorix.geolace.ui.Tool
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EditorControllerTest {
    private fun loadedController(settings: AppSettings = AppSettings()): EditorController {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = DrawingRepository(context)
        val meta = repository.create(drawing = DrawingFile(zoom = 100f))
        val controller = EditorController(repository, meta.id, settings)
        val mainLooper = shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000
        while (!controller.loaded && System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            Thread.sleep(5)
        }
        assertTrue("Controller did not load", controller.loaded)
        controller.onViewportChanged(1000, 2000, 2f)
        return controller
    }

    private fun EditorController.drawTriangle() {
        onTapScreen(200f, 700f)
        onTapScreen(800f, 700f)
        onTapScreen(500f, 1300f)
        onTapScreen(200f, 700f)
    }

    @Test
    fun geometryAndStrokeCanBeMovedAndDuplicated() {
        val controller = loadedController()
        try {
            controller.drawTriangle()
            assertEquals(1, controller.shapes.size)
            val original = controller.shapes.single()

            controller.onLongPressScreen(500f, 1000f)
            assertEquals(Tool.SELECT, controller.tool)
            assertTrue(controller.beginSelectedDrag(500f, 1000f))
            controller.onSelectedDragMove(650f, 1150f)
            controller.endSelectedDrag()

            val moved = controller.shapes.single()
            assertEquals(original.points[0] + 15f, moved.points[0], 0.01f)
            assertEquals(original.points[1] - 15f, moved.points[1], 0.01f)
            controller.undo()
            assertEquals(original.points[0], controller.shapes.single().points[0], 0.01f)

            controller.duplicateSelected()
            assertEquals(2, controller.shapes.size)
            val grid = controller.gridSpacing()
            assertEquals(controller.shapes[0].points[0] + grid, controller.shapes[1].points[0], 0.01f)
            assertEquals(controller.shapes[0].points[1] + grid, controller.shapes[1].points[1], 0.01f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun inkStyleExposesCapJoinAndScalableThickness() {
        val controller = loadedController()
        try {
            controller.chooseInkThickness(15f)
            assertEquals(150f, controller.thicknessPixels(15f), 0.01f)
            assertEquals(200f, controller.thicknessLimit(), 0.01f)

            controller.cycleInkLineCap()
            assertEquals(InkLineCap.SQUARE, controller.inkStyle.lineCap)
            controller.cycleInkLineJoin()
            assertEquals(InkLineJoin.BEVEL, controller.inkStyle.lineJoin)
            controller.chooseInkLineCap(InkLineCap.BUTT)
            assertEquals(InkLineCap.BUTT, controller.inkStyle.lineCap)
            controller.chooseInkLineJoin(InkLineJoin.MITER)
            assertEquals(InkLineJoin.MITER, controller.inkStyle.lineJoin)
            assertFalse(controller.inkStyle.fill)

            controller.chooseInkThickness(500f)
            assertEquals(500f, controller.inkStyle.thickness, 0.01f)
            controller.stepInkThickness(5)
            assertEquals(505f, controller.inkStyle.thickness, 0.01f)
            controller.chooseInkThickness(1_000_000f)
            assertEquals(InkRules.MAX_INK_THICKNESS, controller.inkStyle.thickness, 0.01f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun inkClosesAndFillsOnlyWhenTappingFirstPoint() {
        val controller = loadedController()
        try {
            controller.chooseTool(Tool.INK)
            controller.onTapScreen(200f, 700f)
            controller.onTapScreen(800f, 700f)
            controller.onTapScreen(800f, 1300f)
            assertTrue(controller.canCloseInkPending())
            controller.onTapScreen(200f, 700f)

            assertEquals(1, controller.shapes.size)
            val closed = controller.shapes.single()
            assertEquals(ShapeType.STROKE, closed.shapeType)
            val path = closed.stroke!!
            assertTrue(path.segments.any { it.type == InkSegmentType.CLOSE })
            assertTrue(path.style.fill)
            assertTrue(controller.inkPending.isEmpty())

            controller.onTapScreen(200f, 1300f)
            controller.onTapScreen(800f, 1300f)
            controller.finishPending()
            val open = controller.shapes.last()
            assertEquals(ShapeType.STROKE, open.shapeType)
            assertFalse(open.stroke!!.segments.any { it.type == InkSegmentType.CLOSE })
            assertFalse(open.stroke!!.style.fill)
        } finally {
            controller.close()
        }
    }

    @Test
    fun outlineModeAppliesToGeometryAndClosedStrokes() {
        val controller = loadedController()
        try {
            controller.chooseClosedFill(false)
            controller.chooseInkThickness(40f)
            controller.drawTriangle()
            val geometry = controller.shapes.single()
            assertFalse(geometry.fill)
            assertEquals(40f, geometry.outlineThickness, 0.01f)

            controller.chooseTool(Tool.INK)
            controller.onTapScreen(200f, 700f)
            controller.onTapScreen(800f, 700f)
            controller.onTapScreen(800f, 1300f)
            controller.onTapScreen(200f, 700f)
            val stroke = controller.shapes.last().stroke!!
            assertTrue(stroke.segments.any { it.type == InkSegmentType.CLOSE })
            assertFalse(stroke.style.fill)

            controller.chooseClosedFill(true)
            controller.chooseTool(Tool.DRAW)
            controller.onTapScreen(200f, 1500f)
            controller.onTapScreen(800f, 1500f)
            controller.onTapScreen(500f, 1800f)
            controller.onTapScreen(200f, 1500f)
            val filled = controller.shapes.last()
            assertTrue(filled.fill)
        } finally {
            controller.close()
        }
    }

    @Test
    fun draggingWithoutMovementDoesNotRecordUndo() {
        val controller = loadedController()
        try {
            controller.drawTriangle()
            val original = controller.shapes.single()
            controller.onLongPressScreen(500f, 1000f)
            assertTrue(controller.beginSelectedDrag(500f, 1000f))
            controller.onSelectedDragMove(500f, 1000f)
            controller.endSelectedDrag()
            assertEquals(original, controller.shapes.single())
            controller.undo()
            assertTrue("A no-op drag must not add an undo entry", controller.shapes.isEmpty())
        } finally {
            controller.close()
        }
    }

    @Test
    fun gridSubdividesWhenZoomingInAndStopsAtZoomLimit() {
        val controller = loadedController()
        try {
            val coarse = controller.gridSpacing()
            assertEquals(15f, coarse, 0.001f)
            val coarsePx = coarse * 2000f / (2f * controller.halfHeight)

            controller.onTransform(Offset(500f, 1000f), Offset.Zero, 4f)
            assertEquals(25f, controller.halfHeight, 0.01f)
            val fine = controller.gridSpacing()
            assertTrue("Grid should subdivide when zooming in", fine < coarse)
            assertEquals(coarsePx, fine * 2000f / (2f * controller.halfHeight), 0.01f)

            controller.onTransform(Offset(500f, 1000f), Offset.Zero, 10_000f)
            assertEquals(1f, controller.halfHeight, 0.01f)
            assertTrue(controller.maxZoomReached)
            val finest = controller.gridSpacing()
            assertTrue("Finest grid should stay positive", finest > 0f && finest < fine)

            controller.onTransform(Offset(500f, 1000f), Offset.Zero, 2f)
            assertEquals(1f, controller.halfHeight, 0.01f)
            assertTrue(controller.maxZoomReached)
        } finally {
            controller.close()
        }
    }

    @Test
    fun settingsSupplyInitialThicknessAndClosedStyle() {
        val controller = loadedController(
            AppSettings(defaultInkThickness = 40f, defaultClosedFilled = false)
        )
        try {
            assertEquals(40f, controller.inkStyle.thickness, 0.01f)
            assertFalse(controller.fillClosedShapes)
            controller.drawTriangle()
            val geometry = controller.shapes.single()
            assertFalse(geometry.fill)
            assertEquals(40f, geometry.outlineThickness, 0.01f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun multiSelectionCopiesPastesCutsAndRecolorsTogether() {
        val controller = loadedController()
        try {
            controller.drawTriangle()
            controller.onTapScreen(650f, 700f)
            controller.onTapScreen(950f, 700f)
            controller.onTapScreen(800f, 1300f)
            controller.onTapScreen(650f, 700f)
            assertEquals(2, controller.shapes.size)

            controller.onLongPressScreen(500f, 1000f)
            controller.onTapScreen(800f, 1000f)
            assertEquals(setOf(0, 1), controller.selectedIndices)

            controller.chooseColor(0xFFE53935.toInt())
            assertTrue(controller.shapes.all { it.color == 0xFFE53935.toInt() })

            controller.copySelected()
            assertTrue(controller.hasClipboard)
            controller.pasteClipboard()
            assertEquals(4, controller.shapes.size)
            assertEquals(setOf(2, 3), controller.selectedIndices)
            assertTrue(controller.shapes.drop(2).all { it.color == 0xFFE53935.toInt() })

            controller.cutSelected()
            assertEquals(2, controller.shapes.size)
            assertTrue(controller.hasClipboard)
            controller.pasteClipboard()
            assertEquals(4, controller.shapes.size)
            controller.undo()
            assertEquals(2, controller.shapes.size)
        } finally {
            controller.close()
        }
    }

    @Test
    fun polygonVertexCanBeDraggedAndDeleted() {
        val controller = loadedController()
        try {
            controller.onTapScreen(200f, 700f)
            controller.onTapScreen(800f, 700f)
            controller.onTapScreen(800f, 1300f)
            controller.onTapScreen(200f, 1300f)
            controller.onTapScreen(200f, 700f)
            assertEquals(1, controller.shapes.size)
            assertEquals(8, controller.shapes.single().points.size)

            controller.onLongPressScreen(500f, 1000f)
            assertTrue(controller.beginSelectedDrag(200f, 700f))
            controller.onSelectedDragMove(200f, 860f)
            controller.endSelectedDrag()
            val moved = controller.shapes.single().points
            assertEquals(-30f, moved[0], 0.01f)
            assertEquals(15f, moved[1], 0.01f)

            assertTrue(controller.deleteSelectedPoint())
            assertEquals(6, controller.shapes.single().points.size)
            controller.undo()
            assertEquals(8, controller.shapes.single().points.size)
        } finally {
            controller.close()
        }
    }

    @Test
    fun customColorAppliesToSelectionOnlyWhenConfirmed() {
        val controller = loadedController()
        try {
            controller.drawTriangle()
            controller.onLongPressScreen(500f, 1000f)
            val original = controller.shapes.single().color
            val blue = 0xFF1E88E5.toInt()

            controller.chooseColor(blue, applyToSelection = false)
            assertEquals(blue, controller.color)
            assertEquals(original, controller.shapes.single().color)

            assertTrue(controller.applyCurrentColorToSelection())
            assertEquals(blue, controller.shapes.single().color)
            assertFalse(controller.applyCurrentColorToSelection())
            controller.undo()
            assertEquals(original, controller.shapes.single().color)
        } finally {
            controller.close()
        }
    }

    @Test
    fun generatorSettingsApplyToNewGeometryAndStrokes() {
        val controller = loadedController()
        try {
            controller.chooseGeometryGenerator(
                GeneratorSpec(
                    mirrorStyle = 1,
                    rotation = 45f,
                    scale = 2f,
                    offsetX = 30f,
                    offsetY = -20f
                )
            )
            controller.drawTriangle()
            val geometry = controller.shapes.single()
            assertEquals(1, geometry.mirrorStyle)
            assertEquals(45f, geometry.generatorRotation, 0.001f)
            assertEquals(2f, geometry.generatorScale, 0.001f)
            assertEquals(30f, geometry.generatorOffsetX, 0.001f)
            assertEquals(-20f, geometry.generatorOffsetY, 0.001f)

            controller.chooseTool(Tool.INK)
            controller.chooseInkGenerator(
                GeneratorSpec(
                    mirrorStyle = 2,
                    rotation = 30f,
                    scale = 1.5f,
                    offsetX = -5f,
                    offsetY = 10f
                )
            )
            controller.onTapScreen(200f, 700f)
            controller.onTapScreen(800f, 700f)
            controller.finishPending()
            val stroke = controller.shapes.last()
            assertEquals(ShapeType.STROKE, stroke.shapeType)
            val style = stroke.stroke!!.style
            assertEquals(2, style.mirrorStyle)
            assertEquals(30f, style.generatorRotation, 0.001f)
            assertEquals(1.5f, style.generatorScale, 0.001f)
            assertEquals(-5f, style.generatorOffsetX, 0.001f)
            assertEquals(10f, style.generatorOffsetY, 0.001f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun selectedGeometryCanRotateAndFlip() {
        val controller = loadedController()
        try {
            controller.drawTriangle()
            controller.onLongPressScreen(500f, 1000f)
            val original = controller.shapes.single()
            val x = original.points[0]
            val y = original.points[1]

            controller.rotateSelected(clockwise = false)
            val rotated = controller.shapes.single()
            assertEquals(-y, rotated.points[0], 0.01f)
            assertEquals(x, rotated.points[1], 0.01f)

            controller.undo()
            assertEquals(original.points[0], controller.shapes.single().points[0], 0.01f)

            controller.flipSelectedHorizontal()
            val flipped = controller.shapes.single()
            assertEquals(-x, flipped.points[0], 0.01f)
            assertEquals(y, flipped.points[1], 0.01f)

            controller.flipSelectedVertical()
            val restored = controller.shapes.single()
            assertEquals(-x, restored.points[0], 0.01f)
            assertEquals(-y, restored.points[1], 0.01f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun pristineDiscardNeverDeletesBeforeDrawingLoads() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = DrawingRepository(context)
        val meta = repository.create("Keep me", DrawingFile(zoom = 100f))
        val controller = EditorController(repository, meta.id, AppSettings())
        try {
            assertFalse("Controller should still be loading", controller.loaded)
            assertFalse(controller.isPristineUntitled())
            assertFalse(runBlocking { controller.discardPristine() })
            assertNotNull("Back during load must not delete the file", repository.load(meta.id))

            val mainLooper = shadowOf(Looper.getMainLooper())
            val deadline = System.currentTimeMillis() + 5_000
            while (!controller.loaded && System.currentTimeMillis() < deadline) {
                mainLooper.idle()
                Thread.sleep(5)
            }
            assertTrue(controller.loaded)
            assertFalse(controller.isPristineUntitled())
            assertFalse(runBlocking { controller.discardPristine() })
            assertNotNull(repository.load(meta.id))
        } finally {
            controller.close()
        }
    }

    @Test
    fun closingBeforeLoadDoesNotOverwriteTheStoredDrawing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = DrawingRepository(context)
        val original = DrawingFile(
            shapes = listOf(io.github.monstorix.geolace.model.GeoShape(
                points = listOf(0f, 0f, 60f, 0f, 0f, 60f),
                shapeType = ShapeType.POLYGON
            )),
            bgColor = 0xFF223344.toInt(),
            color = 0xFFAABBCC.toInt(),
            zoom = 100f
        )
        val meta = repository.create("Original", original)
        val controller = EditorController(repository, meta.id, AppSettings())
        assertFalse(controller.loaded)
        controller.close()

        val mainLooper = shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            Thread.sleep(5)
        }
        val saved = DrawingRepository(context).load(meta.id)
        assertNotNull(saved)
        assertEquals(1, saved!!.shapes.size)
        assertEquals(0xFF223344.toInt(), saved.bgColor)
        assertEquals(0xFFAABBCC.toInt(), saved.color)
    }

    @Test
    fun captureFrameMatchesViewportAndRendersPng() {
        val controller = loadedController()
        try {
            val frame = controller.captureFrame()
            assertNotNull(frame)
            assertEquals(2000, frame!!.widthPx)
            assertEquals(4000, frame.heightPx)
            assertEquals(controller.centerX, frame.centerX, 0.001f)
            assertEquals(controller.centerY, frame.centerY, 0.001f)
            assertEquals(controller.halfHeight, frame.halfHeight, 0.001f)
            val bytes = controller.viewportPngBytes(frame)
            assertNotNull(bytes)
            assertEquals(0x89.toByte(), bytes!![0])
            assertEquals('P'.code.toByte(), bytes[1])
        } finally {
            controller.close()
        }
    }

    @Test
    fun rapidEditsPersistLatestSnapshotOnClose() {
        val controller = loadedController()
        val first = 0xFF112233.toInt()
        val second = 0xFF445566.toInt()
        try {
            controller.chooseColor(first, applyToSelection = false)
            controller.chooseColor(second, applyToSelection = false)
        } finally {
            controller.close()
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mainLooper = shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000
        var saved: DrawingFile? = null
        while (System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            saved = DrawingRepository(context).load(controller.id)
            if (saved?.color == second) break
            Thread.sleep(5)
        }
        assertEquals(second, saved?.color)
    }
}
