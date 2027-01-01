package io.github.monstorix.geolace

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.data.DrawingRepository
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class UiRegressionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun s(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun waitForDescription(description: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openHome() {
        val start = s(R.string.welcome_start)
        if (composeRule.onAllNodesWithText(start).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(start).performScrollTo().performClick()
            waitForDescription(s(R.string.cd_colors))
            composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        }
        waitForText(s(R.string.empty_home_title))
    }

    private fun assertOnScreen(node: SemanticsNodeInteraction, what: String) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("$what has empty bounds: $bounds", bounds.width > 0f && bounds.height > 0f)
        assertTrue(
            "$what is clipped horizontally: $bounds / root $root",
            bounds.left >= root.left - 1f && bounds.right <= root.right + 1f
        )
    }

    private fun assertPaletteReachable() {
        composeRule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_standard))
        assertOnScreen(
            composeRule.onNodeWithContentDescription(s(R.string.action_close)),
            "palette close"
        )
        assertOnScreen(
            composeRule.onNodeWithText(s(R.string.palette_standard)).performScrollTo(),
            "standard palette heading"
        )
        composeRule.onNodeWithContentDescription(
            "${s(R.string.palette_scheme_label)}: ${s(R.string.palette_scheme_tones)}"
        ).performScrollTo().assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.0f)
    fun narrowPhoneLightKeepsHomeEditorAndPaletteUsable() {
        openHome()
        assertOnScreen(
            composeRule.onNodeWithContentDescription(s(R.string.cd_tutorials)),
            "home tutorials entry"
        )
        assertOnScreen(
            composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing)),
            "home sample entry"
        )
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        listOf(
            R.string.tool_draw,
            R.string.tool_ink,
            R.string.tool_fill,
            R.string.tool_pick,
            R.string.tool_erase
        ).forEach { id ->
            waitForDescription(s(id))
            assertOnScreen(composeRule.onNodeWithContentDescription(s(id)), s(id))
        }
        composeRule.onNodeWithText(s(R.string.generator_chip)).performClick()
        waitForText(s(R.string.generator_rotation))
        assertOnScreen(
            composeRule.onNodeWithText(s(R.string.generator_rotation)),
            "inline generator panel"
        )
        assertPaletteReachable()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 1.0f)
    fun narrowHomeKeepsSearchFullWidthAndSortBelow() {
        DrawingRepository(composeRule.activity).create("Saved drawing")
        val start = s(R.string.welcome_start)
        if (composeRule.onAllNodesWithText(start).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(start).performScrollTo().performClick()
            waitForDescription(s(R.string.cd_colors))
            composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        }
        waitForText(s(R.string.your_drawings))
        val density = composeRule.activity.resources.displayMetrics.density
        val search = composeRule.onNodeWithContentDescription(s(R.string.search_drawings))
            .fetchSemanticsNode().boundsInRoot
        val sort = composeRule.onNodeWithContentDescription(s(R.string.cd_sort_drawings))
            .fetchSemanticsNode().boundsInRoot
        assertTrue("search field too narrow: $search", search.width >= 300f * density)
        assertTrue("search field wrapped: $search", search.height <= 60f * density)
        assertTrue("sort should stack below search: search=$search sort=$sort", sort.top >= search.bottom)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 2.0f)
    fun darkPhoneLargeFontKeepsHomeEditorAndPaletteReachable() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_tutorials))
            .performScrollTo().assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing))
            .performScrollTo().assertExists()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        listOf(
            R.string.tool_draw,
            R.string.tool_ink,
            R.string.tool_fill,
            R.string.tool_pick,
            R.string.tool_erase
        ).forEach { id -> waitForDescription(s(id)) }
        assertPaletteReachable()
        composeRule.onNodeWithContentDescription(s(R.string.action_close)).performClick()
        waitForDescription(s(R.string.cd_drawing_canvas))
        composeRule.onNodeWithText(s(R.string.generator_chip)).performClick()
        waitForText(s(R.string.generator_rotation))
        composeRule.onNodeWithText(s(R.string.generator_done)).assertExists()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi", fontScale = 1.0f)
    fun landscapeCameraModeAndPaletteRemainReachable() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        val canvas = composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))
        canvas.performTouchInput { longClick() }
        waitForDescription(s(R.string.cd_take_screenshot))
        assertOnScreen(
            composeRule.onNodeWithContentDescription(s(R.string.cd_exit_camera_mode)),
            "camera exit action"
        )
        canvas.performTouchInput { click() }
        waitForDescription(s(R.string.tool_draw))
        assertPaletteReachable()
    }
}
