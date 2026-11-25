package com.moodnag.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.moodnag.app.MoodNagApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoodNagActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COMPLETE_TASK = "com.moodnag.app.ACTION_COMPLETE_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_PERSONA_NAME = "extra_persona_name"
        const val EXTRA_STAGE_LEVEL = "extra_stage_level"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COMPLETE_TASK) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = MoodNagApp.container(appContext).repository
                val toastMessage = repo.completeTask(taskId)
                if (!toastMessage.isNullOrBlank()) {
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(appContext, toastMessage, Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
