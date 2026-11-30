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
        // High priority alerts slightly earlier; Medium/Low never delay past canonical due windows.
        val leadMultiplier = when (priority) {
            TaskPriority.HIGH -> 1.25
            TaskPriority.MEDIUM, TaskPriority.LOW -> 1.0
        }
        return mapOf(
            EscalationStage.STAGE_0_HEADS_UP to (due - (HEADS_UP_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_1_CLOSING_IN to (due - (CLOSING_IN_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_2_URGENT to (due - (URGENT_LEAD_MS * leadMultiplier).toLong()),
            EscalationStage.STAGE_3_OVERDUE to due
        )
    }

    /**
     * Progressively denser checkpoint alarms as due time approaches and repeats after due.
     */
    fun reminderTriggerTimes(task: TaskEntity): List<Pair<Long, EscalationStage>> {
        val due = task.dueAtMillis ?: return emptyList()
        val priority = TaskPriority.fromNameOrDefault(task.priority)
        val triggers = mutableListOf<Pair<Long, EscalationStage>>()

        if (priority == TaskPriority.HIGH) {
            triggers += (due - (225 * 60_000L)) to EscalationStage.STAGE_0_HEADS_UP
            triggers += (due - (75 * 60_000L)) to EscalationStage.STAGE_1_CLOSING_IN
            triggers += (due - (20 * 60_000L)) to EscalationStage.STAGE_2_URGENT
        }
        triggers += (due - 180 * 60_000L) to EscalationStage.STAGE_0_HEADS_UP
        triggers += (due - 120 * 60_000L) to EscalationStage.STAGE_0_HEADS_UP
        triggers += (due - 60 * 60_000L) to EscalationStage.STAGE_1_CLOSING_IN
        triggers += (due - 40 * 60_000L) to EscalationStage.STAGE_1_CLOSING_IN
        triggers += (due - 25 * 60_000L) to EscalationStage.STAGE_1_CLOSING_IN
        triggers += (due - 15 * 60_000L) to EscalationStage.STAGE_2_URGENT
        triggers += (due - 10 * 60_000L) to EscalationStage.STAGE_2_URGENT
        triggers += (due - 5 * 60_000L) to EscalationStage.STAGE_2_URGENT
        triggers += (due - 2 * 60_000L) to EscalationStage.STAGE_2_URGENT
        triggers += due to EscalationStage.STAGE_3_OVERDUE
        triggers += (due + 15 * 60_000L) to EscalationStage.STAGE_3_OVERDUE
        triggers += (due + 45 * 60_000L) to EscalationStage.STAGE_3_OVERDUE
        triggers += (due + 120 * 60_000L) to EscalationStage.STAGE_3_OVERDUE
        triggers += (due + 240 * 60_000L) to EscalationStage.STAGE_3_OVERDUE

        return triggers
            .distinctBy { it.first }
            .sortedBy { it.first }
    }

    /**
     * Returns midnight (12:00 AM of the next calendar day) for the given [epochDay].
     */
    fun endOfEpochDayMillis(epochDay: Long): Long {
        val nextDay = java.time.LocalDate.ofEpochDay(epochDay + 1L)
        return Calendar.getInstance().apply {
            set(nextDay.year, nextDay.monthValue - 1, nextDay.dayOfMonth, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Effective due timestamp for urgency and emotion comparison:
     * - Timed task -> its explicit dueAtMillis
     * - Generic task -> 12:00 AM (end of its scheduled day)
     */
    fun effectiveDueMillis(task: TaskEntity): Long {
        val type = TaskType.fromNameOrDefault(task.taskType)
        if (type == TaskType.TIMED && task.dueAtMillis != null) {
            return task.dueAtMillis
        }
        val scheduledDay = if (task.scheduledEpochDay > 0L) {
            task.scheduledEpochDay
        } else {
            StreakCalculator.epochDay(task.createdAtMillis)
        }
        return endOfEpochDayMillis(scheduledDay)
    }

    /**
     * Evaluates escalation stage:
     * - Generic tasks do NOT display per-card intermediate stages like "Closing in" on task rows
     *   (returns null for today's generic tasks; only past-day uncompleted generic is OVERDUE).
     *   End-of-day generic urgency is evaluated collectively via genericStageForTimeOfDay (due = 12:00 AM).
     * - Timed tasks escalate across 3 before-due stages and 1 after-due stage based on due time first.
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
     * Effective stage used for mascot emotion and urgency ranking across BOTH timed and generic tasks.
     * Generic tasks treat 12:00 AM (end of today) as their deadline.
     */
    fun moodStageForTask(task: TaskEntity, nowMillis: Long): EscalationStage? {
        if (task.isCompleted) return null
        val type = TaskType.fromNameOrDefault(task.taskType)
        if (type == TaskType.GENERIC) {
            val todayEpoch = StreakCalculator.epochDay(nowMillis)
            val scheduledDay = if (task.scheduledEpochDay > 0L) {
                task.scheduledEpochDay
            } else {
                StreakCalculator.epochDay(task.createdAtMillis)
            }
            return if (todayEpoch > scheduledDay) {
                EscalationStage.STAGE_3_OVERDUE
            } else {
                genericStageForTimeOfDay(nowMillis)
            }
        }
        return currentStageForTask(task, nowMillis)
    }

    /**
     * Internal day-is-due mood for pending generic daily tasks (due at 12:00 AM midnight).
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

    fun genericStageForTimeLeftMillis(timeUntilMidnightMillis: Long): EscalationStage = when {
        timeUntilMidnightMillis <= 6 * 3_600_000L -> EscalationStage.STAGE_2_URGENT
        timeUntilMidnightMillis <= 10 * 3_600_000L + 30 * 60_000L -> EscalationStage.STAGE_1_CLOSING_IN
        else -> EscalationStage.STAGE_0_HEADS_UP
    }

    fun genericStageForSlot(slotIndex: Int, slotHour: Int? = null): EscalationStage {
        if (slotHour != null) {
            return when {
                slotHour >= 18 -> EscalationStage.STAGE_2_URGENT
                slotHour >= 13 -> EscalationStage.STAGE_1_CLOSING_IN
                else -> EscalationStage.STAGE_0_HEADS_UP
            }
        }
        return when {
            slotIndex >= 4 -> EscalationStage.STAGE_2_URGENT
            slotIndex >= 2 -> EscalationStage.STAGE_1_CLOSING_IN
            else -> EscalationStage.STAGE_0_HEADS_UP
        }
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
        val maxStage = pending
            .asSequence()
            .mapNotNull { moodStageForTask(it, nowMillis) }
            .maxByOrNull { it.level }
        return MascotMood.fromStage(maxStage)
    }

    fun mostUrgentPendingTask(tasks: List<TaskEntity>, nowMillis: Long): TaskEntity? {
        val todayEpoch = StreakCalculator.epochDay(nowMillis)
        return sortByUrgencyThenPriority(
            tasks = tasks.filter { isVisibleForActiveToday(it, todayEpoch) },
            nowMillis = nowMillis
        ).firstOrNull()
    }

    /**
     * Ranks tasks by due-date urgency first, then priority:
     * 1. Escalated stage (>= STAGE_1_CLOSING_IN or STAGE_3_OVERDUE) first, soonest dueAt/midnight first.
     * 2. Same-day / within-24h due tasks ranked before distant future tasks, soonest effectiveDueMillis first.
     * 3. High > Medium > Low priority breaks ties and orders non-imminent / distant tasks.
     */
    fun sortByUrgencyThenPriority(
        tasks: List<TaskEntity>,
        nowMillis: Long
    ): List<TaskEntity> {
        val nearHorizonMillis = nowMillis + 24 * 3_600_000L
        return tasks.sortedWith(
            Comparator { a, b ->
                val stageA = moodStageForTask(a, nowMillis)?.level ?: -1
                val stageB = moodStageForTask(b, nowMillis)?.level ?: -1
                val dueA = effectiveDueMillis(a)
                val dueB = effectiveDueMillis(b)
                val prioA = TaskPriority.fromNameOrDefault(a.priority).level
                val prioB = TaskPriority.fromNameOrDefault(b.priority).level

                // Escalated closing-in / urgent / overdue (>= STAGE_1) always dominates character emotion
                val urgentTierA = stageA >= EscalationStage.STAGE_1_CLOSING_IN.level
                val urgentTierB = stageB >= EscalationStage.STAGE_1_CLOSING_IN.level
                if (urgentTierA != urgentTierB) return@Comparator if (urgentTierA) -1 else 1
                if (urgentTierA && urgentTierB) {
                    if (stageA != stageB) return@Comparator stageB.compareTo(stageA)
                    if (dueA != dueB) return@Comparator dueA.compareTo(dueB)
                    if (prioA != prioB) return@Comparator prioB.compareTo(prioA)
                    return@Comparator b.id.compareTo(a.id)
                }

                // Due within 24h (including timed today or generic tonight midnight) ranks ahead of distant tasks
                val nearA = dueA <= nearHorizonMillis
                val nearB = dueB <= nearHorizonMillis
                if (nearA != nearB) return@Comparator if (nearA) -1 else 1
                if (nearA && nearB) {
                    if (dueA != dueB) return@Comparator dueA.compareTo(dueB)
                    if (prioA != prioB) return@Comparator prioB.compareTo(prioA)
                    return@Comparator b.id.compareTo(a.id)
                }

                // Distant tasks: Priority first, then sooner due date
                if (prioA != prioB) return@Comparator prioB.compareTo(prioA)
                if (dueA != dueB) return@Comparator dueA.compareTo(dueB)
                b.id.compareTo(a.id)
            }
        )
    }

    fun widgetTopTasks(
        tasks: List<TaskEntity>,
        nowMillis: Long,
        limit: Int = 3
    ): List<TaskEntity> {
        val todayEpoch = StreakCalculator.epochDay(nowMillis)
        val pending = tasks.filter { isVisibleForActiveToday(it, todayEpoch) }
        return sortByUrgencyThenPriority(pending, nowMillis).take(limit)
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
        return maxOf(currentEpochDay + 1L, todayEpochDay + 1L)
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
            "Due in ${formatExactRemaining(diffMs)}"
        } else {
            "Overdue ${formatExactRemaining(-diffMs)}"
        }
    }

    /**
     * Formats exact duration without rounding minutes/hours (e.g. "15m", "14m 42s", "1h 15m", "42m").
     */
    fun formatExactRemaining(durationMs: Long): String {
        val totalSeconds = ((durationMs + 500L) / 1000L).coerceAtLeast(0L)
        return when {
            totalSeconds < 60L -> "${totalSeconds}s"
            totalSeconds < 3600L -> {
                val mins = totalSeconds / 60L
                val secs = totalSeconds % 60L
                if (secs > 0L) "${mins}m ${secs}s" else "${mins}m"
            }
            totalSeconds < 86400L -> {
                val hrs = totalSeconds / 3600L
                val mins = (totalSeconds % 3600L) / 60L
                if (mins > 0L) "${hrs}h ${mins}m" else "${hrs}h"
            }
            else -> {
                val days = totalSeconds / 86400L
                val hrs = (totalSeconds % 86400L) / 3600L
                val mins = (totalSeconds % 3600L) / 60L
                buildString {
                    append("${days}d")
                    if (hrs > 0L) append(" ${hrs}h")
                    if (mins > 0L && hrs == 0L) append(" ${mins}m")
                }
            }
        }
    }

    fun formatDurationShort(durationMs: Long): String = formatExactRemaining(durationMs)
}
