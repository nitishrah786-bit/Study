package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserPreference(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "Nitish",
    val language: String = "hinglish",
    val themeMode: String = "system",
    val empathyTone: String = "warm",
    val voiceOutputEnabled: Boolean = true,
    val speechRate: Double = 0.95,
    val saveHistoryLocally: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val preview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "user",
    val text: String = "",
    val moodTag: String = "neutral",
    @ServerTimestamp val createdAt: Timestamp? = null
)
