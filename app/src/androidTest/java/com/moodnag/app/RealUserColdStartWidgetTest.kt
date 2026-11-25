package com.moodnag.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RealUserColdStartWidgetTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun widgetAddTaskIntent_coldStartOpensNewTaskSheetDirectly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            MoodNagApp.container(context).database.clearAllTables()
        }
        ActivityScenario.launch<MainActivity>(MainActivity.createOpenAddTaskIntent(context)).use {
            composeRule.waitUntil(5_000L) {
                composeRule.onAllNodesWithText("New task").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("New task").assertIsDisplayed()

            val createdTitle = "Cold widget task"
            composeRule.onNode(hasSetTextAction()).performTextInput(createdTitle)
            composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
            composeRule.waitUntil(4_000L) {
                composeRule.onAllNodesWithText(createdTitle).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText(createdTitle).assertIsDisplayed()
            composeRule.onNode(
                hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$createdTitle"))
            ).performClick()
            composeRule.waitUntil(3_000L) {
                composeRule.onAllNodesWithText(createdTitle).fetchSemanticsNodes().isEmpty()
            }
        }
    }
}
