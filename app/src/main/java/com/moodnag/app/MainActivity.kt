package com.moodnag.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moodnag.app.data.AddTaskOutcome
import com.moodnag.app.data.local.TaskEntity
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.RepeatRule
import com.moodnag.app.model.TaskPriority
import com.moodnag.app.ui.MainViewModel
import com.moodnag.app.ui.components.FloatingBottomBar
import com.moodnag.app.ui.components.MoodNagThemedToast
import com.moodnag.app.ui.components.NavTabSpec
import com.moodnag.app.ui.screens.SettingsScreen
import com.moodnag.app.ui.screens.SmartVoiceCaptureDialog
import com.moodnag.app.ui.screens.TaskEditorBottomSheet
import com.moodnag.app.ui.screens.TasksScreen
import com.moodnag.app.ui.screens.VibeStudioScreen
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import com.moodnag.app.ui.theme.MoodNagTheme
import com.moodnag.app.voice.VoiceTaskParser
import kotlinx.coroutines.launch

private enum class MoodNagTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    TASKS("Tasks", Icons.Rounded.CheckCircle),
    VIBE_STUDIO("Vibes", Icons.Rounded.Palette),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private enum class VoiceTarget { QUICK_ADD, EDITOR }

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_ADD_TASK = "com.moodnag.app.ACTION_OPEN_ADD_TASK"
        const val EXTRA_OPEN_ADD_TASK = "extra_open_add_task"
        private const val KEY_INITIAL_ADD_TASK_CONSUMED = "key_initial_add_task_consumed"

        fun createOpenAddTaskIntent(context: android.content.Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_ADD_TASK
                data = "moodnag://open/add_task".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_ADD_TASK, true)
            }
    }

    private val viewModel: MainViewModel by viewModels()
    private val openAddTaskRequestCount = mutableIntStateOf(0)
    private var initialAddTaskIntentConsumed = false

    private fun Intent?.isOpenAddTaskIntent(): Boolean =
        this != null && (action == ACTION_OPEN_ADD_TASK || getBooleanExtra(EXTRA_OPEN_ADD_TASK, false))

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_INITIAL_ADD_TASK_CONSUMED, initialAddTaskIntentConsumed)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.isOpenAddTaskIntent()) {
            initialAddTaskIntentConsumed = true
            openAddTaskRequestCount.intValue += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialAddTaskIntentConsumed = savedInstanceState?.getBoolean(KEY_INITIAL_ADD_TASK_CONSUMED, false) ?: false
        if (!initialAddTaskIntentConsumed && intent.isOpenAddTaskIntent()) {
            initialAddTaskIntentConsumed = true
            openAddTaskRequestCount.intValue += 1
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDarkTheme = uiState.preferences.selectedTheme.isDark
            val addTaskSignal by openAddTaskRequestCount

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshOnResume()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            MoodNagTheme(
                appTheme = uiState.preferences.selectedTheme,
                worstMood = uiState.worstMood
            ) {
                MoodNagRootScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    openAddTaskSignal = addTaskSignal,
                    onOpenNotificationSettings = { openAppNotificationSettings() },
                    onOpenExactAlarmSettings = { openExactAlarmSettings() }
                )
            }
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(fallback)
        }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            runCatching { startActivity(intent) }.onFailure {
                openAppNotificationSettings()
            }
        }
    }
}

