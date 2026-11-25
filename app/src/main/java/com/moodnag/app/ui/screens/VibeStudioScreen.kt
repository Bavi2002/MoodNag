package com.moodnag.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moodnag.app.copy.PersonaCopyEngine
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import com.moodnag.app.ui.MainUiState
import com.moodnag.app.ui.components.MascotMoodBanner
import com.moodnag.app.ui.components.MoodNagCard
import com.moodnag.app.ui.components.MoodNagSegmentedBar
import com.moodnag.app.ui.components.PillTag
import com.moodnag.app.ui.mascot.MascotCanvas
import com.moodnag.app.ui.theme.LocalMoodNagThemeSpec
import com.moodnag.app.ui.theme.MoodNagThemeSpecs

@Composable
fun VibeStudioScreen(
    uiState: MainUiState,
    onSelectOrUnlockPersona: (Persona) -> Unit,
    onSelectTheme: (AppTheme) -> Unit,
    onBuyOrEquipAura: (MascotAura) -> Unit
) {
    val spec = LocalMoodNagThemeSpec.current
    val selectedPersona = uiState.preferences.selectedPersona
    val selectedTheme = uiState.preferences.selectedTheme
    val equippedAura = MascotAura.fromNameOrDefault(uiState.streak.equippedAura)
    val unlockedPersonasMask = uiState.streak.unlockedPersonasMask

    var previewMood by remember { mutableStateOf(MascotMood.HAPPY) }

    val moodQuote = remember(selectedPersona, previewMood, uiState.effectiveStreak, uiState.todayCompleted) {
        PersonaCopyEngine.pickStatusQuote(
            persona = selectedPersona,
            mood = previewMood,
            taskTitle = if (previewMood == MascotMood.HAPPY) null else "Active focus",
            streakDays = uiState.effectiveStreak,
            todayCompleted = uiState.todayCompleted
        )
    }

    val moodLabels = remember {
        listOf(
            MascotMood.HAPPY to "Happy",
            MascotMood.UPCOMING to "Heads-up",
            MascotMood.CLOSING_IN to "Closing",
            MascotMood.URGENT to "Angry",
            MascotMood.OVERDUE to "Overdue"
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero_showcase") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MascotMoodBanner(
                    mood = previewMood,
                    persona = selectedPersona,
                    quote = moodQuote,
                    streakCount = uiState.effectiveStreak,
                    equippedAura = equippedAura
                )

                MoodNagSegmentedBar(
                    items = moodLabels,
                    selected = previewMood,
                    onSelect = { previewMood = it },
                    activeColor = spec.moodAccent(previewMood),
                    activeContentColor = Color.White
                )
            }
        }

        item(key = "persona_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Persona",
                        style = MaterialTheme.typography.titleLarge,
                        color = spec.textPrimary
                    )
                    PillTag(
                        text = "💎 ${uiState.streak.diamonds}",
                        containerColor = spec.primary.copy(alpha = 0.14f),
                        contentColor = spec.primary
                    )
                }

                Persona.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { persona ->
                            val isSelected = persona == selectedPersona
                            val isUnlocked = persona.isUnlocked(unlockedPersonasMask)
                            val emotionEmoji = persona.emojiForMood(previewMood)

                            MoodNagCard(
                                modifier = Modifier.weight(1f),
                                containerColor = if (isSelected) spec.surfaceVariant else spec.surface,
                                borderColor = if (isSelected) spec.primary else spec.borderColor,
                                onClick = { onSelectOrUnlockPersona(persona) },
                                contentPadding = 12.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MascotCanvas(
                                        mood = previewMood,
                                        theme = spec.theme,
                                        persona = persona,
                                        equippedAura = if (isSelected) equippedAura else MascotAura.NONE,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = "$emotionEmoji ${persona.characterName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = spec.textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = persona.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spec.textSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = spec.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = spec.primary
                                            )
                                        } else if (isUnlocked) {
                                            Text(
                                                text = "Free",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = spec.secondary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = spec.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "💎 ${persona.unlockCost}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = spec.primary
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

        item(key = "aura_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mascot Gear",
                    style = MaterialTheme.typography.titleLarge,
                    color = spec.textPrimary
                )
                MascotGearGrid(
                    persona = selectedPersona,
                    equippedAura = equippedAura,
                    unlockedAurasMask = uiState.streak.unlockedAurasMask,
                    onBuyOrEquipAura = onBuyOrEquipAura
                )
            }
        }

        item(key = "theme_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleLarge,
                    color = spec.textPrimary
                )
                AppTheme.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { themeOption ->
                            val themeSpec = MoodNagThemeSpecs.forTheme(themeOption)
                            val isSelected = themeOption == selectedTheme
                            MoodNagCard(
                                modifier = Modifier.weight(1f),
                                containerColor = themeSpec.surface,
                                borderColor = if (isSelected) spec.primary else themeSpec.borderColor,
                                onClick = { onSelectTheme(themeOption) },
                                contentPadding = 12.dp
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(22.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf(
                                                themeSpec.primary,
                                                themeSpec.secondary,
                                                themeSpec.accent,
                                                themeSpec.background
                                            ).forEach { swatch ->
                                                Surface(
                                                    color = swatch,
                                                    shape = CircleShape,
                                                    border = BorderStroke(1.dp, themeSpec.borderColor),
                                                    modifier = Modifier.size(13.dp)
                                                ) {}
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = themeSpec.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = themeOption.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = themeSpec.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
