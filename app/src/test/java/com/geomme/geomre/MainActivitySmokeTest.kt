package com.geomme.geomre

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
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
        waitForText("19 of 19 groups")
    }

    @Test
    fun sampleEntryOpensReadOnlyDrawing() {
        waitForText("A blank canvas awaits")
        composeRule.onNodeWithContentDescription("Sample drawing").performClick()
        waitForText("Chick tutorial")
        waitForDescription("Sample canvas")
        composeRule.onNodeWithText("Original sample drawing").assertExists()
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
}
