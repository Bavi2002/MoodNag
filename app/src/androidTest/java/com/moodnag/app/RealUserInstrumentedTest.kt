package com.moodnag.app

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moodnag.app.data.AddTaskOutcome
import com.moodnag.app.data.MoodNagRepository
import com.moodnag.app.data.local.MoodNagDatabase
import com.moodnag.app.data.local.PreferencesManager
import com.moodnag.app.data.local.StreakStatsEntity
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.ShopPurchaseResult
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import com.moodnag.app.notification.NotificationHelper
import com.moodnag.app.scheduler.EscalationScheduler
import com.moodnag.app.ui.mascot.MascotBitmapRenderer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.time.LocalDate
import java.util.Calendar
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RealUserInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var appContext: Context
    private lateinit var testDb: MoodNagDatabase
    private lateinit var repo: MoodNagRepository
    private lateinit var notificationHelper: NotificationHelper

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        testDb = Room.inMemoryDatabaseBuilder(appContext, MoodNagDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = PreferencesManager(appContext)
        notificationHelper = NotificationHelper(appContext)
        repo = MoodNagRepository(
            appContext = appContext,
            database = testDb,
            preferencesManager = prefs,
            scheduler = EscalationScheduler(appContext),
            notificationHelper = notificationHelper
        )
    }

    @After
    fun tearDown() {
        testDb.close()
    }

    private fun bitmapDiffRatio(a: Bitmap, b: Bitmap): Float {
        var diffs = 0
        val total = a.width * a.height
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                if (a.getPixel(x, y) != b.getPixel(x, y)) {
                    diffs++
                }
            }
        }
        return diffs.toFloat() / total.toFloat()
    }

    @Test
    fun personasAndGear_renderedMascotBitmapsDifferAcrossAllSixPersonasAndGearObjects() {
        for (theme in AppTheme.entries) {
            for (mood in listOf(MascotMood.HAPPY, MascotMood.URGENT, MascotMood.OVERDUE)) {
                val bitmaps = Persona.entries.map {
                    MascotBitmapRenderer.render(
                        mood = mood,
                        theme = theme,
                        persona = it,
                        equippedAura = MascotAura.NONE,
                        widthPx = 120,
                        heightPx = 120
                    )
                }
                for (i in bitmaps.indices) {
                    for (j in i + 1 until bitmaps.size) {
                        val diff = bitmapDiffRatio(bitmaps[i], bitmaps[j])
                        assertTrue(
                            "Personas ${Persona.entries[i]} and ${Persona.entries[j]} look too similar in $theme/$mood (diff=$diff)",
                            diff > 0.06f
                        )
                    }
                }
            }
        }

        // Wearable gear draws distinct physical objects onto the mascot (not just color tinting)
        val gearBitmaps = MascotAura.entries.map { aura ->
            MascotBitmapRenderer.render(
                mood = MascotMood.HAPPY,
                theme = AppTheme.CARTOON_POP,
                persona = Persona.ANGRY_COACH,
                equippedAura = aura,
                widthPx = 120,
                heightPx = 120
            )
        }
        for (i in gearBitmaps.indices) {
            for (j in i + 1 until gearBitmaps.size) {
                val diff = bitmapDiffRatio(gearBitmaps[i], gearBitmaps[j])
                assertTrue(
                    "Gear ${MascotAura.entries[i]} and ${MascotAura.entries[j]} must visually differ (diff=$diff)",
                    diff > 0.025f
                )
            }
        }
    }

    @Test
    fun repository_autoCategorizesGenericVsTimedPersistsPriorityAndGlobalPersonaUnlock() = runBlocking {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)

        // Omitting time automatically produces GENERIC; adding time produces TIMED
        val genId = repo.addTask("Meditate", dueAtMillis = null, repeatRule = RepeatRule.NONE, priority = TaskPriority.HIGH, nowMillis = now)
        val timedId = repo.addTask("Submit project", dueAtMillis = now + 2 * 3_600_000L, repeatRule = RepeatRule.NONE, priority = TaskPriority.LOW, nowMillis = now)

        val genTask = testDb.taskDao().getTaskById(genId)!!
        val timedTask = testDb.taskDao().getTaskById(timedId)!!
        assertEquals(TaskType.GENERIC.name, genTask.taskType)
        assertEquals(TaskPriority.HIGH.name, genTask.priority)
        assertEquals(TaskType.TIMED.name, timedTask.taskType)
        assertEquals(TaskPriority.LOW.name, timedTask.priority)
        assertNull("Per-task persona override must stay null (global only)", genTask.personaOverride)

        // Max 5 generic per day enforced even when time omitted
        repeat(4) { idx ->
            assertTrue(
                repo.addTaskWithOutcome("Habit $idx", dueAtMillis = null, priority = TaskPriority.MEDIUM, nowMillis = now)
                    is AddTaskOutcome.Added
            )
        }
        val sixth = repo.addTaskWithOutcome("Habit extra", dueAtMillis = null, nowMillis = now)
        assertEquals(AddTaskOutcome.MaxGenericLimitReached, sixth)

        // Auto priority sort puts High before Low
        val sorted = EscalationCalculator.sortByPriority(listOf(timedTask, genTask), now)
        assertEquals("Meditate", sorted.first().title)

        // Unlocking diamond persona (Byte = 80 diamonds) & gear (Cool Shades = 60 diamonds) persists
        testDb.streakDao().upsert(StreakStatsEntity(diamonds = 160, lastCompletedEpochDay = today))
        val unlockPersonaRes = repo.unlockOrSelectPersona(Persona.FOCUS_BOT)
        assertTrue(unlockPersonaRes is ShopPurchaseResult.Success)
        assertTrue(Persona.FOCUS_BOT.isUnlocked(testDb.streakDao().getStatsOnce()!!.unlockedPersonasMask))

        val unlockGearRes = repo.buyOrEquipAura(MascotAura.SHADES)
        assertTrue(unlockGearRes is ShopPurchaseResult.Success)
        assertEquals(MascotAura.SHADES.name, testDb.streakDao().getStatsOnce()!!.equippedAura)
    }

    @Test
    fun repository_dailyDisappearsTodayAfterDoneRollsAutoWhileOnceAsksKeepOrDiscard() = runBlocking {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)

        // 1. Daily task finished today spawns tomorrow copy which stays hidden TODAY and appears TOMORROW
        val dailyId = repo.addTask(
            title = "Brush teeth",
            dueAtMillis = null,
            repeatRule = RepeatRule.DAILY,
            priority = TaskPriority.HIGH,
            nowMillis = now
        )
        repo.completeTask(dailyId, now)
        val allAfterDone = testDb.taskDao().getAllTasksOnce()
        val spawned = allAfterDone.first { it.title == "Brush teeth" && !it.isCompleted && it.scheduledEpochDay == today + 1L }
        assertEquals(TaskPriority.HIGH.name, spawned.priority)
        assertTrue(!EscalationCalculator.isVisibleForActiveToday(spawned, today))
        assertTrue(EscalationCalculator.isVisibleForActiveToday(spawned, today + 1L))

        // Redo deletes the spawned tomorrow copy cleanly
        repo.uncompleteTask(dailyId, now)
        val allAfterUndo = testDb.taskDao().getAllTasksOnce()
        assertEquals(1, allAfterUndo.count { it.title == "Brush teeth" })

        // 2. Unfinished yesterday Daily auto-rolls into today; unfinished Once asks Keep today or Discard
        val yesterdayMillis = now - 86_400_000L
        val yDailyId = repo.addTask(
            title = "Stretch",
            dueAtMillis = null,
            repeatRule = RepeatRule.DAILY,
            priority = TaskPriority.MEDIUM,
            nowMillis = yesterdayMillis
        )
        val yOnceId = repo.addTask(
            title = "Mail form",
            dueAtMillis = null,
            repeatRule = RepeatRule.NONE,
            priority = TaskPriority.LOW,
            nowMillis = yesterdayMillis
        )

        repo.processDailyRollover(now)
        val rolledDaily = testDb.taskDao().getTaskById(yDailyId)!!
        assertEquals(today, rolledDaily.scheduledEpochDay)

        val carryover = repo.getCarryoverOnceTasks(now)
        assertEquals(listOf("Mail form"), carryover.map { it.title })
        assertTrue(repo.rescheduleCarryoverToToday(yOnceId, now) is AddTaskOutcome.Added)
        assertEquals(today, testDb.taskDao().getTaskById(yOnceId)!!.scheduledEpochDay)
    }

    @Test
    fun repository_reschedulingOverdueTimedTaskResetsStageToHappy() = runBlocking {
        val now = System.currentTimeMillis()
        // Reject past due date/time on direct add and update
        val pastAttempt = repo.addTaskWithOutcome("Past attempt", now - 2 * 3_600_000L, RepeatRule.NONE, TaskType.TIMED, TaskPriority.MEDIUM, now)
        assertEquals(AddTaskOutcome.PastDueDateNotAllowed, pastAttempt)

        val validFutureId = repo.addTask("Valid task", now + 3 * 3_600_000L, RepeatRule.NONE, TaskType.TIMED, TaskPriority.MEDIUM, now)
        assertTrue(validFutureId > 0L)
        val pastUpdateAttempt = repo.updateTask(validFutureId, "Valid task", now - 60_000L, RepeatRule.NONE, TaskType.TIMED, TaskPriority.MEDIUM, now)
        assertEquals(AddTaskOutcome.PastDueDateNotAllowed, pastUpdateAttempt)
        repo.deleteTask(validFutureId)

        // Task created 5h ago due 2h ago (aged overdue naturally) -> rescheduling to future resets stage to Happy
        val createdEarlier = now - 5 * 3_600_000L
        val overdueId = repo.addTask("Pay bill", now - 2 * 3_600_000L, RepeatRule.NONE, TaskType.TIMED, TaskPriority.MEDIUM, createdEarlier)
        testDb.taskDao().updateLastTriggeredStage(overdueId, 3)

        val futureDue = now + 48 * 3_600_000L
        val res = repo.updateTask(overdueId, "Pay bill", futureDue, RepeatRule.NONE, TaskType.TIMED, TaskPriority.HIGH, now)
        assertEquals(AddTaskOutcome.Added(overdueId), res)
        val updated = testDb.taskDao().getTaskById(overdueId)!!
        assertEquals(-1, updated.lastTriggeredStage)
        assertEquals(TaskPriority.HIGH.name, updated.priority)
        assertNull(EscalationCalculator.currentStageForTask(updated, now))
    }

    @Test
    fun notifications_priorityCalibratesImportanceAndNeitherTimedNorStreakHasSnooze() {
        val highTimedNotif = notificationHelper.buildEscalationNotification(
            taskId = 42L,
            persona = Persona.FOCUS_BOT,
            theme = AppTheme.AURORA_DARK,
            equippedAura = MascotAura.CROWN,
            stage = EscalationStage.STAGE_2_URGENT,
            priority = TaskPriority.HIGH,
            title = "High urgency: 15m left!",
            body = "Priority alert — finish 'Pay bill' in 15m!",
            statusLabel = "15m left"
        )
        val timedActions = highTimedNotif.actions?.map { it.title.toString().lowercase() }.orEmpty()
        assertTrue("Timed notification must have Done action", timedActions.any { it.contains("done") })
        assertTrue("Timed notification must NOT have Snooze action: $timedActions", timedActions.none { it.contains("snooze") })
        val subText = highTimedNotif.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        assertTrue("Notification subText should reflect priority: $subText", subText.contains("High"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertEquals(NotificationHelper.CHANNEL_OVERDUE, highTimedNotif.channelId)
        }

        val streakNotif = notificationHelper.buildStreakReminderNotification(
            persona = Persona.SAGE_OWL,
            theme = AppTheme.MATCHA_GROVE,
            equippedAura = MascotAura.SHADES,
            title = "Protect your streak (1h 12m left)!",
            body = "You finished 5 days — maintain your streak today (1h 12m left)!"
        )
        val streakActions = streakNotif.actions?.map { it.title.toString().lowercase() }.orEmpty()
        assertTrue("Streak notification must NOT contain any snooze action: $streakActions", streakActions.none { it.contains("snooze") })

        // Verify exact-time notification copy at 15m left (Low priority must NEVER say "1 hour")
        val exactMsg = com.moodnag.app.copy.PersonaCopyEngine.pickNotificationMessage(
            persona = Persona.ANGRY_COACH,
            stage = EscalationStage.STAGE_2_URGENT,
            taskTitle = "Submit taxes",
            priority = TaskPriority.LOW,
            exactRemainingLabel = "15m",
            lastUsedMessageId = null
        )
        assertTrue("Notification must include exact '15m': ${exactMsg.body}", exactMsg.body.contains("15m"))
        assertFalse("Notification must NOT falsely say 1 hour: ${exactMsg.body}", exactMsg.body.lowercase().contains("one hour") || exactMsg.body.lowercase().contains("1 hour"))
    }

    @Test
    fun ui_latestStreamlinedWorkflowAllTabsVerified() {
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("Tasks").fetchSemanticsNodes().isNotEmpty()
        }
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val tasksBounds = composeRule.onNodeWithText("Tasks").fetchSemanticsNode().boundsInRoot
        val settingsBounds = composeRule.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot
        assertTrue(tasksBounds.left > rootBounds.left + 8f && settingsBounds.right < rootBounds.right - 8f)

        // 3 floating tabs only
        composeRule.onNodeWithText("Vibes").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Calendar").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Voice add task").assertIsDisplayed()

        // Sort / Due / Priority filter strip must be removed on Tasks screen (auto-sorted by priority)
        composeRule.onNodeWithText("Tasks").performClick()
        assertTrue("Sort bar must be removed", composeRule.onAllNodesWithText("Sort", substring = true).fetchSemanticsNodes().isEmpty())

        val uniqueSuffix = (System.currentTimeMillis() % 100_000L).toString()
        val taskTitle = "Design spec $uniqueSuffix"

        // Task Editor: only Custom ("Pick date & time") & "No time", only Once & Daily repeats, no per-task Persona
        composeRule.onNodeWithText("Add task", ignoreCase = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Pick date & time").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Once").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Daily").fetchSemanticsNodes().isNotEmpty())
        assertTrue("Time presets must be removed", composeRule.onAllNodesWithText("15m", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue("Weekly repeat must be removed", composeRule.onAllNodesWithText("Weekly").fetchSemanticsNodes().isEmpty())
        assertTrue("Weekdays repeat must be removed", composeRule.onAllNodesWithText("Weekdays").fetchSemanticsNodes().isEmpty())
        assertTrue("Weekend repeat must be removed", composeRule.onAllNodesWithText("Weekend").fetchSemanticsNodes().isEmpty())
        assertTrue("Per-task Persona picker must be removed", composeRule.onAllNodesWithText("Nag persona").fetchSemanticsNodes().isEmpty())
        assertTrue("Per-task Persona Use global chip must be removed", composeRule.onAllNodesWithText("Use global", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNode(hasSetTextAction()).performTextInput(taskTitle.lowercase())
        composeRule.waitForIdle()
        val editorSheet = hasTestTag("task_editor_sheet")
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodes(hasText("High") and hasAnyAncestor(editorSheet)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("High") and hasAnyAncestor(editorSheet)).performScrollTo().performClick()
        composeRule.onNode(hasText("Daily") and hasAnyAncestor(editorSheet)).performScrollTo().performClick()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText(taskTitle).fetchSemanticsNodes().isNotEmpty()
        }

        // Generic Daily task card shows Priority & Daily only (no "Anytime today", no "Closing in", no Play/Snooze)
        val taskCard = hasTestTag("task_card_$taskTitle")
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(taskTitle))
        composeRule.onNodeWithText(taskTitle).assertIsDisplayed()
        composeRule.onNode(hasText("High") and hasAnyAncestor(taskCard)).assertIsDisplayed()
        composeRule.onNode(hasText("Daily") and hasAnyAncestor(taskCard)).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Anytime today").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Closing in").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithContentDescription("Start focus").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithContentDescription("Snooze").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasContentDescription("Mark done") and hasAnyAncestor(taskCard)).fetchSemanticsNodes().isNotEmpty())

        // Click Tick -> Daily task disappears from Active TODAY (does not keep tomorrow copy visible today)
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(taskCard)).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(taskTitle).fetchSemanticsNodes().isEmpty()
        }

        // Done tab (redesigned Active/Done switcher bar): date-wise calendar only (NO "All dates" / NO "Clear") + Redo works
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        assertTrue("All dates toggle must be removed", composeRule.onAllNodesWithText("All dates").fetchSemanticsNodes().isEmpty())
        assertTrue("Clear button must be removed", composeRule.onAllNodesWithText("Clear").fetchSemanticsNodes().isEmpty())
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(taskTitle))
        composeRule.onNodeWithText("Today ·", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(taskTitle).assertIsDisplayed()
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(taskCard)).assertIsDisplayed()

        composeRule.onNode(hasText("Redo") and hasAnyAncestor(taskCard)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(taskTitle))
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(taskCard)).performClick()
        composeRule.waitForIdle()

        // Vibes: no Alert/Widget previews or Pin widget; shows 6 Personas + Mascot Gear objects + 6 Free Themes
        composeRule.onNodeWithText("Vibes").performClick()
        composeRule.waitForIdle()
        assertTrue("Alert preview must be removed from Vibes", composeRule.onAllNodesWithText("Alert preview", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue("Pin widget must be removed from Vibes", composeRule.onAllNodesWithText("Pin widget", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Byte", substring = true))
        composeRule.onNodeWithText("Byte", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ollie", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("💎 80")[0].performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("💎 120")[0].performScrollTo().assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Mascot Gear"))
        composeRule.onNodeWithText("Mascot Gear").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cool Shades").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Headphones").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Royal Crown").performScrollTo().assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Theme"))
        composeRule.onNodeWithText("Aurora Dark").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Matcha Grove").performScrollTo().assertIsDisplayed()

        // Settings: NO "Streak alert time" or "Always on" or "Task snooze duration"; 1..5 stepped goal works
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        assertTrue("Always on label must be removed", composeRule.onAllNodesWithText("Always on").fetchSemanticsNodes().isEmpty())
        assertTrue("Streak alert time section must be removed", composeRule.onAllNodesWithText("Streak alert time").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Task snooze duration").fetchSemanticsNodes().isEmpty())
        val sliders = composeRule.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
        ).fetchSemanticsNodes()
        assertTrue("Old Material Slider must not exist", sliders.isEmpty())
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("5 / day").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("5 / day").assertIsDisplayed()
    }

    @Test
    fun repository_allTaskCombinations_createCompleteRedoDeleteAndFutureSync() = runBlocking {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)
        val tomorrowMillis = now + 86_400_000L

        // 1. Daily + Timed created with future date -> ignores date, aligns to TODAY, visible in Active
        val dailyTimedId = repo.addTask(
            title = "Daily pills",
            dueAtMillis = tomorrowMillis,
            repeatRule = RepeatRule.DAILY,
            priority = TaskPriority.HIGH,
            nowMillis = now
        )
        val dailyTimed = testDb.taskDao().getTaskById(dailyTimedId)!!
        assertEquals(today, dailyTimed.scheduledEpochDay)
        assertEquals(today, StreakCalculator.epochDay(dailyTimed.dueAtMillis!!))
        assertTrue(EscalationCalculator.isVisibleForActiveToday(dailyTimed, today))

        // Updating Daily + Timed with another future date still aligns to today
        repo.updateTask(dailyTimedId, "Daily pills", tomorrowMillis + 86_400_000L, RepeatRule.DAILY, TaskType.TIMED, TaskPriority.MEDIUM)
        val updatedDailyTimed = testDb.taskDao().getTaskById(dailyTimedId)!!
        assertEquals(today, updatedDailyTimed.scheduledEpochDay)
        assertEquals(today, StreakCalculator.epochDay(updatedDailyTimed.dueAtMillis!!))

        // Complete Daily + Timed -> spawns tomorrow, Redo deletes tomorrow spawn, Re-complete then Delete deletes BOTH
        repo.completeTask(dailyTimedId, now)
        assertEquals(1, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily pills" && !it.isCompleted && it.scheduledEpochDay == today + 1L })
        repo.uncompleteTask(dailyTimedId, now)
        assertEquals(1, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily pills" })
        repo.completeTask(dailyTimedId, now)
        assertEquals(2, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily pills" })
        repo.deleteTask(dailyTimedId)
        assertEquals("Deleting completed Daily Timed must also clean up hidden tomorrow spawn", 0, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily pills" })

        // 2. Daily + Generic -> Create, Complete, Redo, Complete, Delete (cleans up tomorrow spawn too)
        val dailyGenId = repo.addTask("Daily stretch", dueAtMillis = null, repeatRule = RepeatRule.DAILY, priority = TaskPriority.LOW, nowMillis = now)
        repo.completeTask(dailyGenId, now)
        assertEquals(2, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily stretch" })
        repo.uncompleteTask(dailyGenId, now)
        assertEquals(1, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily stretch" && !it.isCompleted })
        repo.completeTask(dailyGenId, now)
        repo.deleteTask(dailyGenId)
        assertEquals(0, testDb.taskDao().getAllTasksOnce().count { it.title == "Daily stretch" })

        // 3. Once + Timed due TOMORROW -> preserves tomorrow date, completed today logs completedAtMillis on TODAY
        val onceFutureId = repo.addTask("Submit taxes", dueAtMillis = tomorrowMillis, repeatRule = RepeatRule.NONE, priority = TaskPriority.HIGH, nowMillis = now)
        val onceFuture = testDb.taskDao().getTaskById(onceFutureId)!!
        assertEquals(today + 1L, onceFuture.scheduledEpochDay)
        assertTrue(EscalationCalculator.isVisibleForActiveToday(onceFuture, today))
        repo.completeTask(onceFutureId, now)
        val onceFutureDone = testDb.taskDao().getTaskById(onceFutureId)!!
        assertEquals(today, StreakCalculator.epochDay(onceFutureDone.completedAtMillis!!))
        repo.uncompleteTask(onceFutureId, now)
        val onceFutureRedone = testDb.taskDao().getTaskById(onceFutureId)!!
        assertFalse(onceFutureRedone.isCompleted)
        assertEquals(today + 1L, onceFutureRedone.scheduledEpochDay)
        repo.deleteTask(onceFutureId)
        assertNull(testDb.taskDao().getTaskById(onceFutureId))

        // 4. Once + Generic -> Create, Complete, Redo, Delete
        val onceGenId = repo.addTask("Call dentist", dueAtMillis = null, repeatRule = RepeatRule.NONE, priority = TaskPriority.MEDIUM, nowMillis = now)
        repo.completeTask(onceGenId, now)
        repo.uncompleteTask(onceGenId, now)
        repo.deleteTask(onceGenId)
        assertNull(testDb.taskDao().getTaskById(onceGenId))

        // 5. Deleting Day 1 completed Daily must preserve Day 2 if Day 2 is already active today or completed
        val yesterdayMs = now - 86_400_000L
        val day1Id = repo.addTask("Journal", dueAtMillis = null, repeatRule = RepeatRule.DAILY, priority = TaskPriority.MEDIUM, nowMillis = yesterdayMs)
        repo.completeTask(day1Id, yesterdayMs)
        val day1After = testDb.taskDao().getTaskById(day1Id)!!
        val day2Id = day1After.spawnedNextTaskId!!
        repo.deleteTask(day1Id)
        assertTrue("Day 2 task scheduled today must NOT be deleted when cleaning yesterday's log", testDb.taskDao().getTaskById(day2Id) != null)
        repo.deleteTask(day2Id)
    }

    @Test
    fun ui_allCombinations_dailyTimeOnceFutureCalendarSyncRedoDeleteAndWidgetIntent() {
        runBlocking {
            MoodNagApp.container(appContext).database.clearAllTables()
        }
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("Tasks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Tasks").performClick()
        composeRule.waitForIdle()

        // 0. Empty Active state has NO "Create task" button
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("All clear"))
        composeRule.onNodeWithText("All clear").assertIsDisplayed()
        assertTrue("Create task button must be removed from empty state", composeRule.onAllNodesWithText("Create task").fetchSemanticsNodes().isEmpty())

        val todayEpoch = StreakCalculator.epochDay(System.currentTimeMillis())
        val tomorrowEpoch = todayEpoch + 1L
        val tomorrowDate = LocalDate.ofEpochDay(tomorrowEpoch)

        // 1. Daily + Timed: skips DatePicker, displays time only (not date), Complete -> Redo -> Swipe Delete
        val dailyTimedTitle = "Vitamins daily timed"
        composeRule.onNodeWithText("Add task").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput(dailyTimedTitle)
        composeRule.onNodeWithText("Daily").performScrollTo().performClick()
        composeRule.onNodeWithText("Pick time").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("Daily repeat must NOT open DatePicker", composeRule.onAllNodesWithText("Next").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Due time").assertIsDisplayed()
        composeRule.onNodeWithText("Set").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(dailyTimedTitle).fetchSemanticsNodes().isNotEmpty()
        }
        val todayMonthPrefix = LocalDate.ofEpochDay(todayEpoch).format(java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.getDefault()))
        assertTrue(
            "Daily timed active card must show time only without month/date prefix",
            composeRule.onAllNodes(hasText("$todayMonthPrefix ", substring = true) and hasAnyAncestor(hasTestTag("task_card_$dailyTimedTitle"))).fetchSemanticsNodes().isEmpty()
        )
        // Complete -> Done tab -> verify Today has it, Tomorrow does NOT
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$dailyTimedTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(dailyTimedTitle).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$todayEpoch"))
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$tomorrowEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("calendar_pending_dot_$tomorrowEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(dailyTimedTitle))
        composeRule.onNodeWithText(dailyTimedTitle).assertIsDisplayed()

        // Redo from Done -> goes back to Active, Today dot gone
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(hasTestTag("task_card_$dailyTimedTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(dailyTimedTitle).fetchSemanticsNodes().isEmpty()
        }
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("task_card_$dailyTimedTitle"))
        composeRule.onNodeWithTag("task_card_$dailyTimedTitle").performTouchInput { swipeLeft() }
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(dailyTimedTitle).fetchSemanticsNodes().isEmpty()
        }

        // 2. Once + Timed due TOMORROW -> Complete TODAY -> ONLY on Today in Done Calendar (NOT Tomorrow!) -> Redo -> Delete
        val onceTomorrowTitle = "Flight check in"
        composeRule.onNodeWithText("Add task").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput(onceTomorrowTitle)
        composeRule.onNodeWithText("Once").performScrollTo().performClick()
        composeRule.onNodeWithText("Pick date & time").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
        if (tomorrowDate.monthValue == LocalDate.ofEpochDay(todayEpoch).monthValue) {
            val dayLabel = tomorrowDate.format(
                java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)
                    .withLocale(java.util.Locale.getDefault())
            )
            composeRule.onNodeWithText(dayLabel, substring = true).performClick()
        }
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isNotEmpty()
        }
        val tomorrowDatePrefix = tomorrowDate.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.getDefault()))
        assertTrue(
            "Once timed active card must show date & time",
            composeRule.onAllNodes(hasText("$tomorrowDatePrefix,", substring = true) and hasAnyAncestor(hasTestTag("task_card_$onceTomorrowTitle"))).fetchSemanticsNodes().isNotEmpty()
        )

        // Complete today
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$onceTomorrowTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isEmpty()
        }

        // Check Done Calendar: Today has it, Tomorrow MUST be empty with zero dots
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("calendar_day_$todayEpoch").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(onceTomorrowTitle))
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$todayEpoch"))
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue("Tomorrow must NOT have completed dot when finished today", composeRule.onAllNodesWithTag("calendar_done_dot_$tomorrowEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Today ·", substring = true))
        composeRule.onNodeWithTag("calendar_day_$tomorrowEpoch").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Tomorrow ·", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Completed-today task must NOT appear on Tomorrow in calendar", composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("No completed tasks", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_day_$todayEpoch").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(onceTomorrowTitle))
        composeRule.onNodeWithText(onceTomorrowTitle).assertIsDisplayed()

        // Swipe Right in Done tab -> Redo!
        composeRule.onNodeWithTag("task_card_$onceTomorrowTitle").performTouchInput { swipeRight() }
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isEmpty()
        }
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Verify back in Active -> Complete -> Delete from Done via Delete button
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(onceTomorrowTitle))
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$onceTomorrowTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("calendar_day_$todayEpoch").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(onceTomorrowTitle))
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$onceTomorrowTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(onceTomorrowTitle).fetchSemanticsNodes().isEmpty()
        }
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // 3. Daily Generic & Once Generic: create both -> complete Daily Generic -> delete Done -> delete Once Generic
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        val dailyGenTitle = "Stretch routine"
        val onceGenTitle = "Buy stamps"

        composeRule.onNodeWithText("Add task").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput(dailyGenTitle)
        composeRule.onNodeWithText("Daily").performScrollTo().performClick()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()

        composeRule.waitUntil(3_000L) { composeRule.onAllNodesWithText(dailyGenTitle).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Add task").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput(onceGenTitle)
        composeRule.onNodeWithText("Once").performScrollTo().performClick()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()

        composeRule.waitUntil(3_000L) { composeRule.onAllNodesWithText(onceGenTitle).fetchSemanticsNodes().isNotEmpty() }

        // Complete both, go Done -> Delete both
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$dailyGenTitle"))).performClick()
        composeRule.waitUntil(3_000L) { composeRule.onAllNodesWithText(dailyGenTitle).fetchSemanticsNodes().isEmpty() }
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$onceGenTitle"))).performClick()
        composeRule.waitUntil(3_000L) { composeRule.onAllNodesWithText("All clear").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(dailyGenTitle))
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$dailyGenTitle"))).performClick()
        composeRule.waitUntil(3_000L) { composeRule.onAllNodesWithText(dailyGenTitle).fetchSemanticsNodes().isEmpty() }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(onceGenTitle))
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$onceGenTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("No completed tasks", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // 4. Widget "+ Add task" intent directly opens Task Creation Form even from Settings tab,
        //    and completing creation from it adds directly to Active and closes cleanly.
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { activity ->
            val inTaskIntent = Intent(MainActivity.createOpenAddTaskIntent(activity)).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            activity.startActivity(inTaskIntent)
        }
        composeRule.waitUntil(4_000L) {
            composeRule.onAllNodesWithText("New task").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("New task").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("Widget quick task")
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Widget quick task").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_Widget quick task"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Widget quick task").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun ui_cycle2_switchOnceToDaily_toastUndo_carryoverDiscardKeep_andWidgetConfigVerified() {
        val repoApp = MoodNagApp.container(appContext).repository
        runBlocking {
            MoodNagApp.container(appContext).database.clearAllTables()
        }
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("Tasks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Tasks").performClick()
        composeRule.waitForIdle()

        val todayEpoch = StreakCalculator.epochDay(System.currentTimeMillis())
        val tomorrowEpoch = todayEpoch + 1L
        val tomorrowDate = LocalDate.ofEpochDay(tomorrowEpoch)
        val yesterdayEpoch = todayEpoch - 1L
        val yesterdayMillis = System.currentTimeMillis() - 86_400_000L

        // A. Switch Once (with tomorrow date picked) -> Daily in Editor drops tomorrow date & saves to Active today
        val switchedTitle = "Switched daily task"
        composeRule.onNodeWithText("Add task").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput(switchedTitle)
        composeRule.onNodeWithText("Once").performScrollTo().performClick()
        composeRule.onNodeWithText("Pick date & time").performScrollTo().performClick()
        composeRule.waitForIdle()
        if (tomorrowDate.monthValue == LocalDate.ofEpochDay(todayEpoch).monthValue) {
            val dayLabel = tomorrowDate.format(
                java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)
                    .withLocale(java.util.Locale.getDefault())
            )
            composeRule.onNodeWithText(dayLabel, substring = true).performClick()
        }
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set").performClick()
        composeRule.waitForIdle()

        // Switch Repeat to Daily -> editor pill drops tomorrow date and shows "h:mm a" only, then save
        composeRule.onNodeWithText("Daily").performScrollTo().performClick()
        composeRule.waitForIdle()
        val tomorrowShort = tomorrowDate.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.getDefault()))
        assertTrue(
            "Switching to Daily must drop future date from time pill",
            composeRule.onAllNodes(hasText("$tomorrowShort,", substring = true) and hasAnyAncestor(hasTestTag("task_editor_sheet"))).fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(switchedTitle).fetchSemanticsNodes().isNotEmpty()
        }
        // Must appear in Active TODAY without tomorrow date prefix
        assertTrue(
            composeRule.onAllNodes(hasText("$tomorrowShort,", substring = true) and hasAnyAncestor(hasTestTag("task_card_$switchedTitle"))).fetchSemanticsNodes().isEmpty()
        )

        // B. Complete switched Daily task -> click Toast "Undo" -> returns to Active & tomorrow spawn deleted
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_$switchedTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(switchedTitle).fetchSemanticsNodes().isNotEmpty()
        }
        // Delete via card button cleanly
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$switchedTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(switchedTitle).fetchSemanticsNodes().isEmpty()
        }

        // C. Carryover Once Generic from yesterday: "Keep today" moves out of carryover into Active; "Discard" deletes
        val keepTitle = "Keep me today"
        val discardTitle = "Discard old task"
        runBlocking {
            repoApp.addTask(keepTitle, dueAtMillis = null, repeatRule = RepeatRule.NONE, priority = TaskPriority.HIGH, nowMillis = yesterdayMillis)
            repoApp.addTask(discardTitle, dueAtMillis = null, repeatRule = RepeatRule.NONE, priority = TaskPriority.LOW, nowMillis = yesterdayMillis)
        }
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Unfinished from earlier").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Discard")[0] // ensures Discard is present
        composeRule.onAllNodesWithText("Keep today")[0].performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Discard").fetchSemanticsNodes().size == 1
        }
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Unfinished from earlier").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(keepTitle))
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$keepTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(keepTitle).fetchSemanticsNodes().isEmpty()
        }
        // Yesterday must have NO leftover dots after Keep + Discard
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$yesterdayEpoch"))
        assertTrue(composeRule.onAllNodesWithTag("calendar_pending_dot_$yesterdayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // D. Verify Widget is resizable (horizontal|vertical) and uses SizeMode.Responsive
        val widgetManager = android.appwidget.AppWidgetManager.getInstance(appContext)
        val widgetProviderInfo = widgetManager.installedProviders.first {
            it.provider.packageName == appContext.packageName &&
                it.provider.className == com.moodnag.app.widget.MoodNagWidgetReceiver::class.java.name
        }
        assertEquals(android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH, widgetProviderInfo.resizeMode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            assertEquals(4, widgetProviderInfo.targetCellWidth)
            assertEquals(3, widgetProviderInfo.targetCellHeight)
        }
        assertTrue(com.moodnag.app.widget.MoodNagWidget().sizeMode is androidx.glance.appwidget.SizeMode.Responsive)

        // Verify Top-3 Widget selector picks due-soonest / urgent tasks + High priority ahead of distant Low tasks
        val nowMs = System.currentTimeMillis()
        val urgentLow = com.moodnag.app.data.local.TaskEntity(
            id = 101L,
            title = "Urgent low 10m",
            createdAtMillis = nowMs,
            dueAtMillis = nowMs + 10 * 60_000L,
            taskType = TaskType.TIMED.name,
            scheduledEpochDay = StreakCalculator.epochDay(nowMs),
            priority = TaskPriority.LOW.name
        )
        val highTomorrow = urgentLow.copy(
            id = 102L,
            title = "High tomorrow",
            dueAtMillis = nowMs + 28 * 3_600_000L,
            scheduledEpochDay = StreakCalculator.epochDay(nowMs) + 1L,
            priority = TaskPriority.HIGH.name
        )
        val medToday = urgentLow.copy(
            id = 103L,
            title = "Med 3h",
            dueAtMillis = nowMs + 3 * 3_600_000L,
            priority = TaskPriority.MEDIUM.name
        )
        val lowFar = urgentLow.copy(
            id = 104L,
            title = "Low far future",
            dueAtMillis = nowMs + 72 * 3_600_000L,
            scheduledEpochDay = StreakCalculator.epochDay(nowMs) + 3L,
            priority = TaskPriority.LOW.name
        )
        val top3 = EscalationCalculator.widgetTopTasks(listOf(lowFar, highTomorrow, medToday, urgentLow), nowMs, limit = 3)
        assertEquals(listOf("Urgent low 10m", "Med 3h", "High tomorrow"), top3.map { it.title })
    }

    @Test
    fun ui_cycle3_editTransitions_andFullFiveCombinationCalendarMatrix() {
        runBlocking {
            MoodNagApp.container(appContext).database.clearAllTables()
        }
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("Tasks").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Tasks").performClick()
        composeRule.waitForIdle()

        val now = System.currentTimeMillis()
        val todayEpoch = StreakCalculator.epochDay(now)
        val tomorrowEpoch = todayEpoch + 1L
        val tomorrowDate = LocalDate.ofEpochDay(tomorrowEpoch)
        val yesterdayEpoch = todayEpoch - 1L
        val tomorrowShort = tomorrowDate.format(
            java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.getDefault())
        )

        // 1. Create Once + Timed for TOMORROW -> Edit & tap "No time" -> stays visible in Active TODAY as Once Generic!
        val convertTitle = "Convert future timed"
        composeRule.onNodeWithText("Add task").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput(convertTitle)
        composeRule.onNodeWithText("Once").performScrollTo().performClick()
        composeRule.onNodeWithText("Pick date & time").performScrollTo().performClick()
        composeRule.waitForIdle()
        if (tomorrowDate.monthValue == LocalDate.ofEpochDay(todayEpoch).monthValue) {
            val dayLabel = tomorrowDate.format(
                java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)
                    .withLocale(java.util.Locale.getDefault())
            )
            composeRule.onNodeWithText(dayLabel, substring = true).performClick()
        }
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(convertTitle).fetchSemanticsNodes().isNotEmpty()
        }
        // Tap card -> Edit -> verify "Nudge" button is completely removed -> "No time" -> Save changes -> must stay visible in Active TODAY
        composeRule.onNode(hasText(convertTitle) and hasAnyAncestor(hasTestTag("task_card_$convertTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Nudge button must be removed from task editor", composeRule.onAllNodesWithText("Nudge").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("No time").performScrollTo().performClick()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(convertTitle).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isEmpty()
        }
        assertTrue(
            "Converted generic task must drop date text",
            composeRule.onAllNodes(hasText("$tomorrowShort,", substring = true) and hasAnyAncestor(hasTestTag("task_card_$convertTitle"))).fetchSemanticsNodes().isEmpty()
        )
        // Also edit to Daily Generic -> add time via "Pick time" (must skip DatePicker) -> Delete
        composeRule.onNode(hasText(convertTitle) and hasAnyAncestor(hasTestTag("task_card_$convertTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Daily").performScrollTo().performClick()
        composeRule.onNodeWithText("Pick time").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("Editing Daily task Pick time must skip DatePicker", composeRule.onAllNodesWithText("Next").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Set").performClick()
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$convertTitle"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText(convertTitle).fetchSemanticsNodes().isEmpty()
        }

        // 2. Full 5-combination Done Calendar Sync Matrix via Repository + UI verification:
        //    Once Timed Today, Once Timed Tomorrow, Once Generic, Daily Timed, Daily Generic
        val repoApp = MoodNagApp.container(appContext).repository
        runBlocking {
            val id1 = repoApp.addTask("Combo Once Today", dueAtMillis = now + 2 * 3_600_000L, repeatRule = RepeatRule.NONE, priority = TaskPriority.HIGH, nowMillis = now)
            val id2 = repoApp.addTask("Combo Once Tomorrow", dueAtMillis = now + 26 * 3_600_000L, repeatRule = RepeatRule.NONE, priority = TaskPriority.MEDIUM, nowMillis = now)
            val id3 = repoApp.addTask("Combo Once Generic", dueAtMillis = null, repeatRule = RepeatRule.NONE, priority = TaskPriority.LOW, nowMillis = now)
            val id4 = repoApp.addTask("Combo Daily Timed", dueAtMillis = now + 28 * 3_600_000L, repeatRule = RepeatRule.DAILY, priority = TaskPriority.HIGH, nowMillis = now)
            val id5 = repoApp.addTask("Combo Daily Generic", dueAtMillis = null, repeatRule = RepeatRule.DAILY, priority = TaskPriority.MEDIUM, nowMillis = now)
            listOf(id1, id2, id3, id4, id5).forEach { repoApp.completeTask(it, now) }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$todayEpoch"))
        composeRule.waitForIdle()

        // Today MUST have done dot & all 5 tasks; Tomorrow & Yesterday MUST have NO dots & NO tasks
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$tomorrowEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("calendar_pending_dot_$tomorrowEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$yesterdayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Today ·", substring = true))
        composeRule.onNodeWithTag("calendar_day_$tomorrowEpoch").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("No completed tasks", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("calendar_day_$todayEpoch").performClick()
        composeRule.waitForIdle()

        listOf(
            "Combo Once Today",
            "Combo Once Tomorrow",
            "Combo Once Generic",
            "Combo Daily Timed",
            "Combo Daily Generic"
        ).forEach { title ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
            composeRule.onNodeWithText(title).assertIsDisplayed()
        }

        // Redo Once Tomorrow & Daily Timed -> both leave Today calendar & return to Active with correct date format
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Combo Once Tomorrow"))
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(hasTestTag("task_card_Combo Once Tomorrow"))).performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Combo Daily Timed"))
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(hasTestTag("task_card_Combo Daily Timed"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Combo Daily Timed").fetchSemanticsNodes().isEmpty()
        }

        // Delete remaining 3 in Done -> Today dot must vanish
        listOf("Combo Once Today", "Combo Once Generic", "Combo Daily Generic").forEach { title ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
            composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$title"))).performClick()
            composeRule.waitUntil(3_000L) {
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty()
            }
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$todayEpoch"))
        assertTrue(composeRule.onAllNodesWithTag("calendar_done_dot_$todayEpoch", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Clean up the 2 redone tasks back in Active
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        listOf("Combo Once Tomorrow", "Combo Daily Timed").forEach { title ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
            composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$title"))).performClick()
            composeRule.waitUntil(3_000L) {
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty()
            }
        }

        // 3. Live UI Due-Date-First Character Emotion & Multi-Cycle Redo Flow:
        //    Create High priority task due tomorrow + Low priority task due in 12 mins.
        //    Character mood MUST become Angry (not Happy!) and cite Low 12m task.
        runBlocking {
            repoApp.addTask("High distant task", dueAtMillis = now + 26 * 3_600_000L, repeatRule = RepeatRule.NONE, priority = TaskPriority.HIGH, nowMillis = now)
            repoApp.addTask("Low urgent pill", dueAtMillis = now + 12 * 60_000L, repeatRule = RepeatRule.NONE, priority = TaskPriority.LOW, nowMillis = now)
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Angry", substring = true))
        composeRule.onNodeWithText("Angry", substring = true).assertIsDisplayed()
        composeRule.onNode(hasText("Low urgent pill", substring = true) and hasAnyAncestor(hasTestTag("task_card_Low urgent pill")).not()).assertIsDisplayed()

        // Complete 12m task -> mood changes away from Angry -> Redo from Done -> returns to Active & Angry!
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Low urgent pill"))
        composeRule.onNode(hasContentDescription("Mark done") and hasAnyAncestor(hasTestTag("task_card_Low urgent pill"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Angry", substring = true).fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Low urgent pill"))
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(hasTestTag("task_card_Low urgent pill"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Low urgent pill").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Angry", substring = true))
        composeRule.onNodeWithText("Angry", substring = true).assertIsDisplayed()

        // Also test Yesterday Daily completed -> Redo moves it out of Done tab cleanly to Active Today (not stuck in Done!)
        val yMillis = now - 86_400_000L
        runBlocking {
            val yDaily = repoApp.addTask("Yesterday daily", dueAtMillis = null, repeatRule = RepeatRule.DAILY, priority = TaskPriority.MEDIUM, nowMillis = yMillis)
            repoApp.completeTask(yDaily, yMillis)
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Done"))
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("calendar_day_$yesterdayEpoch"))
        composeRule.onNodeWithTag("calendar_day_$yesterdayEpoch").performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Yesterday daily").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("Redo") and hasAnyAncestor(hasTestTag("task_card_Yesterday daily"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Yesterday daily").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Active"))
        composeRule.onNodeWithText("Active").performClick()
        listOf("High distant task", "Low urgent pill", "Yesterday daily").forEach { title ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
            composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_$title"))).performClick()
            composeRule.waitUntil(3_000L) {
                composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty()
            }
        }

        // 4. Aged overdue task edited in UI -> shows "Only future date and time can be selected" & disables Save until fixed
        runBlocking {
            MoodNagApp.container(appContext).database.taskDao().insert(
                com.moodnag.app.data.local.TaskEntity(
                    title = "Aged overdue check",
                    createdAtMillis = now - 3 * 3_600_000L,
                    dueAtMillis = now - 30 * 60_000L,
                    taskType = TaskType.TIMED.name,
                    scheduledEpochDay = todayEpoch,
                    priority = TaskPriority.MEDIUM.name
                )
            )
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Aged overdue check"))
        composeRule.onNode(hasText("Aged overdue check") and hasAnyAncestor(hasTestTag("task_card_Aged overdue check"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Only future date and time can be selected").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("editor_submit_btn").assertExists()
        // Switching to "No time" clears the past-due error and enables saving cleanly
        composeRule.onNodeWithText("No time").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Only future date and time can be selected").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("editor_submit_btn").performScrollTo().performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Edit task").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNode(hasContentDescription("Delete") and hasAnyAncestor(hasTestTag("task_card_Aged overdue check"))).performClick()
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithText("Aged overdue check").fetchSemanticsNodes().isEmpty()
        }
    }
}
