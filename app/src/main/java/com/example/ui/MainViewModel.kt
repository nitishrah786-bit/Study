package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiChatRepository
import com.example.data.cloud.FirestoreSyncRepository
import com.example.data.local.ChatRepository
import com.example.data.local.PreferencesRepository
import com.example.device.DeviceController
import com.example.device.LocalCommandResult
import com.example.device.VoiceController
import com.example.ui.model.AiStreamState
import com.example.ui.model.AppThemeMode
import com.example.ui.model.AssistantLanguage
import com.example.ui.model.ChatMessageItem
import com.example.ui.model.EmpathyTone
import com.example.ui.model.MainUiState
import com.example.ui.model.MoodTone
import com.example.ui.model.PendingDeviceAction
import com.example.ui.model.SupportedAppInfo
import com.example.ui.model.UserPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

class MainViewModel(
    private val aiRepository: AiChatRepository,
    private val chatRepository: ChatRepository,
    private val preferencesRepository: PreferencesRepository,
    private val firestoreRepository: FirestoreSyncRepository,
    private val currentUserId: String,
    private val deviceController: DeviceController,
    appContext: android.content.Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(
            deviceSnapshot = deviceController.getDeviceSnapshot(),
            installedApps = deviceController.getInstalledSupportedApps()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val voiceController = VoiceController(
        context = appContext,
        onFinalTranscript = { spokenText ->
            sendMessage(spokenText, fromVoice = true)
        }
    )

    private var messagesJob: Job? = null
    private var conversationsJob: Job? = null
    private var cloudPrefsJob: Job? = null
    private var streamingJob: Job? = null
    private var activeCloudConversationId: String? = null
    private val ephemeralMessages = mutableListOf<ChatMessageItem>()

    init {
        observePreferences()
        observeCloudPreferences()
        observeConversations()
        observeNetwork()
        observeVoiceState()
        startDeviceTicker()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                voiceController.setSpeechRate(prefs.speechRate)
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    private fun observeCloudPreferences() {
        if (currentUserId.isBlank()) return
        cloudPrefsJob = viewModelScope.launch {
            firestoreRepository.observePreferences()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Cloud preferences listener ended: ${(firestoreError ?: error).message}")
                }
                .collect { cloudPrefs ->
                    if (cloudPrefs != null) {
                        voiceController.setSpeechRate(cloudPrefs.speechRate)
                        _uiState.update { it.copy(preferences = cloudPrefs) }
                    }
                }
        }
    }

    private fun observeConversations() {
        if (currentUserId.isBlank()) return
        conversationsJob = viewModelScope.launch {
            firestoreRepository.observeConversations()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.e(TAG, "Failed to observe cloud conversations", root)
                    showToast(root.localizedMessage ?: "Cloud sync unavailable.")
                }
                .collect { list ->
                    _uiState.update { it.copy(conversations = list) }
                }
        }
    }

    fun detachCloudListeners() {
        streamingJob?.cancel()
        messagesJob?.cancel()
        conversationsJob?.cancel()
        cloudPrefsJob?.cancel()
        voiceController.stopSpeaking()
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            deviceController.observeNetworkStatus().collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    private fun observeVoiceState() {
        viewModelScope.launch {
            voiceController.state.collect { voice ->
                _uiState.update { it.copy(voiceState = voice) }
            }
        }
    }

    private fun startDeviceTicker() {
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(deviceSnapshot = deviceController.getDeviceSnapshot()) }
                delay(30_000L)
            }
        }
    }

    fun refreshDeviceInfo() {
        voiceController.refreshPermissionStatus()
        _uiState.update {
            it.copy(
                deviceSnapshot = deviceController.getDeviceSnapshot(),
                installedApps = deviceController.getInstalledSupportedApps()
            )
        }
    }

    fun startNewConversation() {
        streamingJob?.cancel()
        messagesJob?.cancel()
        voiceController.stopSpeaking()
        activeCloudConversationId = null
        ephemeralMessages.clear()
        _uiState.update {
            it.copy(
                currentConversationId = null,
                messages = emptyList(),
                detectedMood = MoodTone.NEUTRAL,
                aiState = AiStreamState.Idle
            )
        }
    }

    fun openConversation(conversationId: Long) {
        streamingJob?.cancel()
        messagesJob?.cancel()
        voiceController.stopSpeaking()
        val matched = _uiState.value.conversations.firstOrNull { it.id == conversationId }
        val cloudId = matched?.cloudId
        activeCloudConversationId = cloudId
        _uiState.update {
            it.copy(
                currentConversationId = conversationId,
                aiState = AiStreamState.Idle
            )
        }
        messagesJob = viewModelScope.launch {
            val flow = if (!cloudId.isNullOrBlank()) {
                firestoreRepository.observeMessages(cloudId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        showToast((firestoreError ?: error).localizedMessage ?: "Failed to load chat.")
                    }
            } else {
                chatRepository.observeMessages(conversationId)
            }
            flow.collect { dbMessages ->
                _uiState.update { current ->
                    val streamState = current.aiState
                    val list = if (streamState is AiStreamState.Streaming && streamState.partialText.isNotEmpty()) {
                        dbMessages + ChatMessageItem(
                            id = -1L,
                            conversationId = conversationId,
                            isFromUser = false,
                            text = streamState.partialText,
                            moodTag = current.detectedMood.code,
                            isStreaming = true
                        )
                    } else {
                        dbMessages
                    }
                    current.copy(messages = list)
                }
            }
        }
    }

    fun sendMessage(rawText: String, fromVoice: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        voiceController.stopSpeaking()
        val mood = aiRepository.detectMoodCue(text)
        _uiState.update { it.copy(detectedMood = mood, aiState = AiStreamState.Idle) }

        val saveLocally = _uiState.value.preferences.saveHistoryLocally
        val currentSnapshot = deviceController.getDeviceSnapshot()
        _uiState.update { it.copy(deviceSnapshot = currentSnapshot) }

        // Check for instant safe local Android commands first (works online & offline!)
        val localResult = deviceController.tryParseLocalCommand(text)
        if (localResult != null) {
            handleLocalCommand(text, mood, saveLocally, localResult)
            return
        }

        // If offline, transparently explain which features are unavailable
        if (!_uiState.value.isOnline) {
            val offlineMsg = "Abhi internet connection nahi hai, isliye main AI se naya jawab nahi la pa raha hoon. " +
                "Lekin offline bhi aap Time/Date, Battery status, Settings open karna, Alarm aur Reminders jaise Android controls use kar sakte hain."
            viewModelScope.launch {
                val convId = ensureConversationId(text, saveLocally)
                appendMessage(convId, true, text, mood.code, saveLocally)
                val replyId = appendMessage(convId, false, offlineMsg, MoodTone.WARM.code, saveLocally)
                _uiState.update {
                    it.copy(aiState = AiStreamState.Error("Offline: Internet required for AI chat.", lastPrompt = text))
                }
                if (_uiState.value.preferences.voiceOutputEnabled || fromVoice) {
                    voiceController.speak(offlineMsg, replyId, preferHindi = true)
                }
            }
            return
        }

        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            val convId = ensureConversationId(text, saveLocally)
            val priorHistory = if (saveLocally && convId > 0L) {
                chatRepository.getMessagesSnapshot(convId)
            } else {
                ephemeralMessages.toList()
            }

            appendMessage(convId, true, text, mood.code, saveLocally)
            _uiState.update { it.copy(aiState = AiStreamState.Thinking) }

            try {
                val fullReply = aiRepository.streamReply(
                    prompt = text,
                    historyMessages = priorHistory,
                    preferences = _uiState.value.preferences,
                    snapshot = currentSnapshot,
                    onDelta = { accumulated ->
                        _uiState.update { current ->
                            val baseMessages = current.messages.filterNot { it.isStreaming }
                            current.copy(
                                aiState = AiStreamState.Streaming(accumulated),
                                messages = baseMessages + ChatMessageItem(
                                    id = -1L,
                                    conversationId = convId,
                                    isFromUser = false,
                                    text = accumulated,
                                    moodTag = mood.code,
                                    isStreaming = true
                                )
                            )
                        }
                    }
                )

                if (fullReply.isNotBlank()) {
                    val savedId = appendMessage(convId, false, fullReply, mood.code, saveLocally)
                    _uiState.update { current ->
                        current.copy(
                            aiState = AiStreamState.Idle,
                            messages = current.messages.filterNot { it.isStreaming }.let { list ->
                                if (saveLocally) list else list
                            }
                        )
                    }
                    if (_uiState.value.preferences.voiceOutputEnabled || fromVoice) {
                        val preferHindi = _uiState.value.preferences.language != AssistantLanguage.ENGLISH
                        voiceController.speak(fullReply, savedId, preferHindi = preferHindi)
                    }
                } else {
                    _uiState.update { current ->
                        current.copy(
                            messages = current.messages.filterNot { it.isStreaming },
                            aiState = AiStreamState.Error(
                                "AI ne khali jawab bheja. Please dobara koshish karein.",
                                lastPrompt = text
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _uiState.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.isStreaming },
                        aiState = AiStreamState.Error(
                            "Jawab aane me zyada samay lag gaya. Internet check karke dobara try karein.",
                            lastPrompt = text
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat failed", e)
                val friendlyError = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "AI se connect karne me samasya aayi."
                _uiState.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.isStreaming },
                        aiState = AiStreamState.Error(friendlyError, lastPrompt = text)
                    )
                }
            }
        }
    }

    private fun handleLocalCommand(
        text: String,
        mood: MoodTone,
        saveLocally: Boolean,
        result: LocalCommandResult
    ) {
        viewModelScope.launch {
            val convId = ensureConversationId(text, saveLocally)
            appendMessage(convId, true, text, mood.code, saveLocally)

            val replyText = when (result) {
                is LocalCommandResult.InstantReply -> result.message
                is LocalCommandResult.ActionExecuted -> result.message
                is LocalCommandResult.NeedsConfirmation -> {
                    _uiState.update { it.copy(pendingAction = result.action) }
                    result.previewMessage
                }
            }

            val savedId = appendMessage(convId, false, replyText, MoodTone.WARM.code, saveLocally)
            if (_uiState.value.preferences.voiceOutputEnabled) {
                val preferHindi = _uiState.value.preferences.language != AssistantLanguage.ENGLISH
                voiceController.speak(replyText, savedId, preferHindi = preferHindi)
            }
        }
    }

    private suspend fun ensureConversationId(firstPrompt: String, saveLocally: Boolean): Long {
        val existing = _uiState.value.currentConversationId
        if (existing != null && existing > 0L) return existing
        if (!saveLocally) {
            _uiState.update { it.copy(currentConversationId = 0L) }
            return 0L
        }
        val createdLocalId = chatRepository.createConversation(firstPrompt)
        val cloudResult = firestoreRepository.createConversation(firstPrompt)
        val cloudId = cloudResult.getOrNull()
        activeCloudConversationId = cloudId
        val uiConvId = if (cloudId != null) {
            kotlin.math.abs(cloudId.hashCode().toLong()).coerceAtLeast(1L)
        } else {
            createdLocalId
        }
        _uiState.update { it.copy(currentConversationId = uiConvId) }
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            val flow = if (!cloudId.isNullOrBlank()) {
                firestoreRepository.observeMessages(cloudId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        showToast((firestoreError ?: error).localizedMessage ?: "Cloud chat sync issue.")
                    }
            } else {
                chatRepository.observeMessages(createdLocalId)
            }
            flow.collect { dbMessages ->
                _uiState.update { current ->
                    val streamState = current.aiState
                    val list = if (streamState is AiStreamState.Streaming && streamState.partialText.isNotEmpty()) {
                        dbMessages + ChatMessageItem(
                            id = -1L,
                            conversationId = uiConvId,
                            isFromUser = false,
                            text = streamState.partialText,
                            moodTag = current.detectedMood.code,
                            isStreaming = true
                        )
                    } else {
                        dbMessages
                    }
                    current.copy(messages = list)
                }
            }
        }
        return uiConvId
    }

    private suspend fun appendMessage(
        conversationId: Long,
        isFromUser: Boolean,
        text: String,
        moodTag: String,
        saveLocally: Boolean
    ): Long {
        if (saveLocally && conversationId > 0L) {
            val cloudId = activeCloudConversationId
            if (!cloudId.isNullOrBlank()) {
                firestoreRepository.addMessage(cloudId, isFromUser, text, moodTag)
                    .onFailure { err ->
                        showToast(err.localizedMessage ?: "Failed to sync message to cloud.")
                    }
                return System.currentTimeMillis()
            }
            return chatRepository.saveMessage(conversationId, isFromUser, text, moodTag)
        } else {
            val newId = (ephemeralMessages.size + 1).toLong()
            val item = ChatMessageItem(
                id = newId,
                conversationId = 0L,
                isFromUser = isFromUser,
                text = text,
                moodTag = moodTag
            )
            ephemeralMessages.add(item)
            _uiState.update { it.copy(messages = ephemeralMessages.toList()) }
            return newId
        }
    }

    fun retryLastPrompt() {
        val last = (_uiState.value.aiState as? AiStreamState.Error)?.lastPrompt ?: return
        sendMessage(last)
    }

    fun dismissAiError() {
        _uiState.update { it.copy(aiState = AiStreamState.Idle) }
    }

    // --- Voice controls ---
    fun toggleListening() {
        if (_uiState.value.voiceState.isListening) {
            voiceController.stopListening()
        } else {
            val locale = _uiState.value.preferences.language.speechLocale
            voiceController.startListening(locale)
        }
    }

    fun stopListening() {
        voiceController.stopListening()
    }

    fun speakMessage(message: ChatMessageItem) {
        if (_uiState.value.voiceState.speakingMessageId == message.id && _uiState.value.voiceState.isSpeaking) {
            voiceController.stopSpeaking()
        } else {
            val preferHindi = _uiState.value.preferences.language != AssistantLanguage.ENGLISH
            voiceController.speak(message.text, message.id, preferHindi = preferHindi)
        }
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    fun testVoiceOutput() {
        val snapshot = deviceController.getDeviceSnapshot()
        _uiState.update { it.copy(deviceSnapshot = snapshot) }
        val name = _uiState.value.preferences.userName.ifBlank { "Nitish" }
        val greet = snapshot.dayPhase.greetingHinglish
        val phaseLabel = if (snapshot.dayPhase.isNight) "raat" else "din"
        val greeting = "Ji $name! $greet. Abhi $phaseLabel ke ${snapshot.timeText} ho rahe hain. Boliye, main dhyan se sun rahi hoon."
        voiceController.speak(greeting, messageId = null, preferHindi = true)
    }

    fun clearVoiceError() {
        voiceController.clearVoiceError()
    }

    fun onMicPermissionResult(granted: Boolean) {
        voiceController.refreshPermissionStatus()
        if (granted) {
            showToast("Microphone permission mil gayi! Ab aap bol kar baat kar sakte hain.")
        } else {
            showToast("Microphone permission nahi mili. Aap text chat use kar sakte hain.")
        }
    }

    // --- Safe Android device controls ---
    fun requestActionConfirmation(action: PendingDeviceAction) {
        _uiState.update { it.copy(pendingAction = action) }
    }

    fun dismissPendingAction() {
        _uiState.update { it.copy(pendingAction = null) }
    }

    fun confirmPendingAction() {
        val action = _uiState.value.pendingAction ?: return
        _uiState.update { it.copy(pendingAction = null) }

        if (action is PendingDeviceAction.ClearAllHistory) {
            viewModelScope.launch {
                chatRepository.clearAllConversations()
                firestoreRepository.clearAllConversations()
                startNewConversation()
                showToast("Saari chat history delete kar di gayi hai.")
            }
            return
        }

        val message = deviceController.executeConfirmedAction(action)
        showToast(message)
    }

    fun launchSupportedApp(app: SupportedAppInfo) {
        val ok = deviceController.launchApp(app)
        showToast(
            if (ok) "${app.label} khol diya hai." else "${app.label} is device par open nahi ho saka."
        )
    }

    fun openSettingsScreen(action: String, label: String) {
        val ok = deviceController.openSettingsScreen(action)
        if (!ok) {
            showToast("$label open nahi ho saka.")
        }
    }

    fun openAppPermissionSettings() {
        deviceController.openAppPermissionSettings()
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            val cloudId = _uiState.value.conversations.firstOrNull { it.id == conversationId }?.cloudId
            if (!cloudId.isNullOrBlank()) {
                firestoreRepository.deleteConversation(cloudId)
            } else {
                chatRepository.deleteConversation(conversationId)
            }
            if (_uiState.value.currentConversationId == conversationId) {
                startNewConversation()
            }
            showToast("Conversation delete ho gayi.")
        }
    }

    // --- Preferences (local + Firestore sync) ---
    private fun syncPrefsToCloud(updated: UserPreferences) {
        viewModelScope.launch {
            firestoreRepository.savePreferences(updated)
        }
    }

    fun updateUserName(name: String) {
        val next = _uiState.value.preferences.copy(userName = name)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateUserName(name) }
        syncPrefsToCloud(next)
    }

    fun updateLanguage(language: AssistantLanguage) {
        val next = _uiState.value.preferences.copy(language = language)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateLanguage(language) }
        syncPrefsToCloud(next)
    }

    fun updateThemeMode(themeMode: AppThemeMode) {
        val next = _uiState.value.preferences.copy(themeMode = themeMode)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateThemeMode(themeMode) }
        syncPrefsToCloud(next)
    }

    fun updateEmpathyTone(tone: EmpathyTone) {
        val next = _uiState.value.preferences.copy(empathyTone = tone)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateEmpathyTone(tone) }
        syncPrefsToCloud(next)
    }

    fun toggleVoiceOutput(enabled: Boolean) {
        if (!enabled) voiceController.stopSpeaking()
        val next = _uiState.value.preferences.copy(voiceOutputEnabled = enabled)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateVoiceOutputEnabled(enabled) }
        syncPrefsToCloud(next)
    }

    fun updateSpeechRate(rate: Float) {
        voiceController.setSpeechRate(rate)
        val next = _uiState.value.preferences.copy(speechRate = rate)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateSpeechRate(rate) }
        syncPrefsToCloud(next)
    }

    fun toggleSaveHistoryLocally(enabled: Boolean) {
        val next = _uiState.value.preferences.copy(saveHistoryLocally = enabled)
        _uiState.update { it.copy(preferences = next) }
        viewModelScope.launch { preferencesRepository.updateSaveHistoryLocally(enabled) }
        syncPrefsToCloud(next)
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(statusToast = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    override fun onCleared() {
        detachCloudListeners()
        voiceController.release()
        super.onCleared()
    }

    class Factory(
        private val aiRepository: AiChatRepository,
        private val chatRepository: ChatRepository,
        private val preferencesRepository: PreferencesRepository,
        private val firestoreRepository: FirestoreSyncRepository,
        private val currentUserId: String,
        private val deviceController: DeviceController,
        private val appContext: android.content.Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                aiRepository = aiRepository,
                chatRepository = chatRepository,
                preferencesRepository = preferencesRepository,
                firestoreRepository = firestoreRepository,
                currentUserId = currentUserId,
                deviceController = deviceController,
                appContext = appContext.applicationContext
            ) as T
        }
    }
}
