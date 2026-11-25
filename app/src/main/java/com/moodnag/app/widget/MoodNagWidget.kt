package com.moodnag.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.moodnag.app.MainActivity
import com.moodnag.app.MoodNagApp
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskType
import com.moodnag.app.ui.mascot.MascotBitmapRenderer
import com.moodnag.app.ui.theme.MoodNagThemeSpecs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class WidgetPalette(
    val canvasBg: Color,
    val heroTileBg: Color,
    val dockSurface: Color,
    val chipSurface: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val streakBg: Color,
    val streakText: Color,
    val happyAccent: Color,
    val titleColor: Color,
    val quoteColor: Color,
    val subtextColor: Color,
    val buttonBg: Color,
    val buttonText: Color,
    val cornerRadius: Dp
)

private fun resolveWidgetPalette(
    theme: AppTheme,
    mood: MascotMood,
    streakSecuredToday: Boolean
): WidgetPalette {
    val spec = MoodNagThemeSpecs.forTheme(theme)
    val isOverdue = mood == MascotMood.OVERDUE
    val moodAccent = spec.moodAccent(mood)
    val happyAccent = spec.moodAccent(MascotMood.HAPPY)
    val streakActiveColor = if (streakSecuredToday) happyAccent else Color(0xFFF97316)

    return if (isOverdue) {
        when (theme) {
            AppTheme.CYBER_CHAOS, AppTheme.AURORA_DARK -> WidgetPalette(
                canvasBg = Color(0xFF150812),
                heroTileBg = Color(0xFF2A0E22),
                dockSurface = Color(0xFF220B1A),
                chipSurface = Color(0xFF331127),
                badgeBg = spec.meltdownAccent,
                badgeText = Color.White,
                streakBg = Color(0xFF3A1626),
                streakText = Color(0xFFFFB4C6),
                happyAccent = happyAccent,
                titleColor = Color.White,
                quoteColor = Color(0xFFFFE4EB),
                subtextColor = Color(0xFFFF9DB2),
                buttonBg = spec.primary,
                buttonText = spec.onPrimary,
                cornerRadius = 22.dp
            )
            AppTheme.MINIMAL_INK -> WidgetPalette(
                canvasBg = Color(0xFFFFF5F5),
                heroTileBg = Color(0xFFFEE2E2),
                dockSurface = Color(0xFFFFFFFF),
                chipSurface = Color(0xFFFEE2E2),
                badgeBg = Color(0xFFDC2626),
                badgeText = Color.White,
                streakBg = Color(0xFFFEE2E2),
                streakText = Color(0xFF991B1B),
                happyAccent = happyAccent,
                titleColor = Color(0xFF111111),
                quoteColor = Color(0xFF7F1D1D),
                subtextColor = Color(0xFF991B1B),
                buttonBg = Color(0xFFDC2626),
                buttonText = Color.White,
                cornerRadius = 24.dp
            )
            else -> WidgetPalette(
                canvasBg = spec.meltdownBgStart,
                heroTileBg = spec.meltdownBgEnd.copy(alpha = 0.85f),
                dockSurface = Color.White.copy(alpha = 0.94f),
                chipSurface = Color(0xFFFCE7F3),
                badgeBg = spec.meltdownAccent,
                badgeText = Color.White,
                streakBg = Color.White.copy(alpha = 0.90f),
                streakText = Color(0xFF9A162B),
                happyAccent = happyAccent,
                titleColor = Color(0xFF2A0813),
                quoteColor = Color(0xFF4A1525),
                subtextColor = Color(0xFF6B2032),
                buttonBg = spec.meltdownAccent,
                buttonText = Color.White,
                cornerRadius = 24.dp
            )
        }
    } else {
        WidgetPalette(
            canvasBg = if (theme == AppTheme.CARTOON_POP) Color(0xFFFFF6DC) else spec.surface,
            heroTileBg = if (theme == AppTheme.CARTOON_POP) Color(0xFFFFE89C) else spec.surfaceVariant,
            dockSurface = if (theme == AppTheme.CARTOON_POP) Color.White else spec.background,
            chipSurface = spec.surfaceVariant,
            badgeBg = moodAccent,
            badgeText = Color.White,
            streakBg = streakActiveColor.copy(alpha = if (theme.isDark) 0.24f else 0.14f),
            streakText = if (theme.isDark) Color(0xFFFDE68A) else streakActiveColor,
            happyAccent = happyAccent,
            titleColor = spec.textPrimary,
            quoteColor = spec.textPrimary,
            subtextColor = spec.textSecondary,
            buttonBg = spec.primary,
            buttonText = spec.onPrimary,
            cornerRadius = if (theme == AppTheme.CYBER_CHAOS) 20.dp else 24.dp
        )
    }
}

