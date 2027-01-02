package io.github.monstorix.geolace.tutorial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.MainActivity
import io.github.monstorix.geolace.R
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Records the bundled tutorial clips from the real Compose UI under Robolectric.
 *
 * This is a developer tool rather than part of the normal unit-test suite: the Gradle
 * build excludes it unless GEOLACE_RECORD_TUTORIALS=1 is set. `tools/generate_tutorials.py`
 * invokes it, then encodes the emitted JPEG frames (with ffmpeg) into the MP4 resources
 * and poster images. No physical-device screenshots are involved: every frame is drawn
 * from the production MainActivity UI in a reproducible 800x450dp landscape viewport.
 */
private data class PointerMark(
    val id: Int,
    var pos: Offset,
    var pressed: Boolean = false,
    var alpha: Float = 1f
)

private data class Ripple(val origin: Offset, val startFrame: Int)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w800dp-h450dp-land-xhdpi", fontScale = 1.0f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TutorialRecorderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val outputDir: File by lazy {
        File(
            System.getProperty("geolace.tutorialOutput")
                ?: File(composeRule.activity.filesDir, "../../../build/tutorial-frames").absolutePath
        )
    }

    @Before
    fun requireRecording() {
        assumeTrue(
            "Set GEOLACE_RECORD_TUTORIALS=1 to record tutorial clips",
            System.getProperty("geolace.recordTutorials") == "true"
        )
    }

    private fun s(id: Int, vararg args: Any): String =
        composeRule.activity.getString(id, *args)

    private fun openEditor() {
        val start = s(R.string.welcome_start)
        if (composeRule.onAllNodesWithText(start).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(start).performScrollTo().performClick()
        } else {
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(s(R.string.new_drawing), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true)
                .performClick()
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithContentDescription(s(R.string.cd_drawing_canvas))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun record(name: String, block: Clip.() -> Unit) {
        openEditor()
        val clip = Clip(name)
        clip.prepare()
        clip.block()
        clip.finish()
    }

    @Test
    fun polygon() = record("polygon") {
        tapGrid(-2, 2)
        tapGrid(2, 2)
        tapGrid(2, 0)
        tapGrid(-2, 0)
        tapGrid(-2, 2)
    }

    @Test
    fun circle() = record("circle") {
        tapGrid(0, 1)
        tapGrid(2, 1)
        tapGrid(2, 1)
    }

    @Test
    fun segment() = record("segment") {
        tapGrid(-2, 1)
        tapGrid(2, 1)
        val b = gridPoint(2, 1)
        dragSingle(
            from = b,
            to = Offset(b.x, b.y + 212f),
            seconds = 1.0f
        )
    }

    @Test
    fun zoom() = record("zoom") {
        tapGrid(-1, 1)
        tapGrid(1, 1)
        tapGrid(1, 0)
        tapGrid(-1, 0)
        tapGrid(-1, 1)
        val center = Offset(canvasBounds.center.x, canvasBounds.center.y - 58f)
        pinch(
            center = center,
            startHalf = 95f,
            endHalf = 190f,
            seconds = 1.2f
        )
    }

    @Test
    fun goBack() = record("go_back") {
        tapGrid(-2, 2)
        tapGrid(2, 2)
        tapGrid(2, 0)
        tapGrid(-2, 0)
        // Tapping the previous point removes the most recent point.
        tapGrid(2, 0)
    }

    @Test
    fun editLine() = record("edit_line") {
        tapGrid(-3, 1)
        tapGrid(2, 1)
        // Inside the segment: shortens it.
        tapGrid(0, 1)
        // Beyond the last point: extends it again.
        tapGrid(4, 1)
    }

    @Test
    fun lastPoint() = record("last_point") {
        tapGrid(-2, 2)
        tapGrid(2, 2)
        tapGrid(0, 0)
        // Tapping the most recent point again closes the polygon.
        tapGrid(0, 0)
    }

    @Test
    fun inkStroke() = record("ink_stroke") {
        tapDescription(s(R.string.tool_ink))
        waitForText(s(R.string.ink_curve))
        tapText(s(R.string.ink_curve))
        tapGrid(-4, 1)
        tapGrid(-2, 3)
        tapGrid(0, 1)
        tapGrid(2, 3)
        tapGrid(4, 1)
        waitForText(s(R.string.action_finish))
        tapText(s(R.string.action_finish))
    }

    @Test
    fun mirror() = record("mirror") {
        tapText(s(R.string.generator_chip))
        waitForText(s(R.string.generator_rotation))
        tapText(s(R.string.mirror_x))
        tapText(s(R.string.generator_done))
        waitUntilGoneText(s(R.string.generator_rotation))
        tapGrid(1, 2)
        tapGrid(3, 1)
        tapGrid(1, 0)
        tapGrid(1, 2)
    }

    @Test
    fun thickness() = record("thickness") {
        tapDescription(s(R.string.tool_ink))
        waitForText(s(R.string.thickness_chip_value, 15))
        tapDescription(s(R.string.cd_width_chip, 15))
        waitForDescription(s(R.string.thickness_increase_five))
        tapDescription(s(R.string.thickness_increase_five))
        tapDescription(s(R.string.thickness_increase_one))
        waitForText(s(R.string.stroke_thickness, 21))
        dragThicknessSlider(targetFraction = 0.6418f, seconds = 0.9f)
        waitForText(s(R.string.stroke_thickness, 30))
        tapDescription(s(R.string.cd_width_chip, 30))
        waitUntilGoneDescription(s(R.string.thickness_increase_five))
        tapGrid(-3, 1)
        tapGrid(3, 1)
        waitForText(s(R.string.action_finish))
        tapText(s(R.string.action_finish))
    }

    @Test
    fun captureScreen() = record("capture_screen") {
        tapGrid(-1, 1)
        tapGrid(0, 1)
        tapGrid(0, 1)
        tapGrid(1, 2)
        tapGrid(3, 1)
        tapGrid(1, 0)
        tapGrid(1, 2)

        val emptyPoint = gridPoint(-4, 0)
        val local = Offset(
            emptyPoint.x - canvasBounds.left,
            emptyPoint.y - canvasBounds.top
        )
        movePointer(emptyPoint, 0.3f)
        beginPress(emptyPoint)
        emitFrames(9)
        canvasNode.performTouchInput { longClick(local) }
        settleAfterAction()
        waitForDescription(s(R.string.cd_take_screenshot))
        markReleased()
        emitFrames(3)

        tapDescription(s(R.string.cd_take_screenshot))
        emitFrames(4)

        tapDescription(s(R.string.cd_exit_camera_mode))
        waitForDescription(s(R.string.tool_draw))
        waitUntilGoneDescription(s(R.string.cd_take_screenshot))
    }

    private val canvasNode: SemanticsNodeInteraction
        get() = composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))

    private fun waitForDescription(description: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitUntilGoneDescription(description: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitUntilGoneText(text: String) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private inner class Clip(private val name: String) {
        val fps = 24
        val decor: View = composeRule.activity.window.decorView
        val composeView: View = findComposeView(decor)
            ?: error("AndroidComposeView not found")
        val width = decor.width
        val height = decor.height
        val frameDir = File(outputDir, name)
        val baseBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val baseCanvas = Canvas(baseBitmap)
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        var frameIndex = 0

        lateinit var canvasBounds: Rect
        var spacingPx = 0f
        var eventClock = SystemClock.uptimeMillis() + 1_000L
        val density = composeRule.activity.resources.displayMetrics.density

        val pointers = LinkedHashMap<Int, PointerMark>()
        val ripples = ArrayList<Ripple>()
        var lastPointerRoot = Offset(width / 2f, height * 0.88f)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(46, 0, 0, 0)
            style = Paint.Style.FILL
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        fun prepare() {
            frameDir.deleteRecursively()
            frameDir.mkdirs()
            composeRule.waitForIdle()
            val node = canvasNode.fetchSemanticsNode()
            canvasBounds = node.boundsInRoot
            val viewHeight = canvasBounds.height
            val dpHeight = viewHeight / density
            val target = 100f * 192f / dpHeight
            var gridWorld = 15f
            while (gridWorld * 2f <= target) gridWorld *= 2f
            while (gridWorld > target && gridWorld > 15f) gridWorld /= 2f
            spacingPx = gridWorld * (viewHeight / 200f)
            refreshBase()
            hold(0.35f)
        }

        fun finish() {
            fadePointer(0.28f)
            holdFrames(max(1, (0.55f * fps).roundToInt()))
        }

        fun findComposeView(view: View): View? {
            if (view.javaClass.name.contains("AndroidComposeView")) return view
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    findComposeView(view.getChildAt(i))?.let { return it }
                }
            }
            return null
        }

        fun refreshBase() {
            composeRule.waitForIdle()
            composeRule.runOnUiThread {
                baseBitmap.eraseColor(AndroidColor.WHITE)
                baseCanvas.save()
                decor.draw(baseCanvas)
                baseCanvas.restore()
            }
        }

        fun gridPoint(gx: Int, gy: Int): Offset = Offset(
            canvasBounds.center.x + gx * spacingPx,
            canvasBounds.center.y - gy * spacingPx
        )

        fun tapGrid(gx: Int, gy: Int) {
            val point = gridPoint(gx, gy)
            tapRoot(point) { singleTap(point) }
        }

        fun tapDescription(description: String) {
            waitForDescription(description)
            tapNode(composeRule.onNodeWithContentDescription(description))
        }

        fun tapText(text: String) {
            waitForText(text)
            tapNode(composeRule.onNodeWithText(text))
        }

        fun tapNode(node: SemanticsNodeInteraction) {
            val bounds = node.fetchSemanticsNode().boundsInRoot
            val point = Offset(bounds.center.x, bounds.center.y)
            tapRoot(point) { node.performClick() }
        }

        fun tapRoot(point: Offset, action: () -> Unit) {
            movePointer(point, 0.24f)
            beginPress(point)
            emitFrames(1)
            action()
            settleAfterAction()
            markReleased()
            emitFrames(3)
        }

        fun settleAfterAction() {
            composeRule.waitForIdle()
            refreshBase()
        }

        fun beginPress(point: Offset) {
            val mark = pointers[0] ?: PointerMark(0, point).also { pointers[0] = it }
            mark.pos = point
            mark.pressed = true
            mark.alpha = 1f
            ripples += Ripple(point, frameIndex)
        }

        fun markReleased() {
            pointers.values.forEach { it.pressed = false }
        }

        fun movePointer(point: Offset, seconds: Float) {
            val frames = max(2, (seconds * fps).roundToInt())
            var mark = pointers[0]
            val appeared = mark == null
            if (mark == null) {
                mark = PointerMark(0, lastPointerRoot, alpha = 0f)
                pointers[0] = mark
            }
            val start = mark.pos
            for (i in 1..frames) {
                val t = easeInOut(i.toFloat() / frames)
                mark.pos = Offset(
                    start.x + (point.x - start.x) * t,
                    start.y + (point.y - start.y) * t
                )
                if (appeared) {
                    mark.alpha = min(1f, i.toFloat() / min(4, frames).coerceAtLeast(1))
                }
                mark.pressed = false
                emitFrame()
            }
            mark.pos = point
            mark.alpha = 1f
            lastPointerRoot = point
        }

        fun fadePointer(seconds: Float) {
            if (pointers.isEmpty()) return
            val frames = max(2, (seconds * fps).roundToInt())
            val startAlpha = pointers.values.maxOf { it.alpha }
            for (i in 1..frames) {
                val alpha = startAlpha * (1f - i.toFloat() / frames)
                pointers.values.forEach { it.alpha = alpha; it.pressed = false }
                emitFrame()
            }
            pointers.clear()
        }

        fun hold(seconds: Float) {
            emitFrames(max(1, (seconds * fps).roundToInt()))
        }

        fun holdFrames(frames: Int) {
            emitFrames(frames)
        }

        fun emitFrames(count: Int) {
            repeat(count) { emitFrame() }
        }

        fun emitFrame() {
            pruneRipples()
            frameCanvas.drawColor(AndroidColor.WHITE)
            frameCanvas.drawBitmap(baseBitmap, 0f, 0f, null)
            drawOverlay(frameCanvas)
            val file = File(frameDir, String.format(Locale.US, "frame_%04d.jpg", frameIndex))
            FileOutputStream(file).use { out ->
                frameBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            frameIndex += 1
        }

        fun pruneRipples() {
            val rippleFrames = rippleFrames()
            ripples.removeAll { frameIndex - it.startFrame > rippleFrames }
        }

        fun rippleFrames(): Int = max(1, (0.42f * fps).roundToInt())

        fun drawOverlay(canvas: Canvas) {
            val totalRipple = rippleFrames()
            for (ripple in ripples) {
                val age = frameIndex - ripple.startFrame
                if (age !in 0..totalRipple) continue
                val t = age.toFloat() / totalRipple
                val radius = 38f + 68f * t
                val alpha = ((1f - t).coerceIn(0f, 1f) * 0.62f * 255f).roundToInt()
                if (alpha <= 0) continue
                ripplePaint.color = AndroidColor.argb(alpha, 224, 128, 78)
                ripplePaint.strokeWidth = 8f - 5f * t
                canvas.drawCircle(ripple.origin.x, ripple.origin.y, radius, ripplePaint)
            }
            for (mark in pointers.values) {
                if (mark.alpha <= 0.01f) continue
                val r = if (mark.pressed) 26f else 30f
                val alpha = mark.alpha
                shadowPaint.color = AndroidColor.argb((0.20f * alpha * 255f).roundToInt(), 0, 0, 0)
                canvas.drawCircle(mark.pos.x, mark.pos.y + 3f, r + 9f, shadowPaint)
                fillPaint.color = AndroidColor.argb(
                    ((if (mark.pressed) 0.94f else 0.62f) * alpha * 255f).roundToInt(),
                    224, 128, 78
                )
                canvas.drawCircle(mark.pos.x, mark.pos.y, r, fillPaint)
                ringPaint.strokeWidth = 5f
                ringPaint.color = AndroidColor.argb((0.95f * alpha * 255f).roundToInt(), 255, 255, 255)
                canvas.drawCircle(mark.pos.x, mark.pos.y, r - 1.5f, ringPaint)
            }
        }

        fun nextEventTime(): Long {
            eventClock += 24L
            return eventClock
        }

        fun dispatchTouchEvent(
            action: Int,
            pointers: List<Pair<Int, Offset>>,
            downTime: Long,
            eventTime: Long
        ) {
            val props = Array(pointers.size) { i ->
                MotionEvent.PointerProperties().apply {
                    id = pointers[i].first
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(pointers.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = pointers[i].second.x
                    y = pointers[i].second.y
                    pressure = 1f
                    size = 1f
                }
            }
            val event = MotionEvent.obtain(
                downTime,
                eventTime,
                action,
                pointers.size,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0
            )
            composeRule.runOnUiThread {
                composeView.dispatchTouchEvent(event)
            }
            event.recycle()
            composeRule.waitForIdle()
        }

        fun singleTap(point: Offset) {
            val down = nextEventTime()
            dispatchTouchEvent(
                MotionEvent.ACTION_DOWN,
                listOf(0 to point),
                down,
                down
            )
            dispatchTouchEvent(
                MotionEvent.ACTION_UP,
                listOf(0 to point),
                down,
                nextEventTime()
            )
        }

        fun dragSingle(from: Offset, to: Offset, seconds: Float) {
            movePointer(from, 0.24f)
            beginPress(from)
            val frames = max(4, (seconds * fps).roundToInt())
            val down = nextEventTime()
            dispatchTouchEvent(MotionEvent.ACTION_DOWN, listOf(0 to from), down, down)
            refreshBase()
            emitFrames(1)
            for (i in 1..frames) {
                val t = i.toFloat() / frames
                val pos = Offset(
                    from.x + (to.x - from.x) * t,
                    from.y + (to.y - from.y) * t
                )
                dispatchTouchEvent(
                    MotionEvent.ACTION_MOVE,
                    listOf(0 to pos),
                    down,
                    nextEventTime()
                )
                pointers[0]?.pos = pos
                refreshBase()
                emitFrame()
            }
            dispatchTouchEvent(
                MotionEvent.ACTION_UP,
                listOf(0 to to),
                down,
                nextEventTime()
            )
            pointers[0]?.pos = to
            markReleased()
            settleAfterAction()
            emitFrames(3)
        }

        fun pinch(center: Offset, startHalf: Float, endHalf: Float, seconds: Float) {
            val leftStart = Offset(center.x - startHalf, center.y)
            val rightStart = Offset(center.x + startHalf, center.y)
            // Fade both touch points in before the pinch begins.
            pointers[0] = PointerMark(0, leftStart, alpha = 0f)
            pointers[1] = PointerMark(1, rightStart, alpha = 0f)
            for (i in 1..4) {
                pointers[0]?.alpha = i / 4f
                pointers[1]?.alpha = i / 4f
                emitFrame()
            }
            pointers[0]?.pressed = true
            pointers[1]?.pressed = true
            ripples += Ripple(leftStart, frameIndex)
            ripples += Ripple(rightStart, frameIndex)
            val down = nextEventTime()
            dispatchTouchEvent(MotionEvent.ACTION_DOWN, listOf(0 to leftStart), down, down)
            dispatchTouchEvent(
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                listOf(0 to leftStart, 1 to rightStart),
                down,
                nextEventTime()
            )
            refreshBase()
            emitFrames(1)
            val frames = max(6, (seconds * fps).roundToInt())
            var lastLeft = leftStart
            var lastRight = rightStart
            for (i in 1..frames) {
                val t = easeInOut(i.toFloat() / frames)
                val half = startHalf + (endHalf - startHalf) * t
                lastLeft = Offset(center.x - half, center.y)
                lastRight = Offset(center.x + half, center.y)
                dispatchTouchEvent(
                    MotionEvent.ACTION_MOVE,
                    listOf(0 to lastLeft, 1 to lastRight),
                    down,
                    nextEventTime()
                )
                pointers[0]?.pos = lastLeft
                pointers[1]?.pos = lastRight
                refreshBase()
                emitFrame()
            }
            dispatchTouchEvent(
                MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                listOf(0 to lastLeft, 1 to lastRight),
                down,
                nextEventTime()
            )
            dispatchTouchEvent(
                MotionEvent.ACTION_UP,
                listOf(0 to lastLeft),
                down,
                nextEventTime()
            )
            pointers[0]?.pressed = false
            pointers[1]?.pressed = false
            settleAfterAction()
            emitFrames(3)
            // Keep only pointer 0 as the persistent touch indicator and fade pointer 1 out.
            pointers.remove(1)
            pointers[0]?.let {
                it.pos = lastLeft
                it.alpha = 1f
                lastPointerRoot = lastLeft
            }
        }

        fun dragThicknessSlider(targetFraction: Float, seconds: Float) {
            val sliderMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
            val slider = composeRule.onNode(sliderMatcher)
            val bounds = slider.fetchSemanticsNode().boundsInRoot
            val info = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            val rangeStart = info.range.start
            val rangeEnd = info.range.endInclusive
            val startFraction = ((info.current - rangeStart) / (rangeEnd - rangeStart))
                .coerceIn(0f, 1f)
            val pad = 10f * density
            fun xFor(fraction: Float) = bounds.left + pad + (bounds.width - 2f * pad) * fraction
            val start = Offset(xFor(startFraction), bounds.center.y)
            movePointer(start, 0.28f)
            beginPress(start)
            emitFrames(1)
            val frames = max(6, (seconds * fps).roundToInt())
            for (i in 1..frames) {
                val t = easeInOut(i.toFloat() / frames)
                val fraction = startFraction + (targetFraction - startFraction) * t
                slider.performSemanticsAction(SemanticsActions.SetProgress) { it(fraction) }
                pointers[0]?.pos = Offset(xFor(fraction), bounds.center.y)
                refreshBase()
                emitFrame()
            }
            markReleased()
            emitFrames(3)
        }

        fun easeInOut(t: Float): Float {
            val clamped = t.coerceIn(0f, 1f)
            return clamped * clamped * (3f - 2f * clamped)
        }
    }
}
