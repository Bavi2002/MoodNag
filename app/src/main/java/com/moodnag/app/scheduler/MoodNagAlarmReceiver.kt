package com.moodnag.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.moodnag.app.MoodNagApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoodNagAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ESCALATE_TASK = "com.moodnag.app.ACTION_ESCALATE_TASK"
        const val ACTION_GENERIC_CHECKIN = "com.moodnag.app.ACTION_GENERIC_CHECKIN"
        const val ACTION_STREAK_REMINDER = "com.moodnag.app.ACTION_STREAK_REMINDER"
        const val ACTION_FREQUENT_GUILT_NUDGE = "com.moodnag.app.ACTION_FREQUENT_GUILT_NUDGE"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_STAGE_LEVEL = "extra_stage_level"
        const val EXTRA_GENERIC_SLOT = "extra_generic_slot"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = MoodNagApp.container(appContext).repository
                when (action) {
                    ACTION_ESCALATE_TASK -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        val stageLevel = intent.getIntExtra(EXTRA_STAGE_LEVEL, 0)
                        if (taskId != -1L) {
                            repo.handleEscalationAlarm(taskId = taskId, stageLevel = stageLevel)
                        }
                    }
                    ACTION_GENERIC_CHECKIN -> {
                        val slot = intent.getIntExtra(EXTRA_GENERIC_SLOT, 0)
                        repo.handleGenericCheckIn(slotIndex = slot)
                    }
                    ACTION_STREAK_REMINDER -> {
                        repo.handleDailyStreakReminder()
                    }
                    ACTION_FREQUENT_GUILT_NUDGE -> {
                        repo.handleFrequentGuiltNudge()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