private data class WidgetUiModel(
    val palette: WidgetPalette,
    val worstMood: MascotMood,
    val persona: Persona,
    val quote: String,
    val streakCount: Int,
    val todayCompleted: Int,
    val dailyGoal: Int,
    val streakSecuredToday: Boolean,
    val isStreakAtRisk: Boolean,
    val weeklyDaysMask: Int,
    val todayDayIndex: Int,
    val mascotBitmap: Bitmap
)

class MoodNagWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            MoodNagApp.container(context).repository.getSnapshot()
        }
        val now = System.currentTimeMillis()
        val todayEpoch = StreakCalculator.epochDay(now)
        val theme = snapshot.preferences.selectedTheme
        val worstMood = EscalationCalculator.worstMood(snapshot.tasks, now)
        val pendingSorted = EscalationCalculator.sortByPriority(
            tasks = snapshot.tasks.filter { EscalationCalculator.isVisibleForActiveToday(it, todayEpoch) },
            nowMillis = now
        )
        val urgentTask = pendingSorted.firstOrNull()
        val activePersona = snapshot.preferences.selectedPersona
        val equippedAura = MascotAura.fromNameOrDefault(snapshot.streak.equippedAura)

        val effectiveStreak = StreakCalculator.effectiveStreak(snapshot.streak, now)
        val todayDone = StreakCalculator.effectiveTodayCompleted(snapshot.streak, now)
        val pendingGenericToday = pendingSorted.count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= todayEpoch
        }
        val streakSecured = (snapshot.streak.protectedEpochDay == todayEpoch) ||
            (snapshot.streak.lastCompletedEpochDay == todayEpoch && todayDone > 0 && pendingGenericToday == 0)
        val isAtRisk = StreakCalculator.isStreakAtRiskToday(snapshot.streak, now)

        val isGenericOnly = pendingSorted.isNotEmpty() &&
            pendingSorted.all { TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC }
        val genericSlot = when (EscalationCalculator.genericStageForTimeOfDay(now)) {
            EscalationStage.STAGE_1_CLOSING_IN -> 1
            EscalationStage.STAGE_2_URGENT -> 2
            else -> 0
        }

        val quote = PersonaCopyEngine.pickStatusQuote(
            persona = activePersona,
            mood = worstMood,
            taskTitle = urgentTask?.title,
            isGenericOnly = isGenericOnly,
            pendingGenericCount = pendingGenericToday,
            genericSlotIndex = genericSlot,
            streakDays = effectiveStreak,
            streakAtRiskDays = if (isAtRisk) effectiveStreak else 0,
            todayCompleted = todayDone,
            seed = urgentTask?.id?.toInt() ?: 0
        )

        val mascotBitmap = MascotBitmapRenderer.render(
            mood = worstMood,
            theme = theme,
            persona = activePersona,
            equippedAura = equippedAura,
            widthPx = 220,
            heightPx = 220
        )

        val model = WidgetUiModel(
            palette = resolveWidgetPalette(theme, worstMood, streakSecured),
            worstMood = worstMood,
            persona = activePersona,
            quote = quote,
            streakCount = effectiveStreak,
            todayCompleted = todayDone,
            dailyGoal = snapshot.preferences.dailyGoal,
            streakSecuredToday = streakSecured,
            isStreakAtRisk = isAtRisk,
            weeklyDaysMask = snapshot.streak.weeklyDaysMask,
            todayDayIndex = StreakCalculator.dayOfWeekIndex(todayEpoch),
            mascotBitmap = mascotBitmap
        )

        val addTaskIntent = MainActivity.createOpenAddTaskIntent(context)

        provideContent {
            SingleMoodNagWidgetLayout(
                model = model,
                addTaskIntent = addTaskIntent
            )
        }
    }
}

