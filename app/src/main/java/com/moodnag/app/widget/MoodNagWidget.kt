package com.moodnag.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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
import com.moodnag.app.QuickAddWidgetActivity
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import com.moodnag.app.ui.mascot.MascotBitmapRenderer
import com.moodnag.app.ui.theme.MoodNagThemeSpecs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val WidgetTaskIdKey = ActionParameters.Key<Long>("widget_task_id")

class CompleteWidgetTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[WidgetTaskIdKey] ?: return
        withContext(Dispatchers.IO) {
            MoodNagApp.container(context).repository.completeTask(taskId)
        }
    }
}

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
    val urgentAccent: Color,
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
    val urgentAccent = spec.moodAccent(MascotMood.URGENT)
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
                urgentAccent = Color(0xFFFB7185),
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
                urgentAccent = Color(0xFFDC2626),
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
                urgentAccent = Color(0xFFDC2626),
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
            canvasBg = when (theme) {
                AppTheme.CARTOON_POP -> Color(0xFFFFF6DC)
                AppTheme.SOFT_AESTHETIC -> Color(0xFFFBF3EC)
                AppTheme.MATCHA_GROVE -> Color(0xFFF1F6EF)
                AppTheme.MINIMAL_INK -> Color(0xFFF3F4F6)
                else -> spec.surface
            },
            heroTileBg = if (theme == AppTheme.CARTOON_POP) Color(0xFFFFE89C) else spec.surfaceVariant,
            dockSurface = if (theme.isDark) spec.background else Color.White,
            chipSurface = spec.surfaceVariant,
            badgeBg = moodAccent,
            badgeText = Color.White,
            streakBg = streakActiveColor.copy(alpha = if (theme.isDark) 0.24f else 0.14f),
            streakText = if (theme.isDark) Color(0xFFFDE68A) else streakActiveColor,
            happyAccent = happyAccent,
            urgentAccent = urgentAccent,
            titleColor = spec.textPrimary,
            quoteColor = spec.textPrimary,
            subtextColor = spec.textSecondary,
            buttonBg = spec.primary,
            buttonText = spec.onPrimary,
            cornerRadius = if (theme == AppTheme.CYBER_CHAOS) 20.dp else 24.dp
        )
    }
}

private data class WidgetTaskRowModel(
    val id: Long,
    val title: String,
    val subtitle: String,
    val priorityColor: Color,
    val isUrgentOrOverdue: Boolean
)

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
    val mascotBitmap: Bitmap,
    val topTasks: List<WidgetTaskRowModel>,
    val totalPendingCount: Int
)

class MoodNagWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(220.dp, 130.dp)
        private val STANDARD_SIZE = DpSize(280.dp, 200.dp)
        private val LARGE_SIZE = DpSize(340.dp, 260.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, STANDARD_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            MoodNagApp.container(context).repository.getSnapshot()
        }
        val now = System.currentTimeMillis()
        val todayEpoch = StreakCalculator.epochDay(now)
        val theme = snapshot.preferences.selectedTheme
        val worstMood = EscalationCalculator.worstMood(snapshot.tasks, now)
        val pendingVisible = snapshot.tasks.filter {
            EscalationCalculator.isVisibleForActiveToday(it, todayEpoch)
        }
        val top3Raw = EscalationCalculator.widgetTopTasks(snapshot.tasks, now, limit = 3)
        val urgentTask = top3Raw.firstOrNull()
        val activePersona = snapshot.preferences.selectedPersona
        val equippedAura = MascotAura.fromNameOrDefault(snapshot.streak.equippedAura)

        val effectiveStreak = StreakCalculator.effectiveStreak(snapshot.streak, now)
        val todayDone = StreakCalculator.effectiveTodayCompleted(snapshot.streak, now)
        val pendingGenericToday = pendingVisible.count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay <= todayEpoch
        }
        val streakSecured = (snapshot.streak.protectedEpochDay == todayEpoch) ||
            (snapshot.streak.lastCompletedEpochDay == todayEpoch && todayDone > 0 && pendingGenericToday == 0)
        val isAtRisk = StreakCalculator.isStreakAtRiskToday(snapshot.streak, now)

        val isGenericOnly = pendingVisible.isNotEmpty() &&
            pendingVisible.all { TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC }
        val genericSlot = when (EscalationCalculator.genericStageForTimeOfDay(now)) {
            EscalationStage.STAGE_1_CLOSING_IN -> 1
            EscalationStage.STAGE_2_URGENT -> 2
            else -> 0
        }

        val urgentRemainingLabel = urgentTask?.let {
            val diff = kotlin.math.abs(EscalationCalculator.effectiveDueMillis(it) - now)
            EscalationCalculator.formatExactRemaining(diff)
        }
        val quote = PersonaCopyEngine.pickStatusQuote(
            persona = activePersona,
            mood = worstMood,
            taskTitle = urgentTask?.title,
            exactRemainingLabel = urgentRemainingLabel,
            isGenericOnly = isGenericOnly,
            pendingGenericCount = pendingGenericToday,
            genericSlotIndex = genericSlot,
            streakDays = effectiveStreak,
            streakAtRiskDays = if (isAtRisk) effectiveStreak else 0,
            todayCompleted = todayDone,
            seed = urgentTask?.id?.toInt() ?: 0
        )

        val palette = resolveWidgetPalette(theme, worstMood, streakSecured)
        val topTaskRows = top3Raw.map { task ->
            buildWidgetTaskRowModel(task, now, palette)
        }

        val mascotBitmap = MascotBitmapRenderer.render(
            mood = worstMood,
            theme = theme,
            persona = activePersona,
            equippedAura = equippedAura,
            widthPx = 200,
            heightPx = 200
        )

        val model = WidgetUiModel(
            palette = palette,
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
            mascotBitmap = mascotBitmap,
            topTasks = topTaskRows,
            totalPendingCount = pendingVisible.size
        )

        val quickAddIntent = QuickAddWidgetActivity.createIntent(context)

        provideContent {
            MoodNagResponsiveWidgetLayout(
                model = model,
                quickAddIntent = quickAddIntent
            )
        }
    }

    private fun buildWidgetTaskRowModel(
        task: TaskEntity,
        nowMillis: Long,
        palette: WidgetPalette
    ): WidgetTaskRowModel {
        val priority = TaskPriority.fromNameOrDefault(task.priority)
        val taskType = TaskType.fromNameOrDefault(task.taskType)
        val repeatRule = RepeatRule.fromNameOrDefault(task.repeatRule)
        val stage = EscalationCalculator.moodStageForTask(task, nowMillis)
        val priorityColor = when (priority) {
            TaskPriority.HIGH -> Color(0xFFEF4444)
            TaskPriority.MEDIUM -> palette.buttonBg
            TaskPriority.LOW -> palette.subtextColor
        }
        val timingPart = when {
            taskType == TaskType.TIMED && task.dueAtMillis != null -> {
                val diff = task.dueAtMillis - nowMillis
                if (diff >= 0L) "Due in ${EscalationCalculator.formatExactRemaining(diff)}"
                else "Overdue ${EscalationCalculator.formatExactRemaining(-diff)}"
            }
            repeatRule == RepeatRule.DAILY -> "Daily · 12:00 AM"
            else -> "Ends 12:00 AM"
        }
        val subtitle = "${priority.label} · $timingPart"
        val isUrgent = stage == EscalationStage.STAGE_2_URGENT || stage == EscalationStage.STAGE_3_OVERDUE
        return WidgetTaskRowModel(
            id = task.id,
            title = task.title,
            subtitle = subtitle,
            priorityColor = priorityColor,
            isUrgentOrOverdue = isUrgent
        )
    }
}

private fun streakCompactLabel(model: WidgetUiModel): String = when {
    model.isStreakAtRisk -> "🔥 ${model.streakCount}d!"
    model.streakCount > 0 -> "🔥 ${model.streakCount}d"
    else -> "🔥 0d"
}

