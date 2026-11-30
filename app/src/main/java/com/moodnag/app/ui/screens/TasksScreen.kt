package com.moodnag.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import com.moodnag.app.ui.MainUiState
import com.moodnag.app.ui.components.ActiveDoneSwitcherBar
import com.moodnag.app.ui.components.MascotMoodBanner
import com.moodnag.app.ui.components.MoodNagCard
import com.moodnag.app.ui.components.MoodNagSegmentedBar
import com.moodnag.app.ui.components.PillTag
import com.moodnag.app.ui.components.StreakMotivationCard
import com.moodnag.app.ui.mascot.MascotCanvas
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import com.moodnag.app.voice.VoiceTaskParser
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TaskFilter { PENDING, COMPLETED }

@Composable
fun TasksScreen(
    uiState: MainUiState,
    onEditTask: (TaskEntity) -> Unit,
    onCompleteTask: (TaskEntity) -> Unit,
    onUncompleteTask: (Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onCarryoverDoToday: (Long) -> Unit,
    onCarryoverDiscard: (Long) -> Unit,
    onBuyShield: () -> Unit,
    onBuyTodayPass: () -> Unit,
    onRestoreStreak: () -> Unit,
    onBuyOrEquipAura: (MascotAura) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAddSheet: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    var filter by remember { mutableStateOf(TaskFilter.PENDING) }
    var showStreakHub by remember { mutableStateOf(false) }
    var selectedDoneEpoch by remember(uiState.todayEpochDay) {
        mutableLongStateOf(uiState.todayEpochDay)
    }

    val pendingGenericToday = remember(uiState.pendingTasks, uiState.todayEpochDay) {
        uiState.pendingTasks.count {
            TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC && it.scheduledEpochDay == uiState.todayEpochDay
        }
    }
    val carryoverIds = remember(uiState.carryoverOnceTasks) {
        uiState.carryoverOnceTasks.map { it.id }.toSet()
    }
    val activeShownTasks = remember(uiState.pendingTasks, carryoverIds) {
        uiState.pendingTasks.filter { it.id !in carryoverIds }
    }

    val calendarTasksByDay = remember(uiState.tasks) {
        val map = mutableMapOf<Long, MutableList<TaskEntity>>()
        uiState.tasks.forEach { task ->
            if (task.isCompleted) {
                val doneDay = StreakCalculator.epochDay(task.completedAtMillis ?: task.createdAtMillis)
                map.getOrPut(doneDay) { mutableListOf() }.add(task)
            }
        }
        map
    }

    val selectedDayDoneTasks = remember(calendarTasksByDay, selectedDoneEpoch) {
        calendarTasksByDay[selectedDoneEpoch].orEmpty()
            .sortedWith(
                compareByDescending<TaskEntity> { it.isCompleted }
                    .thenByDescending { TaskPriority.fromNameOrDefault(it.priority).level }
                    .thenByDescending { it.completedAtMillis ?: it.createdAtMillis }
            )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "banner") {
            MascotMoodBanner(
                mood = uiState.worstMood,
                persona = uiState.bannerPersona,
                quote = uiState.bannerQuote,
                streakCount = uiState.effectiveStreak,
                equippedAura = MascotAura.fromNameOrDefault(uiState.streak.equippedAura)
            )
        }

        if (!uiState.hasNotificationPermission || !uiState.hasExactAlarmPermission) {
            item(key = "permission_nudge") {
                MoodNagCard(
                    containerColor = spec.surfaceVariant,
                    onClick = onOpenSettings,
                    contentPadding = 12.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = spec.meltdownAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (!uiState.hasNotificationPermission) "Notifications off" else "Exact alarms off",
                            style = MaterialTheme.typography.titleMedium,
                            color = spec.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        PillTag(
                            text = "Fix",
                            containerColor = spec.primary,
                            contentColor = spec.onPrimary
                        )
                    }
                }
            }
        }

        if (uiState.carryoverOnceTasks.isNotEmpty()) {
            item(key = "carryover_card") {
                MoodNagCard(
                    containerColor = spec.surfaceVariant,
                    borderColor = spec.primary,
                    contentPadding = 14.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Unfinished from earlier",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = spec.textPrimary
                        )
                        uiState.carryoverOnceTasks.forEach { task ->
                            val priority = TaskPriority.fromNameOrDefault(task.priority)
                            val dotColor = when (priority) {
                                TaskPriority.HIGH -> Color(0xFFEF4444)
                                TaskPriority.MEDIUM -> spec.primary
                                TaskPriority.LOW -> spec.textSecondary
                            }
                            Surface(
                                color = spec.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.2f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = spec.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = spec.primary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onCarryoverDoToday(task.id) }
                                    ) {
                                        Text(
                                            text = "Keep today",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = spec.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        color = spec.surfaceVariant,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.25f)),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onCarryoverDiscard(task.id) }
                                    ) {
                                        Text(
                                            text = "Discard",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = spec.textSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "streak_card") {
            StreakMotivationCard(
                currentStreak = uiState.effectiveStreak,
                todayCompleted = uiState.todayCompleted,
                dailyGoal = uiState.preferences.dailyGoal,
                streakShields = uiState.streak.streakShields,
                diamonds = uiState.streak.diamonds,
                pendingGenericToday = pendingGenericToday,
                weeklyDaysMask = uiState.streak.weeklyDaysMask,
                isAtRiskToday = uiState.isStreakAtRisk,
                todayDayIndex = uiState.todayDayIndex,
                onClick = { showStreakHub = true }
            )
        }

        item(key = "filter_strip") {
            ActiveDoneSwitcherBar(
                isDoneSelected = filter == TaskFilter.COMPLETED,
                activeCount = activeShownTasks.size,
                doneCount = uiState.completedTasks.size,
                onSelectDone = { isDone ->
                    filter = if (isDone) TaskFilter.COMPLETED else TaskFilter.PENDING
                }
            )
        }

        if (filter == TaskFilter.PENDING) {
            if (activeShownTasks.isEmpty()) {
                item(key = "empty_active") {
                    MoodNagCard(contentPadding = 22.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = spec.moodAccent(MascotMood.HAPPY),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "All clear",
                                style = MaterialTheme.typography.titleLarge,
                                color = spec.textPrimary
                            )
                        }
                    }
                }
            } else {
                items(
                    items = activeShownTasks,
                    key = { "active_${it.id}" }
                ) { task ->
                    TaskRowItem(
                        task = task,
                        nowMillis = uiState.nowMillis,
                        onEdit = { onEditTask(task) },
                        onComplete = { onCompleteTask(task) },
                        onUncomplete = { onUncompleteTask(task.id) },
                        onDelete = { onDeleteTask(task.id) }
                    )
                }
            }
        } else {
            item(key = "done_calendar") {
                DoneCalendarCard(
                    todayEpochDay = uiState.todayEpochDay,
                    selectedEpochDay = selectedDoneEpoch,
                    tasksByEpochDay = calendarTasksByDay,
                    onSelectEpochDay = { selectedDoneEpoch = it }
                )
            }

            item(key = "selected_date_header") {
                DoneDateSectionHeader(
                    epochDay = selectedDoneEpoch,
                    todayEpochDay = uiState.todayEpochDay,
                    count = selectedDayDoneTasks.size
                )
            }

            if (selectedDayDoneTasks.isEmpty()) {
                item(key = "empty_calendar_day") {
                    MoodNagCard(contentPadding = 16.dp) {
                        Text(
                            text = "No completed tasks for ${formatEpochDayHeader(selectedDoneEpoch, uiState.todayEpochDay)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = spec.textSecondary
                        )
                    }
                }
            } else {
                items(selectedDayDoneTasks, key = { "done_${selectedDoneEpoch}_${it.id}" }) { task ->
                    TaskRowItem(
                        task = task,
                        nowMillis = uiState.nowMillis,
                        onEdit = { if (!task.isCompleted) onEditTask(task) },
                        onComplete = { onCompleteTask(task) },
                        onUncomplete = { onUncompleteTask(task.id) },
                        onDelete = { onDeleteTask(task.id) }
                    )
                }
            }
        }
    }

    if (showStreakHub) {
        StreakCoachBottomSheet(
            uiState = uiState,
            onBuyShield = onBuyShield,
            onBuyTodayPass = onBuyTodayPass,
            onRestoreStreak = onRestoreStreak,
            onBuyOrEquipAura = onBuyOrEquipAura,
            onDismiss = { showStreakHub = false }
        )
    }
}

