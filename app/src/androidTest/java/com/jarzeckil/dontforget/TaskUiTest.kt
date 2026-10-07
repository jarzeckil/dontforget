package com.jarzeckil.dontforget

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
    fun todayScreenShowsTheDailySurface() {
        val todayNodes = composeRule.onAllNodesWithText("Today").fetchSemanticsNodes()
        assertEquals(2, todayNodes.size)
        val completedNodes = composeRule.onAllNodesWithText("Completed").fetchSemanticsNodes()
        assertEquals(1, completedNodes.size)
        val planNodes = composeRule.onAllNodesWithText("Plan").fetchSemanticsNodes()
        assertEquals(1, planNodes.size)
    }

    @Test
    fun fabOpensAddTaskBottomSheet() {
        composeRule.onNodeWithContentDescription("Add task").performClick()

        assertEquals(1, composeRule.onAllNodesWithText("New task").fetchSemanticsNodes().size)
        assertEquals(1, composeRule.onAllNodesWithText("Task title").fetchSemanticsNodes().size)
    }

    @Test
    fun upcomingWidgetIntentOpensPlanWhenAppIsAlreadyRunning() {
        val activity = composeRule.activity
        val launchIntent = Intent(activity.intent)
        try {
            composeRule.runOnUiThread {
                activity.startActivity(Intent(activity, MainActivity::class.java).apply {
                    action = ACTION_OPEN_PLAN
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                })
            }
            composeRule.waitUntil(timeoutMillis = 5000) {
                composeRule.onAllNodesWithText("Everything coming up").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(2, composeRule.onAllNodesWithText("Plan").fetchSemanticsNodes().size)
        } finally {
            // ActivityScenario identifies its activity by the original launch Intent.
            // MainActivity.setIntent(newIntent) changes that identity on warm navigation.
            composeRule.runOnUiThread { activity.intent = launchIntent }
        }
    }
}
