package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.model.AppThemeMode
import com.example.ui.model.AssistantLanguage
import com.example.ui.model.EmpathyTone
import com.example.ui.model.MainUiState
import com.example.ui.model.PendingDeviceAction
import com.example.ui.theme.OnlineGreen
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    currentUserEmail: String?,
    onSignOut: () -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateLanguage: (AssistantLanguage) -> Unit,
    onUpdateTheme: (AppThemeMode) -> Unit,
    onUpdateEmpathyTone: (EmpathyTone) -> Unit,
    onToggleVoiceOutput: (Boolean) -> Unit,
    onUpdateSpeechRate: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestClearHistory: (PendingDeviceAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    var nameDraft by remember(prefs.userName) { mutableStateOf(prefs.userName) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings & Privacy",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "पसंद, भाषा, आवाज़, क्लाउड बैकअप और सुरक्षा कंट्रोल",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Google Account & Firebase Cloud Sync Card
        item {
            SettingsCard(title = "Google Account & Cloud Sync", icon = Icons.Rounded.CloudDone) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUserEmail ?: "Signed in with Google",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Private Firestore backup active",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnlineGreen
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "Sign out",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Personalization Card
        item {
            SettingsCard(title = "Personalization", icon = Icons.Rounded.Person) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        onUpdateUserName(it)
                    },
                    label = { Text("मुझे किस नाम से बुलाएँ?") },
                    placeholder = { Text("e.g., Rahul, Dost") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_name_input")
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preferred Language", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistantLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = prefs.language == lang,
                            onClick = { onUpdateLanguage(lang) },
                            label = { Text(lang.displayLabel) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Personality Tone", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmpathyTone.entries.forEach { tone ->
                        FilterChip(
                            selected = prefs.empathyTone == tone,
                            onClick = { onUpdateEmpathyTone(tone) },
                            label = { Text(tone.displayLabel) },
                            modifier = Modifier.testTag("tone_chip_${tone.code}")
                        )
                    }
                }
            }
        }

        // Theme Card
        item {
            SettingsCard(title = "Appearance (Dark / Light)", icon = Icons.Rounded.DarkMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onUpdateTheme(mode) },
                            label = { Text(mode.displayLabel) },
                            modifier = Modifier.testTag("theme_chip_${mode.code}")
                        )
                    }
                }
            }
        }

        // Voice Settings Card
        item {
            SettingsCard(title = "Voice & Hindi TTS", icon = Icons.AutoMirrored.Rounded.VolumeUp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Speak AI Replies",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = uiState.voiceState.ttsVoiceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.voiceOutputEnabled,
                        onCheckedChange = onToggleVoiceOutput,
                        modifier = Modifier.testTag("voice_output_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "बोलने की गति (Speed): ${String.format(Locale.getDefault(), "%.2fx", prefs.speechRate)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = prefs.speechRate,
                    onValueChange = onUpdateSpeechRate,
                    valueRange = 0.7f..1.35f,
                    modifier = Modifier.testTag("speech_rate_slider")
                )

                OutlinedButton(
                    onClick = onTestVoice,
                    enabled = uiState.voiceState.ttsReady,
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("आवाज़ टेस्ट करें (Test Hindi Voice)")
                }
            }
        }

        // Permissions Card
        item {
            SettingsCard(title = "Permissions Status", icon = Icons.Rounded.Security) {
                PermissionRow(
                    icon = Icons.Rounded.Mic,
                    title = "Microphone (RECORD_AUDIO)",
                    subtitle = if (uiState.voiceState.micPermissionGranted) {
                        "Granted · केवल Mic बटन दबाने पर सक्रिय"
                    } else {
                        "Denied · Voice input के लिए आवश्यक"
                    },
                    isGranted = uiState.voiceState.micPermissionGranted
                )
                if (!uiState.voiceState.micPermissionGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onRequestMicPermission,
                        modifier = Modifier.testTag("request_mic_button")
                    ) {
                        Text("Allow Microphone")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                PermissionRow(
                    icon = Icons.Rounded.Wifi,
                    title = "Internet & Network State",
                    subtitle = if (uiState.isOnline) "Online · AI Chat ready" else "Offline · Local controls only",
                    isGranted = uiState.isOnline
                )
                Spacer(modifier = Modifier.height(10.dp))
                PermissionRow(
                    icon = Icons.Rounded.Alarm,
                    title = "Set Alarm (Official Intent)",
                    subtitle = "Clock app के माध्यम से सुरक्षित उपयोग",
                    isGranted = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onOpenAppSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Android App Permissions खोलें")
                }
            }
        }

        // Privacy & Security Card
        item {
            SettingsCard(title = "Privacy, Local Data & AI Honesty", icon = Icons.Rounded.Lock) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save Conversations Locally",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "बंद करने पर चैट फोन में सेव नहीं होगी",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.saveHistoryLocally,
                        onCheckedChange = onToggleSaveHistory,
                        modifier = Modifier.testTag("save_history_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.privacy_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• कोई बैकग्राउंड रिकॉर्डिंग या गुप्त निगरानी नहीं।\n" +
                        "• Call, SMS या संवेदनशील कार्यों से पहले हर बार आपकी पुष्टि।\n" +
                        "• Firebase AI Logic + App Check द्वारा सुरक्षित — APK में कोई API key हार्डकोड नहीं।\n" +
                        "• ${stringResource(R.string.ai_honesty_note)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (uiState.conversations.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            onRequestClearHistory(
                                PendingDeviceAction.ClearAllHistory(uiState.conversations.size)
                            )
                        },
                        modifier = Modifier.testTag("settings_clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Delete All Local History (${uiState.conversations.size})",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = if (isGranted) "Granted" else "Not granted",
            tint = if (isGranted) OnlineGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
    }
}
