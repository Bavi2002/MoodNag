package com.moodnag.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moodnag.app.MoodNagApp
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.data.AddTaskOutcome
import com.moodnag.app.data.local.StreakStatsEntity
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.data.local.UserPreferences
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
import com.moodnag.app.voice.ParsedVoiceTask
import com.moodnag.app.voice.VoiceTaskParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val pendingTasks: List<TaskEntity> = emptyList(),
    val completedTasks: List<TaskEntity> = emptyList(),
    val carryoverOnceTasks: List<TaskEntity> = emptyList(),
    val genericTodayCount: Int = 0,
    val streak: StreakStatsEntity = StreakStatsEntity(),
    val effectiveStreak: Int = 0,
    val recoverableLostStreak: Int = 0,
    val todayCompleted: Int = 0,
    val isStreakAtRisk: Boolean = false,
    val daysToNextShield: Int? = 3,
    val todayDayIndex: Int = 0,
    val todayEpochDay: Long = 0L,
    val preferences: UserPreferences = UserPreferences(),
    val nowMillis: Long = System.currentTimeMillis(),
    val worstMood: MascotMood = MascotMood.HAPPY,
    val urgentTask: TaskEntity? = null,
    val bannerPersona: Persona = Persona.ANGRY_COACH,
    val bannerQuote: String = "",
    val hasNotificationPermission: Boolean = true,
    val hasExactAlarmPermission: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = MoodNagApp.container(application)
    private val repository = container.repository
    private val scheduler = container.scheduler
    private val notificationHelper = container.notificationHelper

    private val nowTicker = MutableStateFlow(System.currentTimeMillis())
    private val permissionsState = MutableStateFlow(
        notificationHelper.canPostNotifications() to scheduler.canScheduleExactAlarms()
    )

    val uiState: StateFlow<MainUiState> = combine(
        repository.tasksFlow,
        repository.preferencesFlow,
        repository.streakFlow,
        combine(nowTicker, permissionsState) { now, perms -> now to perms }
    ) { tasks, prefs, streak, extras ->
        val now = extras.first
        val perms = extras.second

        val todayEpoch = StreakCalculator.epochDay(now)
        val pendingRaw = tasks.filter { EscalationCalculator.isVisibleForActiveToday(it, todayEpoch) }
        val pendingSorted = EscalationCalculator.sortByPriority(pendingRaw, now)
        val completed = tasks.filter { it.isCompleted }.sortedByDescending { it.completedAtMillis ?: 0L }
        val carryover = pendingSorted.filter {
            RepeatRule.fromNameOrDefault(it.repeatRule) == RepeatRule.NONE &&
                it.scheduledEpochDay in 1L until todayEpoch
        }
        val genericTodayCount = tasks.count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay == todayEpoch
        }
        val pendingGenericToday = pendingRaw.count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= todayEpoch
        }

        val worstMood = EscalationCalculator.worstMood(tasks, now)
        val urgentTask = EscalationCalculator.mostUrgentPendingTask(tasks, now)
        val bannerPersona = prefs.selectedPersona

        val effectiveStreak = StreakCalculator.effectiveStreak(streak, now)
        val recoverable = StreakCalculator.recoverableLostStreak(streak, now)
        val todayCompleted = StreakCalculator.effectiveTodayCompleted(streak, now)
        val isAtRisk = StreakCalculator.isStreakAtRiskToday(streak, now)
        val daysToNextShield = StreakCalculator.daysUntilNextShield(effectiveStreak, streak.streakShields)
        val todayIdx = StreakCalculator.dayOfWeekIndex(todayEpoch)

        val isGenericOnly = pendingRaw.isNotEmpty() &&
            pendingRaw.all { TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC }
        val genericSlot = when (EscalationCalculator.genericStageForTimeOfDay(now)) {
            EscalationStage.STAGE_1_CLOSING_IN -> 1
            EscalationStage.STAGE_2_URGENT -> 2
            else -> 0
        }

        val quote = PersonaCopyEngine.pickStatusQuote(
            persona = bannerPersona,
            mood = worstMood,
            taskTitle = urgentTask?.title,
            exactRemainingLabel = if (urgentTask != null) {
                val diff = kotlin.math.abs(EscalationCalculator.effectiveDueMillis(urgentTask) - now)
                EscalationCalculator.formatExactRemaining(diff)
            } else {
                null
            },
            isGenericOnly = isGenericOnly,
            pendingGenericCount = pendingGenericToday,
            genericSlotIndex = genericSlot,
            streakDays = effectiveStreak,
            streakAtRiskDays = if (isAtRisk) effectiveStreak else 0,
            todayCompleted = todayCompleted,
            seed = urgentTask?.id?.toInt() ?: 0
        )

        MainUiState(
            tasks = tasks,
            pendingTasks = pendingSorted,
            completedTasks = completed,
            carryoverOnceTasks = carryover,
            genericTodayCount = genericTodayCount,
            streak = streak,
            effectiveStreak = effectiveStreak,
            recoverableLostStreak = recoverable,
            todayCompleted = todayCompleted,
            isStreakAtRisk = isAtRisk,
            daysToNextShield = daysToNextShield,
            todayDayIndex = todayIdx,
            todayEpochDay = todayEpoch,
            preferences = prefs,
            nowMillis = now,
            worstMood = worstMood,
            urgentTask = urgentTask,
            bannerPersona = bannerPersona,
            bannerQuote = quote,
            hasNotificationPermission = perms.first,
            hasExactAlarmPermission = perms.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(
            bannerQuote = PersonaCopyEngine.pickStatusQuote(
                persona = Persona.ANGRY_COACH,
                mood = MascotMood.HAPPY,
                taskTitle = null
            ),
            hasNotificationPermission = notificationHelper.canPostNotifications(),
            hasExactAlarmPermission = scheduler.canScheduleExactAlarms()
        )
    )

    init {
        viewModelScope.launch {
            repository.processDailyRollover()
            repository.rescheduleAllPendingAlarms()
        }
        viewModelScope.launch {
            var lastRolloverEpoch = StreakCalculator.epochDay(System.currentTimeMillis())
            while (true) {
                val hasImminent = uiState.value.pendingTasks.any { task ->
                    val due = task.dueAtMillis ?: return@any false
                    kotlin.math.abs(due - System.currentTimeMillis()) < 180_000L
                }
                delay(if (hasImminent) 1_000L else 10_000L)
                val now = System.currentTimeMillis()
                val currentEpoch = StreakCalculator.epochDay(now)
                if (currentEpoch != lastRolloverEpoch) {
                    lastRolloverEpoch = currentEpoch
                    repository.processDailyRollover(now)
                }
                nowTicker.value = now
            }
        }
    }

    fun refreshOnResume() {
        permissionsState.value =
            notificationHelper.canPostNotifications() to scheduler.canScheduleExactAlarms()
        viewModelScope.launch {
            repository.processDailyRollover()
            nowTicker.value = System.currentTimeMillis()
        }
    }

    fun addTask(
        title: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule = RepeatRule.NONE,
        priority: TaskPriority = TaskPriority.MEDIUM,
        onResult: (AddTaskOutcome) -> Unit = {}
    ) {
        if (title.isBlank()) return
        val inferredType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC
        viewModelScope.launch {
            val outcome = repository.addTaskWithOutcome(
                title = title,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule,
                taskType = inferredType,
                priority = priority
            )
            nowTicker.value = System.currentTimeMillis()
            onResult(outcome)
        }
    }

    fun addTaskFromVoice(
        spokenText: String,
        onAdded: (AddTaskOutcome, ParsedVoiceTask) -> Unit
    ) {
        val parsed = VoiceTaskParser.parse(spokenText)
        if (parsed.title.isBlank()) return
        viewModelScope.launch {
            val outcome = repository.addTaskWithOutcome(
                title = parsed.title,
                dueAtMillis = parsed.dueAtMillis,
                repeatRule = parsed.repeatRule,
                taskType = parsed.taskType,
                priority = parsed.priority
            )
            nowTicker.value = System.currentTimeMillis()
            onAdded(outcome, parsed)
        }
    }

    fun completeTask(taskId: Long, onFeedback: (String) -> Unit = {}) {
        viewModelScope.launch {
            val reply = repository.completeTask(taskId)
            nowTicker.value = System.currentTimeMillis()
            if (!reply.isNullOrBlank()) onFeedback(reply)
        }
    }

    fun uncompleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.uncompleteTask(taskId)
            nowTicker.value = System.currentTimeMillis()
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            nowTicker.value = System.currentTimeMillis()
        }
    }

    fun updateTask(
        taskId: Long,
        title: String,
        dueAtMillis: Long?,
        repeatRule: RepeatRule = RepeatRule.NONE,
        priority: TaskPriority = TaskPriority.MEDIUM,
        onResult: (AddTaskOutcome) -> Unit = {}
    ) {
        val inferredType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC
        viewModelScope.launch {
            val outcome = repository.updateTask(
                taskId = taskId,
                title = title,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule,
                taskType = inferredType,
                priority = priority
            )
            nowTicker.value = System.currentTimeMillis()
            onResult(outcome)
        }
    }

    fun doCarryoverToday(taskId: Long, onLimitReached: () -> Unit) {
        viewModelScope.launch {
            val res = repository.rescheduleCarryoverToToday(taskId)
            nowTicker.value = System.currentTimeMillis()
            if (res == AddTaskOutcome.MaxGenericLimitReached) {
                onLimitReached()
            }
        }
    }

    fun buyStreakShield(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.buyStreakShield()
            val msg = when (res) {
                is ShopPurchaseResult.Success -> res.message
                is ShopPurchaseResult.Rejected -> res.reason
            }
            onMessage(msg)
        }
    }

    fun buyStreakPassToday(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.buyStreakPassToday()
            nowTicker.value = System.currentTimeMillis()
            val msg = when (res) {
                is ShopPurchaseResult.Success -> res.message
                is ShopPurchaseResult.Rejected -> res.reason
            }
            onMessage(msg)
        }
    }

    fun buyStreakRestore(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.buyStreakRestore()
            nowTicker.value = System.currentTimeMillis()
            val msg = when (res) {
                is ShopPurchaseResult.Success -> res.message
                is ShopPurchaseResult.Rejected -> res.reason
            }
            onMessage(msg)
        }
    }

    fun buyOrEquipAura(aura: MascotAura, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.buyOrEquipAura(aura)
            val msg = when (res) {
                is ShopPurchaseResult.Success -> res.message
                is ShopPurchaseResult.Rejected -> res.reason
            }
            onMessage(msg)
        }
    }

    fun selectOrUnlockPersona(persona: Persona, onMessage: (String?) -> Unit = {}) {
        viewModelScope.launch {
            val currentStats = uiState.value.streak
            val wasLocked = !persona.isUnlocked(currentStats.unlockedPersonasMask)
            val res = repository.unlockOrSelectPersona(persona)
            when (res) {
                is ShopPurchaseResult.Success -> {
                    if (wasLocked) onMessage(res.message) else onMessage(null)
                }
                is ShopPurchaseResult.Rejected -> onMessage(res.reason)
            }
        }
    }

    fun selectTheme(theme: AppTheme) {
        viewModelScope.launch {
            repository.setSelectedTheme(theme)
        }
    }

    fun cycleNextTheme() {
        val all = AppTheme.entries
        val current = uiState.value.preferences.selectedTheme
        val next = all[(all.indexOf(current) + 1) % all.size]
        selectTheme(next)
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch {
            repository.setDailyGoal(goal)
        }
    }
}
