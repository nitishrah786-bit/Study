package com.example.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ui.model.VoiceUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceController"

class VoiceController(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val _state = MutableStateFlow(
        VoiceUiState(micPermissionGranted = hasMicPermission())
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var speechRate: Float = 0.95f

    init {
        initTextToSpeech()
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermissionStatus() {
        _state.update { it.copy(micPermissionGranted = hasMicPermission()) }
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.7f, 1.35f)
        textToSpeech?.setSpeechRate(speechRate)
    }

    private fun initTextToSpeech() {
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val tts = textToSpeech ?: return@TextToSpeech
                    val hindiLocale = Locale("hi", "IN")
                    val indianEngLocale = Locale("en", "IN")
                    val hiResult = tts.setLanguage(hindiLocale)
                    val voiceLabel = when {
                        hiResult != TextToSpeech.LANG_MISSING_DATA &&
                            hiResult != TextToSpeech.LANG_NOT_SUPPORTED -> "Hindi (India) Ready"
                        else -> {
                            val enResult = tts.setLanguage(indianEngLocale)
                            if (enResult != TextToSpeech.LANG_MISSING_DATA &&
                                enResult != TextToSpeech.LANG_NOT_SUPPORTED
                            ) {
                                "English (India) Ready"
                            } else {
                                tts.language = Locale.getDefault()
                                "Default Device Voice"
                            }
                        }
                    }
                    tts.setSpeechRate(speechRate)
                    tts.setPitch(1.03f)
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            val msgId = utteranceId?.substringAfter("msg_")?.toLongOrNull()
                            _state.update { it.copy(isSpeaking = true, speakingMessageId = msgId) }
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = false, speakingMessageId = null) }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = false, speakingMessageId = null) }
                        }
                    })
                    _state.update { it.copy(ttsReady = true, ttsVoiceLabel = voiceLabel) }
                } else {
                    _state.update {
                        it.copy(
                            ttsReady = false,
                            ttsVoiceLabel = "TTS Engine Unavailable"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
            _state.update { it.copy(ttsReady = false, ttsVoiceLabel = "TTS Init Error") }
        }
    }

    fun speak(text: String, messageId: Long? = null, preferHindi: Boolean = true) {
        val tts = textToSpeech
        if (tts == null || !_state.value.ttsReady) {
            _state.update { it.copy(voiceError = "Is device par Text-to-Speech ready nahi hai.") }
            return
        }
        val cleanText = cleanForSpeech(text)
        if (cleanText.isBlank()) return

        stopSpeaking()
        if (preferHindi) {
            val hi = Locale("hi", "IN")
            val availability = tts.isLanguageAvailable(hi)
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = hi
            }
        }
        tts.setSpeechRate(speechRate)
        val utteranceId = if (messageId != null) "msg_$messageId" else "utt_${UUID.randomUUID()}"
        tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        _state.update { it.copy(isSpeaking = false, speakingMessageId = null) }
    }

    fun startListening(localeTag: String = "hi-IN") {
        refreshPermissionStatus()
        if (!hasMicPermission()) {
            _state.update {
                it.copy(voiceError = "Voice input ke liye Microphone permission chahiye.")
            }
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.update {
                it.copy(voiceError = "Is device par Speech Recognition service उपलब्ध nahi hai.")
            }
            return
        }

        stopSpeaking()
        destroyRecognizer()

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                speechRecognizer = it
            }
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.update {
                        it.copy(
                            isListening = true,
                            partialTranscript = "",
                            voiceError = null,
                            audioLevel = 0.2f
                        )
                    }
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.update { it.copy(audioLevel = normalized) }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _state.update { it.copy(audioLevel = 0.1f) }
                }

                override fun onError(error: Int) {
                    val friendly = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Aapki aawaz saaf sunai nahi di. Phir se koshish karein."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Koi aawaz nahi mili. Mic button dabakar phir bolein."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Voice recognition ke liye internet ya offline Hindi pack chahiye."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission denied hai."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording me dikkat aayi."
                        else -> "Voice input ruk gaya ($error). Dobara try karein."
                    }
                    _state.update {
                        it.copy(
                            isListening = false,
                            audioLevel = 0f,
                            voiceError = friendly
                        )
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
                    _state.update {
                        it.copy(
                            isListening = false,
                            partialTranscript = "",
                            audioLevel = 0f,
                            voiceError = null
                        )
                    }
                    if (text.isNotBlank()) {
                        onFinalTranscript(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.update { it.copy(partialTranscript = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            _state.update {
                it.copy(
                    isListening = false,
                    audioLevel = 0f,
                    voiceError = "Microphone start nahi ho saka: ${e.localizedMessage ?: "error"}"
                )
            }
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.update { it.copy(isListening = false, audioLevel = 0f) }
    }

    fun clearVoiceError() {
        _state.update { it.copy(voiceError = null) }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun cleanForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*_#`~>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun release() {
        stopSpeaking()
        destroyRecognizer()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }
}
