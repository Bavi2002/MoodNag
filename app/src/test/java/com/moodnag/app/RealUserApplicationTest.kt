package com.moodnag.app

import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.data.local.StreakStatsEntity
import com.moodnag.app.data.local.TaskEntity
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
import com.moodnag.app.scheduler.EscalationScheduler
import com.moodnag.app.ui.mascot.MascotPaletteResolver
import com.moodnag.app.voice.VoiceTaskParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

class RealUserApplicationTest {

    private fun localTimeMillis(
        year: Int = 2026,
        month: Int = Calendar.NOVEMBER,
        day: Int = 25,
        hour: Int = 10,
        minute: Int = 0
    ): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun isAllCapsShouting(text: String): Boolean {
        val words = text.split(Regex("""\s+"""))
            .map { it.filter { ch -> ch.isLetter() } }
            .filter { it.length >= 3 }
        if (words.size < 2) return false
        return words.all { word -> word.all { it.isUpperCase() } }
    }

    private fun startsWithCapitalLetter(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed[0].isDigit()) return true
        val firstLetter = trimmed.firstOrNull { it.isLetter() } ?: return false
        return firstLetter.isUpperCase()
    }

    @Test
    fun escalation_threeStagesBeforeDueAndPriorityAdjustedLeadWindows() {
        val dueAt = localTimeMillis(hour = 16, minute = 0)
        val mediumTask = TaskEntity(
            id = 7L,
            title = "Submit assignment",
            createdAtMillis = dueAt - 5 * 3_600_000L,
            dueAtMillis = dueAt,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.MEDIUM.name
        )

        // > 3h before due: Happy
        assertNull(EscalationCalculator.currentStageForTask(mediumTask, dueAt - 200 * 60_000L))
        assertEquals(MascotMood.HAPPY, EscalationCalculator.worstMood(listOf(mediumTask), dueAt - 200 * 60_000L))

        // 3 escalating stages BEFORE due: 3h (180m), 1h (60m), 15m
        assertEquals(EscalationStage.STAGE_0_HEADS_UP, EscalationCalculator.currentStageForTask(mediumTask, dueAt - 180 * 60_000L))
        assertEquals(EscalationStage.STAGE_1_CLOSING_IN, EscalationCalculator.currentStageForTask(mediumTask, dueAt - 60 * 60_000L))
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.currentStageForTask(mediumTask, dueAt - 15 * 60_000L))
        assertEquals(MascotMood.URGENT, EscalationCalculator.worstMood(listOf(mediumTask), dueAt - 10 * 60_000L))

        // Single unified stage AT / AFTER due
        assertEquals(EscalationStage.STAGE_3_OVERDUE, EscalationCalculator.currentStageForTask(mediumTask, dueAt))
        assertEquals(EscalationStage.STAGE_3_OVERDUE, EscalationCalculator.currentStageForTask(mediumTask, dueAt + 60 * 60_000L))
        assertEquals(MascotMood.OVERDUE, EscalationCalculator.worstMood(listOf(mediumTask), dueAt + 300 * 60_000L))

        // High priority notifies slightly earlier (1.25x = 225m / 75m / 18.75m),
        // while Low/Medium NEVER delay past canonical due windows (180m / 60m / 15m -> Low at 15m IS Angry!)
        val highTask = mediumTask.copy(priority = TaskPriority.HIGH.name)
        val lowTask = mediumTask.copy(priority = TaskPriority.LOW.name)
        val checkAt200m = dueAt - 200 * 60_000L
        assertEquals(EscalationStage.STAGE_0_HEADS_UP, EscalationCalculator.currentStageForTask(highTask, checkAt200m))
        assertNull(EscalationCalculator.currentStageForTask(lowTask, checkAt200m))
        val checkAt15m = dueAt - 15 * 60_000L
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.currentStageForTask(highTask, checkAt15m))
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.currentStageForTask(lowTask, checkAt15m))

        // Due-date-first emotion: Low-priority task ending in 12m overrides High-priority task due tomorrow
        val now = localTimeMillis(hour = 10, minute = 0)
        val highTomorrow = TaskEntity(
            id = 88L,
            title = "Quarterly deck",
            createdAtMillis = now,
            dueAtMillis = now + 26 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.HIGH.name
        )
        val lowClosingIn = TaskEntity(
            id = 89L,
            title = "Water plants",
            createdAtMillis = now,
            dueAtMillis = now + 12 * 60_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.LOW.name
        )
        val pendingPair = listOf(highTomorrow, lowClosingIn)
        assertEquals(MascotMood.URGENT, EscalationCalculator.worstMood(pendingPair, now))
        assertEquals("Water plants", EscalationCalculator.mostUrgentPendingTask(pendingPair, now)?.title)

        // Completed task returns Happy
        assertEquals(MascotMood.HAPPY, EscalationCalculator.worstMood(listOf(mediumTask.copy(isCompleted = true)), dueAt + 300 * 60_000L))
    }

    @Test
    fun genericTasks_omitPerCardClosingInAndEscalateCollectivelyBeforeMidnight() {
        val zone = TimeZone.getDefault().toZoneId()
        val morning = localTimeMillis(day = 25, hour = 9, minute = 5)
        val afternoon = localTimeMillis(day = 25, hour = 13, minute = 35)
        val evening = localTimeMillis(day = 25, hour = 18, minute = 5)
        val lateNight = localTimeMillis(day = 25, hour = 22, minute = 35)
        val nextDay = localTimeMillis(day = 26, hour = 8, minute = 0)
        val todayEpoch = StreakCalculator.epochDay(morning, zone)

        val generic = TaskEntity(
            id = 12L,
            title = "Brush teeth",
            createdAtMillis = morning,
            dueAtMillis = null,
            taskType = TaskType.GENERIC.name,
            scheduledEpochDay = todayEpoch,
            priority = TaskPriority.LOW.name
        )

        // Same-day generic card stays clean without per-card "Closing in" label
        assertNull(EscalationCalculator.currentStageForTask(generic, morning))
        assertNull(EscalationCalculator.currentStageForTask(generic, afternoon))
        assertNull(EscalationCalculator.currentStageForTask(generic, evening))
        assertEquals("", EscalationCalculator.formatRelativeDue(generic, morning))
        assertEquals(EscalationStage.STAGE_3_OVERDUE, EscalationCalculator.currentStageForTask(generic, nextDay))

        // Generic due date is midnight (12:00 AM tonight): at 10 PM it beats High task due 3 days away
        val highFuture = TaskEntity(
            id = 13L,
            title = "Long project",
            createdAtMillis = morning,
            dueAtMillis = lateNight + 72 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.HIGH.name
        )
        assertEquals("Brush teeth", EscalationCalculator.mostUrgentPendingTask(listOf(highFuture, generic), lateNight)?.title)
        assertEquals(MascotMood.URGENT, EscalationCalculator.worstMood(listOf(highFuture, generic), lateNight))

        // Collective mood & progressive evening slots escalate toward angry before 12:00 AM
        assertEquals(EscalationStage.STAGE_0_HEADS_UP, EscalationCalculator.genericStageForTimeOfDay(morning))
        assertEquals(EscalationStage.STAGE_1_CLOSING_IN, EscalationCalculator.genericStageForTimeOfDay(afternoon))
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.genericStageForTimeOfDay(evening))
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.genericStageForSlot(4, 19))
        assertEquals(EscalationStage.STAGE_2_URGENT, EscalationCalculator.genericStageForSlot(11, 23))
    }

    @Test
    fun streakNotifications_fireEvenWithZeroTasksAndCiteStreakDays() {
        val activeStreakNoTasks = PersonaCopyEngine.pickStreakReminderNotification(
            persona = Persona.ANGRY_COACH,
            streakDays = 5,
            pendingCount = 0
        )
        assertTrue(activeStreakNoTasks.body.contains("5"))
        assertTrue(activeStreakNoTasks.body.lowercase().contains("streak"))

        val zeroStreakNoTasks = PersonaCopyEngine.pickStreakReminderNotification(
            persona = Persona.GUILT_BESTIE,
            streakDays = 0,
            pendingCount = 0
        )
        assertTrue(startsWithCapitalLetter(zeroStreakNoTasks.title))
        assertTrue(startsWithCapitalLetter(zeroStreakNoTasks.body))
    }

    @Test
    fun personas_sixTotalFourFreeTwoDiamondAndDistinctPalettes() {
        assertEquals(6, Persona.entries.size)
        val freePersonas = Persona.entries.filter { it.unlockCost == 0 }
        val paidPersonas = Persona.entries.filter { it.unlockCost > 0 }
        assertEquals(4, freePersonas.size)
        assertEquals(2, paidPersonas.size)
        assertEquals(setOf(Persona.FOCUS_BOT, Persona.SAGE_OWL), paidPersonas.toSet())

        val disallowedEmojis = setOf("💀", "🤬", "😼", "🥀", "🌥️", "⛈️")
        for (persona in Persona.entries) {
            val emojis = MascotMood.entries.map { persona.emojiForMood(it) }.toSet()
            assertEquals("Expected unique emoji per mood for $persona", MascotMood.entries.size, emojis.size)
            assertTrue("Non-standard emoji found for $persona", emojis.none { it in disallowedEmojis })
        }

        // Six free themes available with distinct palettes across all 6 personas
        assertEquals(6, AppTheme.entries.size)
        for (theme in AppTheme.entries) {
            for (mood in MascotMood.entries) {
                val palettes = Persona.entries.map { MascotPaletteResolver.resolve(theme, mood, it) }
                val distinctCombinations = palettes.map { Triple(it.bodyFill, it.characterDetail, it.bellyFill) }.toSet()
                assertEquals(
                    "Personas collapsed in theme=$theme mood=$mood",
                    Persona.entries.size,
                    distinctCombinations.size
                )
            }
        }

        // 4 original personas unlock with 0 diamonds; Byte (80) & Ollie (120) require diamonds
        val broke = StreakStatsEntity(diamonds = 40)
        freePersonas.forEach { freePersona ->
            assertTrue(StreakCalculator.unlockPersona(broke, freePersona) is ShopPurchaseResult.Success)
        }
        assertTrue(StreakCalculator.unlockPersona(broke, Persona.FOCUS_BOT) is ShopPurchaseResult.Rejected)
        assertTrue(StreakCalculator.unlockPersona(broke, Persona.SAGE_OWL) is ShopPurchaseResult.Rejected)

        val funded = StreakStatsEntity(diamonds = 100)
        val unlockedRes = StreakCalculator.unlockPersona(funded, Persona.FOCUS_BOT) as ShopPurchaseResult.Success
        assertEquals(20, unlockedRes.updatedStats.diamonds)
        assertTrue(Persona.FOCUS_BOT.isUnlocked(unlockedRes.updatedStats.unlockedPersonasMask))
    }

    @Test
    fun priority_alwaysSortsHighMediumLowAndEarlierDueWithinSamePriority() {
        val now = localTimeMillis(hour = 10, minute = 0)
        val lowSooner = TaskEntity(
            id = 1L,
            title = "Low task",
            createdAtMillis = now,
            dueAtMillis = now + 2 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.LOW.name
        )
        val highLater = TaskEntity(
            id = 2L,
            title = "High later",
            createdAtMillis = now,
            dueAtMillis = now + 5 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.HIGH.name
        )
        val highSooner = TaskEntity(
            id = 4L,
            title = "High sooner",
            createdAtMillis = now,
            dueAtMillis = now + 1 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.HIGH.name
        )
        val medMid = TaskEntity(
            id = 3L,
            title = "Med task",
            createdAtMillis = now,
            dueAtMillis = now + 3 * 3_600_000L,
            taskType = TaskType.TIMED.name,
            priority = TaskPriority.MEDIUM.name
        )

        val sorted = EscalationCalculator.sortByPriority(
            listOf(lowSooner, highLater, medMid, highSooner),
            now
        )
        assertEquals(listOf("High sooner", "High later", "Med task", "Low task"), sorted.map { it.title })
    }

    @Test
    fun gamification_onTimeCompletionAwardsMoreDiamondsAndGoalAndMilestoneBonuses() {
        val zone = TimeZone.getDefault().toZoneId()
        val day1 = localTimeMillis(day = 10, hour = 9)
        val day2 = localTimeMillis(day = 11, hour = 9)
        val day3 = localTimeMillis(day = 12, hour = 9)

        val onTimeOut = StreakCalculator.applyCompletion(
            current = StreakStatsEntity(),
            nowMillis = day1,
            dailyGoal = 2,
            completedOnTime = true,
            zoneId = zone
        )
        val lateOut = StreakCalculator.applyCompletion(
            current = StreakStatsEntity(),
            nowMillis = day1,
            dailyGoal = 2,
            completedOnTime = false,
            zoneId = zone
        )
        assertTrue(onTimeOut.diamondsEarned > lateOut.diamondsEarned)

        val goalOut = StreakCalculator.applyCompletion(
            current = onTimeOut.updatedStats,
            nowMillis = day1 + 3_600_000L,
            dailyGoal = 2,
            completedOnTime = true,
            zoneId = zone
        )
        assertTrue(goalOut.reachedDailyGoal)
        assertEquals(StreakCalculator.DIAMONDS_ON_TIME + StreakCalculator.DIAMONDS_DAILY_GOAL, goalOut.diamondsEarned)

        val day2Out = StreakCalculator.applyCompletion(goalOut.updatedStats, day2, dailyGoal = 2, zoneId = zone)
        val day3Out = StreakCalculator.applyCompletion(day2Out.updatedStats, day3, dailyGoal = 2, zoneId = zone)
        assertEquals(3, day3Out.updatedStats.currentStreak)
        assertTrue(day3Out.earnedNewShield)
        assertTrue(day3Out.diamondsEarned >= StreakCalculator.DIAMONDS_ON_TIME + 30)
    }

    @Test
    fun gamification_buyStreakShieldTodayPassRestoreAndWearableGearWithDiamonds() {
        val zone = TimeZone.getDefault().toZoneId()
        val today = localTimeMillis(day = 25, hour = 11)
        val todayEpoch = StreakCalculator.epochDay(today, zone)

        assertEquals(
            listOf(MascotAura.NONE, MascotAura.SHADES, MascotAura.HEADPHONES, MascotAura.CROWN),
            MascotAura.entries
        )

        val richStats = StreakStatsEntity(
            currentStreak = 0,
            longestStreak = 6,
            diamonds = 250,
            lostStreakValue = 6,
            lostStreakEpochDay = todayEpoch
        )

        val shieldRes = StreakCalculator.buyStreakShield(richStats) as ShopPurchaseResult.Success
        assertEquals(200, shieldRes.updatedStats.diamonds)
        assertEquals(1, shieldRes.updatedStats.streakShields)

        val restoreRes = StreakCalculator.buyStreakRestore(shieldRes.updatedStats, today, zone) as ShopPurchaseResult.Success
        assertEquals(120, restoreRes.updatedStats.diamonds)
        assertEquals(6, restoreRes.updatedStats.currentStreak)

        val gearRes = StreakCalculator.buyOrEquipAura(restoreRes.updatedStats, MascotAura.CROWN) as ShopPurchaseResult.Success
        assertEquals(0, gearRes.updatedStats.diamonds)
        assertEquals(MascotAura.CROWN.name, gearRes.updatedStats.equippedAura)

        val passTarget = StreakStatsEntity(currentStreak = 4, lastCompletedEpochDay = todayEpoch - 1L, diamonds = 50)
        val passRes = StreakCalculator.buyStreakPassForToday(passTarget, today, zone) as ShopPurchaseResult.Success
        assertEquals(10, passRes.updatedStats.diamonds)
        assertFalse(StreakCalculator.isStreakAtRiskToday(passRes.updatedStats, today, zone))
    }

    @Test
    fun genericWorkflow_rampingMidnightSlotsAndExactTimeWithoutTaskNames() {
        val dayStart = localTimeMillis(hour = 0, minute = 5)
        val slots = EscalationScheduler.computeGenericCheckInTriggerTimesForDay(dayStart)

        assertTrue("Expected denser ramping schedule before midnight", slots.size >= 8)
        assertTrue(slots.zipWithNext().all { (a, b) -> a < b })
        // Evening slots become progressively denser than daytime gaps
        val afternoonGap = slots[2] - slots[1]
        val finalGap = slots.last() - slots[slots.lastIndex - 1]
        assertTrue("Evening intervals must tighten before 12:00 AM", finalGap < afternoonGap)

        val endOfDay = localTimeMillis(hour = 23, minute = 59)
        assertTrue(slots.last() <= endOfDay)

        for (persona in Persona.entries) {
            for (slot in listOf(0, 3, 6, 11)) {
                val msg = PersonaCopyEngine.pickGenericCheckInNotification(
                    persona = persona,
                    pendingGenericCount = 3,
                    slotIndex = slot,
                    timeLeftTodayLabel = "15m"
                )
                assertTrue(startsWithCapitalLetter(msg.title))
                assertTrue(startsWithCapitalLetter(msg.body))
                assertTrue("Generic notification must include exact time left today", msg.body.contains("15m") || msg.title.contains("15m"))
                assertFalse(msg.body.contains("Brush teeth"))
            }
        }
    }

    @Test
    fun repeatRules_onceAndDailyOnlyHideTomorrowSpawnTodayAndRolloverDaily() {
        assertEquals(
            listOf(RepeatRule.NONE, RepeatRule.DAILY),
            RepeatRule.entries
        )
        assertEquals(RepeatRule.NONE, RepeatRule.fromNameOrDefault("WEEKDAYS"))
        assertEquals(RepeatRule.NONE, RepeatRule.fromNameOrDefault("WEEKEND"))
        assertEquals(RepeatRule.DAILY, RepeatRule.fromNameOrDefault("DAILY"))

        val friday9Am = localTimeMillis(year = 2026, month = Calendar.NOVEMBER, day = 27, hour = 9, minute = 0)
        val fridayEpoch = StreakCalculator.epochDay(friday9Am)
        val tomorrowEpoch = fridayEpoch + 1L

        assertEquals(tomorrowEpoch, EscalationCalculator.nextOccurrenceEpochDay(fridayEpoch, RepeatRule.DAILY, fridayEpoch))
        assertNull(EscalationCalculator.nextOccurrenceEpochDay(fridayEpoch, RepeatRule.NONE, fridayEpoch))

        // Completing Daily (generic or timed) spawns tomorrow's copy -> hidden TODAY, visible TOMORROW
        val spawnedTomorrowGeneric = TaskEntity(
            id = 50L,
            title = "Brush teeth",
            createdAtMillis = friday9Am,
            dueAtMillis = null,
            repeatRule = RepeatRule.DAILY.name,
            taskType = TaskType.GENERIC.name,
            scheduledEpochDay = tomorrowEpoch
        )
        val spawnedTomorrowTimed = TaskEntity(
            id = 51L,
            title = "Take vitamins",
            createdAtMillis = friday9Am,
            dueAtMillis = friday9Am + 86_400_000L,
            repeatRule = RepeatRule.DAILY.name,
            taskType = TaskType.TIMED.name,
            scheduledEpochDay = tomorrowEpoch
        )
        assertFalse(EscalationCalculator.isVisibleForActiveToday(spawnedTomorrowGeneric, fridayEpoch))
        assertFalse(EscalationCalculator.isVisibleForActiveToday(spawnedTomorrowTimed, fridayEpoch))
        assertTrue(EscalationCalculator.isVisibleForActiveToday(spawnedTomorrowGeneric, tomorrowEpoch))
        assertTrue(EscalationCalculator.isVisibleForActiveToday(spawnedTomorrowTimed, tomorrowEpoch))

        // Unfinished yesterday Daily stays visible in Active today (no Keep/Discard prompt)
        val yesterdayUnfinishedDaily = spawnedTomorrowGeneric.copy(id = 52L, scheduledEpochDay = fridayEpoch - 1L)
        assertTrue(EscalationCalculator.isVisibleForActiveToday(yesterdayUnfinishedDaily, fridayEpoch))

        // Future Once timed task remains visible cleanly
        val futureOnceTimed = spawnedTomorrowTimed.copy(id = 53L, repeatRule = RepeatRule.NONE.name)
        assertTrue(EscalationCalculator.isVisibleForActiveToday(futureOnceTimed, fridayEpoch))
    }

    @Test
    fun voice_parsesTimedGenericPriorityAndRepeatPhrases() {
        val now = localTimeMillis(hour = 10, minute = 0)

        val rel = VoiceTaskParser.parse("remind me to buy groceries in 30 minutes", now)
        assertEquals("Buy groceries", rel.title)
        assertEquals(TaskType.TIMED, rel.taskType)
        assertEquals(now + 30 * 60_000L, rel.dueAtMillis)

        val urgent = VoiceTaskParser.parse("urgent finish the report by 5 pm", now)
        assertEquals("Finish the report", urgent.title)
        assertEquals(TaskPriority.HIGH, urgent.priority)
        assertEquals(localTimeMillis(hour = 17, minute = 0), urgent.dueAtMillis)

        val dailyGeneric = VoiceTaskParser.parse("brush teeth daily", now)
        assertEquals("Brush teeth", dailyGeneric.title)
        assertEquals(TaskType.GENERIC, dailyGeneric.taskType)
        assertEquals(RepeatRule.DAILY, dailyGeneric.repeatRule)
        assertNull(dailyGeneric.dueAtMillis)

        // Daily timed voice phrase ignores "tomorrow" date and keeps time on today
        val dailyTimed = VoiceTaskParser.parse("take vitamins tomorrow at 9 pm daily", now)
        assertEquals("Take vitamins", dailyTimed.title)
        assertEquals(TaskType.TIMED, dailyTimed.taskType)
        assertEquals(RepeatRule.DAILY, dailyTimed.repeatRule)
        assertEquals(localTimeMillis(hour = 21, minute = 0), dailyTimed.dueAtMillis)

        // Once timed voice phrase preserves "tomorrow" date AND time
        val onceTomorrow = VoiceTaskParser.parse("pay rent tomorrow at 9 am", now)
        assertEquals(RepeatRule.NONE, onceTomorrow.repeatRule)
        assertEquals(localTimeMillis(day = 26, hour = 9, minute = 0), onceTomorrow.dueAtMillis)
    }

    @Test
    fun dailyAlignment_andExactRedoRollbackAcrossGenericTimedLateAndGoal() {
        val zone = TimeZone.getDefault().toZoneId()
        val today = localTimeMillis(day = 25, hour = 10, minute = 0)
        val todayEpoch = StreakCalculator.epochDay(today, zone)
        val futureTime = localTimeMillis(day = 28, hour = 17, minute = 45)
        val aligned = EscalationCalculator.alignTimestampToEpochDay(futureTime, todayEpoch)
        assertEquals(localTimeMillis(day = 25, hour = 17, minute = 45), aligned)
        assertEquals(todayEpoch, StreakCalculator.epochDay(aligned, zone))

        // Generic task 1 done while 1 generic task remains -> todayCompleted = 1, streak locked = false
        val start = StreakStatsEntity(
            currentStreak = 2,
            longestStreak = 2,
            lastCompletedEpochDay = todayEpoch - 1L,
            diamonds = 100
        )
        val afterG1 = StreakCalculator.applyCompletion(
            current = start,
            nowMillis = today,
            dailyGoal = 2,
            completedOnTime = true,
            allGenericDoneToday = false,
            zoneId = zone
        ).updatedStats
        assertEquals(1, StreakCalculator.effectiveTodayCompleted(afterG1, today, zone))
        assertEquals(2, afterG1.currentStreak)
        assertEquals(todayEpoch - 1L, afterG1.lastCompletedEpochDay)
        assertEquals(115, afterG1.diamonds)

        // Task 2 done (late, unlocks allGenericDoneToday = true + daily goal + 3d milestone)
        val afterG2 = StreakCalculator.applyCompletion(
            current = afterG1,
            nowMillis = today + 60_000L,
            dailyGoal = 2,
            completedOnTime = false,
            allGenericDoneToday = true,
            zoneId = zone
        ).updatedStats
        assertEquals(2, StreakCalculator.effectiveTodayCompleted(afterG2, today, zone))
        assertEquals(3, afterG2.currentStreak)
        assertEquals(todayEpoch, afterG2.lastCompletedEpochDay)
        assertEquals(115 + 5 + 25 + 30, afterG2.diamonds)
        assertEquals(1, afterG2.streakShields)

        // Redo Task 2 (Generic) -> streak rolls back from 3 to 2, todayCompleted = 1, exact 60 diamonds + shield removed
        val afterRedoG2 = StreakCalculator.rollbackCompletionWithTodayHistory(
            current = afterG2,
            undoneCompletedAtMillis = today + 60_000L,
            undoneWasOnTime = false,
            remainingDoneTodayOnTimeFlags = listOf(true),
            dailyGoal = 2,
            allGenericDoneTodayAfterRedo = false,
            nowMillis = today + 120_000L,
            zoneId = zone,
            undoneWasGeneric = true
        )
        assertEquals(1, StreakCalculator.effectiveTodayCompleted(afterRedoG2, today, zone))
        assertEquals(2, afterRedoG2.currentStreak)
        assertEquals(todayEpoch - 1L, afterRedoG2.lastCompletedEpochDay)
        assertEquals(115, afterRedoG2.diamonds)
        assertEquals(0, afterRedoG2.streakShields)

        // Redo Task 1 -> back to exact baseline
        val afterRedoG1 = StreakCalculator.rollbackCompletionWithTodayHistory(
            current = afterRedoG2,
            undoneCompletedAtMillis = today,
            undoneWasOnTime = true,
            remainingDoneTodayOnTimeFlags = emptyList(),
            dailyGoal = 2,
            allGenericDoneTodayAfterRedo = false,
            nowMillis = today + 180_000L,
            zoneId = zone,
            undoneWasGeneric = true
        )
        assertEquals(0, StreakCalculator.effectiveTodayCompleted(afterRedoG1, today, zone))
        assertEquals(2, afterRedoG1.currentStreak)
        assertEquals(100, afterRedoG1.diamonds)
        assertEquals(-1L, afterRedoG1.prevAnchorEpochDay)
    }

    @Test
    fun copyAndLabels_exactRemainingTimeNeverRoundedAndFrequentGuiltVariety() {
        // Exact remaining time formatting never rounds 15m -> 1h or 42m -> 1h
        assertEquals("15m", EscalationCalculator.formatExactRemaining(15 * 60_000L))
        assertEquals("42m", EscalationCalculator.formatExactRemaining(42 * 60_000L))
        assertEquals("1h 23m", EscalationCalculator.formatExactRemaining(83 * 60_000L))
        assertEquals("14m 30s", EscalationCalculator.formatExactRemaining(14 * 60_000L + 30_000L))

        val random = Random(42)
        for (persona in Persona.entries) {
            for (stage in EscalationStage.entries) {
                for (priority in TaskPriority.entries) {
                    val distinctBodies = mutableSetOf<String>()
                    var lastId: String? = null
                    val recent = mutableListOf<String>()
                    repeat(12) {
                        val msg = PersonaCopyEngine.pickNotificationMessage(
                            persona = persona,
                            stage = stage,
                            taskTitle = "water the plants",
                            priority = priority,
                            exactRemainingLabel = "15m",
                            lastUsedMessageId = lastId,
                            recentMessageIds = recent.takeLast(20),
                            random = random
                        )
                        assertTrue(startsWithCapitalLetter(msg.title))
                        assertTrue(startsWithCapitalLetter(msg.body))
                        assertFalse(isAllCapsShouting(msg.title))
                        assertFalse(isAllCapsShouting(msg.body))
                        assertTrue(msg.body.contains("Water the plants"))
                        assertTrue("Notification with 15m remaining must state exact '15m': ${msg.body}", msg.body.contains("15m"))
                        assertFalse("Notification with 15m remaining must NOT falsely say 1 hour: ${msg.body}", msg.body.lowercase().contains("one hour") || msg.body.lowercase().contains("1 hour"))
                        assertNotEquals(lastId, msg.id)
                        lastId = msg.id
                        recent.add(msg.id)
                        distinctBodies.add(msg.body)
                    }
                    assertTrue("Expected varied unpredictable notifications for $persona/$stage/$priority", distinctBodies.size >= 4)
                }
            }

            // Frequent guilt & streak nudges vary without repeats and cite exact remaining time
            val nudgeBodies = mutableSetOf<String>()
            var lastNudgeId: String? = null
            val recentNudges = mutableListOf<String>()
            repeat(6) {
                val nudge = PersonaCopyEngine.pickFrequentGuiltNudge(
                    persona = persona,
                    pendingCount = 3,
                    soonestTaskTitle = "Pay bill",
                    soonestRemainingLabel = "15m",
                    soonestIsOverdue = false,
                    timeLeftTodayLabel = "2h 15m",
                    streakDays = 4,
                    todayCompleted = 0,
                    lastUsedMessageId = lastNudgeId,
                    recentMessageIds = recentNudges.toList(),
                    random = random
                )
                assertNotEquals(lastNudgeId, nudge.id)
                assertTrue(startsWithCapitalLetter(nudge.title))
                assertTrue(startsWithCapitalLetter(nudge.body))
                assertTrue("Frequent guilt nudge must cite exact remaining time: ${nudge.body}", nudge.body.contains("15m") || nudge.body.contains("2h 15m"))
                lastNudgeId = nudge.id
                recentNudges.add(nudge.id)
                nudgeBodies.add(nudge.body)
            }
            assertTrue("Expected at least 5 distinct guilt nudges for $persona", nudgeBodies.size >= 5)

            val streakMsg = PersonaCopyEngine.pickStreakReminderNotification(persona, streakDays = 4, pendingCount = 2, timeLeftTodayLabel = "1h 12m")
            assertTrue(startsWithCapitalLetter(streakMsg.title))
            assertTrue(startsWithCapitalLetter(streakMsg.body))
            assertTrue(streakMsg.body.contains("1h 12m"))

            for (mood in MascotMood.entries) {
                val quote = PersonaCopyEngine.pickStatusQuote(persona, mood, "pay bill", exactRemainingLabel = "15m", streakAtRiskDays = 3, todayCompleted = 0)
                assertTrue(startsWithCapitalLetter(quote))
                assertFalse(isAllCapsShouting(quote))
            }

            assertTrue(startsWithCapitalLetter(PersonaCopyEngine.pickDoneReply(persona)))
        }

        EscalationStage.entries.forEach {
            assertTrue(startsWithCapitalLetter(it.label))
            assertTrue(startsWithCapitalLetter(it.shortLabel))
            assertFalse(it.shortLabel.all { ch -> !ch.isLetter() || ch.isUpperCase() })
        }
    }
}
