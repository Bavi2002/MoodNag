package com.moodnag.app.model

import com.moodnag.app.data.local.StreakStatsEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class MascotAura(val label: String, val cost: Int, val bit: Int) {
    NONE("Classic", 0, 0),
    SHADES("Cool Shades", 60, 1),
    HEADPHONES("Headphones", 90, 2),
    CROWN("Royal Crown", 120, 4);

    companion object {
        fun fromNameOrDefault(raw: String?): MascotAura =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

data class StreakCompletionOutcome(
    val updatedStats: StreakStatsEntity,
    val diamondsEarned: Int,
    val onTimeBonus: Boolean,
    val usedShieldToSaveStreak: Boolean,
    val earnedNewShield: Boolean,
    val reachedDailyGoal: Boolean
)

sealed interface ShopPurchaseResult {
    data class Success(val updatedStats: StreakStatsEntity, val message: String) : ShopPurchaseResult
    data class Rejected(val reason: String) : ShopPurchaseResult
}

object StreakCalculator {

    const val MAX_SHIELDS = 3
    const val MAX_GENERIC_PER_DAY = 5

    const val DIAMONDS_ON_TIME = 15
    const val DIAMONDS_LATE = 5
    const val DIAMONDS_DAILY_GOAL = 25

    const val COST_STREAK_SHIELD = 50
    const val COST_STREAK_PASS_TODAY = 40
    const val COST_STREAK_RESTORE = 80

    fun epochDay(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().toEpochDay()
    }

    fun dayOfWeekIndex(epochDay: Long): Int {
        // Monday = 0 .. Sunday = 6
        return LocalDate.ofEpochDay(epochDay).dayOfWeek.value - 1
    }

    fun applyCompletion(
        current: StreakStatsEntity,
        nowMillis: Long,
        dailyGoal: Int,
        completedOnTime: Boolean = true,
        allGenericDoneToday: Boolean = true,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakCompletionOutcome {
        val today = epochDay(nowMillis, zoneId)
        val dayBit = 1 shl dayOfWeekIndex(today)
        val prevDay = current.lastCompletedEpochDay

        val snapStreak = if (current.prevAnchorEpochDay == today) current.prevStreak else current.currentStreak
        val snapLongest = if (current.prevAnchorEpochDay == today) current.prevLongestStreak else current.longestStreak
        val snapLastDay = if (current.prevAnchorEpochDay == today) current.prevLastCompletedEpochDay else current.lastCompletedEpochDay
        val snapShields = if (current.prevAnchorEpochDay == today) current.prevStreakShields else current.streakShields
        val snapMask = if (current.prevAnchorEpochDay == today) current.prevWeeklyDaysMask else current.weeklyDaysMask
        val snapDiamonds = if (current.prevAnchorEpochDay == today) current.prevDiamonds else current.diamonds

        val resetWeekMask = if (prevDay != -1L && (today - prevDay) >= 7L) {
            dayBit
        } else {
            val prevMonday = if (prevDay != -1L) prevDay - dayOfWeekIndex(prevDay) else today - dayOfWeekIndex(today)
            val thisMonday = today - dayOfWeekIndex(today)
            if (thisMonday > prevMonday) dayBit else (current.weeklyDaysMask or dayBit)
        }

        val hadCompletionToday = prevDay == today || current.prevAnchorEpochDay == today
        val todayCompleted = if (hadCompletionToday) current.todayCompleted + 1 else 1
        val prevTodayDone = if (hadCompletionToday) current.todayCompleted else 0
        val reachedGoal = prevTodayDone < dailyGoal && todayCompleted >= dailyGoal

        var usedShield = false
        var remainingShields = current.streakShields
        var lostStreakValue = current.lostStreakValue
        var lostStreakDay = current.lostStreakEpochDay

        val canAdvanceStreakToday = allGenericDoneToday
        val newStreak = when {
            !canAdvanceStreakToday -> current.currentStreak
            prevDay == today -> current.currentStreak.coerceAtLeast(1)
            prevDay == today - 1L -> current.currentStreak + 1
            prevDay == today - 2L && remainingShields > 0 -> {
                remainingShields -= 1
                usedShield = true
                current.currentStreak + 1
            }
            prevDay == today - 2L && current.protectedEpochDay == today - 1L -> {
                current.currentStreak + 1
            }
            else -> {
                if (prevDay != -1L && prevDay < today - 1L && current.currentStreak > 1) {
                    lostStreakValue = current.currentStreak
                    lostStreakDay = today
                }
                1
            }
        }

        var earnedShield = false
        if (canAdvanceStreakToday && prevDay != today && newStreak >= 3 && newStreak % 3 == 0 && remainingShields < MAX_SHIELDS) {
            remainingShields += 1
            earnedShield = true
        }

        val baseDiamonds = if (completedOnTime) DIAMONDS_ON_TIME else DIAMONDS_LATE
        val goalDiamonds = if (reachedGoal) DIAMONDS_DAILY_GOAL else 0
        val milestoneDiamonds = if (canAdvanceStreakToday && prevDay != today) {
            when (newStreak) {
                3 -> 30
                7 -> 75
                14 -> 150
                30 -> 300
                else -> 0
            }
        } else {
            0
        }
        val earnedTotal = baseDiamonds + goalDiamonds + milestoneDiamonds

        val effectiveLastDay = if (canAdvanceStreakToday) today else prevDay

        val updated = current.copy(
            currentStreak = newStreak,
            longestStreak = maxOf(current.longestStreak, newStreak),
            totalCompleted = current.totalCompleted + 1,
            todayCompleted = todayCompleted,
            lastCompletedEpochDay = if (canAdvanceStreakToday) today else current.lastCompletedEpochDay,
            streakShields = remainingShields,
            weeklyDaysMask = if (canAdvanceStreakToday) resetWeekMask else current.weeklyDaysMask,
            diamonds = current.diamonds + earnedTotal,
            lostStreakValue = if (newStreak > 1 && lostStreakDay < today) 0 else lostStreakValue,
            lostStreakEpochDay = if (newStreak > 1 && lostStreakDay < today) -1L else lostStreakDay,
            prevAnchorEpochDay = today,
            prevStreak = snapStreak,
            prevLongestStreak = snapLongest,
            prevLastCompletedEpochDay = snapLastDay,
            prevStreakShields = snapShields,
            prevWeeklyDaysMask = snapMask,
            prevDiamonds = snapDiamonds
        )

        val finalStats = if (!canAdvanceStreakToday && prevDay != today) {
            updated.copy(
                lastCompletedEpochDay = effectiveLastDay,
                currentStreak = current.currentStreak
            )
        } else {
            updated
        }

        return StreakCompletionOutcome(
            updatedStats = finalStats,
            diamondsEarned = earnedTotal,
            onTimeBonus = completedOnTime,
            usedShieldToSaveStreak = usedShield,
            earnedNewShield = earnedShield,
            reachedDailyGoal = reachedGoal
        )
    }

    fun rollbackCompletion(
        current: StreakStatsEntity,
        completedAtMillis: Long?,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakStatsEntity {
        val today = epochDay(nowMillis, zoneId)
        val completedDay = completedAtMillis?.let { epochDay(it, zoneId) }
        val newTotal = (current.totalCompleted - 1).coerceAtLeast(0)

        if (completedDay == null || completedDay != today) {
            return current.copy(totalCompleted = newTotal)
        }

        val activeTodayCount = (current.todayCompleted - 1).coerceAtLeast(0)

        return if (activeTodayCount == 0 && current.prevAnchorEpochDay == today) {
            current.copy(
                currentStreak = current.prevStreak,
                longestStreak = current.prevLongestStreak,
                totalCompleted = newTotal,
                todayCompleted = 0,
                lastCompletedEpochDay = current.prevLastCompletedEpochDay,
                streakShields = current.prevStreakShields,
                weeklyDaysMask = current.prevWeeklyDaysMask,
                diamonds = current.prevDiamonds,
                prevAnchorEpochDay = -1L
            )
        } else {
            current.copy(
                totalCompleted = newTotal,
                todayCompleted = activeTodayCount,
                diamonds = (current.diamonds - DIAMONDS_ON_TIME).coerceAtLeast(current.prevDiamonds)
            )
        }
    }

    /**
     * Accurately recalculates today's streak, shields, weekly mask, and earned diamond delta
     * when a completed task is redone (marked active again).
     */
    fun rollbackCompletionWithTodayHistory(
        current: StreakStatsEntity,
        undoneCompletedAtMillis: Long?,
        undoneWasOnTime: Boolean,
        remainingDoneTodayOnTimeFlags: List<Boolean>,
        dailyGoal: Int,
        allGenericDoneTodayAfterRedo: Boolean,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        undoneWasGeneric: Boolean = false
    ): StreakStatsEntity {
        val today = epochDay(nowMillis, zoneId)
        val completedDay = undoneCompletedAtMillis?.let { epochDay(it, zoneId) }
        val newTotal = (current.totalCompleted - 1).coerceAtLeast(0)

        if (completedDay == null || completedDay != today) {
            return current.copy(totalCompleted = newTotal)
        }
        if (current.prevAnchorEpochDay != today) {
            val activeTodayCount = remainingDoneTodayOnTimeFlags.size
            val penalty = if (undoneWasOnTime) DIAMONDS_ON_TIME else DIAMONDS_LATE
            return current.copy(
                totalCompleted = newTotal,
                todayCompleted = activeTodayCount,
                diamonds = (current.diamonds - penalty).coerceAtLeast(0)
            )
        }

        val baseline = current.copy(
            currentStreak = current.prevStreak,
            longestStreak = current.prevLongestStreak,
            totalCompleted = (current.totalCompleted - remainingDoneTodayOnTimeFlags.size - 1).coerceAtLeast(0),
            todayCompleted = 0,
            lastCompletedEpochDay = current.prevLastCompletedEpochDay,
            streakShields = current.prevStreakShields,
            weeklyDaysMask = current.prevWeeklyDaysMask,
            diamonds = 0,
            prevAnchorEpochDay = -1L
        )

        val wasStreakUnlockedToday = current.lastCompletedEpochDay == today
        val beforeFlags = remainingDoneTodayOnTimeFlags + listOf(undoneWasOnTime)
        var beforeStats = baseline
        beforeFlags.forEachIndexed { idx, onTime ->
            val isLast = idx == beforeFlags.lastIndex
            beforeStats = applyCompletion(
                current = beforeStats,
                nowMillis = nowMillis,
                dailyGoal = dailyGoal,
                completedOnTime = onTime,
                allGenericDoneToday = isLast && wasStreakUnlockedToday,
                zoneId = zoneId
            ).updatedStats
        }

        val preserveStreakAfterRedo = allGenericDoneTodayAfterRedo || (!undoneWasGeneric && wasStreakUnlockedToday)
        var afterStats = baseline
        remainingDoneTodayOnTimeFlags.forEachIndexed { idx, onTime ->
            val isLast = idx == remainingDoneTodayOnTimeFlags.lastIndex
            afterStats = applyCompletion(
                current = afterStats,
                nowMillis = nowMillis,
                dailyGoal = dailyGoal,
                completedOnTime = onTime,
                allGenericDoneToday = isLast && preserveStreakAfterRedo,
                zoneId = zoneId
            ).updatedStats
        }

        val earnedDiamondsDelta = (beforeStats.diamonds - afterStats.diamonds).coerceAtLeast(0)
        val shieldDelta = beforeStats.streakShields - afterStats.streakShields
        val newDiamonds = (current.diamonds - earnedDiamondsDelta).coerceAtLeast(0)
        val newShields = (current.streakShields - shieldDelta).coerceIn(0, MAX_SHIELDS)

        return if (remainingDoneTodayOnTimeFlags.isEmpty()) {
            current.copy(
                currentStreak = current.prevStreak,
                longestStreak = current.prevLongestStreak,
                totalCompleted = newTotal,
                todayCompleted = 0,
                lastCompletedEpochDay = current.prevLastCompletedEpochDay,
                streakShields = newShields,
                weeklyDaysMask = current.prevWeeklyDaysMask,
                diamonds = newDiamonds,
                prevAnchorEpochDay = -1L
            )
        } else {
            afterStats.copy(
                totalCompleted = newTotal,
                diamonds = newDiamonds,
                streakShields = newShields
            )
        }
    }

    fun applyMissedGenericPenaltyIfNeeded(
        current: StreakStatsEntity,
        hadUnfinishedGenericYesterday: Boolean,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakStatsEntity {
        if (!hadUnfinishedGenericYesterday) return current
        val today = epochDay(nowMillis, zoneId)
        val yesterday = today - 1L
        if (current.protectedEpochDay == yesterday) return current
        if (current.lastCompletedEpochDay == yesterday && current.currentStreak > 0) {
            return if (current.streakShields > 0) {
                current.copy(
                    streakShields = current.streakShields - 1,
                    protectedEpochDay = yesterday
                )
            } else {
                current.copy(
                    lostStreakValue = current.currentStreak,
                    lostStreakEpochDay = today,
                    currentStreak = 0,
                    lastCompletedEpochDay = -1L
                )
            }
        }
        return current
    }

    fun buyStreakShield(current: StreakStatsEntity): ShopPurchaseResult {
        if (current.streakShields >= MAX_SHIELDS) {
            return ShopPurchaseResult.Rejected("Max shields ($MAX_SHIELDS) already owned")
        }
        if (current.diamonds < COST_STREAK_SHIELD) {
            return ShopPurchaseResult.Rejected("Need $COST_STREAK_SHIELD 💎 for a shield")
        }
        val updated = current.copy(
            diamonds = current.diamonds - COST_STREAK_SHIELD,
            streakShields = current.streakShields + 1
        )
        return ShopPurchaseResult.Success(updated, "Bought 1 streak shield!")
    }

    fun buyStreakPassForToday(
        current: StreakStatsEntity,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ShopPurchaseResult {
        val today = epochDay(nowMillis, zoneId)
        if (current.protectedEpochDay == today || current.lastCompletedEpochDay == today) {
            return ShopPurchaseResult.Rejected("Today's streak is already safe")
        }
        if (current.diamonds < COST_STREAK_PASS_TODAY) {
            return ShopPurchaseResult.Rejected("Need $COST_STREAK_PASS_TODAY 💎 for today's pass")
        }
        val dayBit = 1 shl dayOfWeekIndex(today)
        val restoredStreak = maxOf(effectiveStreak(current, nowMillis, zoneId), 1)
        val updated = current.copy(
            diamonds = current.diamonds - COST_STREAK_PASS_TODAY,
            currentStreak = restoredStreak,
            longestStreak = maxOf(current.longestStreak, restoredStreak),
            lastCompletedEpochDay = today,
            protectedEpochDay = today,
            weeklyDaysMask = current.weeklyDaysMask or dayBit
        )
        return ShopPurchaseResult.Success(updated, "Today's streak secured!")
    }

    fun buyStreakRestore(
        current: StreakStatsEntity,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ShopPurchaseResult {
        val today = epochDay(nowMillis, zoneId)
        val repairable = recoverableLostStreak(current, nowMillis, zoneId)
        if (repairable <= 0) {
            return ShopPurchaseResult.Rejected("No broken streak to restore")
        }
        if (current.diamonds < COST_STREAK_RESTORE) {
            return ShopPurchaseResult.Rejected("Need $COST_STREAK_RESTORE 💎 to restore streak")
        }
        val dayBit = 1 shl dayOfWeekIndex(today)
        val restored = maxOf(repairable, current.currentStreak)
        val updated = current.copy(
            diamonds = current.diamonds - COST_STREAK_RESTORE,
            currentStreak = restored,
            longestStreak = maxOf(current.longestStreak, restored),
            lastCompletedEpochDay = today,
            protectedEpochDay = today,
            lostStreakValue = 0,
            lostStreakEpochDay = -1L,
            weeklyDaysMask = current.weeklyDaysMask or dayBit
        )
        return ShopPurchaseResult.Success(updated, "Restored ${restored}d streak!")
    }

    fun buyOrEquipAura(current: StreakStatsEntity, aura: MascotAura): ShopPurchaseResult {
        if (aura == MascotAura.NONE || (current.unlockedAurasMask and aura.bit) != 0) {
            return ShopPurchaseResult.Success(
                current.copy(equippedAura = aura.name),
                "Equipped ${aura.label}"
            )
        }
        if (current.diamonds < aura.cost) {
            return ShopPurchaseResult.Rejected("Need ${aura.cost} 💎 for ${aura.label}")
        }
        val updated = current.copy(
            diamonds = current.diamonds - aura.cost,
            unlockedAurasMask = current.unlockedAurasMask or aura.bit,
            equippedAura = aura.name
        )
        return ShopPurchaseResult.Success(updated, "Unlocked ${aura.label}!")
    }

    fun unlockPersona(current: StreakStatsEntity, persona: Persona): ShopPurchaseResult {
        if (persona.isUnlocked(current.unlockedPersonasMask)) {
            return ShopPurchaseResult.Success(current, "Selected ${persona.characterName}")
        }
        if (current.diamonds < persona.unlockCost) {
            return ShopPurchaseResult.Rejected("Need ${persona.unlockCost} 💎 for ${persona.characterName}")
        }
        val updated = current.copy(
            diamonds = current.diamonds - persona.unlockCost,
            unlockedPersonasMask = current.unlockedPersonasMask or persona.unlockBit
        )
        return ShopPurchaseResult.Success(updated, "Unlocked ${persona.characterName}!")
    }

    fun recoverableLostStreak(
        stats: StreakStatsEntity,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val today = epochDay(nowMillis, zoneId)
        if (stats.lostStreakValue > 0 && (today - stats.lostStreakEpochDay) <= 2L) {
            return stats.lostStreakValue
        }
        val prev = stats.lastCompletedEpochDay
        if (prev != -1L && prev < today - 1L && stats.currentStreak > 0 && effectiveStreak(stats, nowMillis, zoneId) == 0) {
            return stats.currentStreak
        }
        return 0
    }

    fun effectiveTodayCompleted(stats: StreakStatsEntity, nowMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val today = epochDay(nowMillis, zoneId)
        return if (stats.lastCompletedEpochDay == today || stats.prevAnchorEpochDay == today) {
            stats.todayCompleted
        } else {
            0
        }
    }

    fun effectiveStreak(stats: StreakStatsEntity, nowMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val today = epochDay(nowMillis, zoneId)
        val prev = stats.lastCompletedEpochDay
        return when {
            prev == today || prev == today - 1L -> stats.currentStreak
            prev == today - 2L && (stats.streakShields > 0 || stats.protectedEpochDay == today - 1L) -> stats.currentStreak
            else -> 0
        }
    }

    fun isStreakAtRiskToday(stats: StreakStatsEntity, nowMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Boolean {
        val today = epochDay(nowMillis, zoneId)
        if (stats.protectedEpochDay == today) return false
        return effectiveStreak(stats, nowMillis, zoneId) > 0 && stats.lastCompletedEpochDay < today
    }

    fun daysUntilNextShield(currentStreak: Int, streakShields: Int): Int? {
        if (streakShields >= MAX_SHIELDS) return null
        val mod = currentStreak % 3
        return if (currentStreak > 0 && mod == 0) 3 else 3 - mod
    }
}
