package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.model.AppThemeMode
import com.example.ui.model.AssistantLanguage
import com.example.ui.model.EmpathyTone
import com.example.ui.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_love_ai_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EMPATHY_TONE = stringPreferencesKey("empathy_tone")
        val VOICE_OUTPUT_ENABLED = booleanPreferencesKey("voice_output_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SAVE_HISTORY_LOCALLY = booleanPreferencesKey("save_history_locally")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            userName = prefs[Keys.USER_NAME]?.ifBlank { "Nitish" } ?: "Nitish",
            language = AssistantLanguage.entries.find { it.code == prefs[Keys.LANGUAGE] }
                ?: AssistantLanguage.HINGLISH,
            themeMode = AppThemeMode.entries.find { it.code == prefs[Keys.THEME_MODE] }
                ?: AppThemeMode.SYSTEM,
            empathyTone = EmpathyTone.entries.find { it.code == prefs[Keys.EMPATHY_TONE] }
                ?: EmpathyTone.WARM,
            voiceOutputEnabled = prefs[Keys.VOICE_OUTPUT_ENABLED] ?: true,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.95f).coerceIn(0.7f, 1.35f),
            saveHistoryLocally = prefs[Keys.SAVE_HISTORY_LOCALLY] ?: true
        )
    }

    suspend fun updateUserName(name: String) {
        context.userPreferencesDataStore.edit { it[Keys.USER_NAME] = name.trim().take(28) }
    }

    suspend fun updateLanguage(language: AssistantLanguage) {
        context.userPreferencesDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun updateThemeMode(themeMode: AppThemeMode) {
        context.userPreferencesDataStore.edit { it[Keys.THEME_MODE] = themeMode.code }
    }

    suspend fun updateEmpathyTone(tone: EmpathyTone) {
        context.userPreferencesDataStore.edit { it[Keys.EMPATHY_TONE] = tone.code }
    }

    suspend fun updateVoiceOutputEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.VOICE_OUTPUT_ENABLED] = enabled }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.userPreferencesDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.7f, 1.35f) }
    }

    suspend fun updateSaveHistoryLocally(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.SAVE_HISTORY_LOCALLY] = enabled }
    }
}
