package com.moodnag.app.model

enum class Persona(
    val displayName: String,
    val shortBadge: String,
    val characterName: String,
    val emoji: String,
    val unlockCost: Int,
    val unlockBit: Int
) {
    ANGRY_COACH(
        displayName = "Angry Coach",
        shortBadge = "Coach",
        characterName = "Coach Toro",
        emoji = "😤",
        unlockCost = 0,
        unlockBit = 0
    ),
    GUILT_BESTIE(
        displayName = "Guilt Bestie",
        shortBadge = "Bestie",
        characterName = "Pip",
        emoji = "🥺",
        unlockCost = 0,
        unlockBit = 0
    ),
    CHAOTIC_RIVAL(
        displayName = "Chaotic Rival",
        shortBadge = "Rival",
        characterName = "Jinx",
        emoji = "😎",
        unlockCost = 0,
        unlockBit = 0
    ),
    SOFT_AESTHETIC(
        displayName = "Soft Aesthetic",
        shortBadge = "Soft",
        characterName = "Mochi",
        emoji = "😌",
        unlockCost = 0,
        unlockBit = 0
    ),
    FOCUS_BOT(
        displayName = "Focus Bot",
        shortBadge = "Bot",
        characterName = "Byte",
        emoji = "🤓",
        unlockCost = 80,
        unlockBit = 1
    ),
    SAGE_OWL(
        displayName = "Wise Mentor",
        shortBadge = "Sage",
        characterName = "Ollie",
        emoji = "😇",
        unlockCost = 120,
        unlockBit = 2
    );

    fun emojiForMood(mood: MascotMood): String = when (this) {
        ANGRY_COACH -> when (mood) {
            MascotMood.HAPPY -> "😄"
            MascotMood.UPCOMING -> "🧐"
            MascotMood.CLOSING_IN -> "😤"
            MascotMood.URGENT -> "😠"
            MascotMood.OVERDUE -> "😡"
        }
        GUILT_BESTIE -> when (mood) {
            MascotMood.HAPPY -> "😊"
            MascotMood.UPCOMING -> "🥺"
            MascotMood.CLOSING_IN -> "😟"
            MascotMood.URGENT -> "😢"
            MascotMood.OVERDUE -> "😭"
        }
        CHAOTIC_RIVAL -> when (mood) {
            MascotMood.HAPPY -> "😎"
            MascotMood.UPCOMING -> "🤨"
            MascotMood.CLOSING_IN -> "😒"
            MascotMood.URGENT -> "😠"
            MascotMood.OVERDUE -> "🤯"
        }
        SOFT_AESTHETIC -> when (mood) {
            MascotMood.HAPPY -> "😌"
            MascotMood.UPCOMING -> "🙂"
            MascotMood.CLOSING_IN -> "😕"
            MascotMood.URGENT -> "😣"
            MascotMood.OVERDUE -> "😞"
        }
        FOCUS_BOT -> when (mood) {
            MascotMood.HAPPY -> "🤓"
            MascotMood.UPCOMING -> "🧐"
            MascotMood.CLOSING_IN -> "😐"
            MascotMood.URGENT -> "😤"
            MascotMood.OVERDUE -> "😡"
        }
        SAGE_OWL -> when (mood) {
            MascotMood.HAPPY -> "😇"
            MascotMood.UPCOMING -> "🤔"
            MascotMood.CLOSING_IN -> "😒"
            MascotMood.URGENT -> "😠"
            MascotMood.OVERDUE -> "😤"
        }
    }

    fun isUnlocked(unlockedMask: Int): Boolean =
        unlockCost == 0 || (unlockedMask and unlockBit) != 0

    companion object {
        fun fromNameOrNull(raw: String?): Persona? =
            entries.firstOrNull { it.name == raw }

        fun fromNameOrDefault(raw: String?): Persona =
            fromNameOrNull(raw) ?: ANGRY_COACH
    }
}
