package com.moodnag.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, COALESCE(dueAtMillis, 9223372036854775807) ASC, id DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 ORDER BY COALESCE(dueAtMillis, 9223372036854775807) ASC")
    suspend fun getPendingTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, COALESCE(dueAtMillis, 9223372036854775807) ASC")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE taskType = 'GENERIC' AND scheduledEpochDay = :epochDay")
    suspend fun countGenericTasksForDay(epochDay: Long): Int

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("UPDATE tasks SET isCompleted = 1, completedAtMillis = :completedAtMillis, snoozedUntilMillis = NULL, spawnedNextTaskId = :spawnedNextTaskId WHERE id = :taskId")
    suspend fun markCompleted(taskId: Long, completedAtMillis: Long, spawnedNextTaskId: Long? = null)

    @Query("UPDATE tasks SET isCompleted = 0, completedAtMillis = NULL, spawnedNextTaskId = NULL, snoozedUntilMillis = NULL, lastTriggeredStage = -1 WHERE id = :taskId")
    suspend fun markActive(taskId: Long)

    @Query("UPDATE tasks SET snoozedUntilMillis = :snoozedUntilMillis WHERE id = :taskId")
    suspend fun updateSnooze(taskId: Long, snoozedUntilMillis: Long?)

    @Query("UPDATE tasks SET lastTriggeredStage = :stage WHERE id = :taskId AND lastTriggeredStage < :stage")
    suspend fun updateLastTriggeredStage(taskId: Long, stage: Int)

    @Query(
        "UPDATE tasks SET title = :title, dueAtMillis = :dueAtMillis, personaOverride = :personaOverride, " +
            "repeatRule = :repeatRule, taskType = :taskType, scheduledEpochDay = :scheduledEpochDay, " +
            "priority = :priority, snoozedUntilMillis = NULL, lastTriggeredStage = -1 WHERE id = :taskId"
    )
    suspend fun updateDetails(
        taskId: Long,
        title: String,
        dueAtMillis: Long?,
        personaOverride: String?,
        repeatRule: String,
        taskType: String,
        scheduledEpochDay: Long,
        priority: String
    )

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks()

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)
}

@Dao
interface StreakDao {
    @Query("SELECT * FROM streak_stats WHERE id = 1 LIMIT 1")
    fun observeStats(): Flow<StreakStatsEntity?>

    @Query("SELECT * FROM streak_stats WHERE id = 1 LIMIT 1")
    suspend fun getStatsOnce(): StreakStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stats: StreakStatsEntity)
}

@Database(
    entities = [
        TaskEntity::class,
        StreakStatsEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class MoodNagDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun streakDao(): StreakDao

    companion object {
        @Volatile
        private var instance: MoodNagDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatRule TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN spawnedNextTaskId INTEGER")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevAnchorEpochDay INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevStreak INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevLongestStreak INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevLastCompletedEpochDay INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevStreakShields INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevWeeklyDaysMask INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tasks_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`createdAtMillis` INTEGER NOT NULL, " +
                        "`dueAtMillis` INTEGER, " +
                        "`isCompleted` INTEGER NOT NULL, " +
                        "`completedAtMillis` INTEGER, " +
                        "`personaOverride` TEXT, " +
                        "`lastTriggeredStage` INTEGER NOT NULL, " +
                        "`snoozedUntilMillis` INTEGER, " +
                        "`repeatRule` TEXT NOT NULL, " +
                        "`spawnedNextTaskId` INTEGER, " +
                        "`taskType` TEXT NOT NULL, " +
                        "`scheduledEpochDay` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO `tasks_new` (`id`, `title`, `createdAtMillis`, `dueAtMillis`, `isCompleted`, `completedAtMillis`, `personaOverride`, `lastTriggeredStage`, `snoozedUntilMillis`, `repeatRule`, `spawnedNextTaskId`, `taskType`, `scheduledEpochDay`) " +
                        "SELECT `id`, `title`, `createdAtMillis`, `dueAtMillis`, `isCompleted`, `completedAtMillis`, `personaOverride`, `lastTriggeredStage`, `snoozedUntilMillis`, `repeatRule`, `spawnedNextTaskId`, 'TIMED', (`dueAtMillis` / 86400000) FROM `tasks`"
                )
                db.execSQL("DROP TABLE `tasks`")
                db.execSQL("ALTER TABLE `tasks_new` RENAME TO `tasks`")

                db.execSQL("ALTER TABLE streak_stats ADD COLUMN diamonds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN lostStreakValue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN lostStreakEpochDay INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN protectedEpochDay INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN unlockedAurasMask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN equippedAura TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN prevDiamonds INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN priority TEXT NOT NULL DEFAULT 'MEDIUM'")
                db.execSQL("ALTER TABLE streak_stats ADD COLUMN unlockedPersonasMask INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): MoodNagDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoodNagDatabase::class.java,
                    "moodnag.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
