package com.moodnag.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotMood

@Immutable
data class MoodNagThemeSpec(
    val theme: AppTheme,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val cardCornerRadius: Dp,
    val comicShadowOffset: Dp,
    val bannerGradientStart: Color,
    val bannerGradientEnd: Color,
    val meltdownBgStart: Color,
    val meltdownBgEnd: Color,
    val meltdownAccent: Color,
    val displayFontFamily: FontFamily,
    val timerFontFamily: FontFamily
) {
    fun moodAccent(mood: MascotMood): Color = when (mood) {
        MascotMood.HAPPY -> when (theme) {
            AppTheme.CARTOON_POP -> Color(0xFF16A34A)
            AppTheme.SOFT_AESTHETIC -> Color(0xFF6B9E78)
            AppTheme.CYBER_CHAOS -> Color(0xFF00F5D4)
            AppTheme.MINIMAL_INK -> Color(0xFF0F766E)
            AppTheme.AURORA_DARK -> Color(0xFF34D399)
            AppTheme.MATCHA_GROVE -> Color(0xFF2D6A4F)
        }
        MascotMood.UPCOMING -> when (theme) {
            AppTheme.CARTOON_POP -> Color(0xFF2563EB)
            AppTheme.SOFT_AESTHETIC -> Color(0xFF8B8CE8)
            AppTheme.CYBER_CHAOS -> Color(0xFF38BDF8)
            AppTheme.MINIMAL_INK -> Color(0xFF2563EB)
            AppTheme.AURORA_DARK -> Color(0xFF60A5FA)
            AppTheme.MATCHA_GROVE -> Color(0xFF3B82F6)
        }
        MascotMood.CLOSING_IN -> when (theme) {
            AppTheme.CARTOON_POP -> Color(0xFFD97706)
            AppTheme.SOFT_AESTHETIC -> Color(0xFFD99B66)
            AppTheme.CYBER_CHAOS -> Color(0xFFC8FF00)
            AppTheme.MINIMAL_INK -> Color(0xFFD97706)
            AppTheme.AURORA_DARK -> Color(0xFFFBBF24)
            AppTheme.MATCHA_GROVE -> Color(0xFFD97706)
        }
        MascotMood.URGENT -> when (theme) {
            AppTheme.CARTOON_POP -> Color(0xFFEA580C)
            AppTheme.SOFT_AESTHETIC -> Color(0xFFD97268)
            AppTheme.CYBER_CHAOS -> Color(0xFFFF7B00)
            AppTheme.MINIMAL_INK -> Color(0xFFEA580C)
            AppTheme.AURORA_DARK -> Color(0xFFFB923C)
            AppTheme.MATCHA_GROVE -> Color(0xFFD97757)
        }
        MascotMood.OVERDUE -> meltdownAccent
    }
}

