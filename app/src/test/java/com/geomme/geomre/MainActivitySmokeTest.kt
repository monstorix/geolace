package com.geomme.geomre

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
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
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

    @Test
    fun homeStartsEmptyAndEditorUsesIconTools() {
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithText(s(R.string.app_name)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_tutorials)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_import)).assertExists()

        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.tool_draw)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_ink)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_fill)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_pick)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.tool_erase)).assertExists()

        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))
    }

    @Test
    fun paletteSheetFiltersGroupsWithoutDuplicates() {
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_colors)).performClick()
        waitForText(s(R.string.palette_scheme))
        composeRule.onNodeWithText(s(R.string.palette_palette)).performClick()
        waitForText(s(R.string.palette_color_groups))
        composeRule.onNodeWithText(s(R.string.action_none)).performClick()
        waitForText(s(R.string.palette_all_hidden))
        composeRule.onNodeWithText(s(R.string.action_all)).performClick()
        waitForText(s(R.string.palette_color_groups_count, 13, 13))
    }

    @Test
    fun sampleEntryOpensReadOnlyDrawing() {
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_sample_drawing)).performClick()
        waitForText(s(R.string.sample_title))
        waitForDescription(s(R.string.cd_sample_canvas))
        composeRule.onNodeWithText(s(R.string.sample_subtitle)).assertExists()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.empty_home_title))
    }

    @Test
    fun longPressBackgroundEntersCameraModeAndTapExits() {
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))

        val canvas = composeRule.onNodeWithContentDescription(s(R.string.cd_drawing_canvas))
        canvas.performTouchInput { longClick() }
        waitForDescription(s(R.string.cd_take_screenshot))
        composeRule.onNodeWithContentDescription(s(R.string.tool_draw)).assertDoesNotExist()

        canvas.performTouchInput { click() }
        waitForDescription(s(R.string.tool_draw))
        composeRule.onNodeWithContentDescription(s(R.string.cd_take_screenshot)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).assertExists()
    }

    @Test
    fun drawingsCanBeMovedToTrashRestoredAndDeleted() {
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithText(s(R.string.new_drawing), useUnmergedTree = true).performClick()
        waitForDescription(s(R.string.cd_colors))
        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))

        composeRule.onNodeWithContentDescription(s(R.string.cd_more)).performClick()
        waitForText(s(R.string.move_to_trash))
        composeRule.onNodeWithText(s(R.string.move_to_trash)).performClick()
        waitForText(s(R.string.empty_home_title))

        composeRule.onNodeWithContentDescription(s(R.string.cd_trash)).performClick()
        waitForText(s(R.string.trash_count_one))
        composeRule.onNodeWithContentDescription(s(R.string.cd_more)).performClick()
        waitForText(s(R.string.action_restore))
        composeRule.onNodeWithText(s(R.string.action_restore)).performClick()
        waitForText(s(R.string.trash_empty_title))

        composeRule.onNodeWithContentDescription(s(R.string.cd_back)).performClick()
        waitForText(s(R.string.untitled))
        composeRule.onNodeWithContentDescription(s(R.string.cd_more)).performClick()
        waitForText(s(R.string.move_to_trash))
        composeRule.onNodeWithText(s(R.string.move_to_trash)).performClick()
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_trash)).performClick()
        waitForText(s(R.string.trash_count_one))
        composeRule.onNodeWithContentDescription(s(R.string.cd_more)).performClick()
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
        waitForText(s(R.string.empty_home_title))
        composeRule.onNodeWithContentDescription(s(R.string.cd_about)).performClick()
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
        waitForText(s(R.string.empty_home_title))
    }
}
