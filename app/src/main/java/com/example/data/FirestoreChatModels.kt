package com.example.data

import androidx.annotation.Keep
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.MessageRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class FirestoreConversationDto(
    @DocumentId var id: String = "",
    var userId: String = "",
    var title: String = "",
    var toolId: String? = null,
    var demoSeeded: Boolean = false,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
) {
    fun toChatSession(existingMessages: List<ChatMessage> = emptyList()): ChatSession {
        val resolvedTool = toolId?.let { idValue ->
            AiTool.entries.firstOrNull { it.id == idValue }
        }
        return ChatSession(
            id = id,
            title = title.ifBlank { "${resolvedTool?.title ?: "Smart"} Chat" },
            tool = resolvedTool,
            messages = existingMessages,
            updatedLabel = formatTimestampLabel(updatedAt ?: createdAt),
            isDemoSeeded = demoSeeded
        )
    }

    private fun formatTimestampLabel(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        val elapsedMs = System.currentTimeMillis() - date.time
        return when {
            elapsedMs < 60_000L -> "Just now"
            elapsedMs < 3_600_000L -> "${(elapsedMs / 60_000L).coerceAtLeast(1L)}m ago"
            elapsedMs < 86_400_000L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreMessageDto(
    @DocumentId var id: String = "",
    var userId: String = "",
    var conversationId: String = "",
    var role: String = MessageRole.USER.name,
    var text: String = "",
    var timestampLabel: String = "",
    var toolId: String? = null,
    var attachedImageType: String? = null,
    var attachedImageValue: String? = null,
    var attachedImageLabel: String? = null,
    var errorReply: Boolean = false,
    var retryPrompt: String? = null,
    var simulatedReply: Boolean = true,
    var sequenceIndex: Long = 0L,
    @ServerTimestamp var createdAt: Timestamp? = null
) {
    fun toChatMessage(): ChatMessage {
        val resolvedRole = if (role == MessageRole.ASSISTANT.name) {
            MessageRole.ASSISTANT
        } else {
            MessageRole.USER
        }
        val resolvedTool = toolId?.let { idValue ->
            AiTool.entries.firstOrNull { it.id == idValue }
        }
        val resolvedImage: AttachedImage? = when (attachedImageType) {
            TYPE_PICKED_URI -> {
                val uri = attachedImageValue
                if (!uri.isNullOrBlank()) {
                    AttachedImage.PickedUri(
                        uriString = uri,
                        label = attachedImageLabel ?: "Selected Photo"
                    )
                } else {
                    null
                }
            }
            TYPE_SAMPLE_ASSET -> {
                val key = attachedImageValue
                if (!key.isNullOrBlank()) {
                    AttachedImage.SampleAsset(
                        label = attachedImageLabel ?: "Demo Workspace",
                        assetKey = key
                    )
                } else {
                    null
                }
            }
            else -> null
        }

        val safeTimeLabel = timestampLabel.ifBlank {
            createdAt?.toDate()?.let { date ->
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
            } ?: "Just now"
        }

        return ChatMessage(
            id = id,
            role = resolvedRole,
            text = text,
            timestampLabel = safeTimeLabel,
            tool = resolvedTool,
            attachedImage = resolvedImage,
            isError = errorReply,
            retryPrompt = retryPrompt,
            retryImage = if (errorReply) resolvedImage else null,
            isSimulated = simulatedReply
        )
    }

    companion object {
        const val TYPE_PICKED_URI = "picked_uri"
        const val TYPE_SAMPLE_ASSET = "sample_asset"

        fun fromChatMessage(
            userId: String,
            conversationId: String,
            message: ChatMessage,
            sequenceIndex: Long
        ): FirestoreMessageDto {
            val attachment = message.attachedImage ?: message.retryImage
            val (imgType, imgValue, imgLabel) = when (attachment) {
                is AttachedImage.PickedUri -> Triple(
                    TYPE_PICKED_URI,
                    attachment.uriString.take(1024),
                    attachment.label.take(200)
                )
                is AttachedImage.SampleAsset -> Triple(
                    TYPE_SAMPLE_ASSET,
                    attachment.assetKey.take(1024),
                    attachment.label.take(200)
                )
                null -> Triple(null, null, null)
            }

            return FirestoreMessageDto(
                id = message.id,
                userId = userId,
                conversationId = conversationId,
                role = message.role.name,
                text = message.text.take(20000).ifBlank { "(Empty)" },
                timestampLabel = message.timestampLabel.take(32).ifBlank {
                    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                },
                toolId = message.tool?.id?.take(40),
                attachedImageType = imgType,
                attachedImageValue = imgValue,
                attachedImageLabel = imgLabel,
                errorReply = message.isError,
                retryPrompt = message.retryPrompt?.take(4000),
                simulatedReply = message.isSimulated,
                sequenceIndex = sequenceIndex
            )
        }
    }
}
