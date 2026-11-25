package com.moodnag.app.model

enum class AppTheme(
    val displayName: String,
    val isDark: Boolean
) {
    CARTOON_POP(
        displayName = "Cartoon Pop",
        isDark = false
    ),
    SOFT_AESTHETIC(
        displayName = "Soft Aesthetic",
        isDark = false
    ),
    CYBER_CHAOS(
        displayName = "Cyber Chaos",
        isDark = true
    ),
    MINIMAL_INK(
        displayName = "Minimal Ink",
        isDark = false
    ),
    AURORA_DARK(
        displayName = "Aurora Dark",
        isDark = true
    ),
    MATCHA_GROVE(
        displayName = "Matcha Grove",
        isDark = false
    );

    companion object {
        fun fromNameOrDefault(raw: String?): AppTheme =
            entries.firstOrNull { it.name == raw } ?: CARTOON_POP
    }
}
