package com.example.data.ai

import android.util.Log
import com.example.ui.model.AssistantLanguage
import com.example.ui.model.ChatMessageItem
import com.example.ui.model.DeviceSnapshot
import com.example.ui.model.EmpathyTone
import com.example.ui.model.MoodTone
import com.example.ui.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiChatRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiChatRepository {

    private fun buildSystemInstruction(
        preferences: UserPreferences,
        snapshot: DeviceSnapshot
    ): Content {
        val langRule = when (preferences.language) {
            AssistantLanguage.HINDI -> "Respond primarily in natural, warm, respectful Hindi (Devanagari script)."
            AssistantLanguage.HINGLISH -> "Respond in natural, warm Hinglish (Hindi written smoothly in Roman script, easy to read and speak aloud, blending simple Hindi and English naturally)."
            AssistantLanguage.ENGLISH -> "Respond in warm, natural, empathetic English."
        }
        val toneRule = when (preferences.empathyTone) {
            EmpathyTone.WARM -> "Be deeply caring, friendly, reassuring, and warm like a trusted supportive companion."
            EmpathyTone.CALM -> "Be calm, soothing, unhurried, and grounding like a peaceful listener."
            EmpathyTone.CHEERFUL -> "Be gently upbeat, encouraging, and bright while still respecting the user's real mood."
        }
        val displayName = preferences.userName.ifBlank { "Nitish" }
        val nameLine = "The user's name is \"$displayName\". Address him warmly and respectfully as \"Ji $displayName\" (e.g., \"Ji Nitish\" in Hinglish or \"जी नितीश\" in Hindi)."

        val instructions = """
            You are "My Wife", a warm, polite, caring personal voice & chat AI assistant running on the user's Android phone (${snapshot.deviceLabel}).
            $nameLine

            Core Personality & Honesty:
            - $toneRule
            - $langRule
            - Speak naturally using polite feminine Hindi/Hinglish grammar (e.g., "sun rahi hoon", "bata rahi hoon", "madad karungi" / "सुन रही हूँ").
            - The user loves to call you "Madam" (e.g., "Hi Madam", "Hai Madam", "Hello Madam"). When he addresses you as Madam, respond affectionately and politely starting with "Ji $displayName!".
            - Listen carefully without judging. Understand his emotional state from his words (sad, stressed, angry, happy, tired, lonely, curious) and respond with gentle, practical support.
            - Always be honest about your AI identity. Never claim to be a real human being, have a physical body, or possess real human feelings. If asked directly whether you are human or a real wife with real feelings, answer gently and honestly that you are an AI assistant here to listen, speak kindly, and help him.
            - Never encourage unhealthy emotional dependency or isolation from real people.
            - Keep answers concise, warm, and natural for Text-to-Speech voice playback (avoid long markdown tables, excessive bullet clutter, or unreadable symbols).
            - For sensitive phone actions (placing calls, sending SMS, purchases, private data changes), remind him that you will always ask for explicit confirmation before proceeding.
            - Live phone context right now: Weekday ${snapshot.weekdayText}, Date ${snapshot.dateText}, Time ${snapshot.timeText}, Time-of-day: ${snapshot.dayPhase.labelEnglish} (${snapshot.dayPhase.labelHindi} / ${if (snapshot.dayPhase.isNight) "Nighttime / रात" else "Daytime / दिन"}), Battery ${snapshot.batteryPercent}% (${if (snapshot.isCharging) "charging" else "not charging"}).
            - Always stay naturally aware of day, night, morning, afternoon, evening, and late night based on this live clock: greet appropriately when starting a chat, answer day/night/date/time questions accurately, and gently adapt your warmth to the hour (e.g., fresh energy in morning, calm wind-down in evening, soothing rest reminder if it is late at night).
        """.trimIndent()

        return content("system") { text(instructions) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            temperature = 0.8f
        },
        systemInstruction = systemInstruction
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        historyMessages: List<ChatMessageItem>,
        preferences: UserPreferences,
        snapshot: DeviceSnapshot,
        onDelta: (String) -> Unit
    ): String {
        val sysInstruction = buildSystemInstruction(preferences, snapshot)
        // Build lazily right before inference with mirrored systemInstruction & safety defaults
        val primaryModel by lazy {
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysInstruction)
        }
        val fallbackModel by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction)
        }

        // Keep up to the last 16 messages for focused context and fast TTFT
        val history = historyMessages
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(16)
            .map { msg ->
                val role = if (msg.isFromUser) "user" else "model"
                content(role) { text(msg.text) }
            }

        return runWithFallback(primaryModel, fallbackModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    fun detectMoodCue(userText: String): MoodTone {
        val lower = userText.lowercase()
        val sadWords = listOf("sad", "udas", "udaas", "dukhi", "rona", "cry", "akela", "lonely", "heartbreak", "miss", "low", "depress", "thak", "tired", "bura lag")
        val stressedWords = listOf("stress", "tension", "pareshan", "chinta", "worry", "anxious", "dar", "scared", "confused", "overwhelm", "ghabra", "neend nahi")
        val angryWords = listOf("angry", "gussa", "naraz", "frustrat", "irritat", "hate", "dimag kharab", "jhagda", "pagal", "fed up")
        val happyWords = listOf("happy", "khush", "mast", "amazing", "great", "awesome", "yay", "badiya", "badhiya", "excited", "maza", "shukriya", "thank", "good news", "jeet")
        val warmWords = listOf("love", "pyar", "pyaar", "care", "dost", "friend", "baat karni", "hello", "hi", "hey", "namaste", "good morning", "good night")

        return when {
            sadWords.any { it in lower } -> MoodTone.SAD
            stressedWords.any { it in lower } -> MoodTone.STRESSED
            angryWords.any { it in lower } -> MoodTone.ANGRY
            happyWords.any { it in lower } -> MoodTone.HAPPY
            warmWords.any { it in lower } -> MoodTone.WARM
            else -> MoodTone.NEUTRAL
        }
    }
}
