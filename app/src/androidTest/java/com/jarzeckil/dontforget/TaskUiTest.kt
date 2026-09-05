package com.jarzeckil.dontforget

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
}
