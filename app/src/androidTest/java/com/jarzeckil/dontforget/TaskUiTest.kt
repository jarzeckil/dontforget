package com.jarzeckil.dontforget

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class TaskUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun singleTaskListReplacesTabs() {
        composeRule.onNodeWithText("Today", useUnmergedTree = true).assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("Plan").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Completed").fetchSemanticsNodes().size)
    }

    @Test
    fun overflowMenuOpensCompletedHistoryAndBack() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Completed").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithContentDescription("Back to tasks").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeRule.onAllNodesWithContentDescription("Add task").fetchSemanticsNodes().size)

        composeRule.onNodeWithContentDescription("Back to tasks").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithContentDescription("Add task").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun overflowMenuOpensSettings() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithContentDescription("Back to tasks").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun fabOpensAddTaskBottomSheet() {
        composeRule.onNodeWithContentDescription("Add task").performClick()

        assertEquals(1, composeRule.onAllNodesWithText("New task").fetchSemanticsNodes().size)
        assertEquals(1, composeRule.onAllNodesWithText("Task title").fetchSemanticsNodes().size)
    }

    @Test
    fun widgetIntentReturnsToTaskListWhenAppIsAlreadyRunning() {
        val activity = composeRule.activity
        val launchIntent = Intent(activity.intent)
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Completed").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithContentDescription("Back to tasks").fetchSemanticsNodes().isNotEmpty()
        }
        try {
            composeRule.runOnUiThread {
                activity.startActivity(Intent(activity, MainActivity::class.java).apply {
                    action = ACTION_OPEN_PLAN
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                })
            }
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithContentDescription("Add task").fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            // ActivityScenario identifies its activity by the original launch Intent.
            // MainActivity.setIntent(newIntent) changes that identity on warm navigation.
            composeRule.runOnUiThread { activity.intent = launchIntent }
        }
    }
}
