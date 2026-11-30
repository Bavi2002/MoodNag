package com.moodnag.app.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.moodnag.app.MainActivity
import com.moodnag.app.R
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.ui.mascot.MascotBitmapRenderer

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_NAGS = "moodnag_nags"
        const val CHANNEL_OVERDUE = "moodnag_overdue"
        const val CHANNEL_GENERIC = "moodnag_generic"
        private const val GENERIC_NOTIFICATION_ID = 900_010
        private const val STREAK_NOTIFICATION_ID = 900_002
        private const val GUILT_NUDGE_NOTIFICATION_ID = 900_020
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val timedChannel = NotificationChannel(
            CHANNEL_NAGS,
            "Timed Task Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Escalating alerts before a timed task is due"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 100, 180)
        }

        val overdueChannel = NotificationChannel(
            CHANNEL_OVERDUE,
            "Overdue Task Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Urgent alerts when a timed task passes its due time"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250, 120, 350)
        }

        val genericChannel = NotificationChannel(
            CHANNEL_GENERIC,
            "Daily Habit & Streak Check-ins",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Collective daily check-ins and streak warnings"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 160, 90, 160)
        }

        manager.createNotificationChannel(timedChannel)
        manager.createNotificationChannel(overdueChannel)
        manager.createNotificationChannel(genericChannel)
    }

    fun canPostNotifications(): Boolean {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!enabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Builds a priority-calibrated timed task notification with Done action only (no Snooze).
     */
    fun buildEscalationNotification(
        taskId: Long,
        persona: Persona,
        theme: AppTheme = AppTheme.CARTOON_POP,
        equippedAura: MascotAura = MascotAura.NONE,
        stage: EscalationStage,
        priority: TaskPriority = TaskPriority.MEDIUM,
        title: String,
        body: String,
        statusLabel: String
    ): Notification {
        val notificationId = notificationIdForTask(taskId)
        val channelId = if (stage == EscalationStage.STAGE_3_OVERDUE || priority == TaskPriority.HIGH) {
            CHANNEL_OVERDUE
        } else {
            CHANNEL_NAGS
        }
        val mood = MascotMood.fromStage(stage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_task_id", taskId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, MoodNagActionReceiver::class.java).apply {
            action = MoodNagActionReceiver.ACTION_COMPLETE_TASK
            data = "moodnag://action/done/$taskId".toUri()
            putExtra(MoodNagActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(MoodNagActionReceiver.EXTRA_PERSONA_NAME, persona.name)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            actionRequestCode(taskId, 1),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accentColor = when {
            priority == TaskPriority.HIGH -> 0xFFEF4444.toInt()
            stage == EscalationStage.STAGE_0_HEADS_UP -> 0xFF2563EB.toInt()
            stage == EscalationStage.STAGE_1_CLOSING_IN -> 0xFFF59E0B.toInt()
            stage == EscalationStage.STAGE_2_URGENT -> 0xFFF97316.toInt()
            else -> 0xFFEF4444.toInt()
        }

        val notifPriority = when (priority) {
            TaskPriority.HIGH -> NotificationCompat.PRIORITY_MAX
            TaskPriority.MEDIUM -> NotificationCompat.PRIORITY_HIGH
            TaskPriority.LOW -> if (stage == EscalationStage.STAGE_3_OVERDUE) {
                NotificationCompat.PRIORITY_HIGH
            } else {
                NotificationCompat.PRIORITY_DEFAULT
            }
        }

        val safeTitle = PersonaCopyEngine.ensureCapitalFirst(title)
        val safeBody = PersonaCopyEngine.ensureCapitalFirst(body)
        val safeStatus = PersonaCopyEngine.ensureCapitalFirst(statusLabel)
        val mascotBitmap = MascotBitmapRenderer.render(
            mood = mood,
            theme = theme,
            persona = persona,
            equippedAura = equippedAura,
            widthPx = 192,
            heightPx = 192
        )

        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_nag)
            .setLargeIcon(mascotBitmap)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setSubText("${persona.emojiForMood(mood)} ${persona.characterName} • ${priority.label} • $safeStatus")
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setColor(accentColor)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(notifPriority)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent)
            .setOnlyAlertOnce(false)
            .addAction(0, "Done", donePendingIntent)
            .build()
    }

    fun showEscalationNotification(
        taskId: Long,
        persona: Persona,
        theme: AppTheme = AppTheme.CARTOON_POP,
        equippedAura: MascotAura = MascotAura.NONE,
        stage: EscalationStage,
        priority: TaskPriority = TaskPriority.MEDIUM,
        title: String,
        body: String,
        statusLabel: String
    ) {
        if (!canPostNotifications()) return
        ensureChannels()

        val notificationId = notificationIdForTask(taskId)
        val notification = buildEscalationNotification(
            taskId = taskId,
            persona = persona,
            theme = theme,
            equippedAura = equippedAura,
            stage = stage,
            priority = priority,
            title = title,
            body = body,
            statusLabel = statusLabel
        )
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully if permission was revoked concurrently.
        }
    }

    fun buildGenericCheckInNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        slotIndex: Int,
        slotHour: Int? = null,
        title: String,
        body: String
    ): Notification {
        val stage = EscalationCalculator.genericStageForSlot(slotIndex, slotHour)
        val mood = MascotMood.fromStage(stage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            GENERIC_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mascotBitmap = MascotBitmapRenderer.render(
            mood = mood,
            theme = theme,
            persona = persona,
            equippedAura = equippedAura,
            widthPx = 192,
            heightPx = 192
        )

        val accentColor = when (mood) {
            MascotMood.URGENT -> 0xFFF97316.toInt()
            MascotMood.CLOSING_IN -> 0xFFD97706.toInt()
            else -> 0xFF7C3AED.toInt()
        }

        return NotificationCompat.Builder(context, CHANNEL_GENERIC)
            .setSmallIcon(R.drawable.ic_notification_nag)
            .setLargeIcon(mascotBitmap)
            .setContentTitle(PersonaCopyEngine.ensureCapitalFirst(title))
            .setContentText(PersonaCopyEngine.ensureCapitalFirst(body))
            .setSubText("${persona.emojiForMood(mood)} ${persona.characterName} • ${mood.label}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(PersonaCopyEngine.ensureCapitalFirst(body)))
            .setColor(accentColor)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    fun showGenericCheckInNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        slotIndex: Int,
        slotHour: Int? = null,
        title: String,
        body: String
    ) {
        if (!canPostNotifications()) return
        ensureChannels()
        val notification = buildGenericCheckInNotification(persona, theme, equippedAura, slotIndex, slotHour, title, body)
        try {
            NotificationManagerCompat.from(context).notify(GENERIC_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully if permission was revoked concurrently.
        }
    }

    fun buildFrequentGuiltNudgeNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        mood: MascotMood,
        title: String,
        body: String
    ): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            GUILT_NUDGE_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val mascotBitmap = MascotBitmapRenderer.render(
            mood = mood,
            theme = theme,
            persona = persona,
            equippedAura = equippedAura,
            widthPx = 192,
            heightPx = 192
        )
        val channelId = if (mood == MascotMood.OVERDUE) CHANNEL_OVERDUE else CHANNEL_GENERIC
        val accentColor = when (mood) {
            MascotMood.OVERDUE -> 0xFFEF4444.toInt()
            MascotMood.URGENT -> 0xFFF97316.toInt()
            MascotMood.CLOSING_IN -> 0xFFD97706.toInt()
            else -> 0xFF7C3AED.toInt()
        }
        val safeTitle = PersonaCopyEngine.ensureCapitalFirst(title)
        val safeBody = PersonaCopyEngine.ensureCapitalFirst(body)
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_nag)
            .setLargeIcon(mascotBitmap)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setSubText("${persona.emojiForMood(mood)} ${persona.characterName} • ${mood.label}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setColor(accentColor)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    fun showFrequentGuiltNudgeNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        mood: MascotMood,
        title: String,
        body: String
    ) {
        if (!canPostNotifications()) return
        ensureChannels()
        val notification = buildFrequentGuiltNudgeNotification(persona, theme, equippedAura, mood, title, body)
        try {
            NotificationManagerCompat.from(context).notify(GUILT_NUDGE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully if permission was revoked concurrently.
        }
    }

    fun buildStreakReminderNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        title: String,
        body: String
    ): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            STREAK_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mood = MascotMood.URGENT
        val mascotBitmap = MascotBitmapRenderer.render(
            mood = mood,
            theme = theme,
            persona = persona,
            equippedAura = equippedAura,
            widthPx = 192,
            heightPx = 192
        )
        val safeTitle = PersonaCopyEngine.ensureCapitalFirst(title)
        val safeBody = PersonaCopyEngine.ensureCapitalFirst(body)

        return NotificationCompat.Builder(context, CHANNEL_GENERIC)
            .setSmallIcon(R.drawable.ic_notification_nag)
            .setLargeIcon(mascotBitmap)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setSubText("${persona.emojiForMood(mood)} ${persona.characterName} • Streak alert")
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setColor(0xFFF97316.toInt())
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    fun showStreakReminderNotification(
        persona: Persona,
        theme: AppTheme,
        equippedAura: MascotAura = MascotAura.NONE,
        title: String,
        body: String
    ) {
        if (!canPostNotifications()) return
        ensureChannels()
        val notification = buildStreakReminderNotification(persona, theme, equippedAura, title, body)
        try {
            NotificationManagerCompat.from(context).notify(STREAK_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully if permission was revoked concurrently.
        }
    }

    fun cancelTaskNotification(taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdForTask(taskId))
    }

    private fun notificationIdForTask(taskId: Long): Int = (taskId.toInt() and 0x0FFF_FFFF)

    private fun actionRequestCode(taskId: Long, offset: Int): Int {
        return ((taskId.toInt() and 0x00FF_FFFF) * 10) + offset
    }
}
