package com.moodnag.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moodnag.app.ui.MainUiState
import com.moodnag.app.ui.components.MoodNagCard
import com.moodnag.app.ui.components.PillTag
import com.moodnag.app.ui.components.SteppedDailyGoalTrack
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import com.moodnag.app.widget.MoodNagWidgetReceiver

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onRequestNotificationsPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onSelectDailyGoal: (Int) -> Unit
) {
    val context = LocalContext.current
    val spec = LocalMoodNagThemeSpec.current
    val widgetManager = AppWidgetManager.getInstance(context)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "streak_summary") {
            MoodNagCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Streak & Goals",
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.textPrimary
                        )
                        PillTag(
                            text = "💎 ${uiState.streak.diamonds}",
                            containerColor = spec.primary.copy(alpha = 0.14f),
                            contentColor = spec.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatBadge(
                            icon = Icons.Rounded.LocalFireDepartment,
                            tint = Color(0xFFF97316),
                            value = "${uiState.effectiveStreak}d",
                            label = "Best ${uiState.streak.longestStreak}d",
                            modifier = Modifier.weight(1f)
                        )
                        StatBadge(
                            icon = Icons.Rounded.Shield,
                            tint = spec.secondary,
                            value = "${uiState.streak.streakShields}/3",
                            label = "Shields",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily goal",
                                style = MaterialTheme.typography.labelLarge,
                                color = spec.textSecondary
                            )
                            PillTag(
                                text = "${uiState.preferences.dailyGoal} / day",
                                containerColor = spec.surfaceVariant,
                                contentColor = spec.textPrimary
                            )
                        }
                        SteppedDailyGoalTrack(
                            goal = uiState.preferences.dailyGoal,
                            onSelectGoal = onSelectDailyGoal
                        )
                    }
                }
            }
        }

        item(key = "permissions_card") {
            MoodNagCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleLarge,
                        color = spec.textPrimary
                    )

                    PermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Notifications",
                        granted = uiState.hasNotificationPermission,
                        grantedLabel = "Active",
                        missingLabel = "Off",
                        actionLabel = if (uiState.hasNotificationPermission) "Settings" else "Allow",
                        onClick = onRequestNotificationsPermission
                    )

                    PermissionRow(
                        icon = Icons.Rounded.Alarm,
                        title = "Exact alarms",
                        granted = uiState.hasExactAlarmPermission,
                        grantedLabel = "Exact",
                        missingLabel = "Fallback",
                        actionLabel = if (uiState.hasExactAlarmPermission) "Review" else "Allow",
                        onClick = onRequestExactAlarmPermission
                    )
                }
            }
        }

        if (widgetManager.isRequestPinAppWidgetSupported) {
            item(key = "widget_card") {
                MoodNagCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Home widget",
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.textPrimary
                        )
                        OutlinedButton(
                            onClick = {
                                val provider = ComponentName(context, MoodNagWidgetReceiver::class.java)
                                widgetManager.requestPinAppWidget(provider, null, null)
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pin widget", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val spec = LocalMoodNagThemeSpec.current
    MoodNagCard(
        modifier = modifier,
        containerColor = spec.surfaceVariant,
        contentPadding = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = spec.textPrimary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = spec.textSecondary
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    grantedLabel: String,
    missingLabel: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val statusColor = if (granted) Color(0xFF16A34A) else spec.meltdownAccent

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = spec.textPrimary,
            modifier = Modifier.weight(1f)
        )
        PillTag(
            text = if (granted) grantedLabel else missingLabel,
            containerColor = statusColor.copy(alpha = 0.15f),
            contentColor = statusColor
        )
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(34.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}
