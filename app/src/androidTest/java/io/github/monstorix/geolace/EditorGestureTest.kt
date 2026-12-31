package io.github.monstorix.geolace

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.Palettes
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow

/**
 * Device-side regression tests for the touch gestures that drive the canvas. These run on the
 * real Canvas/Compose pipeline, unlike the Robolectric unit tests that only exercise the
 * controller model.
 */
@RunWith(AndroidJUnit4::class)
class EditorGestureTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun s(id: Int, vararg args: Any) =
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(id, *args)

    private fun freshList() = DrawingRepository(ApplicationProvider.getApplicationContext()).list()

    private fun freshLoad(id: String) =
        DrawingRepository(ApplicationProvider.getApplicationContext()).load(id)

    private fun waitForDescription(description: String) {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String) {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openNewDrawing(): String {
        val welcome = s(R.string.welcome_start)
        val before = freshList().map { it.id }.toSet()
        if (rule.onAllNodesWithText(welcome).fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithText(welcome).performScrollTo().performClick()
            waitForDescription(s(R.string.cd_colors))
        } else {
            waitForDescription(s(R.string.cd_home_options))
            rule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
            waitForDescription(s(R.string.cd_colors))
        }
        var id: String? = null
        rule.waitUntil(10_000) {
            val fresh = freshList().firstOrNull { it.id !in before }
            if (fresh != null) id = fresh.id
            fresh != null
        }
        return id!!
    }

    private fun waitForShape(
        id: String,
        predicate: (List<io.github.monstorix.geolace.model.GeoShape>) -> Boolean
    ): List<io.github.monstorix.geolace.model.GeoShape> {
        val deadline = System.currentTimeMillis() + 10_000
        var last: DrawingFile? = null
        while (System.currentTimeMillis() < deadline) {
            last = runCatching { freshLoad(id) }.getOrNull()
            val shapes = last?.shapes
            if (shapes != null && predicate(shapes)) return shapes
            Thread.sleep(100)
        }
        fail("Timed out waiting for saved shape; last file=$last")
        throw AssertionError()
    }

    private fun canvasSize() =
        rule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas)).fetchSemanticsNode().size

    private fun center(size: androidx.compose.ui.unit.IntSize) =
        Offset(size.width / 2f, size.height / 2f)

    /** Initial half-height is 100 world units; grid spacing is 2^floor(log2(192*100/dpHeight)). */
    private fun spacingPx(size: androidx.compose.ui.unit.IntSize): Float {
        val density = rule.density.density
        val dpHeight = size.height / density
        val gridWorld = 2f.pow(floor(log2(192f * 100f / dpHeight)))
        val pxPerWorld = size.height / 200f
        return gridWorld * pxPerWorld
    }

    private fun canvas() = rule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))

    @Test
    fun polygonClosesWhenTappingFirstPointAgain() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val a = c + Offset(-2 * s, -2 * s)
        val b = c + Offset(2 * s, -2 * s)
        val d = c + Offset(0f, 2 * s)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }

        val shapes = waitForShape(id) { it.isNotEmpty() }
        assertEquals(1, shapes.size)
        val shape = shapes.single()
        assertEquals(ShapeType.POLYGON, shape.shapeType)
        assertEquals(0, shape.vertexFormat)
        assertEquals(6, shape.points.size)
    }

    @Test
    fun arcDragFromEndpointCreatesSemicircle() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val a = c + Offset(-2 * s, 0f)
        val b = c + Offset(2 * s, 0f)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        val drag = 48f * rule.density.density * 2.2f
        canvas().performTouchInput {
            swipe(start = b, end = b + Offset(0f, drag), durationMillis = 500)
        }

        val shapes = waitForShape(id) { it.isNotEmpty() }
        assertEquals(1, shapes.size)
        val shape = shapes.single()
        assertEquals(ShapeType.ARC, shape.shapeType)
        assertEquals(-2, shape.segmentFlag)
    }

    @Test
    fun pinchChangesSavedZoomAndBackSaves() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        canvas().performTouchInput {
            pinch(
                start0 = c + Offset(-s, 0f),
                end0 = c + Offset(-3 * s, 0f),
                start1 = c + Offset(s, 0f),
                end1 = c + Offset(3 * s, 0f),
                durationMillis = 400
            )
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForDescription(s(R.string.cd_home_options))
        val deadline = System.currentTimeMillis() + 10_000
        var zoom = 0f
        while (System.currentTimeMillis() < deadline) {
            zoom = freshLoad(id)?.zoom ?: 0f
            if (zoom in 0.1f..90f) break
            Thread.sleep(100)
        }
        assertTrue("Expected pinch to reduce saved zoom, got $zoom", zoom in 0.1f..90f)
    }

    @Test
    fun zoomLimitShowsFinestGridNotice() {
        openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val dx = size.width * 0.35f
        val dy = size.height * 0.15f
        repeat(6) {
            canvas().performTouchInput {
                pinch(
                    start0 = c + Offset(-dx * 0.5f, -dy),
                    end0 = c + Offset(-dx * 2f, -dy * 2f),
                    start1 = c + Offset(dx * 0.5f, dy),
                    end1 = c + Offset(dx * 2f, dy * 2f),
                    durationMillis = 250
                )
            }
            rule.waitForIdle()
        }
        waitForText(s(R.string.zoom_max_hint))
    }

    @Test
    fun longPressShapeEntersReorderAndTapBackgroundExits() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val a = c + Offset(-2 * s, -2 * s)
        val b = c + Offset(2 * s, -2 * s)
        val d = c + Offset(0f, 2 * s)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }
        waitForShape(id) { it.isNotEmpty() }

        val centroid = (a + b + d) / 3f
        canvas().performTouchInput { longClick(centroid) }
        waitForDescription(s(R.string.action_more))
        rule.onNodeWithContentDescription(s(R.string.action_more)).performClick()
        waitForText(s(R.string.action_to_back))
        waitForText(s(R.string.action_cut))
        rule.onNodeWithText(s(R.string.action_to_back)).performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.action_to_back)).fetchSemanticsNodes().isEmpty()
        }

        val empty = c + Offset(0f, -4 * s)
        canvas().performTouchInput { click(empty) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(s(R.string.action_more)).fetchSemanticsNodes().isEmpty()
        }
        waitForDescription(s(R.string.tool_draw))
    }

    @Test
    fun geometryMirrorPlacesTwinAcrossVerticalAxis() {
        val id = openNewDrawing()
        rule.onNodeWithText(s(R.string.generator_chip)).performClick()
        waitForText(s(R.string.mirror_x))
        rule.onNodeWithText(s(R.string.mirror_x)).performClick()
        waitForText(s(R.string.generator_rotation))
        waitForText(s(R.string.generator_scale))
        waitForText(s(R.string.generator_offset_x))
        waitForText(s(R.string.generator_offset_y))
        rule.onNodeWithText(s(R.string.generator_done)).performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.generator_rotation)).fetchSemanticsNodes().isEmpty()
        }

        val size = canvasSize()
        val c = center(size)
        val step = spacingPx(size)
        val a = c + Offset(0f, -2 * step)
        val b = c + Offset(2 * step, -2 * step)
        val d = c + Offset(0f, 2 * step)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }

        val shapes = waitForShape(id) { it.isNotEmpty() }
        assertEquals(1, shapes.size)
        assertEquals(1, shapes.single().mirrorStyle)
        val copies = GeoMath.variants(shapes.single())
        assertEquals(2, copies.size)
        val mirroredXs = copies[1].points.filterIndexed { index, _ -> index % 2 == 0 }
        assertTrue(mirroredXs.all { it <= 0f })
    }

    @Test
    fun selectedGeometryCanRotateAndFlipFromActionBar() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val step = spacingPx(size)
        val a = c + Offset(0f, -2 * step)
        val b = c + Offset(2 * step, -2 * step)
        val d = c + Offset(0f, 2 * step)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }
        val original = waitForShape(id) { it.isNotEmpty() }.single().points

        canvas().performTouchInput { longClick(c) }
        waitForDescription(s(R.string.action_rotate_right))
        rule.onNodeWithContentDescription(s(R.string.action_rotate_right)).performClick()
        val rotated = waitForShape(id) {
            it.isNotEmpty() && it.single().points != original
        }.single().points
        val xs = original.filterIndexed { index, _ -> index % 2 == 0 }
        val ys = original.filterIndexed { index, _ -> index % 2 == 1 }
        val pivotX = (xs.min() + xs.max()) / 2f
        val pivotY = (ys.min() + ys.max()) / 2f
        assertEquals(pivotX + original[1] - pivotY, rotated[0], 0.01f)
        assertEquals(pivotY - (original[0] - pivotX), rotated[1], 0.01f)

        rule.onNodeWithContentDescription(s(R.string.action_flip_horizontal)).performClick()
        val flipped = waitForShape(id) {
            it.isNotEmpty() && it.single().points != rotated
        }.single().points
        assertEquals(2 * pivotX - rotated[0], flipped[0], 0.01f)
        assertEquals(rotated[1], flipped[1], 0.01f)
    }

    @Test
    fun thicknessDialogAllowsSingleAndFiveStepAdjustment() {
        openNewDrawing()
        rule.onNodeWithContentDescription(s(R.string.tool_ink)).performClick()
        waitForText(s(R.string.thickness_chip_value, 15))
        rule.onNodeWithContentDescription(s(R.string.cd_width_chip, 15)).performClick()
        waitForText(s(R.string.stroke_thickness, 15))

        rule.onNodeWithContentDescription(s(R.string.thickness_increase_five)).performClick()
        waitForText(s(R.string.stroke_thickness, 20))
        rule.onNodeWithContentDescription(s(R.string.thickness_increase_one)).performClick()
        waitForText(s(R.string.stroke_thickness, 21))
        rule.onNodeWithContentDescription(s(R.string.thickness_decrease_one)).performClick()
        waitForText(s(R.string.stroke_thickness, 20))
        rule.onNodeWithContentDescription(s(R.string.cd_width_chip, 20)).performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(s(R.string.thickness_increase_five))
                .fetchSemanticsNodes().isEmpty()
        }
        rule.waitForIdle()
    }

    @Test
    fun selectedGeometryCanBeDraggedAndDuplicated() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val step = spacingPx(size)
        val density = rule.density.density
        val dpHeight = size.height / density
        val target = 192f * 100f / dpHeight
        var gridWorld = 15f
        while (gridWorld * 2f <= target) gridWorld *= 2f
        val a = c + Offset(-2 * step, -2 * step)
        val b = c + Offset(2 * step, -2 * step)
        val d = c + Offset(0f, 2 * step)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }
        val original = waitForShape(id) { it.isNotEmpty() }.single()

        val centroid = (a + b + d) / 3f
        canvas().performTouchInput { longClick(centroid) }
        waitForDescription(s(R.string.action_more))
        waitForText(s(R.string.selection_point_hint))
        canvas().performTouchInput {
            swipe(start = centroid, end = centroid + Offset(2 * step, 2 * step), durationMillis = 400)
        }
        val moved = waitForShape(id) { shapes ->
            val shape = shapes.singleOrNull() ?: return@waitForShape false
            shape.points[0] > original.points[0] + gridWorld * 1.5f
        }.single()
        assertTrue(moved.points[0] > original.points[0] + gridWorld * 1.5f)
        assertTrue(moved.points[1] < original.points[1] - gridWorld * 1.5f)

        rule.onNodeWithContentDescription(s(R.string.action_duplicate)).performClick()
        val duplicated = waitForShape(id) { it.size == 2 }
        assertEquals(2, duplicated.size)
        assertEquals(duplicated[0].points[0] + gridWorld, duplicated[1].points[0], 0.01f)
        assertEquals(duplicated[0].points[1] + gridWorld, duplicated[1].points[1], 0.01f)
    }

    @Test
    fun inkControlsExposeCapAndJoin() {
        openNewDrawing()
        rule.onNodeWithContentDescription(s(R.string.tool_ink)).performClick()
        waitForText(s(R.string.thickness_chip_value, 15))

        rule.onNodeWithText(s(R.string.ink_style_chip)).performClick()
        waitForDescription(s(R.string.ink_cap_label, s(R.string.ink_cap_square)))

        val squareCap = rule.onNodeWithContentDescription(
            s(R.string.ink_cap_label, s(R.string.ink_cap_square))
        )
        squareCap.performClick()
        squareCap.assertIsSelected()
        val bevelJoin = rule.onNodeWithContentDescription(
            s(R.string.ink_join_label, s(R.string.ink_join_bevel))
        )
        bevelJoin.performClick()
        bevelJoin.assertIsSelected()
        rule.onNodeWithText(s(R.string.ink_style_chip)).performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(
                s(R.string.ink_cap_label, s(R.string.ink_cap_square))
            ).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun inkStrokeClosesAndFillsWhenTappingFirstPoint() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val a = c + Offset(-2 * s, -s)
        val b = c + Offset(2 * s, -s)
        val d = c + Offset(0f, s)
        rule.onNodeWithContentDescription(s(R.string.tool_ink)).performClick()
        waitForText(s(R.string.thickness_chip_value, 15))
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        waitForText(s(R.string.ink_close_fill_hint))
        canvas().performTouchInput { click(a) }

        val shape = waitForShape(id) { it.isNotEmpty() }.single()
        assertEquals(ShapeType.STROKE, shape.shapeType)
        assertTrue(shape.stroke!!.segments.any { it.type == InkSegmentType.CLOSE })
        assertTrue(shape.stroke!!.style.fill)
    }

    @Test
    fun fillModeChipAppliesToGeometryAndClosedStrokes() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)

        rule.onNodeWithText(s(R.string.fill_mode_filled)).performClick()
        waitForText(s(R.string.fill_mode_outline))

        val a = c + Offset(-2 * s, -2 * s)
        val b = c + Offset(2 * s, -2 * s)
        val d = c + Offset(0f, 2 * s)
        canvas().performTouchInput { click(a) }
        rule.waitForIdle()
        canvas().performTouchInput { click(b) }
        rule.waitForIdle()
        canvas().performTouchInput { click(d) }
        rule.waitForIdle()
        canvas().performTouchInput { click(a) }
        val geometry = waitForShape(id) { it.isNotEmpty() }.single()
        assertFalse(geometry.fill)
        assertEquals(15f, geometry.outlineThickness, 0.01f)

        rule.onNodeWithContentDescription(s(R.string.tool_ink)).performClick()
        waitForText(s(R.string.ink_line))
        val p1 = c + Offset(-2 * s, -3 * s)
        val p2 = c + Offset(2 * s, -3 * s)
        val p3 = c + Offset(0f, -2 * s)
        canvas().performTouchInput { click(p1) }
        rule.waitForIdle()
        canvas().performTouchInput { click(p2) }
        rule.waitForIdle()
        canvas().performTouchInput { click(p3) }
        rule.waitForIdle()
        waitForText(s(R.string.ink_close_outline_hint))
        canvas().performTouchInput { click(p1) }

        val shapes = waitForShape(id) { it.size == 2 }
        val stroke = shapes.last().stroke!!
        assertTrue(stroke.segments.any { it.type == InkSegmentType.CLOSE })
        assertFalse(stroke.style.fill)
    }

    @Test
    fun multiSelectCopiesPastesAndBatchRecolors() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val a1 = c + Offset(-3 * s, -2 * s)
        val b1 = c + Offset(-s, -2 * s)
        val d1 = c + Offset(-2 * s, 0f)
        listOf(a1, b1, d1, a1).forEach { point ->
            canvas().performTouchInput { click(point) }
            rule.waitForIdle()
        }
        val a2 = c + Offset(s, -2 * s)
        val b2 = c + Offset(3 * s, -2 * s)
        val d2 = c + Offset(2 * s, 0f)
        listOf(a2, b2, d2, a2).forEach { point ->
            canvas().performTouchInput { click(point) }
            rule.waitForIdle()
        }
        waitForShape(id) { it.size == 2 }

        canvas().performTouchInput { longClick((a1 + b1 + d1) / 3f) }
        waitForText(s(R.string.selection_point_hint))
        canvas().performTouchInput { click((a2 + b2 + d2) / 3f) }
        waitForText(s(R.string.selection_multi_hint, 2))

        rule.onNodeWithContentDescription(s(R.string.action_copy)).performClick()
        waitForDescription(s(R.string.action_paste))
        rule.onNodeWithContentDescription(s(R.string.action_paste)).performClick()
        waitForShape(id) { it.size == 4 }

        rule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_standard))
        val color = Palettes.groups[0][0]
        val hex = String.format(Locale.US, "#%06X", color and 0xFFFFFF)
        rule.onNodeWithContentDescription(hex, substring = true)
            .performScrollTo().performClick()
        waitForShape(id) { shapes ->
            shapes.size == 4 && shapes.drop(2).all { it.color == color }
        }
    }

    @Test
    fun selectedPolygonVertexCanBeDraggedAndDeleted() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val s = spacingPx(size)
        val density = rule.density.density
        val dpHeight = size.height / density
        val target = 192f * 100f / dpHeight
        var gridWorld = 15f
        while (gridWorld * 2f <= target) gridWorld *= 2f

        val a = c + Offset(-2 * s, -2 * s)
        val b = c + Offset(2 * s, -2 * s)
        val d = c + Offset(2 * s, 2 * s)
        val e = c + Offset(-2 * s, 2 * s)
        listOf(a, b, d, e, a).forEach { point ->
            canvas().performTouchInput { click(point) }
            rule.waitForIdle()
        }
        val original = waitForShape(id) { it.isNotEmpty() }.single()
        assertEquals(8, original.points.size)

        canvas().performTouchInput { longClick(c) }
        waitForText(s(R.string.selection_point_hint))
        canvas().performTouchInput {
            swipe(start = a, end = a + Offset(-s, 0f), durationMillis = 400)
        }
        waitForShape(id) { shapes ->
            val shape = shapes.singleOrNull() ?: return@waitForShape false
            shape.points[0] < original.points[0] - gridWorld * 0.5f
        }
        waitForText(s(R.string.point_selected_hint))
        rule.onNodeWithContentDescription(s(R.string.action_more)).performClick()
        waitForText(s(R.string.action_delete_point))
        rule.onNodeWithText(s(R.string.action_delete_point)).performClick()
        waitForShape(id) { shapes ->
            shapes.singleOrNull()?.points?.size == 6
        }
    }

    @Test
    fun toolButtonsKeepStablePositionAcrossToolSwitches() {
        openNewDrawing()
        val draw = rule.onNodeWithContentDescription(s(R.string.tool_draw))
        val ink = rule.onNodeWithContentDescription(s(R.string.tool_ink))
        val fill = rule.onNodeWithContentDescription(s(R.string.tool_fill))
        val erase = rule.onNodeWithContentDescription(s(R.string.tool_erase))
        val drawLeft = draw.getBoundsInRoot().left.value
        val fillLeft = fill.getBoundsInRoot().left.value
        val eraseLeft = erase.getBoundsInRoot().left.value

        ink.performClick()
        rule.waitForIdle()
        assertEquals(drawLeft, draw.getBoundsInRoot().left.value, 0.5f)
        assertEquals(fillLeft, fill.getBoundsInRoot().left.value, 0.5f)
        assertEquals(eraseLeft, erase.getBoundsInRoot().left.value, 0.5f)

        fill.performClick()
        rule.waitForIdle()
        assertEquals(drawLeft, draw.getBoundsInRoot().left.value, 0.5f)
        assertEquals(fillLeft, fill.getBoundsInRoot().left.value, 0.5f)
        assertEquals(eraseLeft, erase.getBoundsInRoot().left.value, 0.5f)
    }

    @Test
    fun generatorPanelClosesAfterStartingShapeAndStaysClosed() {
        openNewDrawing()
        rule.onNodeWithText(s(R.string.generator_chip)).performClick()
        waitForText(s(R.string.generator_rotation))
        rule.onNodeWithText(s(R.string.mirror_x)).performClick()

        val size = canvasSize()
        canvas().performTouchInput { click(center(size)) }
        waitForText(s(R.string.action_clear_points))
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.generator_rotation))
                .fetchSemanticsNodes().isEmpty()
        }

        rule.onNodeWithText(s(R.string.action_clear_points)).performClick()
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.generator_rotation))
                .fetchSemanticsNodes().isEmpty()
        }
        waitForDescription(s(R.string.tool_draw))
    }

    @Test
    fun paletteOverlayHidesEditorToolbarUntilClosed() {
        openNewDrawing()
        waitForDescription(s(R.string.cd_hide_toolbar))
        rule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_standard))
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription(s(R.string.cd_hide_toolbar))
                .fetchSemanticsNodes().isEmpty()
        }

        rule.onNodeWithContentDescription(s(R.string.action_close)).performClick()
        waitForDescription(s(R.string.cd_hide_toolbar))
    }

    @Test
    fun clipboardPasteIsAvailableInOptionsAndClearsAfterPaste() {
        val id = openNewDrawing()
        val size = canvasSize()
        val c = center(size)
        val step = spacingPx(size)
        val a = c + Offset(0f, -2 * step)
        val b = c + Offset(2 * step, -2 * step)
        val d = c + Offset(0f, 2 * step)
        listOf(a, b, d, a).forEach { point ->
            canvas().performTouchInput { click(point) }
            rule.waitForIdle()
        }
        waitForShape(id) { it.isNotEmpty() }

        canvas().performTouchInput { longClick(c) }
        waitForDescription(s(R.string.action_copy))
        rule.onNodeWithContentDescription(s(R.string.action_copy)).performClick()
        val empty = c + Offset(0f, -4 * step)
        canvas().performTouchInput { click(empty) }
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.action_paste))
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText(s(R.string.action_paste)).performClick()
        waitForShape(id) { it.size == 2 }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.action_paste))
                .fetchSemanticsNodes().isEmpty()
        }

        canvas().performTouchInput { click(empty) }
        rule.waitForIdle()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText(s(R.string.action_paste))
                .fetchSemanticsNodes().isEmpty()
        }
    }
}
