package com.moodnag.app.model

import com.moodnag.app.data.local.TaskEntity
import java.util.Calendar

enum class TaskType(val label: String) {
    GENERIC("Daily"),
    TIMED("Timed");

    companion object {
        fun fromNameOrDefault(raw: String?): TaskType =
            entries.firstOrNull { it.name == raw } ?: TIMED
    }
}

enum class TaskPriority(val label: String, val level: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3);

    companion object {
        fun fromNameOrDefault(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RepeatRule(val label: String, val shortLabel: String) {
    NONE("Once", "Once"),
    DAILY("Daily", "Daily");

    companion object {
        fun fromNameOrDefault(raw: String?): RepeatRule =
            if (raw == DAILY.name) DAILY else NONE
    }
}

/**
 * 3 escalation stages BEFORE due (3h, 1h, 15m before due — getting angrier as due nears)
 * and 1 unified emotion stage AT/AFTER due.
 */
enum class EscalationStage(
    val level: Int,
    val label: String,
    val shortLabel: String
) {
    STAGE_0_HEADS_UP(0, "Heads-up", "Heads-up"),
    STAGE_1_CLOSING_IN(1, "Closing in", "Closing in"),
    STAGE_2_URGENT(2, "Almost due", "Angry"),
    STAGE_3_OVERDUE(3, "Overdue", "Overdue");

    companion object {
        fun fromLevel(level: Int): EscalationStage =
            entries.firstOrNull { it.level == level } ?: STAGE_0_HEADS_UP
    }
}

enum class MascotMood(
    val label: String,
    val subtitle: String,
    val stage: EscalationStage?
) {
    HAPPY("Happy", "All clear", null),
    UPCOMING("Heads-up", "Coming up", EscalationStage.STAGE_0_HEADS_UP),
    CLOSING_IN("Impatient", "Closing in", EscalationStage.STAGE_1_CLOSING_IN),
    URGENT("Angry", "Almost due!", EscalationStage.STAGE_2_URGENT),
    OVERDUE("Overdue", "Past due", EscalationStage.STAGE_3_OVERDUE);

    companion object {
        fun fromStage(stage: EscalationStage?): MascotMood = when (stage) {
            null -> HAPPY
            EscalationStage.STAGE_0_HEADS_UP -> UPCOMING
            EscalationStage.STAGE_1_CLOSING_IN -> CLOSING_IN
            EscalationStage.STAGE_2_URGENT -> URGENT
            EscalationStage.STAGE_3_OVERDUE -> OVERDUE
        }
    }
}

object EscalationCalculator {
    const val HEADS_UP_LEAD_MS = 180 * 60_000L
    const val CLOSING_IN_LEAD_MS = 60 * 60_000L
    const val URGENT_LEAD_MS = 15 * 60_000L

    fun stageTriggerTimes(task: TaskEntity): Map<EscalationStage, Long> {
        val due = task.dueAtMillis ?: return emptyMap()
        val priority = TaskPriority.fromNameOrDefault(task.priority)
        // High priority alerts even earlier before due; Low priority keeps a slightly gentler window.
        val leadMultiplier = when (priority) {
            TaskPriority.HIGH -> 1.25
            TaskPriority.MEDIUM -> 1.0
            TaskPriority.LOW -> 0.75
        }
        return mapOf(
            EscalationStage.STAGE_0_HEADS_UP to (due - (HEADS_UP_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_1_CLOSING_IN to (due - (CLOSING_IN_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_2_URGENT to (due - (URGENT_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_3_OVERDUE to due
        )
    }

    /**
     * Evaluates escalation stage:
     * - Generic tasks do NOT display per-card intermediate stages like "Closing in" on task rows
     *   (returns null for today's generic tasks; only past-day uncompleted generic is OVERDUE).
     *   End-of-day generic urgency is evaluated collectively via genericStageForTimeOfDay / 4x slots.
     * - Timed tasks escalate across 3 before-due stages and 1 after-due stage.
     */
    fun currentStageForTask(task: TaskEntity, nowMillis: Long): EscalationStage? {
        if (task.isCompleted) return null
        val type = TaskType.fromNameOrDefault(task.taskType)
        if (type == TaskType.GENERIC) {
            val todayEpoch = StreakCalculator.epochDay(nowMillis)
            val scheduledDay = if (task.scheduledEpochDay > 0L) {
                task.scheduledEpochDay
            } else {
                StreakCalculator.epochDay(task.createdAtMillis)
            }
            return if (todayEpoch > scheduledDay) EscalationStage.STAGE_3_OVERDUE else null
        }

        val due = task.dueAtMillis ?: return null
        val times = stageTriggerTimes(task)

        val timeStage = when {
            nowMillis >= times.getValue(EscalationStage.STAGE_3_OVERDUE) -> EscalationStage.STAGE_3_OVERDUE
            nowMillis >= times.getValue(EscalationStage.STAGE_2_URGENT) -> EscalationStage.STAGE_2_URGENT
            nowMillis >= times.getValue(EscalationStage.STAGE_1_CLOSING_IN) -> EscalationStage.STAGE_1_CLOSING_IN
            nowMillis >= times.getValue(EscalationStage.STAGE_0_HEADS_UP) -> EscalationStage.STAGE_0_HEADS_UP
            else -> null
        }

        val triggeredStage = if (task.lastTriggeredStage in 0..3) {
            EscalationStage.fromLevel(task.lastTriggeredStage)
        } else {
            null
        }

        return listOfNotNull(timeStage, triggeredStage).maxByOrNull { it.level }
    }

    /**
     * Internal day-is-due mood for pending generic daily tasks (used in banner & 4x/day alerts).
     */
    fun genericStageForTimeOfDay(nowMillis: Long): EscalationStage? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return when {
            minuteOfDay >= 18 * 60 -> EscalationStage.STAGE_2_URGENT
            minuteOfDay >= 13 * 60 + 30 -> EscalationStage.STAGE_1_CLOSING_IN
            minuteOfDay >= 9 * 60 -> EscalationStage.STAGE_0_HEADS_UP
            else -> null
        }
    }

    fun genericStageForSlot(slotIndex: Int): EscalationStage = when (slotIndex) {
        0 -> EscalationStage.STAGE_0_HEADS_UP
        1 -> EscalationStage.STAGE_1_CLOSING_IN
        else -> EscalationStage.STAGE_2_URGENT
    }

    /**
     * Future-scheduled Daily repeating tasks (including newly spawned tomorrow occurrences after finishing today)
     * and future Generic tasks are hidden from today's active queue so completed daily tasks disappear immediately.
     */
    fun isVisibleForActiveToday(task: TaskEntity, todayEpochDay: Long): Boolean {
        if (task.isCompleted) return false
        val repeat = RepeatRule.fromNameOrDefault(task.repeatRule)
        val type = TaskType.fromNameOrDefault(task.taskType)
        return !((repeat == RepeatRule.DAILY || type == TaskType.GENERIC) && task.scheduledEpochDay > todayEpochDay)
    }

    fun worstMood(tasks: List<TaskEntity>, nowMillis: Long): MascotMood {
        val todayEpoch = StreakCalculator.epochDay(nowMillis)
        val pending = tasks.filter { isVisibleForActiveToday(it, todayEpoch) }
        val timedStage = pending
            .asSequence()
            .mapNotNull { currentStageForTask(it, nowMillis) }
            .maxByOrNull { it.level }

        val hasGenericToday = pending.any {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= todayEpoch
        }
        val genericEveningStage = if (hasGenericToday) genericStageForTimeOfDay(nowMillis) else null

        val maxStage = listOfNotNull(timedStage, genericEveningStage).maxByOrNull { it.level }
        return MascotMood.fromStage(maxStage)
    }

    fun mostUrgentPendingTask(tasks: List<TaskEntity>, nowMillis: Long): TaskEntity? {
        val todayEpoch = StreakCalculator.epochDay(nowMillis)
        return sortByPriority(tasks.filter { isVisibleForActiveToday(it, todayEpoch) }, nowMillis).firstOrNull()
    }

    /**
     * Always prioritizes by Priority (High > Medium > Low), then escalation stage, then nearest due time.
     */
    fun sortByPriority(
        tasks: List<TaskEntity>,
        nowMillis: Long
    ): List<TaskEntity> {
        return tasks.sortedWith(
            compareByDescending<TaskEntity> { TaskPriority.fromNameOrDefault(it.priority).level }
                .thenByDescending { currentStageForTask(it, nowMillis)?.level ?: -1 }
                .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
                .thenByDescending { it.id }
        )
    }

    fun nextOccurrenceDueMillis(
        currentDueMillis: Long?,
        rule: RepeatRule,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (rule != RepeatRule.DAILY || currentDueMillis == null) return null
        val cal = Calendar.getInstance().apply { timeInMillis = currentDueMillis }
        do {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        } while (cal.timeInMillis <= nowMillis)
        return cal.timeInMillis
    }

    fun nextOccurrenceEpochDay(
        currentEpochDay: Long,
        rule: RepeatRule,
        todayEpochDay: Long
    ): Long? {
        if (rule != RepeatRule.DAILY) return null
        val nextDay = maxOf(currentEpochDay + 1L, todayEpochDay + 1L)
        return nextDay
    }

    /**
     * Combines the hour/minute from [sourceMillis] with [targetEpochDay] in the system timezone.
     */
    fun alignTimestampToEpochDay(sourceMillis: Long, targetEpochDay: Long): Long {
        val sourceCal = Calendar.getInstance().apply { timeInMillis = sourceMillis }
        val targetDate = java.time.LocalDate.ofEpochDay(targetEpochDay)
        return Calendar.getInstance().apply {
            set(targetDate.year, targetDate.monthValue - 1, targetDate.dayOfMonth)
            set(Calendar.HOUR_OF_DAY, sourceCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, sourceCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatRelativeDue(task: TaskEntity, nowMillis: Long): String {
        if (task.isCompleted) return "Done"
        if (TaskType.fromNameOrDefault(task.taskType) == TaskType.GENERIC || task.dueAtMillis == null) {
            return ""
        }

        val diffMs = task.dueAtMillis - nowMillis
        return if (diffMs >= 0L) {
            "Due in ${formatDurationShort(diffMs)}"
        } else {
            "Overdue ${formatDurationShort(-diffMs)}"
        }
    }

    fun formatDurationShort(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        return when {
            totalSeconds < 60L -> "${totalSeconds}s"
            totalSeconds < 3600L -> {
                val mins = totalSeconds / 60L
                val secs = totalSeconds % 60L
                if (mins < 5L && secs > 0L) "${mins}m ${secs}s" else "${mins}m"
            }
            totalSeconds < 86400L -> {
                val hrs = totalSeconds / 3600L
                val mins = (totalSeconds % 3600L) / 60L
                if (mins > 0L) "${hrs}h ${mins}m" else "${hrs}h"
            }
            else -> {
                val days = totalSeconds / 86400L
                val hrs = (totalSeconds % 86400L) / 3600L
                if (hrs > 0L) "${days}d ${hrs}h" else "${days}d"
            }
        }
    }
}
