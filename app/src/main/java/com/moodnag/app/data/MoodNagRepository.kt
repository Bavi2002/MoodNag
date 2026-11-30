package com.moodnag.app.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.data.local.MoodNagDatabase
import com.moodnag.app.data.local.PreferencesManager
import com.moodnag.app.data.local.StreakStatsEntity
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.data.local.UserPreferences
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.Persona
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.ShopPurchaseResult
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import com.moodnag.app.notification.NotificationHelper
import com.moodnag.app.scheduler.EscalationScheduler
import com.moodnag.app.voice.VoiceTaskParser
import com.moodnag.app.widget.MoodNagWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface AddTaskOutcome {
    data class Added(val taskId: Long) : AddTaskOutcome
    data object BlankTitle : AddTaskOutcome
    data object MaxGenericLimitReached : AddTaskOutcome
    data object PastDueDateNotAllowed : AddTaskOutcome
}

class MoodNagRepository(
    private val appContext: Context,
    private val database: MoodNagDatabase,
    private val preferencesManager: PreferencesManager,
    private val scheduler: EscalationScheduler,
    private val notificationHelper: NotificationHelper
) {
    companion object {
        private const val STREAK_REMINDER_FIXED_HOUR = 20
    }

    private val taskDao = database.taskDao()
    private val streakDao = database.streakDao()

    val tasksFlow: Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    val preferencesFlow: Flow<UserPreferences> = preferencesManager.preferencesFlow
    val streakFlow: Flow<StreakStatsEntity> = streakDao.observeStats().map { it ?: StreakStatsEntity() }

    suspend fun getSnapshot(): WidgetSnapshot {
        val prefs = preferencesManager.getPreferencesOnce()
        val tasks = taskDao.getAllTasksOnce()
        val streak = streakDao.getStatsOnce() ?: StreakStatsEntity()
        return WidgetSnapshot(
            preferences = prefs,
            tasks = tasks,
            streak = streak
        )
    }

    /**
     * Auto-categorizes based on presence of dueAtMillis:
     * - dueAtMillis != null -> TaskType.TIMED
     * - dueAtMillis == null -> TaskType.GENERIC (max 5/day)
     */
    suspend fun addTaskWithOutcome(
        title: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule = RepeatRule.NONE,
        taskType: TaskType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC,
        priority: TaskPriority = TaskPriority.MEDIUM,
        nowMillis: Long = System.currentTimeMillis()
    ): AddTaskOutcome {
        val cleaned = VoiceTaskParser.cleanAndCapitalize(title).ifEmpty {
            PersonaCopyEngine.ensureCapitalFirst(title)
        }
        if (cleaned.isEmpty()) return AddTaskOutcome.BlankTitle

        val todayEpoch = StreakCalculator.epochDay(nowMillis)
        val effectiveType = if (dueAtMillis != null) TaskType.TIMED else taskType
        val rawDue = if (effectiveType == TaskType.TIMED) {
            dueAtMillis ?: (nowMillis + 60 * 60_000L)
        } else {
            null
        }
        val effectiveDue = if (repeatRule == RepeatRule.DAILY && rawDue != null) {
            EscalationCalculator.alignTimestampToEpochDay(rawDue, todayEpoch)
        } else {
            rawDue
        }
        // Only block past due for non-repeating tasks; daily tasks re-align each day
        if (repeatRule == RepeatRule.NONE && effectiveDue != null && effectiveDue <= nowMillis) {
            return AddTaskOutcome.PastDueDateNotAllowed
        }
        val scheduledDay = effectiveDue?.let { StreakCalculator.epochDay(it) } ?: todayEpoch

        if (effectiveType == TaskType.GENERIC) {
            val genericCount = taskDao.countGenericTasksForDay(scheduledDay)
            if (genericCount >= StreakCalculator.MAX_GENERIC_PER_DAY) {
                return AddTaskOutcome.MaxGenericLimitReached
            }
        }

        val task = TaskEntity(
            title = cleaned,
            createdAtMillis = nowMillis,
            dueAtMillis = effectiveDue,
            personaOverride = null,
            repeatRule = repeatRule.name,
            taskType = effectiveType.name,
            scheduledEpochDay = scheduledDay,
            priority = priority.name
        )
        val id = taskDao.insert(task)
        val persisted = task.copy(id = id)
        scheduler.scheduleTaskEscalations(persisted, nowMillis)
        rescheduleGenericNotifications(nowMillis)
        rescheduleFrequentNudge(nowMillis)
        refreshWidgets()
        return AddTaskOutcome.Added(id)
    }

    suspend fun addTask(
        title: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule = RepeatRule.NONE,
        taskType: TaskType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC,
        priority: TaskPriority = TaskPriority.MEDIUM,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        return when (val res = addTaskWithOutcome(title, dueAtMillis, repeatRule, taskType, priority, nowMillis)) {
            is AddTaskOutcome.Added -> res.taskId
            else -> -1L
        }
    }

    suspend fun completeTask(taskId: Long, nowMillis: Long = System.currentTimeMillis()): String? {
        val task = taskDao.getTaskById(taskId) ?: return null
        val prefs = preferencesManager.getPreferencesOnce()
        val today = StreakCalculator.epochDay(nowMillis)
        val persona = prefs.selectedPersona

        var outcomeMsg: String? = null
        if (!task.isCompleted) {
            val repeat = RepeatRule.fromNameOrDefault(task.repeatRule)
            val taskType = TaskType.fromNameOrDefault(task.taskType)
            var spawnedNextId: Long? = null

            if (repeat != RepeatRule.NONE) {
                val nextTask = if (taskType == TaskType.TIMED && task.dueAtMillis != null) {
                    val nextDue = EscalationCalculator.nextOccurrenceDueMillis(task.dueAtMillis, repeat, nowMillis)
                    nextDue?.let {
                        TaskEntity(
                            title = task.title,
                            createdAtMillis = nowMillis,
                            dueAtMillis = it,
                            personaOverride = null,
                            repeatRule = task.repeatRule,
                            taskType = TaskType.TIMED.name,
                            scheduledEpochDay = StreakCalculator.epochDay(it),
                            priority = task.priority
                        )
                    }
                } else {
                    val nextDay = EscalationCalculator.nextOccurrenceEpochDay(task.scheduledEpochDay, repeat, today)
                    nextDay?.let {
                        TaskEntity(
                            title = task.title,
                            createdAtMillis = nowMillis,
                            dueAtMillis = null,
                            personaOverride = null,
                            repeatRule = task.repeatRule,
                            taskType = TaskType.GENERIC.name,
                            scheduledEpochDay = it,
                            priority = task.priority
                        )
                    }
                }

                if (nextTask != null) {
                    val nextCanAdd = if (taskType == TaskType.GENERIC) {
                        taskDao.countGenericTasksForDay(nextTask.scheduledEpochDay) < StreakCalculator.MAX_GENERIC_PER_DAY
                    } else true

                    if (nextCanAdd) {
                        spawnedNextId = taskDao.insert(nextTask)
                        scheduler.scheduleTaskEscalations(nextTask.copy(id = spawnedNextId), nowMillis)
                    }
                }
            }

            taskDao.markCompleted(taskId, nowMillis, spawnedNextId)

            val allTasks = taskDao.getAllTasksOnce()
            val pendingGenericToday = allTasks.count {
                !it.isCompleted &&
                    TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC &&
                    it.scheduledEpochDay == today
            }
            val allGenericDoneToday = pendingGenericToday == 0

            val completedOnTime = task.dueAtMillis == null || nowMillis <= task.dueAtMillis
            val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
            val outcome = StreakCalculator.applyCompletion(
                current = current,
                nowMillis = nowMillis,
                dailyGoal = prefs.dailyGoal,
                completedOnTime = completedOnTime,
                allGenericDoneToday = allGenericDoneToday
            )
            streakDao.upsert(outcome.updatedStats)

            val baseReply = PersonaCopyEngine.pickDoneReply(persona)
            outcomeMsg = when {
                outcome.usedShieldToSaveStreak -> "$baseReply +${outcome.diamondsEarned} 💎 · Shield saved streak!"
                outcome.earnedNewShield -> "$baseReply +${outcome.diamondsEarned} 💎 · +1 Streak shield!"
                outcome.reachedDailyGoal -> "$baseReply +${outcome.diamondsEarned} 💎 · Daily goal hit!"
                else -> "$baseReply +${outcome.diamondsEarned} 💎"
            }
        } else {
            outcomeMsg = PersonaCopyEngine.pickDoneReply(persona)
        }

        scheduler.cancelTaskAlarms(taskId)
        notificationHelper.cancelTaskNotification(taskId)
        rescheduleGenericNotifications(nowMillis)
        rescheduleFrequentNudge(nowMillis)
        refreshWidgets()
        return outcomeMsg
    }

    suspend fun uncompleteTask(taskId: Long, nowMillis: Long = System.currentTimeMillis()) {
        val task = taskDao.getTaskById(taskId) ?: return
        if (!task.isCompleted) return

        val today = StreakCalculator.epochDay(nowMillis)
        val spawnedId = task.spawnedNextTaskId
        if (spawnedId != null) {
            val spawned = taskDao.getTaskById(spawnedId)
            if (spawned != null && !spawned.isCompleted) {
                scheduler.cancelTaskAlarms(spawnedId)
                notificationHelper.cancelTaskNotification(spawnedId)
                taskDao.deleteById(spawnedId)
            }
        }

        taskDao.markActive(taskId)

        val refreshedAfterActive = taskDao.getTaskById(taskId)
        val allAfterActive = taskDao.getAllTasksOnce()
        if (refreshedAfterActive != null && RepeatRule.fromNameOrDefault(refreshedAfterActive.repeatRule) == RepeatRule.DAILY) {
            val needsAlign = refreshedAfterActive.scheduledEpochDay != today
            val duplicateTodayExists = allAfterActive.any {
                it.id != taskId &&
                    RepeatRule.fromNameOrDefault(it.repeatRule) == RepeatRule.DAILY &&
                    it.scheduledEpochDay == today &&
                    it.title.equals(refreshedAfterActive.title, ignoreCase = true) &&
                    it.taskType == refreshedAfterActive.taskType
            }
            if (needsAlign && !duplicateTodayExists) {
                val alignedDue = refreshedAfterActive.dueAtMillis?.let {
                    EscalationCalculator.alignTimestampToEpochDay(it, today)
                }
                taskDao.updateDetails(
                    taskId = taskId,
                    title = refreshedAfterActive.title,
                    dueAtMillis = alignedDue,
                    personaOverride = null,
                    repeatRule = refreshedAfterActive.repeatRule,
                    taskType = refreshedAfterActive.taskType,
                    scheduledEpochDay = today,
                    priority = refreshedAfterActive.priority
                )
            }
        }

        val prefs = preferencesManager.getPreferencesOnce()
        val allTasks = taskDao.getAllTasksOnce()
        val remainingDoneToday = allTasks.filter {
            it.isCompleted &&
                it.completedAtMillis != null &&
                StreakCalculator.epochDay(it.completedAtMillis) == today
        }.sortedBy { it.completedAtMillis ?: 0L }

        val remainingOnTimeFlags = remainingDoneToday.map { doneTask ->
            doneTask.dueAtMillis == null || (doneTask.completedAtMillis ?: nowMillis) <= doneTask.dueAtMillis
        }
        val undoneWasOnTime = task.dueAtMillis == null || (task.completedAtMillis ?: nowMillis) <= task.dueAtMillis
        val undoneWasGeneric = TaskType.fromNameOrDefault(task.taskType) == TaskType.GENERIC
        val allGenericDoneTodayAfterRedo = allTasks.none {
            !it.isCompleted &&
                TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC &&
                it.scheduledEpochDay == today
        }

        val currentStats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val rolledBack = StreakCalculator.rollbackCompletionWithTodayHistory(
            current = currentStats,
            undoneCompletedAtMillis = task.completedAtMillis,
            undoneWasOnTime = undoneWasOnTime,
            remainingDoneTodayOnTimeFlags = remainingOnTimeFlags,
            dailyGoal = prefs.dailyGoal,
            allGenericDoneTodayAfterRedo = allGenericDoneTodayAfterRedo,
            nowMillis = nowMillis,
            undoneWasGeneric = undoneWasGeneric
        )
        streakDao.upsert(rolledBack)

        val refreshed = taskDao.getTaskById(taskId) ?: return
        scheduler.scheduleTaskEscalations(refreshed, nowMillis)
        rescheduleGenericNotifications(nowMillis)
        rescheduleFrequentNudge(nowMillis)
        refreshWidgets()
    }

    suspend fun deleteTask(taskId: Long) {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)
        val existing = taskDao.getTaskById(taskId)
        val spawnedId = existing?.spawnedNextTaskId
        if (existing != null && existing.isCompleted && spawnedId != null) {
            val spawned = taskDao.getTaskById(spawnedId)
            if (spawned != null && !spawned.isCompleted && spawned.scheduledEpochDay > today) {
                scheduler.cancelTaskAlarms(spawnedId)
                notificationHelper.cancelTaskNotification(spawnedId)
                taskDao.deleteById(spawnedId)
            }
        }
        scheduler.cancelTaskAlarms(taskId)
        notificationHelper.cancelTaskNotification(taskId)
        taskDao.deleteById(taskId)
        rescheduleGenericNotifications(now)
        rescheduleFrequentNudge(now)
        refreshWidgets()
    }

    suspend fun updateTask(
        taskId: Long,
        title: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule = RepeatRule.NONE,
        taskType: TaskType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC,
        priority: TaskPriority = TaskPriority.MEDIUM,
        nowMillis: Long = System.currentTimeMillis()
    ): AddTaskOutcome {
        val cleaned = VoiceTaskParser.cleanAndCapitalize(title).ifEmpty {
            PersonaCopyEngine.ensureCapitalFirst(title)
        }
        if (cleaned.isEmpty()) return AddTaskOutcome.BlankTitle
        val existing = taskDao.getTaskById(taskId) ?: return AddTaskOutcome.BlankTitle
        val now = nowMillis
        val today = StreakCalculator.epochDay(now)
        val effectiveType = if (dueAtMillis != null) TaskType.TIMED else taskType
        val rawDue = if (effectiveType == TaskType.TIMED) {
            dueAtMillis ?: existing.dueAtMillis ?: (now + 60 * 60_000L)
        } else {
            null
        }
        val effectiveDue = if (repeatRule == RepeatRule.DAILY && rawDue != null) {
            EscalationCalculator.alignTimestampToEpochDay(rawDue, today)
        } else {
            rawDue
        }
        // Only block past due for non-repeating tasks; daily tasks re-align each day
        if (repeatRule == RepeatRule.NONE && effectiveDue != null && effectiveDue <= now) {
            return AddTaskOutcome.PastDueDateNotAllowed
        }
        val scheduledDay = when {
            effectiveDue != null -> StreakCalculator.epochDay(effectiveDue)
            effectiveType == TaskType.GENERIC && existing.scheduledEpochDay > today -> today
            repeatRule == RepeatRule.DAILY -> today
            existing.scheduledEpochDay > 0L -> existing.scheduledEpochDay
            else -> today
        }
        if (effectiveType == TaskType.GENERIC) {
            val wasGenericOnSameDay = TaskType.fromNameOrDefault(existing.taskType) == TaskType.GENERIC &&
                existing.scheduledEpochDay == scheduledDay
            if (!wasGenericOnSameDay && taskDao.countGenericTasksForDay(scheduledDay) >= StreakCalculator.MAX_GENERIC_PER_DAY) {
                return AddTaskOutcome.MaxGenericLimitReached
            }
        }

        taskDao.updateDetails(
            taskId = taskId,
            title = cleaned,
            dueAtMillis = effectiveDue,
            personaOverride = null,
            repeatRule = repeatRule.name,
            taskType = effectiveType.name,
            scheduledEpochDay = scheduledDay,
            priority = priority.name
        )
        val updated = existing.copy(
            title = cleaned,
            dueAtMillis = effectiveDue,
            personaOverride = null,
            repeatRule = repeatRule.name,
            taskType = effectiveType.name,
            scheduledEpochDay = scheduledDay,
            priority = priority.name,
            snoozedUntilMillis = null,
            lastTriggeredStage = -1
        )
        if (!updated.isCompleted) {
            scheduler.scheduleTaskEscalations(updated, now)
        } else {
            scheduler.cancelTaskAlarms(taskId)
        }
        rescheduleGenericNotifications(now)
        rescheduleFrequentNudge(now)
        refreshWidgets()
        return AddTaskOutcome.Added(taskId)
    }

    suspend fun processDailyRollover(nowMillis: Long = System.currentTimeMillis()) {
        val today = StreakCalculator.epochDay(nowMillis)
        val yesterday = today - 1L
        val allTasks = taskDao.getAllTasksOnce()

        val unfinishedGenericYesterday = allTasks.any {
            !it.isCompleted &&
                TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC &&
                it.scheduledEpochDay == yesterday
        }
        val currentStats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val adjustedStats = StreakCalculator.applyMissedGenericPenaltyIfNeeded(
            current = currentStats,
            hadUnfinishedGenericYesterday = unfinishedGenericYesterday,
            nowMillis = nowMillis
        )
        if (adjustedStats != currentStats) {
            streakDao.upsert(adjustedStats)
        }

        val overdueRepeats = allTasks.filter {
            !it.isCompleted &&
                RepeatRule.fromNameOrDefault(it.repeatRule) == RepeatRule.DAILY &&
                it.scheduledEpochDay < today
        }

        for (task in overdueRepeats) {
            val alreadyScheduledToday = allTasks.any {
                it.scheduledEpochDay == today &&
                    it.title.equals(task.title, ignoreCase = true) &&
                    it.taskType == task.taskType
            }
            if (!alreadyScheduledToday) {
                val taskType = TaskType.fromNameOrDefault(task.taskType)
                if (taskType == TaskType.GENERIC && taskDao.countGenericTasksForDay(today) >= StreakCalculator.MAX_GENERIC_PER_DAY) {
                    continue
                }
                val newDue = if (taskType == TaskType.TIMED && task.dueAtMillis != null) {
                    EscalationCalculator.alignTimestampToEpochDay(task.dueAtMillis, today)
                } else {
                    null
                }
                taskDao.updateDetails(
                    taskId = task.id,
                    title = task.title,
                    dueAtMillis = newDue,
                    personaOverride = null,
                    repeatRule = task.repeatRule,
                    taskType = task.taskType,
                    scheduledEpochDay = today,
                    priority = task.priority
                )
                val refreshed = taskDao.getTaskById(task.id)
                if (refreshed != null) scheduler.scheduleTaskEscalations(refreshed, nowMillis)
            }
        }
        rescheduleGenericNotifications(nowMillis)
        refreshWidgets()
    }

    suspend fun getCarryoverOnceTasks(nowMillis: Long = System.currentTimeMillis()): List<TaskEntity> {
        val today = StreakCalculator.epochDay(nowMillis)
        return taskDao.getPendingTasksOnce().filter {
            RepeatRule.fromNameOrDefault(it.repeatRule) == RepeatRule.NONE &&
                it.scheduledEpochDay in 1L until today
        }
    }

    suspend fun rescheduleCarryoverToToday(taskId: Long, nowMillis: Long = System.currentTimeMillis()): AddTaskOutcome {
        val task = taskDao.getTaskById(taskId) ?: return AddTaskOutcome.BlankTitle
        val today = StreakCalculator.epochDay(nowMillis)
        val taskType = TaskType.fromNameOrDefault(task.taskType)
        if (taskType == TaskType.GENERIC && taskDao.countGenericTasksForDay(today) >= StreakCalculator.MAX_GENERIC_PER_DAY) {
            return AddTaskOutcome.MaxGenericLimitReached
        }

        val newDue = if (taskType == TaskType.TIMED) {
            val baseDue = task.dueAtMillis?.let { EscalationCalculator.alignTimestampToEpochDay(it, today) }
            if (baseDue != null && baseDue > nowMillis + 15 * 60_000L) {
                baseDue
            } else {
                nowMillis + 3 * 60 * 60_000L
            }
        } else {
            null
        }

        taskDao.updateDetails(
            taskId = task.id,
            title = task.title,
            dueAtMillis = newDue,
            personaOverride = null,
            repeatRule = task.repeatRule,
            taskType = task.taskType,
            scheduledEpochDay = today,
            priority = task.priority
        )
        taskDao.getTaskById(task.id)?.let {
            scheduler.scheduleTaskEscalations(it, nowMillis)
        }
        rescheduleGenericNotifications(nowMillis)
        refreshWidgets()
        return AddTaskOutcome.Added(task.id)
    }

    suspend fun buyStreakShield(): ShopPurchaseResult {
        val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val res = StreakCalculator.buyStreakShield(current)
        if (res is ShopPurchaseResult.Success) {
            streakDao.upsert(res.updatedStats)
            refreshWidgets()
        }
        return res
    }

    suspend fun buyStreakPassToday(nowMillis: Long = System.currentTimeMillis()): ShopPurchaseResult {
        val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val res = StreakCalculator.buyStreakPassForToday(current, nowMillis)
        if (res is ShopPurchaseResult.Success) {
            streakDao.upsert(res.updatedStats)
            refreshWidgets()
        }
        return res
    }

    suspend fun buyStreakRestore(nowMillis: Long = System.currentTimeMillis()): ShopPurchaseResult {
        val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val res = StreakCalculator.buyStreakRestore(current, nowMillis)
        if (res is ShopPurchaseResult.Success) {
            streakDao.upsert(res.updatedStats)
            refreshWidgets()
        }
        return res
    }

    suspend fun buyOrEquipAura(aura: MascotAura): ShopPurchaseResult {
        val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val res = StreakCalculator.buyOrEquipAura(current, aura)
        if (res is ShopPurchaseResult.Success) {
            streakDao.upsert(res.updatedStats)
            refreshWidgets()
        }
        return res
    }

    suspend fun unlockOrSelectPersona(persona: Persona): ShopPurchaseResult {
        val current = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val res = StreakCalculator.unlockPersona(current, persona)
        if (res is ShopPurchaseResult.Success) {
            streakDao.upsert(res.updatedStats)
            preferencesManager.setSelectedPersona(persona)
            refreshWidgets()
        }
        return res
    }

    suspend fun completeTaskFromWidget(taskId: Long? = null): String? {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)
        val tasks = taskDao.getPendingTasksOnce().filter {
            EscalationCalculator.isVisibleForActiveToday(it, today)
        }
        val target = if (taskId != null && taskId > 0L) {
            tasks.firstOrNull { it.id == taskId } ?: EscalationCalculator.mostUrgentPendingTask(tasks, now)
        } else {
            EscalationCalculator.mostUrgentPendingTask(tasks, now)
        } ?: return null
        return completeTask(target.id, now)
    }

    suspend fun handleEscalationAlarm(taskId: Long, stageLevel: Int) {
        val now = System.currentTimeMillis()
        val prefs = preferencesManager.getPreferencesOnce()
        val stats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val equippedAura = MascotAura.fromNameOrDefault(stats.equippedAura)
        val stage = EscalationStage.fromLevel(stageLevel)

        val task = taskDao.getTaskById(taskId) ?: return
        if (task.isCompleted || TaskType.fromNameOrDefault(task.taskType) == TaskType.GENERIC) {
            scheduler.cancelTaskAlarms(taskId)
            return
        }

        val effectiveStage = EscalationCalculator.currentStageForTask(task, now)
            ?.let { if (it.level > stage.level) it else stage }
            ?: stage

        val priority = TaskPriority.fromNameOrDefault(task.priority)
        val dueAt = task.dueAtMillis
        val exactRemaining = if (dueAt != null) {
            EscalationCalculator.formatExactRemaining(kotlin.math.abs(dueAt - now))
        } else {
            "soon"
        }

        taskDao.updateLastTriggeredStage(taskId, effectiveStage.level)
        fireNotificationWithAntiRepetition(
            taskId = task.id,
            taskTitle = task.title,
            persona = prefs.selectedPersona,
            theme = prefs.selectedTheme,
            equippedAura = equippedAura,
            stage = effectiveStage,
            priority = priority,
            exactRemainingLabel = exactRemaining,
            statusLabel = if (dueAt != null) {
                if (now >= dueAt) "Overdue $exactRemaining" else "$exactRemaining left"
            } else {
                effectiveStage.shortLabel
            }
        )
        preferencesManager.recordAnyNagPosted(now)
        if (effectiveStage == EscalationStage.STAGE_3_OVERDUE) {
            scheduler.scheduleTaskEscalations(task.copy(lastTriggeredStage = effectiveStage.level), now)
        }
        rescheduleFrequentNudge(now)
        refreshWidgets()
    }

    suspend fun handleGenericCheckIn(slotIndex: Int) {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)
        val prefs = preferencesManager.getPreferencesOnce()
        val stats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val equippedAura = MascotAura.fromNameOrDefault(stats.equippedAura)
        val pendingGeneric = taskDao.getPendingTasksOnce().filter {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay == today
        }
        if (pendingGeneric.isNotEmpty()) {
            val hasHigh = pendingGeneric.any { TaskPriority.fromNameOrDefault(it.priority) == TaskPriority.HIGH }
            val timeLeftToday = EscalationCalculator.endOfEpochDayMillis(today) - now
            val exactLeftLabel = EscalationCalculator.formatExactRemaining(timeLeftToday)
            val bucket = "GENERIC_${prefs.selectedPersona.name}"
            val msg = PersonaCopyEngine.pickGenericCheckInNotification(
                persona = prefs.selectedPersona,
                pendingGenericCount = pendingGeneric.size,
                slotIndex = slotIndex,
                timeLeftTodayLabel = exactLeftLabel,
                hasHighPriority = hasHigh,
                lastUsedMessageId = preferencesManager.getLastSpecialMessageId(bucket),
                recentMessageIds = preferencesManager.getRecentSpecialMessageIds(bucket)
            )
            preferencesManager.recordSpecialMessageId(bucket, msg.id)
            val slotHour = EscalationScheduler.GENERIC_DAILY_SLOTS.getOrNull(slotIndex)?.first
            notificationHelper.showGenericCheckInNotification(
                persona = prefs.selectedPersona,
                theme = prefs.selectedTheme,
                equippedAura = equippedAura,
                slotIndex = slotIndex,
                slotHour = slotHour,
                title = msg.title,
                body = msg.body
            )
            preferencesManager.recordAnyNagPosted(now)
        }
        rescheduleGenericNotifications(now)
        rescheduleFrequentNudge(now)
    }

    suspend fun handleDailyStreakReminder() {
        val now = System.currentTimeMillis()
        val today = StreakCalculator.epochDay(now)
        val prefs = preferencesManager.getPreferencesOnce()
        val stats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val equippedAura = MascotAura.fromNameOrDefault(stats.equippedAura)
        val effectiveStreak = StreakCalculator.effectiveStreak(stats, now)
        val todayCompleted = StreakCalculator.effectiveTodayCompleted(stats, now)
        val pendingCount = taskDao.getPendingTasksOnce().size
        val pendingGenericToday = taskDao.getPendingTasksOnce().count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= today
        }

        val streakSecuredToday = (stats.protectedEpochDay == today) ||
            (stats.lastCompletedEpochDay == today && todayCompleted > 0 && pendingGenericToday == 0)

        if (!streakSecuredToday || todayCompleted == 0 || pendingGenericToday > 0) {
            val exactLeft = EscalationCalculator.formatExactRemaining(
                EscalationCalculator.endOfEpochDayMillis(today) - now
            )
            val msg = PersonaCopyEngine.pickStreakReminderNotification(
                persona = prefs.selectedPersona,
                streakDays = effectiveStreak,
                pendingCount = pendingCount,
                longestStreak = stats.longestStreak,
                timeLeftTodayLabel = exactLeft
            )
            notificationHelper.showStreakReminderNotification(
                persona = prefs.selectedPersona,
                theme = prefs.selectedTheme,
                equippedAura = equippedAura,
                title = msg.title,
                body = msg.body
            )
            preferencesManager.recordAnyNagPosted(now)
        }
        scheduler.scheduleDailyStreakReminder(STREAK_REMINDER_FIXED_HOUR, now)
    }

    suspend fun handleFrequentGuiltNudge() {
        val now = System.currentTimeMillis()
        val lastPosted = preferencesManager.getLastAnyNagMillis()
        if (now - lastPosted < 8 * 60_000L) {
            rescheduleFrequentNudge(now)
            return
        }

        val today = StreakCalculator.epochDay(now)
        val prefs = preferencesManager.getPreferencesOnce()
        val stats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val allTasks = taskDao.getAllTasksOnce()
        val pendingToday = allTasks.filter { EscalationCalculator.isVisibleForActiveToday(it, today) }
        val effectiveStreak = StreakCalculator.effectiveStreak(stats, now)
        val todayCompleted = StreakCalculator.effectiveTodayCompleted(stats, now)
        val worstMood = EscalationCalculator.worstMood(allTasks, now)

        val imminentTimed = EscalationCalculator.sortByUrgencyThenPriority(
            pendingToday.filter { TaskType.fromNameOrDefault(it.taskType) == TaskType.TIMED && it.dueAtMillis != null },
            now
        ).firstOrNull()
        val soonestDue = imminentTimed?.dueAtMillis
        val soonestIsOverdue = soonestDue != null && now >= soonestDue
        val soonestLabel = soonestDue?.let {
            EscalationCalculator.formatExactRemaining(kotlin.math.abs(it - now))
        }
        val timeLeftToday = EscalationCalculator.formatExactRemaining(
            EscalationCalculator.endOfEpochDayMillis(today) - now
        )

        val bucket = "NUDGE_${prefs.selectedPersona.name}"
        val msg = PersonaCopyEngine.pickFrequentGuiltNudge(
            persona = prefs.selectedPersona,
            pendingCount = pendingToday.size,
            soonestTaskTitle = imminentTimed?.title,
            soonestRemainingLabel = soonestLabel,
            soonestIsOverdue = soonestIsOverdue,
            timeLeftTodayLabel = timeLeftToday,
            streakDays = effectiveStreak,
            todayCompleted = todayCompleted,
            lastUsedMessageId = preferencesManager.getLastSpecialMessageId(bucket),
            recentMessageIds = preferencesManager.getRecentSpecialMessageIds(bucket)
        )
        preferencesManager.recordSpecialMessageId(bucket, msg.id)
        notificationHelper.showFrequentGuiltNudgeNotification(
            persona = prefs.selectedPersona,
            theme = prefs.selectedTheme,
            equippedAura = MascotAura.fromNameOrDefault(stats.equippedAura),
            mood = worstMood,
            title = msg.title,
            body = msg.body
        )
        preferencesManager.recordAnyNagPosted(now)
        rescheduleFrequentNudge(now)
    }

    suspend fun rescheduleAllPendingAlarms() {
        val now = System.currentTimeMillis()
        val pending = taskDao.getPendingTasksOnce()
        pending.forEach { task ->
            scheduler.scheduleTaskEscalations(task, now)
        }
        rescheduleGenericNotifications(now)
        scheduler.scheduleDailyStreakReminder(STREAK_REMINDER_FIXED_HOUR, now)
        rescheduleFrequentNudge(now)
        refreshWidgets()
    }

    private suspend fun rescheduleGenericNotifications(nowMillis: Long) {
        val today = StreakCalculator.epochDay(nowMillis)
        val hasPendingGeneric = taskDao.getPendingTasksOnce().any {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= today
        }
        scheduler.scheduleGenericDailyCheckIns(hasPendingGeneric, nowMillis)
    }

    private suspend fun rescheduleFrequentNudge(nowMillis: Long) {
        val today = StreakCalculator.epochDay(nowMillis)
        val allTasks = taskDao.getAllTasksOnce()
        val stats = streakDao.getStatsOnce() ?: StreakStatsEntity()
        val mood = EscalationCalculator.worstMood(allTasks, nowMillis)
        val todayDone = StreakCalculator.effectiveTodayCompleted(stats, nowMillis)
        val pendingCount = allTasks.count { EscalationCalculator.isVisibleForActiveToday(it, today) }
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)

        val intervalMinutes = when {
            hour >= 22 && (pendingCount > 0 || todayDone == 0) -> 25
            mood == com.moodnag.app.model.MascotMood.OVERDUE || mood == com.moodnag.app.model.MascotMood.URGENT -> 35
            hour >= 19 && (pendingCount > 0 || todayDone == 0) -> 45
            pendingCount > 0 || todayDone == 0 -> 60
            else -> 90
        }
        scheduler.scheduleFrequentGuiltNudge(intervalMinutes, nowMillis)
    }

    suspend fun setSelectedTheme(theme: AppTheme) {
        preferencesManager.setSelectedTheme(theme)
        refreshWidgets()
    }

    suspend fun setDailyGoal(goal: Int) {
        preferencesManager.setDailyGoal(goal)
        refreshWidgets()
    }

    suspend fun refreshWidgets() {
        runCatching {
            MoodNagWidget().updateAll(appContext)
        }
    }

    private suspend fun fireNotificationWithAntiRepetition(
        taskId: Long,
        taskTitle: String,
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura,
        stage: EscalationStage,
        priority: TaskPriority,
        exactRemainingLabel: String = "soon",
        statusLabel: String
    ) = run {
        val lastId = preferencesManager.getLastMessageId(persona, stage)
        val recentIds = preferencesManager.getRecentMessageIds(persona, stage)
        val nagMessage = PersonaCopyEngine.pickNotificationMessage(
            persona = persona,
            stage = stage,
            taskTitle = taskTitle,
            priority = priority,
            exactRemainingLabel = exactRemainingLabel,
            lastUsedMessageId = lastId,
            recentMessageIds = recentIds
        )

        preferencesManager.recordUsedMessageId(persona, stage, nagMessage.id)
        notificationHelper.showEscalationNotification(
            taskId = taskId,
            persona = persona,
            theme = theme,
            equippedAura = equippedAura,
            stage = stage,
            priority = priority,
            title = nagMessage.title,
            body = nagMessage.body,
            statusLabel = statusLabel
        )
        nagMessage
    }
}

data class WidgetSnapshot(
    val preferences: UserPreferences,
    val tasks: List<TaskEntity>,
    val streak: StreakStatsEntity
)
