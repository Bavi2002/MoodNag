package com.moodnag.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.model.MascotMood
import com.moodnag.app.ui.components.MoodNagCard
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DoneCalendarCard(
    todayEpochDay: Long,
    selectedEpochDay: Long,
    tasksByEpochDay: Map<Long, List<TaskEntity>>,
    onSelectEpochDay: (Long) -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val todayDate = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(todayDate)) }
    val monthLabel = remember(visibleMonth) {
        visibleMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }

    MoodNagCard(contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = spec.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.textPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = spec.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = spec.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = spec.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val firstOfMonth = visibleMonth.atDay(1)
            val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
            val daysInMonth = visibleMonth.lengthOfMonth()
            val cells: List<LocalDate?> = buildList {
                repeat(leadingEmpty) { add(null) }
                for (d in 1..daysInMonth) {
                    add(visibleMonth.atDay(d))
                }
                while (size % 7 != 0) add(null)
            }

            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Box(modifier = Modifier.weight(1f).aspectRatio(1.15f))
                        } else {
                            val epoch = date.toEpochDay()
                            val isSelected = selectedEpochDay == epoch
                            val isToday = epoch == todayEpochDay
                            val dayTasks = tasksByEpochDay[epoch].orEmpty()
                            val hasCompleted = dayTasks.any { it.isCompleted }
                            val hasPending = dayTasks.any { !it.isCompleted }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.15f)
                                    .testTag("calendar_day_$epoch")
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectEpochDay(epoch) },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> spec.primary
                                    isToday -> spec.surfaceVariant
                                    else -> Color.Transparent
                                },
                                border = if (isToday && !isSelected) {
                                    BorderStroke(1.dp, spec.primary)
                                } else null
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) spec.onPrimary else spec.textPrimary
                                    )
                                    if (hasCompleted || hasPending) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.padding(top = 1.dp)
                                        ) {
                                            if (hasCompleted) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.5.dp)
                                                        .testTag("calendar_done_dot_$epoch")
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) spec.onPrimary else spec.moodAccent(MascotMood.HAPPY))
                                                )
                                            }
                                            if (hasPending) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.5.dp)
                                                        .testTag("calendar_pending_dot_$epoch")
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) spec.onPrimary.copy(alpha = 0.7f) else Color(0xFFF97316))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