@Composable
private fun DoneDateSectionHeader(
    epochDay: Long,
    todayEpochDay: Long,
    count: Int
) {
    val spec = LocalMoodNagThemeSpec.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatEpochDayHeader(epochDay, todayEpochDay),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = spec.textPrimary
        )
        PillTag(
            text = "$count",
            containerColor = spec.surfaceVariant,
            contentColor = spec.textPrimary
        )
    }
}

private fun formatEpochDayHeader(epochDay: Long, todayEpochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val short = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    return when (epochDay) {
        todayEpochDay -> "Today · $short"
        todayEpochDay - 1L -> "Yesterday · $short"
        todayEpochDay + 1L -> "Tomorrow · $short"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreakCoachBottomSheet(
    uiState: MainUiState,
    onBuyShield: () -> Unit,
    onBuyTodayPass: () -> Unit,
    onRestoreStreak: () -> Unit,
    onBuyOrEquipAura: (MascotAura) -> Unit,
    onDismiss: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val equippedAura = MascotAura.fromNameOrDefault(uiState.streak.equippedAura)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = spec.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFF97316),
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Streak & Shop",
                        style = MaterialTheme.typography.headlineSmall,
                        color = spec.textPrimary
                    )
                }
                PillTag(
                    text = "💎 ${uiState.streak.diamonds}",
                    containerColor = spec.primary.copy(alpha = 0.16f),
                    contentColor = spec.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatCard(
                    title = "${uiState.effectiveStreak}d",
                    subtitle = "Streak",
                    modifier = Modifier.weight(1f)
                )
                MiniStatCard(
                    title = "${uiState.streak.longestStreak}d",
                    subtitle = "Best",
                    modifier = Modifier.weight(1f)
                )
                MiniStatCard(
                    title = "${uiState.streak.streakShields}/3",
                    subtitle = "Shields",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Streak Shop",
                style = MaterialTheme.typography.titleMedium,
                color = spec.textPrimary
            )

            ShopActionRow(
                title = "Streak shield",
                badge = "💎 ${StreakCalculator.COST_STREAK_SHIELD}",
                enabled = uiState.streak.diamonds >= StreakCalculator.COST_STREAK_SHIELD && uiState.streak.streakShields < StreakCalculator.MAX_SHIELDS,
                onClick = onBuyShield
            )

            ShopActionRow(
                title = "Today's streak pass",
                badge = "💎 ${StreakCalculator.COST_STREAK_PASS_TODAY}",
                enabled = uiState.streak.diamonds >= StreakCalculator.COST_STREAK_PASS_TODAY &&
                    uiState.streak.protectedEpochDay != uiState.todayEpochDay &&
                    uiState.streak.lastCompletedEpochDay != uiState.todayEpochDay,
                onClick = onBuyTodayPass
            )

            if (uiState.recoverableLostStreak > 0) {
                ShopActionRow(
                    title = "Restore ${uiState.recoverableLostStreak}d streak",
                    badge = "💎 ${StreakCalculator.COST_STREAK_RESTORE}",
                    enabled = uiState.streak.diamonds >= StreakCalculator.COST_STREAK_RESTORE,
                    onClick = onRestoreStreak
                )
            }

            Text(
                text = "Mascot Gear",
                style = MaterialTheme.typography.titleMedium,
                color = spec.textPrimary
            )
            MascotGearGrid(
                persona = uiState.preferences.selectedPersona,
                equippedAura = equippedAura,
                unlockedAurasMask = uiState.streak.unlockedAurasMask,
                onBuyOrEquipAura = onBuyOrEquipAura
            )
        }
    }
}

