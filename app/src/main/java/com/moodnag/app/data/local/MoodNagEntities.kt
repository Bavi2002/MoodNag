package com.moodnag.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val createdAtMillis: Long,
    val dueAtMillis: Long? = null,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val personaOverride: String? = null,
    val lastTriggeredStage: Int = -1,
    val snoozedUntilMillis: Long? = null,
    val repeatRule: String = RepeatRule.NONE.name,
    val spawnedNextTaskId: Long? = null,
    val taskType: String = TaskType.TIMED.name,
    val scheduledEpochDay: Long = 0L,
    val priority: String = TaskPriority.MEDIUM.name
)

@Entity(tableName = "streak_stats")
data class StreakStatsEntity(
    @PrimaryKey
    val id: Int = 1,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalCompleted: Int = 0,
    val todayCompleted: Int = 0,
    val lastCompletedEpochDay: Long = -1L,
    val streakShields: Int = 0,
    val weeklyDaysMask: Int = 0,
    val diamonds: Int = 0,
    val lostStreakValue: Int = 0,
    val lostStreakEpochDay: Long = -1L,
    val protectedEpochDay: Long = -1L,
    val unlockedAurasMask: Int = 0,
    val equippedAura: String = MascotAura.NONE.name,
    val unlockedPersonasMask: Int = 0,
    val prevAnchorEpochDay: Long = -1L,
    val prevStreak: Int = 0,
    val prevLongestStreak: Int = 0,
    val prevLastCompletedEpochDay: Long = -1L,
    val prevStreakShields: Int = 0,
    val prevWeeklyDaysMask: Int = 0,
    val prevDiamonds: Int = 0
)
