package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.ui.model.AppThemeMode
import com.example.ui.model.AssistantLanguage
import com.example.ui.model.ChatMessageItem
import com.example.ui.model.ConversationSummary
import com.example.ui.model.EmpathyTone
import com.example.ui.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeConversations(): Flow<List<ConversationSummary>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            CloudConversation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        ConversationSummary(
                            id = doc.id.hashCode().toLong().let { if (it == 0L) 1L else kotlin.math.abs(it) },
                            title = item.title,
                            preview = item.preview,
                            updatedAt = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                            messageCount = item.messageCount.toInt(),
                            cloudId = doc.id
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(cloudConversationId: String): Flow<List<ChatMessageItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations/$cloudConversationId/messages"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("conversations")
                .document(cloudConversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val msg = doc.toObject(
                            CloudMessage::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        ChatMessageItem(
                            id = kotlin.math.abs(doc.id.hashCode().toLong()).coerceAtLeast(1L),
                            conversationId = kotlin.math.abs(cloudConversationId.hashCode().toLong()).coerceAtLeast(1L),
                            isFromUser = msg.senderRole == "user",
                            text = msg.text,
                            moodTag = msg.moodTag,
                            timestamp = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(): Flow<UserPreferences?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/preferences/profile"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("preferences")
                .document("profile")
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) return@map null
                    val pref = doc.toObject(
                        CloudUserPreference::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@map null
                    UserPreferences(
                        userName = pref.userName.ifBlank { "Nitish" },
                        language = AssistantLanguage.entries.firstOrNull { it.code == pref.language }
                            ?: AssistantLanguage.HINGLISH,
                        themeMode = AppThemeMode.entries.firstOrNull { it.code == pref.themeMode }
                            ?: AppThemeMode.SYSTEM,
                        empathyTone = EmpathyTone.entries.firstOrNull { it.code == pref.empathyTone }
                            ?: EmpathyTone.WARM,
                        voiceOutputEnabled = pref.voiceOutputEnabled,
                        speechRate = pref.speechRate.toFloat().coerceIn(0.7f, 1.35f),
                        saveHistoryLocally = pref.saveHistoryLocally
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePreferences(prefs: UserPreferences): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/profile"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("preferences").document("profile")
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val cleanName = prefs.userName.trim().take(40).ifBlank { "Nitish" }
            val cleanRate = prefs.speechRate.toDouble().coerceIn(0.7, 1.35)

            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "userName" to cleanName,
                        "language" to prefs.language.code,
                        "themeMode" to prefs.themeMode.code,
                        "empathyTone" to prefs.empathyTone.code,
                        "voiceOutputEnabled" to prefs.voiceOutputEnabled,
                        "speechRate" to cleanRate,
                        "saveHistoryLocally" to prefs.saveHistoryLocally,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "userName" to cleanName,
                        "language" to prefs.language.code,
                        "themeMode" to prefs.themeMode.code,
                        "empathyTone" to prefs.empathyTone.code,
                        "voiceOutputEnabled" to prefs.voiceOutputEnabled,
                        "speechRate" to cleanRate,
                        "saveHistoryLocally" to prefs.saveHistoryLocally,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createConversation(firstPrompt: String): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document()
            docPath = docRef.path
            val cleanPrompt = firstPrompt.trim().replace("\n", " ").ifBlank { "New Chat" }
            val title = if (cleanPrompt.length > 40) cleanPrompt.take(40) + "…" else cleanPrompt
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.take(120),
                    "preview" to cleanPrompt.take(240),
                    "messageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        cloudConversationId: String,
        isFromUser: Boolean,
        text: String,
        moodTag: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$cloudConversationId/messages"
        return try {
            val uid = requireUserId()
            require(cloudConversationId.isNotBlank()) { "Conversation ID must not be blank" }
            val cleanText = text.trim().take(12000)
            if (cleanText.isEmpty()) return Result.success(Unit)
            val cleanMood = moodTag.trim().take(32).ifBlank { "neutral" }

            val convRef = db.collection("users").document(uid).collection("conversations").document(cloudConversationId)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "senderRole" to if (isFromUser) "user" else "assistant",
                    "text" to cleanText,
                    "moodTag" to cleanMood,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "preview" to cleanText.replace("\n", " ").take(240),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(cloudConversationId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$cloudConversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(cloudConversationId)
            docPath = convRef.path
            val msgs = convRef.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllConversations(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("conversations")
            path = colRef.path
            val docs = colRef.get().await()
            for (doc in docs.documents) {
                deleteConversation(doc.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
