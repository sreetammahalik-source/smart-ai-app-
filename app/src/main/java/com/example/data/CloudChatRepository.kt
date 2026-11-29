package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AiTool
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class CloudConversationsSnapshot(
    val conversations: List<ChatSession> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class CloudMessagesSnapshot(
    val conversationId: String,
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

interface CloudChatRepository {
    val isEnabled: Boolean

    fun observeConversations(userId: String): Flow<CloudConversationsSnapshot>

    fun observeMessages(userId: String, conversationId: String): Flow<CloudMessagesSnapshot>

    suspend fun createConversationWithMessages(
        userId: String,
        conversationId: String,
        title: String,
        tool: AiTool?,
        demoSeeded: Boolean,
        initialMessages: List<ChatMessage>
    ): Result<Unit>

    suspend fun appendMessage(
        userId: String,
        conversationId: String,
        newTitle: String?,
        tool: AiTool?,
        message: ChatMessage,
        sequenceIndex: Long
    ): Result<Unit>

    suspend fun renameConversation(
        userId: String,
        conversationId: String,
        newTitle: String
    ): Result<Unit>

    suspend fun updateConversationTool(
        userId: String,
        conversationId: String,
        tool: AiTool?
    ): Result<Unit>

    suspend fun removeMessage(
        userId: String,
        conversationId: String,
        messageId: String
    ): Result<Unit>

    suspend fun clearConversationMessages(
        userId: String,
        conversationId: String,
        newTitle: String,
        replacementWelcome: ChatMessage?
    ): Result<Unit>

    suspend fun deleteConversation(
        userId: String,
        conversationId: String
    ): Result<Unit>

    suspend fun deleteAllConversations(userId: String): Result<Unit>
}

class NoOpCloudChatRepository : CloudChatRepository {
    override val isEnabled: Boolean = false

    override fun observeConversations(userId: String): Flow<CloudConversationsSnapshot> = emptyFlow()

    override fun observeMessages(userId: String, conversationId: String): Flow<CloudMessagesSnapshot> = emptyFlow()

    override suspend fun createConversationWithMessages(
        userId: String,
        conversationId: String,
        title: String,
        tool: AiTool?,
        demoSeeded: Boolean,
        initialMessages: List<ChatMessage>
    ): Result<Unit> = Result.success(Unit)

    override suspend fun appendMessage(
        userId: String,
        conversationId: String,
        newTitle: String?,
        tool: AiTool?,
        message: ChatMessage,
        sequenceIndex: Long
    ): Result<Unit> = Result.success(Unit)

    override suspend fun renameConversation(
        userId: String,
        conversationId: String,
        newTitle: String
    ): Result<Unit> = Result.success(Unit)

    override suspend fun updateConversationTool(
        userId: String,
        conversationId: String,
        tool: AiTool?
    ): Result<Unit> = Result.success(Unit)

    override suspend fun removeMessage(
        userId: String,
        conversationId: String,
        messageId: String
    ): Result<Unit> = Result.success(Unit)

    override suspend fun clearConversationMessages(
        userId: String,
        conversationId: String,
        newTitle: String,
        replacementWelcome: ChatMessage?
    ): Result<Unit> = Result.success(Unit)

    override suspend fun deleteConversation(
        userId: String,
        conversationId: String
    ): Result<Unit> = Result.success(Unit)

    override suspend fun deleteAllConversations(userId: String): Result<Unit> = Result.success(Unit)
}

class FirestoreChatRepository(
    context: Context
) : CloudChatRepository {

    override val isEnabled: Boolean = true

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )

    private fun conversationsCollection(userId: String) =
        db.collection("users").document(userId).collection("conversations")

    private fun conversationDoc(userId: String, conversationId: String) =
        conversationsCollection(userId).document(conversationId)

    private fun messagesCollection(userId: String, conversationId: String) =
        conversationDoc(userId, conversationId).collection("messages")

    override fun observeConversations(userId: String): Flow<CloudConversationsSnapshot> {
        return conversationsCollection(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { querySnapshot ->
                val list = querySnapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestoreConversationDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toChatSession()
                    }.getOrNull()
                }
                CloudConversationsSnapshot(
                    conversations = list,
                    isLoading = false,
                    errorMessage = null
                )
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                val msg = handleFirestoreError(throwable as? Exception ?: Exception(throwable))
                emit(
                    CloudConversationsSnapshot(
                        conversations = emptyList(),
                        isLoading = false,
                        errorMessage = msg
                    )
                )
            }
    }

    override fun observeMessages(userId: String, conversationId: String): Flow<CloudMessagesSnapshot> {
        return messagesCollection(userId, conversationId)
            .orderBy("sequenceIndex", Query.Direction.ASCENDING)
            .snapshots()
            .map { querySnapshot ->
                val list = querySnapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestoreMessageDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toChatMessage()
                    }.getOrNull()
                }
                CloudMessagesSnapshot(
                    conversationId = conversationId,
                    messages = list,
                    isLoading = false,
                    errorMessage = null
                )
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                val msg = handleFirestoreError(throwable as? Exception ?: Exception(throwable))
                emit(
                    CloudMessagesSnapshot(
                        conversationId = conversationId,
                        messages = emptyList(),
                        isLoading = false,
                        errorMessage = msg
                    )
                )
            }
    }

    override suspend fun createConversationWithMessages(
        userId: String,
        conversationId: String,
        title: String,
        tool: AiTool?,
        demoSeeded: Boolean,
        initialMessages: List<ChatMessage>
    ): Result<Unit> = runFirestoreWrite {
        val convRef = conversationDoc(userId, conversationId)
        val batch = db.batch()
        val cleanTitle = title.trim().take(120).ifBlank { "${tool?.title ?: "Smart"} Chat" }
        val convDto = FirestoreConversationDto(
            id = conversationId,
            userId = userId,
            title = cleanTitle,
            toolId = tool?.id?.take(40),
            demoSeeded = demoSeeded
        )
        batch.set(convRef, convDto)

        initialMessages.forEachIndexed { index, message ->
            val msgRef = messagesCollection(userId, conversationId).document(message.id)
            val msgDto = FirestoreMessageDto.fromChatMessage(
                userId = userId,
                conversationId = conversationId,
                message = message,
                sequenceIndex = index.toLong()
            )
            batch.set(msgRef, msgDto)
        }
        batch.commit().await()
    }

    override suspend fun appendMessage(
        userId: String,
        conversationId: String,
        newTitle: String?,
        tool: AiTool?,
        message: ChatMessage,
        sequenceIndex: Long
    ): Result<Unit> = runFirestoreWrite {
        val convRef = conversationDoc(userId, conversationId)
        val msgRef = messagesCollection(userId, conversationId).document(message.id)
        val batch = db.batch()
        val msgDto = FirestoreMessageDto.fromChatMessage(
            userId = userId,
            conversationId = conversationId,
            message = message,
            sequenceIndex = sequenceIndex
        )
        batch.set(msgRef, msgDto)

        val updates = mutableMapOf<String, Any?>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val cleanTitle = newTitle?.trim()?.take(120)
        if (!cleanTitle.isNullOrBlank()) {
            updates["title"] = cleanTitle
        }
        if (tool != null) {
            updates["toolId"] = tool.id.take(40)
        }
        batch.update(convRef, updates)
        batch.commit().await()
    }

    override suspend fun renameConversation(
        userId: String,
        conversationId: String,
        newTitle: String
    ): Result<Unit> {
        val cleanTitle = newTitle.trim().take(120)
        if (cleanTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a non-empty conversation name."))
        }
        return runFirestoreWrite {
            conversationDoc(userId, conversationId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
    }

    override suspend fun updateConversationTool(
        userId: String,
        conversationId: String,
        tool: AiTool?
    ): Result<Unit> = runFirestoreWrite {
        conversationDoc(userId, conversationId)
            .update(
                mapOf(
                    "toolId" to tool?.id?.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    override suspend fun removeMessage(
        userId: String,
        conversationId: String,
        messageId: String
    ): Result<Unit> = runFirestoreWrite {
        messagesCollection(userId, conversationId)
            .document(messageId)
            .delete()
            .await()
    }

    override suspend fun clearConversationMessages(
        userId: String,
        conversationId: String,
        newTitle: String,
        replacementWelcome: ChatMessage?
    ): Result<Unit> = runFirestoreWrite {
        val existingDocs = messagesCollection(userId, conversationId).get().await().documents
        existingDocs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        val finalBatch = db.batch()
        val cleanTitle = newTitle.trim().take(120).ifBlank { "Smart Session" }
        finalBatch.update(
            conversationDoc(userId, conversationId),
            mapOf(
                "title" to cleanTitle,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (replacementWelcome != null) {
            val welcomeRef = messagesCollection(userId, conversationId).document(replacementWelcome.id)
            val welcomeDto = FirestoreMessageDto.fromChatMessage(
                userId = userId,
                conversationId = conversationId,
                message = replacementWelcome,
                sequenceIndex = 0L
            )
            finalBatch.set(welcomeRef, welcomeDto)
        }
        finalBatch.commit().await()
    }

    override suspend fun deleteConversation(
        userId: String,
        conversationId: String
    ): Result<Unit> = runFirestoreWrite {
        val messageDocs = messagesCollection(userId, conversationId).get().await().documents
        if (messageDocs.isNotEmpty()) {
            messageDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        conversationDoc(userId, conversationId).delete().await()
    }

    override suspend fun deleteAllConversations(userId: String): Result<Unit> = runFirestoreWrite {
        val convDocs = conversationsCollection(userId).get().await().documents
        for (convDoc in convDocs) {
            val msgDocs = convDoc.reference.collection("messages").get().await().documents
            msgDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convDoc.reference.delete().await()
        }
    }

    private suspend inline fun runFirestoreWrite(block: suspend () -> Unit): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e), e))
        }
    }
}