@Composable
fun MascotGearGrid(
    persona: Persona,
    equippedAura: MascotAura,
    unlockedAurasMask: Int,
    onBuyOrEquipAura: (MascotAura) -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    MascotAura.entries.chunked(2).forEach { pair ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            pair.forEach { aura ->
                val unlocked = aura == MascotAura.NONE || (unlockedAurasMask and aura.bit) != 0
                val isEquipped = equippedAura == aura
                MoodNagCard(
                    modifier = Modifier.weight(1f),
                    containerColor = if (isEquipped) spec.surfaceVariant else spec.surface,
                    borderColor = if (isEquipped) spec.primary else spec.borderColor,
                    onClick = { onBuyOrEquipAura(aura) },
                    contentPadding = 10.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MascotCanvas(
                            mood = MascotMood.HAPPY,
                            theme = spec.theme,
                            persona = persona,
                            equippedAura = aura,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = aura.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = spec.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PillTag(
                            text = when {
                                isEquipped -> "Equipped ✓"
                                unlocked -> "Owned"
                                else -> "💎 ${aura.cost}"
                            },
                            containerColor = when {
                                isEquipped -> spec.primary
                                unlocked -> spec.secondary.copy(alpha = 0.16f)
                                else -> spec.surfaceVariant
                            },
                            contentColor = when {
                                isEquipped -> spec.onPrimary
                                unlocked -> spec.secondary
                                else -> spec.textPrimary
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopActionRow(
    title: String,
    badge: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    Surface(
        color = spec.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = spec.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = spec.textPrimary
                )
            }
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MiniStatCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = spec.surfaceVariant,
        border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = spec.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = spec.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRowItem(
    task: TaskEntity,
    nowMillis: Long,
    onEdit: () -> Unit,
    onComplete: () -> Unit,
    onUncomplete: () -> Unit,
    onDelete: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val haptics = LocalHapticFeedback.current
    val taskType = TaskType.fromNameOrDefault(task.taskType)
    val priority = TaskPriority.fromNameOrDefault(task.priority)
    val stage = EscalationCalculator.currentStageForTask(task, nowMillis)
    val taskMood = MascotMood.fromStage(stage)
    val stageAccent = if (task.isCompleted) spec.moodAccent(MascotMood.HAPPY) else spec.moodAccent(taskMood)
    val repeatRule = RepeatRule.fromNameOrDefault(task.repeatRule)
    val dueLabel = EscalationCalculator.formatRelativeDue(task, nowMillis)
    val locale = LocalLocale.current.platformLocale
    val dateText = remember(task.dueAtMillis, taskType, repeatRule, locale) {
        if (taskType == TaskType.TIMED && task.dueAtMillis != null) {
            val pattern = if (repeatRule == RepeatRule.DAILY) "h:mm a" else "MMM d, h:mm a"
            SimpleDateFormat(pattern, locale).format(Date(task.dueAtMillis))
        } else {
            null
        }
    }

    val latestCompleted by rememberUpdatedState(task.isCompleted)
    val latestOnComplete by rememberUpdatedState(onComplete)
    val latestOnUncomplete by rememberUpdatedState(onUncomplete)
    val latestOnDelete by rememberUpdatedState(onDelete)

    val priorityColor = when (priority) {
        TaskPriority.HIGH -> Color(0xFFEF4444)
        TaskPriority.MEDIUM -> spec.secondary
        TaskPriority.LOW -> spec.textSecondary
    }

    val opaqueCardColor = if (stage == EscalationStage.STAGE_3_OVERDUE && !task.isCompleted) {
        spec.meltdownBgStart
            .copy(alpha = if (spec.theme.isDark) 0.48f else 0.16f)
            .compositeOver(spec.surface)
    } else {
        spec.surface
    }

    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(task.id, task.isCompleted) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        modifier = Modifier.testTag("task_card_${task.title}"),
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        onDismiss = { direction ->
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (latestCompleted) latestOnUncomplete() else latestOnComplete()
                }
                SwipeToDismissBoxValue.EndToStart -> latestOnDelete()
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> if (task.isCompleted) Color(0xFF2563EB) else Color(0xFF16A34A)
                    SwipeToDismissBoxValue.EndToStart -> Color(0xFFDC2626)
                    SwipeToDismissBoxValue.Settled -> spec.surfaceVariant
                },
                label = "swipe_bg"
            )
            val shape = RoundedCornerShape(spec.cardCornerRadius)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Arrangement.Start
                    SwipeToDismissBoxValue.EndToStart -> Arrangement.End
                    SwipeToDismissBoxValue.Settled -> Arrangement.Center
                }
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Rounded.Replay else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (task.isCompleted) "Redo" else "Done",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    ) {
        MoodNagCard(
            containerColor = opaqueCardColor,
            borderColor = if (stage == EscalationStage.STAGE_3_OVERDUE && !task.isCompleted) {
                spec.meltdownAccent
            } else {
                spec.borderColor
            },
            onClick = if (!task.isCompleted) onEdit else null,
            contentPadding = 14.dp
        ) {
            val railColor = if (task.isCompleted) spec.moodAccent(MascotMood.HAPPY) else priorityColor
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(railColor)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (task.isCompleted) spec.textSecondary else spec.textPrimary,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PillTag(
                            text = priority.label,
                            containerColor = priorityColor.copy(alpha = 0.14f),
                            contentColor = priorityColor
                        )
                        if (taskType == TaskType.TIMED && !task.isCompleted) {
                            if (dueLabel.isNotBlank()) {
                                PillTag(
                                    text = dueLabel,
                                    containerColor = stageAccent.copy(alpha = 0.14f),
                                    contentColor = stageAccent
                                )
                            }
                            if (stage != null) {
                                PillTag(
                                    text = stage.shortLabel,
                                    containerColor = stageAccent,
                                    contentColor = Color.White
                                )
                            }
                        } else if (!task.isCompleted && repeatRule == RepeatRule.DAILY) {
                            PillTag(
                                text = repeatRule.shortLabel,
                                containerColor = spec.secondary.copy(alpha = 0.14f),
                                contentColor = spec.secondary
                            )
                        }
                    }

                    if (!task.isCompleted && dateText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = spec.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (repeatRule == RepeatRule.DAILY) "$dateText · Daily" else dateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = spec.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!task.isCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = spec.moodAccent(MascotMood.HAPPY),
                            shape = CircleShape,
                            border = if (spec.comicShadowOffset > 0.dp) {
                                BorderStroke(1.5.dp, spec.borderColor)
                            } else null,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onComplete()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Mark done",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            color = spec.surfaceVariant.copy(alpha = 0.85f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { onDelete() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = spec.textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = spec.primary.copy(alpha = 0.14f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, spec.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUncomplete()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Redo",
                                    tint = spec.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Redo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spec.primary
                                )
                            }
                        }
                        Surface(
                            color = spec.surfaceVariant.copy(alpha = 0.85f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onDelete() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = spec.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    Surface(
        color = when {
            selected -> spec.primary
            !enabled -> spec.surfaceVariant.copy(alpha = 0.5f)
            else -> spec.surfaceVariant
        },
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) spec.primary else spec.borderColor.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = when {
                selected -> spec.onPrimary
                !enabled -> spec.textSecondary
                else -> spec.textPrimary
            },
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorBottomSheet(
    existingTask: TaskEntity?,
    genericTodayCount: Int,
    initialVoiceTitle: String?,
    initialVoiceDueMillis: Long?,
    initialVoiceRepeatRule: RepeatRule? = null,
    initialVoicePriority: TaskPriority? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, dueAtMillis: Long?, repeatRule: RepeatRule, priority: TaskPriority) -> Unit,
    onVoiceInput: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingTask != null

    var title by remember(existingTask, initialVoiceTitle) {
        mutableStateOf(existingTask?.title ?: initialVoiceTitle ?: "")
    }
    var customDueMillis by remember(existingTask, initialVoiceDueMillis) {
        mutableStateOf(existingTask?.dueAtMillis ?: initialVoiceDueMillis)
    }
    var repeatRule by remember(existingTask, initialVoiceRepeatRule) {
        mutableStateOf(
            existingTask?.let { RepeatRule.fromNameOrDefault(it.repeatRule) }
                ?: initialVoiceRepeatRule
                ?: RepeatRule.NONE
        )
    }
    var priority by remember(existingTask, initialVoicePriority) {
        mutableStateOf(
            existingTask?.let { TaskPriority.fromNameOrDefault(it.priority) }
                ?: initialVoicePriority
                ?: TaskPriority.MEDIUM
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedDateMillis by remember { mutableLongStateOf(customDueMillis ?: (System.currentTimeMillis() + 60 * 60_000L)) }

    val nowSnapshot = remember(customDueMillis, repeatRule, showTimePicker, showDatePicker) {
        System.currentTimeMillis()
    }
    val previewResolvedDue = if (repeatRule == RepeatRule.DAILY && customDueMillis != null) {
        EscalationCalculator.alignTimestampToEpochDay(
            customDueMillis!!,
            StreakCalculator.epochDay(nowSnapshot)
        )
    } else {
        customDueMillis
    }

    val isGenericInferred = customDueMillis == null
    val wasAlreadyGenericToday = existingTask != null &&
        TaskType.fromNameOrDefault(existingTask.taskType) == TaskType.GENERIC &&
        existingTask.scheduledEpochDay == StreakCalculator.epochDay(nowSnapshot)
    val genericLimitBlocked = isGenericInferred && !wasAlreadyGenericToday && genericTodayCount >= StreakCalculator.MAX_GENERIC_PER_DAY
    val isPastDueBlocked = previewResolvedDue != null && previewResolvedDue <= nowSnapshot

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = spec.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_editor_sheet")
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEditing) "Edit task" else "New task",
                style = MaterialTheme.typography.headlineSmall,
                color = spec.textPrimary
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task") },
                placeholder = { Text("What needs doing?") },
                trailingIcon = {
                    IconButton(onClick = onVoiceInput) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Voice input",
                            tint = spec.primary
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = spec.textSecondary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Priority",
                        style = MaterialTheme.typography.titleMedium,
                        color = spec.textPrimary
                    )
                }
                MoodNagSegmentedBar(
                    items = TaskPriority.entries.map { it to it.label },
                    selected = priority,
                    onSelect = { priority = it },
                    activeColor = when (priority) {
                        TaskPriority.HIGH -> Color(0xFFEF4444)
                        TaskPriority.MEDIUM -> spec.primary
                        TaskPriority.LOW -> spec.secondary
                    },
                    activeContentColor = Color.White
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Due time (Optional)",
                        style = MaterialTheme.typography.titleMedium,
                        color = spec.textPrimary
                    )
                    Text(
                        text = if (isGenericInferred) "${genericTodayCount}/5 daily" else "Timed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (genericLimitBlocked) spec.meltdownAccent else spec.textSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectablePill(
                        label = "No time",
                        selected = customDueMillis == null,
                        onClick = { customDueMillis = null }
                    )
                    Surface(
                        color = if (customDueMillis != null) spec.primary else spec.surfaceVariant,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (customDueMillis != null) spec.primary else spec.borderColor.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (repeatRule == RepeatRule.DAILY) {
                                    showTimePicker = true
                                } else {
                                    showDatePicker = true
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = if (customDueMillis != null) spec.onPrimary else spec.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val locale = LocalLocale.current.platformLocale
                            val timeButtonLabel = customDueMillis?.let {
                                val pattern = if (repeatRule == RepeatRule.DAILY) "h:mm a" else "MMM d, h:mm a"
                                SimpleDateFormat(pattern, locale).format(Date(it))
                            } ?: if (repeatRule == RepeatRule.DAILY) "Pick time" else "Pick date & time"
                            Text(
                                text = timeButtonLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (customDueMillis != null) spec.onPrimary else spec.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (genericLimitBlocked) {
                    Text(
                        text = "Max 5 tasks without time reached — pick a time",
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.meltdownAccent
                    )
                }
                if (isPastDueBlocked) {
                    Text(
                        text = "Only future date and time can be selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.meltdownAccent
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = spec.textSecondary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Repeat",
                        style = MaterialTheme.typography.titleMedium,
                        color = spec.textPrimary
                    )
                }
                MoodNagSegmentedBar(
                    items = RepeatRule.entries.map { it to it.label },
                    selected = repeatRule,
                    onSelect = { nextRepeat ->
                        repeatRule = nextRepeat
                        if (nextRepeat == RepeatRule.DAILY && customDueMillis != null) {
                            customDueMillis = EscalationCalculator.alignTimestampToEpochDay(
                                customDueMillis!!,
                                StreakCalculator.epochDay(System.currentTimeMillis())
                            )
                        }
                    },
                    activeColor = spec.primary,
                    activeContentColor = spec.onPrimary
                )
            }

            Button(
                onClick = {
                    val resolvedDue = if (repeatRule == RepeatRule.DAILY && customDueMillis != null) {
                        EscalationCalculator.alignTimestampToEpochDay(
                            customDueMillis!!,
                            StreakCalculator.epochDay(System.currentTimeMillis())
                        )
                    } else {
                        customDueMillis
                    }
                    onSave(title.trim(), resolvedDue, repeatRule, priority)
                },
                enabled = title.isNotBlank() && !genericLimitBlocked && !isPastDueBlocked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = spec.primary,
                    contentColor = spec.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("editor_submit_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isEditing) "Save changes" else "Add task",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDatePicker) {
        val todayLocalDate = LocalDate.now()
        val rawInitialDate = Instant.ofEpochMilli(customDueMillis ?: System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val localInitialDate = if (rawInitialDate.isBefore(todayLocalDate)) todayLocalDate else rawInitialDate
        val initialUtcMillis = localInitialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val picked = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !picked.isBefore(todayLocalDate)
                }

                override fun isSelectableYear(year: Int): Boolean = year >= todayLocalDate.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickedDateMillis = dateState.selectedDateMillis ?: initialUtcMillis
                    showDatePicker = false
                    showTimePicker = true
                }) {
                    Text("Next")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val nowMs = System.currentTimeMillis()
        val defaultDueMs = if (repeatRule == RepeatRule.DAILY) {
            val plusHour = nowMs + 60 * 60_000L
            if (StreakCalculator.epochDay(plusHour) == StreakCalculator.epochDay(nowMs)) {
                plusHour
            } else {
                minOf(nowMs + 10 * 60_000L, EscalationCalculator.endOfEpochDayMillis(StreakCalculator.epochDay(nowMs)) - 60_000L)
            }
        } else {
            nowMs + 60 * 60_000L
        }
        val initialCal = Calendar.getInstance().apply {
            timeInMillis = customDueMillis ?: defaultDueMs
        }
        val timeState = rememberTimePickerState(
            initialHour = initialCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = initialCal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Due time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val localCal = if (repeatRule == RepeatRule.DAILY) {
                        Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                    } else {
                        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = pickedDateMillis
                        }
                        Calendar.getInstance().apply {
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                    }
                    customDueMillis = localCal.timeInMillis
                    showTimePicker = false
                }) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SmartVoiceCaptureDialog(
    onDismiss: () -> Unit,
    onConfirmSpokenText: (String) -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    var phrase by remember { mutableStateOf("") }
    val preview = remember(phrase) {
        if (phrase.isBlank()) null else VoiceTaskParser.parse(phrase)
    }
    val locale = LocalLocale.current.platformLocale

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = spec.primary)
                Text("Quick capture")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    placeholder = { Text("Call mom tonight at 9") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (preview != null && preview.title.isNotBlank()) {
                    val dueLabel = preview.dueAtMillis?.let {
                        SimpleDateFormat("MMM d, h:mm a", locale).format(Date(it))
                    } ?: preview.priority.label
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillTag(
                            text = preview.title,
                            containerColor = spec.primary.copy(alpha = 0.14f),
                            contentColor = spec.primary
                        )
                        PillTag(
                            text = dueLabel,
                            containerColor = spec.surfaceVariant,
                            contentColor = spec.textPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirmSpokenText(phrase) },
                enabled = phrase.isNotBlank()
            ) {
                Text("Add task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
