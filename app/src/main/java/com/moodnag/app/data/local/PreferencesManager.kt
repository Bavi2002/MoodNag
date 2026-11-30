package com.moodnag.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.EscalationStage
import com.moodnag.app.model.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.moodNagDataStore: DataStore<Preferences> by preferencesDataStore(name = "moodnag_prefs")

data class UserPreferences(
    val selectedPersona: Persona = Persona.ANGRY_COACH,
    val selectedTheme: AppTheme = AppTheme.CARTOON_POP,
    val dailyGoal: Int = 3
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val SELECTED_PERSONA = stringPreferencesKey("selected_persona")
        val SELECTED_THEME = stringPreferencesKey("selected_theme")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val LAST_ANY_NAG_MILLIS = longPreferencesKey("last_any_nag_millis")
    }

    private fun lastMessageKey(persona: Persona, stage: EscalationStage) =
        stringPreferencesKey("last_msg_${persona.name}_${stage.level}")

    private fun recentMessagesKey(persona: Persona, stage: EscalationStage) =
        stringPreferencesKey("recent_msgs_${persona.name}_${stage.level}")

    private fun lastSpecialKey(bucket: String) =
        stringPreferencesKey("last_special_$bucket")

    private fun recentSpecialKey(bucket: String) =
        stringPreferencesKey("recent_special_$bucket")

    val preferencesFlow: Flow<UserPreferences> = context.moodNagDataStore.data.map { prefs ->
        UserPreferences(
            selectedPersona = Persona.fromNameOrDefault(prefs[Keys.SELECTED_PERSONA]),
            selectedTheme = AppTheme.fromNameOrDefault(prefs[Keys.SELECTED_THEME]),
            dailyGoal = (prefs[Keys.DAILY_GOAL] ?: 3).coerceIn(1, 5)
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setSelectedPersona(persona: Persona) {
        context.moodNagDataStore.edit { it[Keys.SELECTED_PERSONA] = persona.name }
    }

    suspend fun setSelectedTheme(theme: AppTheme) {
        context.moodNagDataStore.edit { it[Keys.SELECTED_THEME] = theme.name }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.moodNagDataStore.edit { it[Keys.DAILY_GOAL] = goal.coerceIn(1, 5) }
    }

    suspend fun getLastMessageId(persona: Persona, stage: EscalationStage): String? {
        return context.moodNagDataStore.data.first()[lastMessageKey(persona, stage)]
    }

    suspend fun getRecentMessageIds(persona: Persona, stage: EscalationStage): List<String> {
        val raw = context.moodNagDataStore.data.first()[recentMessagesKey(persona, stage)].orEmpty()
        return raw.split(',').filter { it.isNotBlank() }
    }

    suspend fun recordUsedMessageId(persona: Persona, stage: EscalationStage, messageId: String) {
        val lastKey = lastMessageKey(persona, stage)
        val recentKey = recentMessagesKey(persona, stage)
        context.moodNagDataStore.edit { prefs ->
            prefs[lastKey] = messageId
            val existing = prefs[recentKey].orEmpty().split(',').filter { it.isNotBlank() && it != messageId }
            val updated = (listOf(messageId) + existing).take(32)
            prefs[recentKey] = updated.joinToString(",")
        }
    }

    suspend fun getLastSpecialMessageId(bucket: String): String? {
        return context.moodNagDataStore.data.first()[lastSpecialKey(bucket)]
    }

    suspend fun getRecentSpecialMessageIds(bucket: String): List<String> {
        val raw = context.moodNagDataStore.data.first()[recentSpecialKey(bucket)].orEmpty()
        return raw.split(',').filter { it.isNotBlank() }
    }

    suspend fun recordSpecialMessageId(bucket: String, messageId: String) {
        val lastKey = lastSpecialKey(bucket)
        val recentKey = recentSpecialKey(bucket)
        context.moodNagDataStore.edit { prefs ->
            prefs[lastKey] = messageId
            val existing = prefs[recentKey].orEmpty().split(',').filter { it.isNotBlank() && it != messageId }
            val updated = (listOf(messageId) + existing).take(40)
            prefs[recentKey] = updated.joinToString(",")
        }
    }

    suspend fun getLastAnyNagMillis(): Long {
        return context.moodNagDataStore.data.first()[Keys.LAST_ANY_NAG_MILLIS] ?: 0L
    }

    suspend fun recordAnyNagPosted(nowMillis: Long) {
        context.moodNagDataStore.edit { it[Keys.LAST_ANY_NAG_MILLIS] = nowMillis }
    }
}
