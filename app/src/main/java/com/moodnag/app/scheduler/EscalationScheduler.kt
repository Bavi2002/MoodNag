package com.moodnag.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.TaskType
import java.util.Calendar

class EscalationScheduler(private val context: Context) {

    companion object {
        // Progressively more frequent collective check-ins as midnight (12:00 AM) nears.
        val GENERIC_DAILY_SLOTS: List<Pair<Int, Int>> = listOf(
            9 to 0,
            12 to 0,
            14 to 30,
            17 to 0,
            19 to 0,
            20 to 30,
            21 to 30,
            22 to 15,
            22 to 45,
            23 to 15,
            23 to 35,
            23 to 50
        )

        fun computeGenericCheckInTriggerTimesForDay(nowMillis: Long): List<Long> {
            return GENERIC_DAILY_SLOTS.map { (hour, minute) ->
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
        }
    }

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleTaskEscalations(task: TaskEntity, nowMillis: Long = System.currentTimeMillis()) {
        cancelTaskAlarms(task.id)
        if (task.isCompleted) return
        if (TaskType.fromNameOrDefault(task.taskType) == TaskType.GENERIC || task.dueAtMillis == null) {
            return
        }

        val currentStage = EscalationCalculator.currentStageForTask(task, nowMillis)
        val checkpoints = EscalationCalculator.reminderTriggerTimes(task)
        var slotCounter = 0

        if (currentStage != null && currentStage.level > task.lastTriggeredStage) {
            scheduleSingleAlarm(
                taskId = task.id,
                stageLevel = currentStage.level,
                requestSlot = slotCounter++,
                triggerAtMillis = nowMillis + 1_500L
            )
        }

        checkpoints.forEach { (targetTime, stage) ->
            if (targetTime > nowMillis + 5_000L && slotCounter < 18) {
                scheduleSingleAlarm(
                    taskId = task.id,
                    stageLevel = stage.level,
                    requestSlot = slotCounter++,
                    triggerAtMillis = targetTime
                )
            }
        }

        // If task is already past all fixed checkpoints (> +4h overdue), keep nagging every 45 minutes.
        if (currentStage == EscalationStage.STAGE_3_OVERDUE &&
            checkpoints.none { it.first > nowMillis + 5_000L } &&
            slotCounter < 18
        ) {
            scheduleSingleAlarm(
                taskId = task.id,
                stageLevel = EscalationStage.STAGE_3_OVERDUE.level,
                requestSlot = slotCounter,
                triggerAtMillis = nowMillis + 45 * 60_000L
            )
        }
    }

    fun cancelTaskAlarms(taskId: Long) {
        for (slot in 0..19) {
            val pendingIntent = buildAlarmPendingIntent(
                taskId = taskId,
                stageLevel = slot.coerceAtMost(3),
                requestSlot = slot,
                create = false
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    fun scheduleFrequentGuiltNudge(
        intervalMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        cancelFrequentGuiltNudge()
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis + intervalMinutes.coerceIn(15, 240) * 60_000L
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour < 8 || (hour == 8 && cal.get(Calendar.MINUTE) < 30)) {
            if (hour >= 0 && cal.timeInMillis > nowMillis) {
                // Keep quiet overnight between 00:05 and 08:30, then wake up right at 08:30.
                cal.set(Calendar.HOUR_OF_DAY, 8)
                cal.set(Calendar.MINUTE, 30)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
        }
        val pendingIntent = buildFrequentNudgeIntent(create = true) ?: return
        scheduleAlarmAt(cal.timeInMillis, pendingIntent)
    }

    fun cancelFrequentGuiltNudge() {
        val pendingIntent = buildFrequentNudgeIntent(create = false) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun scheduleGenericDailyCheckIns(
        hasPendingGenericTasks: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        cancelGenericDailyCheckIns()
        if (!hasPendingGenericTasks) return

        GENERIC_DAILY_SLOTS.forEachIndexed { idx, (hour, minute) ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis + 30_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val pendingIntent = buildGenericCheckInIntent(idx, create = true) ?: return@forEachIndexed
            scheduleAlarmAt(cal.timeInMillis, pendingIntent)
        }
    }

    fun cancelGenericDailyCheckIns() {
        GENERIC_DAILY_SLOTS.indices.forEach { idx ->
            val pi = buildGenericCheckInIntent(idx, create = false)
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun scheduleDailyStreakReminder(
        hourOfDay: Int,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        cancelDailyStreakReminder()

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(7, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val pendingIntent = buildStreakPendingIntent(create = true) ?: return
        scheduleAlarmAt(cal.timeInMillis, pendingIntent)
    }

    fun cancelDailyStreakReminder() {
        val pendingIntent = buildStreakPendingIntent(create = false) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun scheduleSingleAlarm(
        taskId: Long,
        stageLevel: Int,
        requestSlot: Int,
        triggerAtMillis: Long
    ) {
        val pendingIntent = buildAlarmPendingIntent(
            taskId = taskId,
            stageLevel = stageLevel,
            requestSlot = requestSlot,
            create = true
        ) ?: return
        scheduleAlarmAt(triggerAtMillis, pendingIntent)
    }

    private fun scheduleAlarmAt(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
                // Graceful fallback if exact alarm permission is denied or revoked.
            }
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    private fun buildAlarmPendingIntent(
        taskId: Long,
        stageLevel: Int,
        requestSlot: Int,
        create: Boolean
    ): PendingIntent? {
        val intent = Intent(context, MoodNagAlarmReceiver::class.java).apply {
            action = MoodNagAlarmReceiver.ACTION_ESCALATE_TASK
            data = "moodnag://alarm/$taskId/$requestSlot".toUri()
            putExtra(MoodNagAlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(MoodNagAlarmReceiver.EXTRA_STAGE_LEVEL, stageLevel)
        }
        val flags = if (create) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        val base = (taskId.toInt() and 0x000F_FFFF) * 20
        return PendingIntent.getBroadcast(context, base + requestSlot, intent, flags)
    }

    private fun buildGenericCheckInIntent(slotIndex: Int, create: Boolean): PendingIntent? {
        val intent = Intent(context, MoodNagAlarmReceiver::class.java).apply {
            action = MoodNagAlarmReceiver.ACTION_GENERIC_CHECKIN
            data = "moodnag://alarm/generic_slot/$slotIndex".toUri()
            putExtra(MoodNagAlarmReceiver.EXTRA_GENERIC_SLOT, slotIndex)
        }
        val flags = if (create) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(context, 900_100 + slotIndex, intent, flags)
    }

    private fun buildStreakPendingIntent(create: Boolean): PendingIntent? {
        val intent = Intent(context, MoodNagAlarmReceiver::class.java).apply {
            action = MoodNagAlarmReceiver.ACTION_STREAK_REMINDER
            data = "moodnag://alarm/streak_daily".toUri()
        }
        val flags = if (create) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(context, 900_001, intent, flags)
    }

    private fun buildFrequentNudgeIntent(create: Boolean): PendingIntent? {
        val intent = Intent(context, MoodNagAlarmReceiver::class.java).apply {
            action = MoodNagAlarmReceiver.ACTION_FREQUENT_GUILT_NUDGE
            data = "moodnag://alarm/frequent_guilt_nudge".toUri()
        }
        val flags = if (create) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(context, 900_005, intent, flags)
    }
}
