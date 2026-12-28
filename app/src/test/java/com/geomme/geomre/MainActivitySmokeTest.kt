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
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithText("GeommeRE").assertExists()
        composeRule.onNodeWithContentDescription("Sample drawing").assertExists()
        composeRule.onNodeWithContentDescription("Tutorials").assertExists()
        composeRule.onNodeWithContentDescription("Import").assertExists()

        composeRule.onNodeWithText("New drawing", useUnmergedTree = true).performClick()
        waitForDescription("Colors")
        composeRule.onNodeWithContentDescription("Draw").assertExists()
        composeRule.onNodeWithContentDescription("Ink").assertExists()
        composeRule.onNodeWithContentDescription("Fill").assertExists()
        composeRule.onNodeWithContentDescription("Pick").assertExists()
        composeRule.onNodeWithContentDescription("Erase").assertExists()

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Untitled")
    }

    @Test
    fun paletteSheetFiltersGroupsWithoutDuplicates() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithText("New drawing", useUnmergedTree = true).performClick()
        waitForDescription("Colors")
        composeRule.onNodeWithContentDescription("Colors").performClick()
        waitForText("Scheme")
        composeRule.onNodeWithText("Palette").performClick()
        waitForText("Color groups")
        composeRule.onNodeWithText("None").performClick()
        waitForText("All color groups are hidden")
        composeRule.onNodeWithText("All").performClick()
        waitForText("13 of 13 groups")
    }

    @Test
    fun sampleEntryOpensReadOnlyDrawing() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithContentDescription("Sample drawing").performClick()
        waitForText("Meadow study")
        waitForDescription("Sample canvas")
        composeRule.onNodeWithText("An original GeommeRE sample").assertExists()
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("A blank canvas awaits")
    }

    @Test
    fun longPressBackgroundEntersCameraModeAndTapExits() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithText("New drawing", useUnmergedTree = true).performClick()
        waitForDescription("Colors")

        val canvas = composeRule.onNodeWithContentDescription("Drawing canvas")
        canvas.performTouchInput { longClick() }
        waitForDescription("Take screenshot")
        composeRule.onNodeWithContentDescription("Draw").assertDoesNotExist()

        canvas.performTouchInput { click() }
        waitForDescription("Draw")
        composeRule.onNodeWithContentDescription("Take screenshot").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").assertExists()
    }

    @Test
    fun drawingsCanBeMovedToTrashRestoredAndDeleted() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithText("New drawing", useUnmergedTree = true).performClick()
        waitForDescription("Colors")
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Untitled")

        composeRule.onNodeWithContentDescription("More").performClick()
        waitForText("Move to trash")
        composeRule.onNodeWithText("Move to trash").performClick()
        waitForText("A blank canvas awaits")

        composeRule.onNodeWithContentDescription("Trash").performClick()
        waitForText("1 item in trash")
        composeRule.onNodeWithContentDescription("More").performClick()
        waitForText("Restore")
        composeRule.onNodeWithText("Restore").performClick()
        waitForText("Trash is empty")

        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Untitled")
        composeRule.onNodeWithContentDescription("More").performClick()
        waitForText("Move to trash")
        composeRule.onNodeWithText("Move to trash").performClick()
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithContentDescription("Trash").performClick()
        waitForText("1 item in trash")
        composeRule.onNodeWithContentDescription("More").performClick()
        waitForText("Delete")
        composeRule.onNodeWithText("Delete").performClick()
        waitForText("Delete drawing?")
        composeRule.onNodeWithText("Delete").performClick()
        waitForText("Trash is empty")
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("A blank canvas awaits")
    }

    @Test
    fun aboutOpensLicensesAndPrivacy() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithContentDescription("About").performClick()
        waitForText("About GeommeRE")
        composeRule.onNodeWithText("Open source licenses").performScrollTo().performClick()
        waitForText("Dotgrid")
        composeRule.onNodeWithText("Dotgrid").performClick()
        waitForTextPart("Permission is hereby granted")
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("About GeommeRE")
        composeRule.onNodeWithText("Privacy policy").performScrollTo().performClick()
        waitForText("No analytics or network access")
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("About GeommeRE")
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("A blank canvas awaits")
    }
}