@Composable
private fun MoodNagRootScreen(
    uiState: com.moodnag.app.ui.MainUiState,
    viewModel: MainViewModel,
    openAddTaskSignal: Int = 0,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    val context = LocalContext.current
    val spec = LocalMoodNagThemeSpec.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MoodNagTab.TASKS) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var voiceTarget by remember { mutableStateOf(VoiceTarget.QUICK_ADD) }
    var showVoiceFallbackDialog by remember { mutableStateOf(false) }

    var voiceTitleDraft by remember { mutableStateOf<String?>(null) }
    var voiceDueDraft by remember { mutableStateOf<Long?>(null) }
    var voiceRepeatDraft by remember { mutableStateOf<RepeatRule?>(null) }
    var voicePriorityDraft by remember { mutableStateOf<TaskPriority?>(null) }

    LaunchedEffect(openAddTaskSignal) {
        if (openAddTaskSignal > 0) {
            activeTab = MoodNagTab.TASKS
            editingTask = null
            showVoiceFallbackDialog = false
            voiceTitleDraft = null
            voiceDueDraft = null
            voiceRepeatDraft = null
            voicePriorityDraft = null
            showAddSheet = true
        }
    }

    fun showThemedToast(message: String, actionLabel: String? = null, duration: SnackbarDuration = SnackbarDuration.Short) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = duration
            )
        }
    }

    fun handleSpokenPhrase(spoken: String) {
        if (voiceTarget == VoiceTarget.QUICK_ADD) {
            viewModel.addTaskFromVoice(spoken) { outcome, parsed ->
                scope.launch {
                    when (outcome) {
                        is AddTaskOutcome.Added -> {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val res = snackbarHostState.showSnackbar(
                                message = "Added: ${parsed.title}",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.deleteTask(outcome.taskId)
                            }
                        }
                        AddTaskOutcome.MaxGenericLimitReached -> {
                            showThemedToast("Max 5 tasks without time reached")
                        }
                        AddTaskOutcome.PastDueDateNotAllowed -> {
                            showThemedToast("Pick a future date & time")
                        }
                        AddTaskOutcome.BlankTitle -> Unit
                    }
                }
            }
        } else {
            val parsed = VoiceTaskParser.parse(spoken)
            voiceTitleDraft = parsed.title
            voiceDueDraft = parsed.dueAtMillis
            voiceRepeatDraft = parsed.repeatRule
            voicePriorityDraft = parsed.priority
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                handleSpokenPhrase(spoken)
            }
        }
    }

    fun launchVoiceCapture(target: VoiceTarget) {
        voiceTarget = target
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a task, like 'Call mom tonight at 9'")
        }
        if (speechIntent.resolveActivity(context.packageManager) != null) {
            speechLauncher.launch(speechIntent)
        } else {
            showVoiceFallbackDialog = true
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshOnResume()
        if (!granted) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Notifications off",
                    actionLabel = "Settings",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onOpenNotificationSettings()
                }
            }
        }
    }

    val navTabs = remember {
        MoodNagTab.entries.map { NavTabSpec(value = it, label = it.label, icon = it.icon) }
    }

    Scaffold(
        containerColor = spec.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 92.dp)
            ) { data ->
                MoodNagThemedToast(snackbarData = data)
            }
        },
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
                    .height(50.dp)
            ) {
                Surface(
                    color = spec.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.25f)),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Text(
                        text = "💎 ${uiState.streak.diamonds}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = spec.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = "MoodNag",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.textPrimary,
                    modifier = Modifier.align(Alignment.Center)
                )

                Surface(
                    color = spec.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.cycleNextTheme()
                        }
                ) {
                    Text(
                        text = uiState.preferences.selectedTheme.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                when (tab) {
                    MoodNagTab.TASKS -> TasksScreen(
                        uiState = uiState,
                        onEditTask = {
                            voiceTitleDraft = null
                            voiceDueDraft = null
                            voiceRepeatDraft = null
                            voicePriorityDraft = null
                            editingTask = it
                        },
                        onCompleteTask = { task ->
                            viewModel.completeTask(task.id) { reply ->
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = reply,
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.uncompleteTask(task.id)
                                    }
                                }
                            }
                        },
                        onUncompleteTask = { viewModel.uncompleteTask(it) },
                        onDeleteTask = { viewModel.deleteTask(it) },
                        onCarryoverDoToday = { taskId ->
                            viewModel.doCarryoverToday(taskId) {
                                showThemedToast("Max 5 tasks without time reached")
                            }
                        },
                        onCarryoverDiscard = { viewModel.deleteTask(it) },
                        onBuyShield = {
                            viewModel.buyStreakShield { msg -> showThemedToast(msg) }
                        },
                        onBuyTodayPass = {
                            viewModel.buyStreakPassToday { msg -> showThemedToast(msg) }
                        },
                        onRestoreStreak = {
                            viewModel.buyStreakRestore { msg -> showThemedToast(msg) }
                        },
                        onBuyOrEquipAura = { aura ->
                            viewModel.buyOrEquipAura(aura) { msg -> showThemedToast(msg) }
                        },
                        onOpenSettings = { activeTab = MoodNagTab.SETTINGS },
                        onOpenAddSheet = {
                            voiceTitleDraft = null
                            voiceDueDraft = null
                            voiceRepeatDraft = null
                            voicePriorityDraft = null
                            showAddSheet = true
                        }
                    )

                    MoodNagTab.VIBE_STUDIO -> VibeStudioScreen(
                        uiState = uiState,
                        onSelectOrUnlockPersona = { persona ->
                            viewModel.selectOrUnlockPersona(persona) { msg ->
                                if (!msg.isNullOrBlank()) showThemedToast(msg)
                            }
                        },
                        onSelectTheme = { viewModel.selectTheme(it) },
                        onBuyOrEquipAura = { aura ->
                            viewModel.buyOrEquipAura(aura) { msg -> showThemedToast(msg) }
                        }
                    )

                    MoodNagTab.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onRequestNotificationsPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.hasNotificationPermission) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onOpenNotificationSettings()
                            }
                        },
                        onRequestExactAlarmPermission = onOpenExactAlarmSettings,
                        onSelectDailyGoal = { viewModel.setDailyGoal(it) }
                    )
                }
            }

            if (activeTab == MoodNagTab.TASKS) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 90.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { launchVoiceCapture(VoiceTarget.QUICK_ADD) },
                        shape = CircleShape,
                        color = spec.surface,
                        contentColor = spec.primary,
                        border = BorderStroke(1.dp, spec.borderColor.copy(alpha = 0.35f)),
                        shadowElevation = 6.dp
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice add task",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            voiceTitleDraft = null
                            voiceDueDraft = null
                            voiceRepeatDraft = null
                            voicePriorityDraft = null
                            showAddSheet = true
                        },
                        shape = RoundedCornerShape(
                            if (spec.theme == AppTheme.CYBER_CHAOS) 16.dp else 24.dp
                        ),
                        color = spec.primary,
                        contentColor = spec.onPrimary,
                        border = if (spec.theme == AppTheme.CARTOON_POP) {
                            BorderStroke(1.5.dp, spec.borderColor)
                        } else null,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text("Add task", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            FloatingBottomBar(
                tabs = navTabs,
                selected = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }
    }

    if (showAddSheet) {
        TaskEditorBottomSheet(
            existingTask = null,
            genericTodayCount = uiState.genericTodayCount,
            initialVoiceTitle = voiceTitleDraft,
            initialVoiceDueMillis = voiceDueDraft,
            initialVoiceRepeatRule = voiceRepeatDraft,
            initialVoicePriority = voicePriorityDraft,
            onDismiss = { showAddSheet = false },
            onSave = { title, dueAtMillis, repeatRule, priority ->
                viewModel.addTask(title, dueAtMillis, repeatRule, priority) { outcome ->
                    when (outcome) {
                        AddTaskOutcome.MaxGenericLimitReached -> showThemedToast("Max 5 tasks without time reached")
                        AddTaskOutcome.PastDueDateNotAllowed -> showThemedToast("Pick a future date & time")
                        else -> Unit
                    }
                }
                showAddSheet = false
            },
            onVoiceInput = { launchVoiceCapture(VoiceTarget.EDITOR) }
        )
    }

    val currentEdit = editingTask
    if (currentEdit != null) {
        TaskEditorBottomSheet(
            existingTask = currentEdit,
            genericTodayCount = uiState.genericTodayCount,
            initialVoiceTitle = voiceTitleDraft,
            initialVoiceDueMillis = voiceDueDraft,
            initialVoiceRepeatRule = voiceRepeatDraft,
            initialVoicePriority = voicePriorityDraft,
            onDismiss = { editingTask = null },
            onSave = { title, dueAtMillis, repeatRule, priority ->
                viewModel.updateTask(currentEdit.id, title, dueAtMillis, repeatRule, priority) { outcome ->
                    when (outcome) {
                        AddTaskOutcome.PastDueDateNotAllowed -> showThemedToast("Pick a future date & time")
                        AddTaskOutcome.MaxGenericLimitReached -> showThemedToast("Max 5 tasks without time reached")
                        else -> Unit
                    }
                }
                editingTask = null
            },
            onVoiceInput = { launchVoiceCapture(VoiceTarget.EDITOR) }
        )
    }

    if (showVoiceFallbackDialog) {
        SmartVoiceCaptureDialog(
            onDismiss = { showVoiceFallbackDialog = false },
            onConfirmSpokenText = { spoken ->
                showVoiceFallbackDialog = false
                handleSpokenPhrase(spoken)
            }
        )
    }
}