object MoodNagThemeSpecs {
    val CartoonPop = MoodNagThemeSpec(
        theme = AppTheme.CARTOON_POP,
        background = Color(0xFFFFF8E7),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFFFE57F),
        primary = Color(0xFFFF4D6D),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF3A86FF),
        onSecondary = Color(0xFFFFFFFF),
        accent = Color(0xFFFFBE0B),
        textPrimary = Color(0xFF16161D),
        textSecondary = Color(0xFF4B4B5C),
        borderColor = Color(0xFF16161D),
        borderWidth = 2.5.dp,
        cardCornerRadius = 20.dp,
        comicShadowOffset = 4.dp,
        bannerGradientStart = Color(0xFFFFE047),
        bannerGradientEnd = Color(0xFFFFB703),
        meltdownBgStart = Color(0xFFFF4D6D),
        meltdownBgEnd = Color(0xFFFF758F),
        meltdownAccent = Color(0xFFD90429),
        displayFontFamily = FontFamily.SansSerif,
        timerFontFamily = FontFamily.SansSerif
    )

    val SoftAesthetic = MoodNagThemeSpec(
        theme = AppTheme.SOFT_AESTHETIC,
        background = Color(0xFFFAF5F0),
        surface = Color(0xFFFFFCF9),
        surfaceVariant = Color(0xFFF3E7DF),
        primary = Color(0xFFC97B84),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF8AA899),
        onSecondary = Color(0xFFFFFFFF),
        accent = Color(0xFFD6B4FC),
        textPrimary = Color(0xFF3A2E39),
        textSecondary = Color(0xFF7B6B76),
        borderColor = Color(0xFFE7D8CE),
        borderWidth = 1.dp,
        cardCornerRadius = 24.dp,
        comicShadowOffset = 0.dp,
        bannerGradientStart = Color(0xFFFBE6E4),
        bannerGradientEnd = Color(0xFFEDE4F7),
        meltdownBgStart = Color(0xFFF4B9C2),
        meltdownBgEnd = Color(0xFFE5989B),
        meltdownAccent = Color(0xFFB54456),
        displayFontFamily = FontFamily.Serif,
        timerFontFamily = FontFamily.SansSerif
    )

    val CyberChaos = MoodNagThemeSpec(
        theme = AppTheme.CYBER_CHAOS,
        background = Color(0xFF0A0D14),
        surface = Color(0xFF121826),
        surfaceVariant = Color(0xFF1B2336),
        primary = Color(0xFF00F5D4),
        onPrimary = Color(0xFF071314),
        secondary = Color(0xFFFF2A85),
        onSecondary = Color(0xFFFFFFFF),
        accent = Color(0xFFC8FF00),
        textPrimary = Color(0xFFF3F6FC),
        textSecondary = Color(0xFF94A3B8),
        borderColor = Color(0xFF00F5D4),
        borderWidth = 1.5.dp,
        cardCornerRadius = 14.dp,
        comicShadowOffset = 0.dp,
        bannerGradientStart = Color(0xFF131B2E),
        bannerGradientEnd = Color(0xFF231336),
        meltdownBgStart = Color(0xFF3B0918),
        meltdownBgEnd = Color(0xFF640D22),
        meltdownAccent = Color(0xFFFF1E56),
        displayFontFamily = FontFamily.SansSerif,
        timerFontFamily = FontFamily.Monospace
    )

    val MinimalInk = MoodNagThemeSpec(
        theme = AppTheme.MINIMAL_INK,
        background = Color(0xFFFAFAFA),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFF1F1F3),
        primary = Color(0xFF111111),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF52525B),
        onSecondary = Color(0xFFFFFFFF),
        accent = Color(0xFF0F766E),
        textPrimary = Color(0xFF111111),
        textSecondary = Color(0xFF5E5E68),
        borderColor = Color(0xFFE2E2E7),
        borderWidth = 1.dp,
        cardCornerRadius = 16.dp,
        comicShadowOffset = 0.dp,
        bannerGradientStart = Color(0xFFFFFFFF),
        bannerGradientEnd = Color(0xFFF4F4F6),
        meltdownBgStart = Color(0xFFFEF2F2),
        meltdownBgEnd = Color(0xFFFEE2E2),
        meltdownAccent = Color(0xFFDC2626),
        displayFontFamily = FontFamily.SansSerif,
        timerFontFamily = FontFamily.Monospace
    )

    val AuroraDark = MoodNagThemeSpec(
        theme = AppTheme.AURORA_DARK,
        background = Color(0xFF0B0E1A),
        surface = Color(0xFF14192B),
        surfaceVariant = Color(0xFF1E2540),
        primary = Color(0xFFA78BFA),
        onPrimary = Color(0xFF110A24),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF052017),
        accent = Color(0xFF38BDF8),
        textPrimary = Color(0xFFF3F4FB),
        textSecondary = Color(0xFF9CA8C7),
        borderColor = Color(0xFF4C3F91),
        borderWidth = 1.2.dp,
        cardCornerRadius = 18.dp,
        comicShadowOffset = 0.dp,
        bannerGradientStart = Color(0xFF171D38),
        bannerGradientEnd = Color(0xFF281A45),
        meltdownBgStart = Color(0xFF3E0F21),
        meltdownBgEnd = Color(0xFF631731),
        meltdownAccent = Color(0xFFFB7185),
        displayFontFamily = FontFamily.SansSerif,
        timerFontFamily = FontFamily.Monospace
    )

    val MatchaGrove = MoodNagThemeSpec(
        theme = AppTheme.MATCHA_GROVE,
        background = Color(0xFFF3F7F2),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE3EFE2),
        primary = Color(0xFF2D6A4F),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFFD97757),
        onSecondary = Color(0xFFFFFFFF),
        accent = Color(0xFF52B788),
        textPrimary = Color(0xFF1B2B22),
        textSecondary = Color(0xFF556B5E),
        borderColor = Color(0xFFB7D1BE),
        borderWidth = 1.2.dp,
        cardCornerRadius = 22.dp,
        comicShadowOffset = 0.dp,
        bannerGradientStart = Color(0xFFE4F2E7),
        bannerGradientEnd = Color(0xFFF7EFE2),
        meltdownBgStart = Color(0xFFFCE4E4),
        meltdownBgEnd = Color(0xFFF7C9C9),
        meltdownAccent = Color(0xFFC81E3A),
        displayFontFamily = FontFamily.SansSerif,
        timerFontFamily = FontFamily.SansSerif
    )

    fun forTheme(theme: AppTheme): MoodNagThemeSpec = when (theme) {
        AppTheme.CARTOON_POP -> CartoonPop
        AppTheme.SOFT_AESTHETIC -> SoftAesthetic
        AppTheme.CYBER_CHAOS -> CyberChaos
        AppTheme.MINIMAL_INK -> MinimalInk
        AppTheme.AURORA_DARK -> AuroraDark
        AppTheme.MATCHA_GROVE -> MatchaGrove
    }
}