private fun streakHeadingText(model: WidgetUiModel): String = when {
    model.isStreakAtRisk -> "🔥 Save ${model.streakCount}d streak"
    model.streakCount > 0 -> "🔥 ${model.streakCount}d streak"
    else -> "🔥 Start streak"
}

@Composable
private fun SingleMoodNagWidgetLayout(
    model: WidgetUiModel,
    addTaskIntent: Intent
) {
    val palette = model.palette
    val emoji = model.persona.emojiForMood(model.worstMood)
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.canvasBg)
            .cornerRadius(palette.cornerRadius)
            .clickable(actionStartActivity<MainActivity>())
            .padding(10.dp)
    ) {
        // ── Top banner section (matches MascotMoodBanner) ───────────────
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .width(84.dp)
                    .background(palette.heroTileBg)
                    .cornerRadius(16.dp)
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    provider = ImageProvider(model.mascotBitmap),
                    contentDescription = model.persona.characterName,
                    modifier = GlanceModifier.size(44.dp)
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Box(
                    modifier = GlanceModifier
                        .background(palette.badgeBg)
                        .cornerRadius(99.dp)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$emoji ${model.worstMood.label}",
                        style = TextStyle(
                            color = ColorProvider(palette.badgeText),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.width(9.dp))

            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(palette.dockSurface)
                            .cornerRadius(99.dp)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$emoji ${model.persona.characterName}",
                            style = TextStyle(
                                color = ColorProvider(palette.titleColor),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Box(
                        modifier = GlanceModifier
                            .background(palette.buttonBg)
                            .cornerRadius(99.dp)
                            .clickable(actionStartActivity(addTaskIntent))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Add task",
                            style = TextStyle(
                                color = ColorProvider(palette.buttonText),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(palette.dockSurface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = model.quote,
                        style = TextStyle(
                            color = ColorProvider(palette.quoteColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // ── Bottom streak card (matches StreakMotivationCard) ──────────
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(palette.dockSurface)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = streakHeadingText(model),
                    style = TextStyle(
                        color = ColorProvider(palette.streakText),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .background(palette.chipSurface)
                        .cornerRadius(99.dp)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${model.todayCompleted}/${model.dailyGoal} today",
                        style = TextStyle(
                            color = ColorProvider(palette.subtextColor),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dayLetters.forEachIndexed { idx, letter ->
                    val active = (model.weeklyDaysMask and (1 shl idx)) != 0
                    val isToday = idx == model.todayDayIndex

                    Box(
                        modifier = GlanceModifier.defaultWeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isToday && !active) {
                            Box(
                                modifier = GlanceModifier
                                    .size(20.dp)
                                    .background(palette.buttonBg)
                                    .cornerRadius(99.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(16.dp)
                                        .background(palette.dockSurface)
                                        .cornerRadius(99.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = letter,
                                        style = TextStyle(
                                            color = ColorProvider(palette.buttonBg),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = GlanceModifier
                                    .size(20.dp)
                                    .background(if (active) palette.happyAccent else palette.chipSurface)
                                    .cornerRadius(99.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    style = TextStyle(
                                        color = ColorProvider(if (active) Color.White else palette.subtextColor),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class MoodNagWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoodNagWidget()
}
