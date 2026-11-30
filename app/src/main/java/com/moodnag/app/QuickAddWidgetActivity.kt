package com.moodnag.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.moodnag.app.data.AddTaskOutcome
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationCalculator
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.StreakCalculator
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.model.TaskType
import com.moodnag.app.ui.components.MoodNagSegmentedBar
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import com.moodnag.app.ui.theme.MoodNagTheme
import com.moodnag.app.voice.VoiceTaskParser
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Date

/**
 * Floating translucent overlay dialog launched directly from the home-screen widget "+ Add" button
 * so users can create tasks without opening the main app.
 */
class QuickAddWidgetActivity : ComponentActivity() {

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, QuickAddWidgetActivity::class.java).apply {
                action = "com.moodnag.app.ACTION_WIDGET_QUICK_ADD"
                data = "moodnag://widget/quick_add".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = MoodNagApp.container(this)
        setContent {
            var theme by remember { mutableStateOf(AppTheme.CARTOON_POP) }
            var worstMood by remember { mutableStateOf(MascotMood.HAPPY) }
            var genericTodayCount by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                val snap = container.repository.getSnapshot()
                val now = System.currentTimeMillis()
                val today = StreakCalculator.epochDay(now)
                theme = snap.preferences.selectedTheme
                worstMood = EscalationCalculator.worstMood(snap.tasks, now)
                genericTodayCount = snap.tasks.count {
                    TaskType.fromNameOrDefault(it.taskType) == TaskType.GENERIC &&
                        it.scheduledEpochDay == today
                }
            }

            val scope = rememberCoroutineScope()
            MoodNagTheme(appTheme = theme, worstMood = worstMood) {
                QuickAddOverlayContent(
                    genericTodayCount = genericTodayCount,
                    onDismiss = { finish() },
                    onSave = { title, dueAtMillis, repeatRule, priority ->
                        scope.launch {
                            val inferredType = if (dueAtMillis != null) TaskType.TIMED else TaskType.GENERIC
                            val outcome = container.repository.addTaskWithOutcome(
                                title = title,
                                dueAtMillis = dueAtMillis,
                                repeatRule = repeatRule,
                                taskType = inferredType,
                                priority = priority
                            )
                            val msg = when (outcome) {
                                is AddTaskOutcome.Added -> "Task added"
                                AddTaskOutcome.MaxGenericLimitReached -> "Max 5 tasks without time reached"
                                AddTaskOutcome.PastDueDateNotAllowed -> "Only future date and time can be added"
                                AddTaskOutcome.BlankTitle -> "Enter a task title"
                            }
                            Toast.makeText(this@QuickAddWidgetActivity, msg, Toast.LENGTH_SHORT).show()
                            if (outcome is AddTaskOutcome.Added) {
                                finish()
                            }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddOverlayContent(
    genericTodayCount: Int,
    onDismiss: () -> Unit,
    onSave: (title: String, dueAtMillis: Long?, repeatRule: RepeatRule, priority: TaskPriority) -> Unit
) {
    val context = LocalContext.current
    val spec = LocalMoodNagThemeSpec.current
    val focusRequester = remember { FocusRequester() }

    var title by remember { mutableStateOf("") }
    var customDueMillis by remember { mutableStateOf<Long?>(null) }
    var repeatRule by remember { mutableStateOf(RepeatRule.NONE) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 60 * 60_000L) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val parsed = VoiceTaskParser.parse(spoken)
                title = parsed.title
                customDueMillis = parsed.dueAtMillis
                repeatRule = parsed.repeatRule
                priority = parsed.priority
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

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
    val genericLimitBlocked = isGenericInferred && genericTodayCount >= StreakCalculator.MAX_GENERIC_PER_DAY
    val isPastDueBlocked = previewResolvedDue != null && previewResolvedDue <= nowSnapshot

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("widget_quick_add_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = spec.surface,
            border = BorderStroke(spec.borderWidth, spec.borderColor),
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick add task",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.textPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = spec.textSecondary)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task") },
                    placeholder = { Text("What needs doing?") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a task")
                            }
                            if (speechIntent.resolveActivity(context.packageManager) != null) {
                                speechLauncher.launch(speechIntent)
                            }
                        }) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Voice input", tint = spec.primary)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = spec.textSecondary, modifier = Modifier.size(16.dp))
                        Text("Priority", style = MaterialTheme.typography.titleMedium, color = spec.textPrimary)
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
                        Text("Due time (Optional)", style = MaterialTheme.typography.titleMedium, color = spec.textPrimary)
                        Text(
                            text = if (isGenericInferred) "$genericTodayCount/5 daily" else "Timed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (genericLimitBlocked) spec.meltdownAccent else spec.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (customDueMillis == null) spec.primary else spec.surfaceVariant,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (customDueMillis == null) spec.primary else spec.borderColor.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { customDueMillis = null }
                        ) {
                            Text(
                                text = "No time",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (customDueMillis == null) spec.onPrimary else spec.textPrimary,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            )
                        }
                        Surface(
                            color = if (customDueMillis != null) spec.primary else spec.surfaceVariant,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (customDueMillis != null) spec.primary else spec.borderColor.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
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
                        Text("Repeat", style = MaterialTheme.typography.titleMedium, color = spec.textPrimary)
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
                        .height(48.dp)
                        .testTag("quick_add_submit_btn"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add task", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val todayLocalDate = java.time.LocalDate.now()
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
                }) { Text("Next") }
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
                }) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

