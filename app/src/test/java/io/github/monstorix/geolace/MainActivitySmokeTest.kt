package io.github.monstorix.geolace

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.animation.AnimationAspect
import io.github.monstorix.geolace.animation.AnimationBackground
import io.github.monstorix.geolace.animation.AnimationFrameRate
import io.github.monstorix.geolace.animation.AnimationLoopMode
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationTempo
import io.github.monstorix.geolace.animation.AnimationVideoQuality
import io.github.monstorix.geolace.data.SettingsStore
import io.github.monstorix.geolace.geometry.Palettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun s(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun waitForDescription(description: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForFocus(description: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().any {
                    it.config.getOrNull(SemanticsProperties.Focused) == true
                }
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTextPart(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openTrashFromHome() {
        composeRule.onNodeWithContentDescription(s(R.string.cd_home_options)).performClick()
        composeRule.onNodeWithText(s(R.string.cd_trash)).performClick()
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

    @Test
    fun homeStartsEmptyAndEditorUsesIconTools() {
        openHome()
        composeRule.onNodeWithText(s(R.string.app_name)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_tutorials)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_home_options)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_settings)).assertExists()

        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.tool_draw)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_ink)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_fill)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_pick)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_erase)).assertExists()

        composeRule.onNodeWithContentDescription(s(R.string.cd_hide_toolbar)).performClick()
        waitForDescription(s(R.string.cd_show_toolbar))
        composeRule.onNodeWithContentDescription(s(R.string.cd_show_toolbar)).performClick()
        waitForDescription(s(R.string.tool_draw))

        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun paletteSheetShowsFinalColorsAndRecentPicks() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_standard))
        waitForText(s(R.string.palette_shades))
        composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(s(R.string.cd_colors)).assertDoesNotExist()
        waitForFocus(s(R.string.action_close))
        val color = Palettes.groups[0][0]
        val hex = String.format(Locale.US, "#%06X", color and 0xFFFFFF)
        composeRule.onNodeWithContentDescription(hex, substring = true)
            .performScrollTo().performClick()
        waitForText(s(R.string.palette_recent))
        val customToggle = composeRule.onNodeWithContentDescription(s(R.string.palette_custom_title))
        assertEquals(
            "$hex, ${s(R.string.palette_custom_collapsed)}",
            customToggle.fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.StateDescription)
        )
        customToggle.performScrollTo().performClick()
        assertEquals(
            "$hex, ${s(R.string.palette_custom_expanded)}",
            customToggle.fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.StateDescription)
        )
        composeRule.onNodeWithText(s(R.string.palette_hue)).assertExists()

        val schemeChip = composeRule.onNodeWithContentDescription(
            "${s(R.string.palette_scheme_label)}: ${s(R.string.palette_scheme_tones)}"
        )
        schemeChip.performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.palette_scheme_complement)).performClick()
        waitForText(s(R.string.palette_include_neutrals))
        composeRule.onNodeWithContentDescription(
            "${s(R.string.palette_scheme_label)}: ${s(R.string.palette_scheme_complement)}"
        ).assertExists()

        composeRule.onNodeWithText(s(R.string.palette_family_strip)).assertExists()
        val secondFamily = composeRule.activity.resources
            .getStringArray(R.array.palette_group_names)[1]
        composeRule.onNodeWithContentDescription(secondFamily)
            .performScrollTo().performClick()
        val injectedDescription = s(
            R.string.palette_swatch_description,
            s(R.string.palette_current_color),
            s(R.string.palette_custom_title),
            hex
        )
        composeRule.onNodeWithContentDescription(injectedDescription).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.action_close)).performClick()
        waitForDescription(s(R.string.cd_drawing_canvas))
        waitForFocus(s(R.string.cd_colors))
    }

    @Test
    fun paletteSwatchSelectionRefreshesCustomSliders() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_shades))
        composeRule.onNodeWithContentDescription(s(R.string.palette_custom_title))
            .performScrollTo().performClick()
        waitForText(s(R.string.palette_hue))

        val target = Palettes.groups[0][2]
        val hex = String.format(Locale.US, "#%06X", target and 0xFFFFFF)
        composeRule.onNodeWithContentDescription(hex, substring = true)
            .performScrollTo().performClick()
        composeRule.waitForIdle()

        val expected = FloatArray(3)
        android.graphics.Color.colorToHSV(target, expected)
        val sliders = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        ).fetchSemanticsNodes()
        assertEquals(3, sliders.size)
        val hue = sliders[0].config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(expected[0], hue, 1f)
        val saturation = sliders[1].config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(expected[1], saturation, 0.02f)
    }

    @Test
    fun primaryActionsExposeOneLabelAndSelectedToolsReportState() {
        openHome()
        assertEquals(
            1,
            composeRule.onAllNodesWithContentDescription(s(R.string.cd_tutorials))
                .fetchSemanticsNodes().size
        )
        assertEquals(
            1,
            composeRule.onAllNodesWithContentDescription(s(R.string.cd_sample_drawing))
                .fetchSemanticsNodes().size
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
            assertEquals(
                "Expected one accessible label for ${s(id)}",
                1,
                composeRule.onAllNodesWithContentDescription(s(id))
                    .fetchSemanticsNodes().size
            )
        }
        val drawNode = composeRule.onNodeWithContentDescription(s(R.string.tool_draw))
            .fetchSemanticsNode()
        assertEquals(true, drawNode.config.getOrNull(SemanticsProperties.Selected))
    }

    @Test
    fun sampleEntryOpensReadOnlyDrawing() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing))
            .performScrollTo().performClick()
        waitForText(s(R.string.sample_title))
        waitForDescription(s(R.string.cd_sample_canvas))
        composeRule.onNodeWithText(s(R.string.sample_subtitle)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun sampleCanBeCopiedToEditableDrawing() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing))
            .performScrollTo().performClick()
        waitForText(s(R.string.sample_title))
        waitForDescription(s(R.string.cd_sample_canvas))
        composeRule.onNodeWithText(s(R.string.sample_copy_editable)).performClick()
        waitForDescription(s(R.string.cd_drawing_canvas))
        waitForText(s(R.string.sample_copy_title, s(R.string.sample_title)))
        composeRule.onNodeWithContentDescription(s(R.string.tool_draw)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.sample_copy_title, s(R.string.sample_title)))
    }

    @Test
    fun longPressBackgroundEntersCameraModeAndTapExits() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))

        val canvas = composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))
        canvas.performTouchInput { longClick() }
        waitForDescription(s(R.string.cd_take_screenshot))
        composeRule.onNodeWithContentDescription(s(R.string.tool_draw)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).assertDoesNotExist()
        waitForDescription(s(R.string.cd_exit_camera_mode))

        canvas.performTouchInput { click() }
        waitForDescription(s(R.string.tool_draw))
        composeRule.onNodeWithContentDescription(s(R.string.cd_take_screenshot)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).assertExists()
    }

    @Test
    fun pristineUntitledDrawingIsDiscardedOnBack() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun drawingsCanBeMovedToTrashRestoredAndDeleted() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        val canvas = composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))
        canvas.performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))

        val moreForUntitled = s(R.string.cd_drawing_options, s(R.string.untitled))
        composeRule.onNodeWithContentDescription(moreForUntitled).performScrollTo().performClick()
        waitForText(s(R.string.move_to_trash))
        composeRule.onNodeWithText(s(R.string.move_to_trash)).performClick()
        waitForText(s(R.string.empty_home_title))

        openTrashFromHome()
        waitForText(s(R.string.trash_count_one))
        composeRule.onNodeWithContentDescription(s(R.string.action_restore)).performClick()
        waitForText(s(R.string.trash_empty_title))

        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))
        composeRule.onNodeWithContentDescription(moreForUntitled).performScrollTo().performClick()
        waitForText(s(R.string.move_to_trash))
        composeRule.onNodeWithText(s(R.string.move_to_trash)).performClick()
        waitForText(s(R.string.empty_home_title))
        openTrashFromHome()
        waitForText(s(R.string.trash_count_one))
        composeRule.onNodeWithContentDescription(moreForUntitled).performScrollTo().performClick()
        waitForText(s(R.string.action_delete))
        composeRule.onNodeWithText(s(R.string.action_delete)).performClick()
        waitForText(s(R.string.delete_drawing_title))
        composeRule.onNodeWithText(s(R.string.action_delete)).performClick()
        waitForText(s(R.string.trash_empty_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun aboutOpensLicensesAndPrivacy() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_settings)).performClick()
        waitForText(s(R.string.settings_title))
        composeRule.onNodeWithText(s(R.string.settings_about)).performScrollTo().performClick()
        waitForText(s(R.string.about_title))
        composeRule.onNodeWithText(s(R.string.about_licenses)).performScrollTo().performClick()
        waitForText("Dotgrid")
        composeRule.onNodeWithText("Dotgrid").performClick()
        waitForTextPart("Permission is hereby granted")
        composeRule.onNodeWithText(s(R.string.action_close)).performClick()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.about_title))
        composeRule.onNodeWithText(s(R.string.about_privacy)).performScrollTo().performClick()
        waitForText(s(R.string.privacy_network_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.about_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.settings_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun settingsScreenShowsPreferencesAndReplaysWelcome() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_settings)).performClick()
        waitForText(s(R.string.settings_title))
        composeRule.onNodeWithText(s(R.string.settings_theme_light)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_theme_system)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_appearance_system)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_appearance_brand)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_one_handed_left)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_one_handed_off)).performClick()
        composeRule.onNodeWithText(s(R.string.settings_default_width)).assertExists()
        composeRule.onNodeWithText(s(R.string.settings_show_welcome))
            .performScrollTo().performClick()
        waitForText(s(R.string.welcome_title))
        composeRule.onNodeWithText(s(R.string.welcome_start)).performScrollTo().performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun homeSearchFiltersClearsAndSortMenuOpens() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))
            .performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))

        waitForText(s(R.string.search_drawings))
        composeRule.onNode(hasSetTextAction()).performTextInput("no-such-drawing")
        waitForText(s(R.string.home_no_matches))
        composeRule.onNodeWithText(s(R.string.action_clear_search)).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(s(R.string.home_no_matches))
                .fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNodeWithContentDescription(s(R.string.cd_sort_drawings)).performClick()
        composeRule.onNodeWithText(s(R.string.sort_name)).performClick()
        waitForText(s(R.string.sort_name))
    }

    @Test
    fun tutorialsFeatureMainVideoAndCollapsibleGroups() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_tutorials)).performClick()
        waitForText(s(R.string.tutorials_heading))
        composeRule.onNodeWithText(s(R.string.tutorial_featured)).assertExists()
        val featuredTitle = s(R.string.tutorial_close_polygon_title)
        composeRule.onNodeWithText(featuredTitle).assertExists()
        val videoBounds = composeRule.onNodeWithContentDescription(
            s(R.string.tutorial_video_desc, featuredTitle)
        ).fetchSemanticsNode().boundsInRoot
        val progressNode = composeRule.onNodeWithContentDescription(
            s(R.string.tutorial_progress_desc, featuredTitle)
        ).fetchSemanticsNode()
        assertTrue(
            "transport controls must sit below the video picture",
            progressNode.boundsInRoot.top >= videoBounds.bottom - 0.5f
        )
        assertTrue(
            "progress control must keep a 44dp touch target",
            progressNode.boundsInRoot.height >= 44f * composeRule.density.density - 0.5f
        )
        composeRule.onNodeWithContentDescription(
            s(R.string.tutorial_play_desc, featuredTitle)
        ).assertHasClickAction()

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText(s(R.string.tutorial_group_basics)))
        composeRule.onNodeWithText(s(R.string.tutorial_group_basics)).performClick()
        composeRule.waitForIdle()
        list.performScrollToNode(hasText(s(R.string.tutorial_circle_title)))
        composeRule.onNodeWithText(s(R.string.tutorial_circle_title)).assertExists()

        list.performScrollToNode(hasText(s(R.string.tutorial_group_basics)))
        composeRule.onNodeWithText(s(R.string.tutorial_group_basics)).performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(s(R.string.tutorial_circle_title))
                .fetchSemanticsNodes().isEmpty()
        }

        list.performScrollToNode(hasText(s(R.string.tutorial_group_editing)))
        composeRule.onNodeWithText(s(R.string.tutorial_group_editing)).performClick()
        composeRule.waitForIdle()
        val diagramDescription = s(R.string.tutorial_depth_diagram_desc)
        list.performScrollToNode(hasContentDescription(diagramDescription))
        composeRule.onNodeWithContentDescription(diagramDescription).assertExists()
    }

    @Test
    fun animationPreviewCompletesRemembersDurationAndCloses() {
        openHome()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing))
            .performScrollTo().performClick()
        waitForText(s(R.string.sample_title))
        waitForDescription(s(R.string.cd_sample_canvas))
        composeRule.onNodeWithText(s(R.string.sample_copy_editable)).performClick()
        waitForDescription(s(R.string.cd_colors))
        waitForDescription(s(R.string.cd_export_or_share))
        waitForText(s(R.string.sample_copy_title, s(R.string.sample_title)))

        composeRule.onNodeWithContentDescription(s(R.string.cd_export_or_share)).performClick()
        waitForText(s(R.string.animation_preview_menu))
        composeRule.onNodeWithText(s(R.string.animation_preview_menu)).performClick()
        waitForText(s(R.string.animation_preview_title))
        waitForDescription(s(R.string.cd_animation_preview))
        val canvas = composeRule.onNodeWithContentDescription(s(R.string.cd_animation_preview))
            .fetchSemanticsNode().boundsInRoot
        assertTrue(canvas.width > 0f && canvas.height > 0f)

        // Finishing the one-shot preview switches the control to Replay.
        waitForDescription(s(R.string.cd_animation_replay))
        composeRule.onNodeWithText(s(R.string.animation_save_video)).assertExists()
        composeRule.onNodeWithText(s(R.string.animation_share_video)).assertExists()

        composeRule.onNodeWithContentDescription(s(R.string.animation_duration_label))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(5.5f) }
        waitForText(s(R.string.animation_duration_value, 5.5f))
        assertEquals(
            5.5f,
            SettingsStore(composeRule.activity).load().animationDurationSeconds,
            0.01f
        )

        composeRule.onNodeWithContentDescription(s(R.string.animation_options)).performClick()
        waitForText(s(R.string.animation_order_label))
        composeRule.onNodeWithText(s(R.string.animation_order_simultaneous)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_tempo_crisp)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_aspect_square)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_background_app)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_quality_1080p)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_fps_60)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_loop_ping_pong)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_copy_transition_label)).performScrollTo().performClick()
        composeRule.onNodeWithText(s(R.string.animation_options_done)).performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(s(R.string.animation_options))
                .fetchSemanticsNodes().isEmpty()
        }
        waitForText(s(R.string.animation_order_hint_together))
        val squareCanvas = composeRule.onNodeWithContentDescription(s(R.string.cd_animation_preview))
            .fetchSemanticsNode().boundsInRoot
        assertEquals(1f, squareCanvas.width / squareCanvas.height, 0.03f)
        val savedSettings = SettingsStore(composeRule.activity).load()
        assertEquals(AnimationOrder.SIMULTANEOUS, savedSettings.animationOrder)
        assertEquals(AnimationTempo.CRISP, savedSettings.animationTempo)
        assertEquals(AnimationLoopMode.PING_PONG, savedSettings.animationLoopMode)
        assertTrue(savedSettings.animationCopyTransition)
        assertEquals(AnimationAspect.SQUARE, savedSettings.animationAspect)
        assertEquals(AnimationBackground.APP, savedSettings.animationBackground)
        assertEquals(AnimationVideoQuality.FHD_1080, savedSettings.animationQuality)
        assertEquals(AnimationFrameRate.FPS_60, savedSettings.animationFrameRate)

        composeRule.onNodeWithContentDescription(s(R.string.action_close)).performClick()
        waitForDescription(s(R.string.cd_colors))
        waitForDescription(s(R.string.cd_export_or_share))
    }

    @Test
    fun emptyDrawingDisablesAnimationPreviewItem() {
        openHome()
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_export_or_share)).performClick()
        waitForText(s(R.string.animation_preview_menu))
        composeRule.onNodeWithText(s(R.string.animation_preview_menu)).assertIsNotEnabled()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(s(R.string.animation_preview_menu))
                .fetchSemanticsNodes().isEmpty()
        }
    }
}