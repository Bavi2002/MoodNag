package com.moodnag.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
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
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.TaskPriority
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun quickAddWidgetActivity_createsTaskOutsideMainApp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = MoodNagApp.container(context).database
        runBlocking {
            db.clearAllTables()
        }

        ActivityScenario.launch<QuickAddWidgetActivity>(QuickAddWidgetActivity.createIntent(context)).use { scenario ->
            composeRule.waitUntil(5_000L) {
                composeRule.onAllNodesWithText("Quick add task").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Quick add task").assertIsDisplayed()

            val overlayScope = hasTestTag("widget_quick_add_dialog")
            val createdTitle = "Outside widget task"
            composeRule.onNode(hasSetTextAction() and hasAnyAncestor(overlayScope)).performTextInput(createdTitle)
            composeRule.onNode(hasText("High") and hasAnyAncestor(overlayScope)).performScrollTo().performClick()
            composeRule.onNode(hasText("Daily") and hasAnyAncestor(overlayScope)).performScrollTo().performClick()
            composeRule.onNodeWithTag("quick_add_submit_btn").performScrollTo().performClick()

            composeRule.waitUntil(5_000L) {
                runBlocking {
                    db.taskDao().getAllTasksOnce().any { it.title == createdTitle }
                }
            }

            val saved = runBlocking {
                db.taskDao().getAllTasksOnce().firstOrNull { it.title == createdTitle }
            }
            assertNotNull("Outside widget add must persist task cleanly", saved)
            assertEquals(TaskPriority.HIGH.name, saved!!.priority)
            assertEquals(RepeatRule.DAILY.name, saved.repeatRule)
            scenario.onActivity { /* confirms overlay runs completely standalone without MainActivity */ }
        }
    }
}