val LocalMoodNagThemeSpec = staticCompositionLocalOf { MoodNagThemeSpecs.CartoonPop }

@Composable
fun MoodNagTheme(
    appTheme: AppTheme,
    worstMood: MascotMood = MascotMood.HAPPY,
    content: @Composable () -> Unit
) {
    val baseSpec = MoodNagThemeSpecs.forTheme(appTheme)
    val dynamicPrimary = when {
        appTheme == AppTheme.MINIMAL_INK -> baseSpec.moodAccent(worstMood)
        worstMood == MascotMood.OVERDUE && (appTheme == AppTheme.CYBER_CHAOS || appTheme == AppTheme.AURORA_DARK) -> baseSpec.meltdownAccent
        else -> baseSpec.primary
    }

    val effectiveSpec = when {
        appTheme == AppTheme.MINIMAL_INK -> baseSpec.copy(
            accent = baseSpec.moodAccent(worstMood),
            borderColor = if (worstMood == MascotMood.OVERDUE) {
                baseSpec.meltdownAccent.copy(alpha = 0.55f)
            } else {
                baseSpec.borderColor
            }
        )
        (appTheme == AppTheme.CYBER_CHAOS || appTheme == AppTheme.AURORA_DARK) && worstMood == MascotMood.OVERDUE -> {
            baseSpec.copy(borderColor = baseSpec.meltdownAccent)
        }
        else -> baseSpec
    }

    val colorScheme = if (appTheme.isDark) {
        darkColorScheme(
            primary = dynamicPrimary,
            onPrimary = effectiveSpec.onPrimary,
            primaryContainer = effectiveSpec.surfaceVariant,
            onPrimaryContainer = effectiveSpec.textPrimary,
            secondary = effectiveSpec.secondary,
            onSecondary = effectiveSpec.onSecondary,
            secondaryContainer = effectiveSpec.surfaceVariant,
            onSecondaryContainer = effectiveSpec.textPrimary,
            tertiary = effectiveSpec.accent,
            background = effectiveSpec.background,
            onBackground = effectiveSpec.textPrimary,
            surface = effectiveSpec.surface,
            onSurface = effectiveSpec.textPrimary,
            surfaceVariant = effectiveSpec.surfaceVariant,
            onSurfaceVariant = effectiveSpec.textSecondary,
            outline = effectiveSpec.borderColor,
            error = effectiveSpec.meltdownAccent
        )
    } else {
        lightColorScheme(
            primary = dynamicPrimary,
            onPrimary = if (appTheme == AppTheme.MINIMAL_INK) Color.White else effectiveSpec.onPrimary,
            primaryContainer = effectiveSpec.surfaceVariant,
            onPrimaryContainer = effectiveSpec.textPrimary,
            secondary = effectiveSpec.secondary,
            onSecondary = effectiveSpec.onSecondary,
            secondaryContainer = effectiveSpec.surfaceVariant,
            onSecondaryContainer = effectiveSpec.textPrimary,
            tertiary = effectiveSpec.accent,
            background = effectiveSpec.background,
            onBackground = effectiveSpec.textPrimary,
            surface = effectiveSpec.surface,
            onSurface = effectiveSpec.textPrimary,
            surfaceVariant = effectiveSpec.surfaceVariant,
            onSurfaceVariant = effectiveSpec.textSecondary,
            outline = effectiveSpec.borderColor,
            error = effectiveSpec.meltdownAccent
        )
    }

    val displayFamily = effectiveSpec.displayFontFamily
    val typography = Typography(
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            lineHeight = 27.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            lineHeight = 24.sp
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelSmall = TextStyle(
            fontFamily = effectiveSpec.timerFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp
        )
    )

    val shapes = Shapes(
        small = RoundedCornerShape((effectiveSpec.cardCornerRadius.value * 0.6f).dp),
        medium = RoundedCornerShape(effectiveSpec.cardCornerRadius),
        large = RoundedCornerShape((effectiveSpec.cardCornerRadius.value * 1.25f).dp)
    )

    CompositionLocalProvider(LocalMoodNagThemeSpec provides effectiveSpec) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