@Composable
private fun MoodNagResponsiveWidgetLayout(
    model: WidgetUiModel,
    quickAddIntent: Intent
) {
    val size = LocalSize.current
    val isCompactHeight = size.height < 185.dp
    val isLarge = size.height >= 250.dp
    val maxVisibleTasks = if (isCompactHeight) 2 else 3

    val palette = model.palette
    val emoji = model.persona.emojiForMood(model.worstMood)
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    val outerPad = if (isLarge) 12.dp else 9.dp
    // Mascot: bigger → 56dp on large, 48dp on standard
    val mascotImgSize = if (isLarge) 56.dp else 48.dp
    val heroTileWidth = if (isLarge) 80.dp else 70.dp
    val fabSize = if (isLarge) 52.dp else 46.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.canvasBg)
            .cornerRadius(palette.cornerRadius)
            .clickable(actionStartActivity<MainActivity>())
            .padding(outerPad)
    ) {
        // ── Row 1: Character hero (bigger) + right column (name chip, progress, quote, streak) ─
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT: Bigger mascot hero tile
            Column(
                modifier = GlanceModifier
                    .width(heroTileWidth)
                    .background(palette.heroTileBg)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    provider = ImageProvider(model.mascotBitmap),
                    contentDescription = model.persona.characterName,
                    modifier = GlanceModifier.size(mascotImgSize)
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

            Spacer(modifier = GlanceModifier.width(8.dp))

            // RIGHT: Name + progress chip row, then quote, then streak strip
            Column(modifier = GlanceModifier.defaultWeight()) {
                // Name + progress
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(palette.dockSurface)
                            .cornerRadius(99.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = model.persona.characterName,
                            style = TextStyle(
                                color = ColorProvider(palette.titleColor),
                                fontSize = 10.sp,  // increased from 8.5sp
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Box(
                        modifier = GlanceModifier
                            .background(palette.chipSurface)
                            .cornerRadius(99.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${model.todayCompleted}/${model.dailyGoal} today",
                            style = TextStyle(
                                color = ColorProvider(palette.subtextColor),
                                fontSize = 9.sp,  // increased from 8sp
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Quote / mood text box (larger text)
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(palette.dockSurface)
                        .cornerRadius(11.dp)
                        .padding(horizontal = 8.dp, vertical = if (isLarge) 6.dp else 5.dp)
                ) {
                    Text(
                        text = model.quote,
                        style = TextStyle(
                            color = ColorProvider(palette.quoteColor),
                            fontSize = if (isLarge) 11.sp else 10.sp,  // increased from 10sp/9sp
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }

                Spacer(modifier = GlanceModifier.height(5.dp))

                // ── 7-day streak strip (now BELOW quote, inside right column) ──
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(palette.dockSurface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(palette.streakBg)
                            .cornerRadius(99.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = streakCompactLabel(model),
                            style = TextStyle(
                                color = ColorProvider(palette.streakText),
                                fontSize = 9.sp,  // increased from 8.5sp
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(5.dp))

                    Row(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val circleSize = if (isLarge) 20.dp else 17.dp
                        val innerCircle = if (isLarge) 16.dp else 13.dp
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
                                            .size(circleSize)
                                            .background(palette.buttonBg)
                                            .cornerRadius(99.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = GlanceModifier
                                                .size(innerCircle)
                                                .background(palette.dockSurface)
                                                .cornerRadius(99.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = letter,
                                                style = TextStyle(
                                                    color = ColorProvider(palette.buttonBg),
                                                    fontSize = 7.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = GlanceModifier
                                            .size(circleSize)
                                            .background(if (active) palette.happyAccent else palette.chipSurface)
                                            .cornerRadius(99.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = letter,
                                            style = TextStyle(
                                                color = ColorProvider(if (active) Color.White else palette.subtextColor),
                                                fontSize = 7.5.sp,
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

        Spacer(modifier = GlanceModifier.height(6.dp))

        // ── Bottom section: Task list with overlapping FAB at bottom-right ─────
        // Use Box so FAB can float over the task container (Glance renders last child on top)
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            val shownTasks = model.topTasks.take(maxVisibleTasks)
            if (shownTasks.isEmpty()) {
                // Empty state: full-width placeholder card
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(palette.dockSurface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All clear today · Tap + to add",
                        style = TextStyle(
                            color = ColorProvider(palette.subtextColor),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            } else {
                // Task list padded on the right so text doesn't hide under FAB
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(end = fabSize + 6.dp)
                ) {
                    shownTasks.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            Spacer(modifier = GlanceModifier.height(3.dp))
                        }
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                                .background(palette.dockSurface)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .width(3.dp)
                                    .height(if (isLarge) 18.dp else 15.dp)
                                    .background(row.priorityColor)
                                    .cornerRadius(99.dp)
                            ) {}

                            Spacer(modifier = GlanceModifier.width(6.dp))

                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = row.title,
                                    style = TextStyle(
                                        color = ColorProvider(palette.titleColor),
                                        fontSize = if (isLarge) 11.sp else 10.5.sp,  // increased
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = row.subtitle,
                                    style = TextStyle(
                                        color = ColorProvider(
                                            if (row.isUrgentOrOverdue) palette.urgentAccent else palette.subtextColor
                                        ),
                                        fontSize = if (isLarge) 8.5.sp else 8.sp,  // increased
                                        fontWeight = if (row.isUrgentOrOverdue) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = GlanceModifier.width(4.dp))

                            Box(
                                modifier = GlanceModifier
                                    .size(if (isLarge) 22.dp else 20.dp)
                                    .background(palette.happyAccent)
                                    .cornerRadius(99.dp)
                                    .clickable(
                                        actionRunCallback<CompleteWidgetTaskAction>(
                                            actionParametersOf(WidgetTaskIdKey to row.id)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✓",
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = if (isLarge) 10.sp else 9.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // ── FAB overlapping task container, bottom-right corner ────────────
            // Rendered last → appears on top. Row+Column trick pins to bottom-right.
            Row(
                modifier = GlanceModifier.fillMaxWidth().fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(fabSize)
                        .background(palette.buttonBg)
                        .cornerRadius(99.dp)
                        .clickable(actionStartActivity(quickAddIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        style = TextStyle(
                            color = ColorProvider(palette.buttonText),
                            fontSize = if (isLarge) 30.sp else 27.sp,  // bigger
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class MoodNagWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoodNagWidget()
}
