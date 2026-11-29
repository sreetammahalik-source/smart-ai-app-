package com.example.data

import android.content.Context
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.MessageRole
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class PersistedChatState(
    val sessions: List<ChatSession>,
    val activeSessionId: String?,
    val simulateErrorMode: Boolean,
    val fastResponseMode: Boolean
)

interface ChatHistoryStorage {
    fun loadState(): PersistedChatState?
    fun saveState(state: PersistedChatState)
    fun clearAll()
}

class InMemoryChatHistoryStorage : ChatHistoryStorage {
    private var snapshot: PersistedChatState? = null

    override fun loadState(): PersistedChatState? = snapshot

    override fun saveState(state: PersistedChatState) {
        snapshot = state
    }

    override fun clearAll() {
        snapshot = PersistedChatState(
            sessions = emptyList(),
            activeSessionId = null,
            simulateErrorMode = false,
            fastResponseMode = false
        )
    }
}

class SharedPreferencesChatHistoryStorage(context: Context) : ChatHistoryStorage {

    private val prefs by lazy {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun loadState(): PersistedChatState? {
        val raw = runCatching { prefs.getString(KEY_STATE_JSON, null) }.getOrNull() ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val sessionsArray = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = buildList {
                for (i in 0 until sessionsArray.length()) {
                    val obj = sessionsArray.optJSONObject(i) ?: continue
                    runCatching { decodeSession(obj) }.getOrNull()?.let(::add)
                }
            }
            val activeSessionId = root.optString("activeSessionId", "").takeIf { it.isNotEmpty() }
            val simulateErrorMode = root.optBoolean("simulateErrorMode", false)
            val fastResponseMode = root.optBoolean("fastResponseMode", false)
            PersistedChatState(
                sessions = sessions,
                activeSessionId = activeSessionId,
                simulateErrorMode = simulateErrorMode,
                fastResponseMode = fastResponseMode
            )
        }.getOrNull()
    }

    override fun saveState(state: PersistedChatState) {
        runCatching {
            val root = JSONObject().apply {
                put("activeSessionId", state.activeSessionId ?: "")
                put("simulateErrorMode", state.simulateErrorMode)
                put("fastResponseMode", state.fastResponseMode)
                val sessionsArray = JSONArray()
                state.sessions.forEach { session ->
                    sessionsArray.put(encodeSession(session))
                }
                put("sessions", sessionsArray)
            }
            prefs.edit().putString(KEY_STATE_JSON, root.toString()).apply()
        }
    }

    override fun clearAll() {
        saveState(
            PersistedChatState(
                sessions = emptyList(),
                activeSessionId = null,
                simulateErrorMode = false,
                fastResponseMode = false
            )
        )
    }

    private fun encodeSession(session: ChatSession): JSONObject = JSONObject().apply {
        put("id", session.id)
        put("title", session.title)
        put("toolId", session.tool?.id ?: "")
        put("updatedLabel", session.updatedLabel)
        put("isDemoSeeded", session.isDemoSeeded)
        val messagesArray = JSONArray()
        session.messages.forEach { msg ->
            messagesArray.put(encodeMessage(msg))
        }
        put("messages", messagesArray)
    }

    private fun decodeSession(obj: JSONObject): ChatSession {
        val toolId = obj.optString("toolId", "").takeIf { it.isNotEmpty() }
        val tool = toolId?.let { id -> AiTool.entries.firstOrNull { it.id == id } }
        val msgArray = obj.optJSONArray("messages") ?: JSONArray()
        val messages = buildList {
            for (i in 0 until msgArray.length()) {
                val msgObj = msgArray.optJSONObject(i) ?: continue
                runCatching { decodeMessage(msgObj) }.getOrNull()?.let(::add)
            }
        }
        val sessionId = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
        return ChatSession(
            id = sessionId,
            title = obj.optString("title", "Smart Chat").ifBlank { "Smart Chat" },
            tool = tool,
            messages = messages,
            updatedLabel = obj.optString("updatedLabel", "Saved").ifBlank { "Saved" },
            isDemoSeeded = obj.optBoolean("isDemoSeeded", false)
        )
    }

    private fun encodeMessage(message: ChatMessage): JSONObject = JSONObject().apply {
        put("id", message.id)
        put("role", message.role.name)
        put("text", message.text)
        put("timestampLabel", message.timestampLabel)
        put("toolId", message.tool?.id ?: "")
        put("isError", message.isError)
        put("retryPrompt", message.retryPrompt ?: "")
        put("isSimulated", message.isSimulated)
        message.attachedImage?.let { put("attachedImage", encodeImage(it)) }
        message.retryImage?.let { put("retryImage", encodeImage(it)) }
    }

    private fun decodeMessage(obj: JSONObject): ChatMessage {
        val role = runCatching { MessageRole.valueOf(obj.optString("role", "ASSISTANT")) }
            .getOrDefault(MessageRole.ASSISTANT)
        val toolId = obj.optString("toolId", "").takeIf { it.isNotEmpty() }
        val tool = toolId?.let { id -> AiTool.entries.firstOrNull { it.id == id } }
        val attachedImage = obj.optJSONObject("attachedImage")?.let { decodeImage(it) }
        val retryImage = obj.optJSONObject("retryImage")?.let { decodeImage(it) }
        val messageId = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
        return ChatMessage(
            id = messageId,
            role = role,
            text = obj.optString("text", ""),
            timestampLabel = obj.optString("timestampLabel", ""),
            tool = tool,
            attachedImage = attachedImage,
            isError = obj.optBoolean("isError", false),
            retryPrompt = obj.optString("retryPrompt", "").takeIf { it.isNotEmpty() },
            retryImage = retryImage,
            isSimulated = obj.optBoolean("isSimulated", true)
        )
    }

    private fun encodeImage(image: AttachedImage): JSONObject = JSONObject().apply {
        when (image) {
            is AttachedImage.PickedUri -> {
                put("type", "picked")
                put("uriString", image.uriString)
                put("label", image.label)
            }
            is AttachedImage.SampleAsset -> {
                put("type", "sample")
                put("assetKey", image.assetKey)
                put("label", image.label)
            }
        }
    }

    private fun decodeImage(obj: JSONObject): AttachedImage? =
        when (obj.optString("type")) {
            "picked" -> {
                val uri = obj.optString("uriString", "")
                if (uri.isNotEmpty()) {
                    AttachedImage.PickedUri(uriString = uri, label = obj.optString("label", "Selected Photo"))
                } else {
                    null
                }
            }
            "sample" -> AttachedImage.SampleAsset(
                label = obj.optString("label", "Demo Developer Workspace"),
                assetKey = obj.optString("assetKey", "img_sample_workspace")
            )
            else -> null
        }

    companion object {
        private const val PREFS_NAME = "smart_ai_local_storage"
        private const val KEY_STATE_JSON = "chat_state_v1"
    }
}
