package com.example.ui.model

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    CHAT("chat", "Chat", Icons.Rounded.AutoAwesome),
    CONTROLS("controls", "Controls", Icons.Rounded.Widgets),
    HISTORY("history", "History", Icons.Rounded.History),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

enum class AssistantLanguage(
    val code: String,
    val displayLabel: String,
    val speechLocale: String
) {
    HINGLISH("hinglish", "Hinglish", "hi-IN"),
    HINDI("hindi", "हिंदी", "hi-IN"),
    ENGLISH("english", "English", "en-IN")
}

enum class AppThemeMode(val code: String, val displayLabel: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark")
}

enum class EmpathyTone(val code: String, val displayLabel: String, val subtitle: String) {
    WARM("warm", "प्यार भरा", "Warm & caring"),
    CALM("calm", "शांत", "Calm & grounded"),
    CHEERFUL("cheerful", "खुशमिज़ाज", "Light & uplifting")
}

enum class MoodTone(val code: String, val label: String) {
    NEUTRAL("neutral", "Ready"),
    WARM("warm", "Connected"),
    HAPPY("happy", "Happy"),
    SAD("sad", "Gentle Care"),
    STRESSED("stressed", "Calming"),
    ANGRY("angry", "Listening")
}

data class UserPreferences(
    val userName: String = "Nitish",
    val language: AssistantLanguage = AssistantLanguage.HINGLISH,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val empathyTone: EmpathyTone = EmpathyTone.WARM,
    val voiceOutputEnabled: Boolean = true,
    val speechRate: Float = 0.95f,
    val saveHistoryLocally: Boolean = true
)

data class ChatMessageItem(
    val id: Long = 0L,
    val conversationId: Long = 0L,
    val isFromUser: Boolean,
    val text: String,
    val moodTag: String = MoodTone.NEUTRAL.code,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
)

data class ConversationSummary(
    val id: Long,
    val title: String,
    val preview: String,
    val updatedAt: Long,
    val messageCount: Int,
    val cloudId: String? = null
)

enum class DayPhase(
    val labelHindi: String,
    val labelHinglish: String,
    val labelEnglish: String,
    val greetingHindi: String,
    val greetingHinglish: String,
    val greetingEnglish: String,
    val isNight: Boolean
) {
    EARLY_MORNING("भोर / सुबह", "Subah (Dawn)", "Early Morning", "सुप्रभात", "Good Morning", "Good morning", false),
    MORNING("सुबह", "Subah (Morning)", "Morning", "सुप्रभात", "Good Morning", "Good morning", false),
    AFTERNOON("दोपहर", "Dopahar (Afternoon)", "Afternoon", "शुभ दोपहर", "Good Afternoon", "Good afternoon", false),
    EVENING("शाम", "Shaam (Evening)", "Evening", "शुभ संध्या", "Good Evening", "Good evening", false),
    NIGHT("रात", "Raat (Night)", "Night", "शुभ रात्रि", "Good Night", "Good night", true),
    LATE_NIGHT("देर रात", "Der Raat (Late Night)", "Late Night", "देर रात हो रही है", "Der Raat", "Late night", true);

    companion object {
        fun fromHour(hour: Int): DayPhase = when (hour) {
            in 4..5 -> EARLY_MORNING
            in 6..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..19 -> EVENING
            in 20..23 -> NIGHT
            else -> LATE_NIGHT
        }
    }
}

data class DeviceSnapshot(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val timeText: String = "",
    val dateText: String = "",
    val weekdayText: String = "",
    val hourOfDay: Int = 9,
    val dayPhase: DayPhase = DayPhase.MORNING,
    val deviceLabel: String = "Android"
)

data class SupportedAppInfo(
    val id: String,
    val label: String,
    val packageNames: List<String>,
    val fallbackAction: String? = null
)

sealed interface PendingDeviceAction {
    data class OpenDialer(val number: String, val reason: String) : PendingDeviceAction
    data class ComposeSms(val recipient: String, val body: String) : PendingDeviceAction
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : PendingDeviceAction
    data class SetTimer(val seconds: Int, val label: String) : PendingDeviceAction
    data class CreateReminder(val title: String, val note: String, val delayMinutes: Int = 60) : PendingDeviceAction
    data class ClearAllHistory(val count: Int) : PendingDeviceAction
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String, val lastPrompt: String? = null) : AiStreamState
}

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val speakingMessageId: Long? = null,
    val partialTranscript: String = "",
    val audioLevel: Float = 0f,
    val micPermissionGranted: Boolean = false,
    val ttsReady: Boolean = false,
    val ttsVoiceLabel: String = "Checking voice…",
    val voiceError: String? = null
)

data class MainUiState(
    val currentConversationId: Long? = null,
    val messages: List<ChatMessageItem> = emptyList(),
    val conversations: List<ConversationSummary> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val deviceSnapshot: DeviceSnapshot = DeviceSnapshot(),
    val isOnline: Boolean = true,
    val detectedMood: MoodTone = MoodTone.NEUTRAL,
    val aiState: AiStreamState = AiStreamState.Idle,
    val voiceState: VoiceUiState = VoiceUiState(),
    val pendingAction: PendingDeviceAction? = null,
    val installedApps: List<SupportedAppInfo> = emptyList(),
    val statusToast: String? = null
)
