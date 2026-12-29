package com.example.data.local

import com.example.ui.model.ChatMessageItem
import com.example.ui.model.ConversationSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(private val chatDao: ChatDao) {

    fun observeConversations(): Flow<List<ConversationSummary>> {
        return chatDao.observeConversations().map { rows ->
            rows.map {
                ConversationSummary(
                    id = it.id,
                    title = it.title,
                    preview = it.preview,
                    updatedAt = it.updatedAt,
                    messageCount = it.messageCount
                )
            }
        }
    }

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageItem>> {
        return chatDao.observeMessages(conversationId).map { rows ->
            rows.map {
                ChatMessageItem(
                    id = it.id,
                    conversationId = it.conversationId,
                    isFromUser = it.isFromUser,
                    text = it.text,
                    moodTag = it.moodTag,
                    timestamp = it.timestamp
                )
            }
        }
    }

    suspend fun getMessagesSnapshot(conversationId: Long): List<ChatMessageItem> {
        return chatDao.getMessagesSnapshot(conversationId).map {
            ChatMessageItem(
                id = it.id,
                conversationId = it.conversationId,
                isFromUser = it.isFromUser,
                text = it.text,
                moodTag = it.moodTag,
                timestamp = it.timestamp
            )
        }
    }

    suspend fun createConversation(firstPrompt: String): Long {
        val trimmed = firstPrompt.trim().replace("\n", " ")
        val title = if (trimmed.length > 36) trimmed.take(36) + "…" else trimmed.ifBlank { "New Chat" }
        val now = System.currentTimeMillis()
        return chatDao.insertConversation(
            ConversationEntity(
                title = title,
                preview = trimmed.take(80),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun saveMessage(
        conversationId: Long,
        isFromUser: Boolean,
        text: String,
        moodTag: String
    ): Long {
        val now = System.currentTimeMillis()
        val id = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                isFromUser = isFromUser,
                text = text,
                moodTag = moodTag,
                timestamp = now
            )
        )
        chatDao.updateConversationPreview(
            conversationId = conversationId,
            preview = text.trim().replace("\n", " ").take(90),
            updatedAt = now
        )
        return id
    }

    suspend fun deleteConversation(conversationId: Long) {
        chatDao.deleteConversation(conversationId)
    }

    suspend fun clearAllConversations() {
        chatDao.clearAllConversations()
    }
}
