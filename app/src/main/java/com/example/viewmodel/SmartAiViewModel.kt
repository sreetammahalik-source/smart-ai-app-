package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiGatewayResponse
import com.example.ai.AiGatewayService
import com.example.ai.AiInputValidator
import com.example.ai.SmartAiGatewayService
import com.example.data.ChatHistoryStorage
import com.example.data.CloudChatRepository
import com.example.data.InMemoryChatHistoryStorage
import com.example.data.MockAiResponder
import com.example.data.NoOpCloudChatRepository
import com.example.data.PersistedChatState
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.MessageRole
import com.example.model.SmartAiUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SmartAiViewModel(
    private val storage: ChatHistoryStorage = InMemoryChatHistoryStorage(),
    private val cloudRepository: CloudChatRepository = NoOpCloudChatRepository(),
    private val aiGatewayService: AiGatewayService = SmartAiGatewayService(backendUrl = ""),
    private val userId: String? = null,
    userDisplayName: String = "Prototype User",
    userEmail: String? = null
) : ViewModel() {

    private val isCloudMode: Boolean
        get() = !userId.isNullOrBlank() && cloudRepository.isEnabled

    private val _uiState: MutableStateFlow<SmartAiUiState>
    val uiState: StateFlow<SmartAiUiState>

    private var generationJob: Job? = null
    private var conversationsJob: Job? = null
    private var messagesJob: Job? = null
    private var observedMessagesSessionId: String? = null

    private val cloudSessionIds = mutableSetOf<String>()
    private val cachedMessagesBySessionId = mutableMapOf<String, List<ChatMessage>>()

    init {
        val loaded = storage.loadState()
        val initialState = if (isCloudMode) {
            SmartAiUiState(
                sessions = emptyList(),
                activeSessionId = null,
                selectedTool = null,
                simulateErrorMode = loaded?.simulateErrorMode ?: false,
                fastResponseMode = loaded?.fastResponseMode ?: false,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                isCloudSyncEnabled = true,
                isCloudLoading = true,
                backendMode = aiGatewayService.backendMode,
                usageSnapshot = aiGatewayService.currentUsageSnapshot()
            )
        } else if (loaded == null) {
            val seeded = MockAiResponder.createSeededDemoSessions()
            storage.saveState(
                PersistedChatState(
                    sessions = seeded,
                    activeSessionId = null,
                    simulateErrorMode = false,
                    fastResponseMode = false
                )
            )
            SmartAiUiState(
                sessions = seeded,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                isCloudSyncEnabled = false,
                backendMode = aiGatewayService.backendMode,
                usageSnapshot = aiGatewayService.currentUsageSnapshot()
            )
        } else {
            val restoredActive = loaded.activeSessionId?.let { activeId ->
                loaded.sessions.firstOrNull { it.id == activeId }
            }
            SmartAiUiState(
                sessions = loaded.sessions,
                activeSessionId = restoredActive?.id,
                selectedTool = restoredActive?.tool,
                simulateErrorMode = loaded.simulateErrorMode,
                fastResponseMode = loaded.fastResponseMode,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                isCloudSyncEnabled = false,
                backendMode = aiGatewayService.backendMode,
                usageSnapshot = aiGatewayService.currentUsageSnapshot()
            )
        }
        _uiState = MutableStateFlow(initialState)
        uiState = _uiState.asStateFlow()

        if (isCloudMode) {
            startObservingCloudConversations()
        }
    }

    private fun startObservingCloudConversations() {
        val uid = userId ?: return
        conversationsJob?.cancel()
        conversationsJob = viewModelScope.launch {
            cloudRepository.observeConversations(uid).collect { snapshot ->
                if (snapshot.errorMessage != null) {
                    _uiState.update {
                        it.copy(
                            isCloudLoading = false,
                            cloudErrorMessage = snapshot.errorMessage
                        )
                    }
                    return@collect
                }

                val incomingIds = snapshot.conversations.mapTo(mutableSetOf()) { it.id }
                cloudSessionIds.clear()
                cloudSessionIds.addAll(incomingIds)

                // Remove cached message lists for conversations that no longer exist
                cachedMessagesBySessionId.keys.retainAll(incomingIds)

                _uiState.update { state ->
                    val mergedCloud = snapshot.conversations.map { cloudSession ->
                        val existingMessages = cachedMessagesBySessionId[cloudSession.id]
                            ?: state.sessions.firstOrNull { it.id == cloudSession.id }?.messages
                            ?: emptyList()
                        cloudSession.copy(messages = existingMessages)
                    }

                    // Preserve an unsaved local draft session (e.g. opened tool welcome or mid-send optimistic create)
                    val localUnsavedDraft = state.sessions.firstOrNull { local ->
                        local.id == state.activeSessionId && local.id !in incomingIds
                    }
                    val finalSessions = if (localUnsavedDraft != null) {
                        listOf(localUnsavedDraft) + mergedCloud
                    } else {
                        mergedCloud
                    }

                    val activeStillExists = state.activeSessionId != null &&
                        finalSessions.any { it.id == state.activeSessionId }

                    state.copy(
                        sessions = finalSessions,
                        activeSessionId = if (activeStillExists) state.activeSessionId else null,
                        selectedTool = if (activeStillExists) {
                            finalSessions.firstOrNull { it.id == state.activeSessionId }?.tool ?: state.selectedTool
                        } else {
                            null
                        },
                        isCloudLoading = false
                    )
                }
            }
        }
    }

    private fun observeMessagesForSession(sessionId: String?) {
        if (!isCloudMode) return
        val uid = userId ?: return

        if (sessionId == null) {
            messagesJob?.cancel()
            messagesJob = null
            observedMessagesSessionId = null
            return
        }
        if (observedMessagesSessionId == sessionId && messagesJob?.isActive == true) {
            return
        }

        messagesJob?.cancel()
        observedMessagesSessionId = sessionId
        messagesJob = viewModelScope.launch {
            cloudRepository.observeMessages(uid, sessionId).collect { snapshot ->
                if (snapshot.errorMessage != null) {
                    _uiState.update {
                        it.copy(cloudErrorMessage = snapshot.errorMessage)
                    }
                    return@collect
                }

                if (snapshot.messages.isNotEmpty() || sessionId in cloudSessionIds) {
                    val existingLocal = _uiState.value.sessions.firstOrNull { it.id == sessionId }?.messages.orEmpty()
                    // Avoid wiping optimistic messages while a create/reply batch is still finalizing
                    val resolvedMessages = if (snapshot.messages.isEmpty() && existingLocal.isNotEmpty() && _uiState.value.isGenerating) {
                        existingLocal
                    } else {
                        snapshot.messages
                    }
                    cachedMessagesBySessionId[sessionId] = resolvedMessages
                    _uiState.update { state ->
                        state.copy(
                            sessions = state.sessions.map { session ->
                                if (session.id == sessionId) {
                                    session.copy(messages = resolvedMessages)
                                } else {
                                    session
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    fun updateInputText(text: String) {
        _uiState.update {
            it.copy(
                inputText = text,
                validationError = null
            )
        }
    }

    fun clearCloudMessages() {
        _uiState.update {
            it.copy(
                cloudErrorMessage = null,
                cloudSuccessMessage = null
            )
        }
    }

    fun selectToolAndOpenChat(tool: AiTool) {
        generationJob?.cancel()
        generationJob = null
        observeMessagesForSession(null)

        val sessionId = newId()
        val session = ChatSession(
            id = sessionId,
            title = "${tool.title} Session",
            tool = tool,
            updatedLabel = "Just now",
            isDemoSeeded = false,
            messages = listOf(buildWelcomeMessage(tool))
        )
        _uiState.update { state ->
            val cleanedHistory = pruneEmptyUserSessions(state.sessions)
            state.copy(
                sessions = listOf(session) + cleanedHistory,
                activeSessionId = sessionId,
                selectedTool = tool,
                isGenerating = false,
                validationError = null,
                showToolSelectorSheet = false
            )
        }
        persistLocalState()
    }

    fun switchToolInWorkspace(tool: AiTool?) {
        val activeId = _uiState.value.activeSessionId
        _uiState.update { state ->
            val updatedSessions = if (activeId != null) {
                state.sessions.map { session ->
                    if (session.id == activeId) {
                        session.copy(tool = tool)
                    } else {
                        session
                    }
                }
            } else {
                state.sessions
            }
            state.copy(
                selectedTool = tool,
                sessions = updatedSessions,
                showToolSelectorSheet = false,
                validationError = null
            )
        }
        persistLocalState()

        if (isCloudMode && activeId != null && activeId in cloudSessionIds) {
            val uid = userId ?: return
            viewModelScope.launch {
                val result = cloudRepository.updateConversationTool(uid, activeId, tool)
                result.onFailure { error ->
                    _uiState.update { it.copy(cloudErrorMessage = error.message) }
                }
            }
        }
    }

    fun clearCurrentChat() {
        val currentId = _uiState.value.activeSessionId ?: return
        generationJob?.cancel()
        generationJob = null

        val tool = _uiState.value.selectedTool ?: _uiState.value.activeSession?.tool
        val welcome = tool?.let { buildWelcomeMessage(it) }
        val newTitle = "${tool?.title ?: "Smart"} Session"

        _uiState.update { state ->
            val updatedSessions = state.sessions.map { session ->
                if (session.id == currentId) {
                    session.copy(
                        title = newTitle,
                        messages = listOfNotNull(welcome),
                        updatedLabel = "Just now",
                        isDemoSeeded = false
                    )
                } else {
                    session
                }
            }
            state.copy(
                sessions = updatedSessions,
                inputText = "",
                pendingImage = null,
                isGenerating = false,
                validationError = null
            )
        }
        persistLocalState()

        if (isCloudMode && currentId in cloudSessionIds) {
            val uid = userId ?: return
            cachedMessagesBySessionId[currentId] = listOfNotNull(welcome)
            viewModelScope.launch {
                _uiState.update { it.copy(isCloudMutating = true) }
                val result = cloudRepository.clearConversationMessages(
                    userId = uid,
                    conversationId = currentId,
                    newTitle = newTitle,
                    replacementWelcome = welcome
                )
                _uiState.update { state ->
                    state.copy(
                        isCloudMutating = false,
                        cloudSuccessMessage = if (result.isSuccess) "Conversation cleared" else null,
                        cloudErrorMessage = result.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    fun startNewChat() {
        generationJob?.cancel()
        generationJob = null
        observeMessagesForSession(null)
        _uiState.update { state ->
            state.copy(
                sessions = pruneEmptyUserSessions(state.sessions),
                activeSessionId = null,
                selectedTool = null,
                inputText = "",
                pendingImage = null,
                validationError = null,
                isGenerating = false
            )
        }
        persistLocalState()
    }

    fun openSession(sessionId: String) {
        generationJob?.cancel()
        generationJob = null
        _uiState.update { state ->
            val cleaned = pruneEmptyUserSessions(state.sessions, preserveId = sessionId)
            val target = cleaned.firstOrNull { it.id == sessionId } ?: return@update state
            state.copy(
                sessions = cleaned,
                activeSessionId = target.id,
                selectedTool = target.tool,
                validationError = null,
                pendingImage = null,
                isGenerating = false
            )
        }
        persistLocalState()
        if (isCloudMode && sessionId in cloudSessionIds) {
            observeMessagesForSession(sessionId)
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val cleanTitle = newTitle.trim().take(120)
        if (cleanTitle.isBlank()) {
            _uiState.update {
                it.copy(cloudErrorMessage = "Conversation title cannot be empty.")
            }
            return
        }

        val previousTitle = _uiState.value.sessions.firstOrNull { it.id == sessionId }?.title
        _uiState.update { state ->
            state.copy(
                sessions = state.sessions.map { session ->
                    if (session.id == sessionId) {
                        session.copy(title = cleanTitle, updatedLabel = "Just now")
                    } else {
                        session
                    }
                },
                cloudErrorMessage = null
            )
        }
        persistLocalState()

        if (isCloudMode && sessionId in cloudSessionIds) {
            val uid = userId ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isCloudMutating = true) }
                val result = cloudRepository.renameConversation(uid, sessionId, cleanTitle)
                result.onSuccess {
                    _uiState.update {
                        it.copy(
                            isCloudMutating = false,
                            cloudSuccessMessage = "Renamed to \"$cleanTitle\""
                        )
                    }
                }.onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isCloudMutating = false,
                            sessions = if (previousTitle != null) {
                                state.sessions.map { s ->
                                    if (s.id == sessionId) s.copy(title = previousTitle) else s
                                }
                            } else {
                                state.sessions
                            },
                            cloudErrorMessage = error.message ?: "Unable to rename conversation."
                        )
                    }
                }
            }
        } else {
            _uiState.update {
                it.copy(cloudSuccessMessage = "Renamed to \"$cleanTitle\"")
            }
        }
    }

    fun deleteSession(sessionId: String) {
        if (_uiState.value.activeSessionId == sessionId) {
            generationJob?.cancel()
            generationJob = null
            observeMessagesForSession(null)
        }
        cachedMessagesBySessionId.remove(sessionId)
        val wasPersisted = sessionId in cloudSessionIds

        _uiState.update { state ->
            val remaining = state.sessions.filterNot { it.id == sessionId }
            val wasActive = state.activeSessionId == sessionId
            state.copy(
                sessions = remaining,
                activeSessionId = if (wasActive) null else state.activeSessionId,
                selectedTool = if (wasActive) null else state.selectedTool,
                isGenerating = if (wasActive) false else state.isGenerating
            )
        }
        persistLocalState()

        if (isCloudMode && wasPersisted) {
            val uid = userId ?: return
            cloudSessionIds.remove(sessionId)
            viewModelScope.launch {
                _uiState.update { it.copy(isCloudMutating = true) }
                val result = cloudRepository.deleteConversation(uid, sessionId)
                _uiState.update { state ->
                    state.copy(
                        isCloudMutating = false,
                        cloudSuccessMessage = if (result.isSuccess) "Conversation deleted" else null,
                        cloudErrorMessage = result.exceptionOrNull()?.message
                    )
                }
            }
        } else {
            _uiState.update { it.copy(cloudSuccessMessage = "Conversation deleted") }
        }
    }

    fun clearAllHistory() {
        generationJob?.cancel()
        generationJob = null
        observeMessagesForSession(null)
        cachedMessagesBySessionId.clear()

        _uiState.update { state ->
            state.copy(
                sessions = emptyList(),
                activeSessionId = null,
                selectedTool = null,
                inputText = "",
                pendingImage = null,
                isGenerating = false,
                showSettingsSheet = false
            )
        }
        persistLocalState()

        if (isCloudMode) {
            val uid = userId ?: return
            cloudSessionIds.clear()
            viewModelScope.launch {
                _uiState.update { it.copy(isCloudMutating = true) }
                val result = cloudRepository.deleteAllConversations(uid)
                _uiState.update { state ->
                    state.copy(
                        isCloudMutating = false,
                        cloudSuccessMessage = if (result.isSuccess) "All cloud conversations deleted" else null,
                        cloudErrorMessage = result.exceptionOrNull()?.message
                    )
                }
            }
        }
    }

    fun attachPickedImage(uriString: String?, displayName: String?) {
        if (uriString.isNullOrBlank()) {
            return
        }
        val cleanName = displayName?.takeIf { it.isNotBlank() } ?: "Selected Photo"
        _uiState.update {
            it.copy(
                pendingImage = AttachedImage.PickedUri(uriString = uriString, label = cleanName),
                selectedTool = it.selectedTool ?: AiTool.IMAGE_UNDERSTANDING,
                validationError = null
            )
        }
    }

    fun attachSampleDemoImage() {
        _uiState.update {
            it.copy(
                pendingImage = AttachedImage.SampleAsset(
                    label = "Demo Developer Workspace",
                    assetKey = "img_sample_workspace"
                ),
                selectedTool = AiTool.IMAGE_UNDERSTANDING,
                validationError = null
            )
        }
    }

    fun clearPendingImage() {
        _uiState.update { it.copy(pendingImage = null) }
    }

    fun dismissValidationError() {
        _uiState.update { it.copy(validationError = null) }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun setToolSelectorVisible(visible: Boolean) {
        _uiState.update { it.copy(showToolSelectorSheet = visible) }
    }

    fun toggleSimulateErrorMode(enabled: Boolean) {
        _uiState.update { it.copy(simulateErrorMode = enabled) }
        persistLocalState()
    }

    fun toggleFastResponseMode(enabled: Boolean) {
        _uiState.update { it.copy(fastResponseMode = enabled) }
        persistLocalState()
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        val activeId = _uiState.value.activeSessionId
        var cancelledMessage: ChatMessage? = null
        var nextIndex = 0L

        _uiState.update { state ->
            val updatedSessions = if (activeId != null) {
                state.sessions.map { session ->
                    if (session.id == activeId) {
                        val msg = ChatMessage(
                            id = newId(),
                            role = MessageRole.ASSISTANT,
                            text = "Simulated generation was cancelled. You can edit your prompt or send a new message anytime.",
                            timestampLabel = currentTimeLabel(),
                            tool = state.selectedTool,
                            isSimulated = true
                        )
                        cancelledMessage = msg
                        nextIndex = session.messages.size.toLong()
                        session.copy(messages = session.messages + msg)
                    } else {
                        session
                    }
                }
            } else {
                state.sessions
            }
            state.copy(
                sessions = updatedSessions,
                isGenerating = false
            )
        }
        persistLocalState()

        val msg = cancelledMessage
        if (isCloudMode && activeId != null && msg != null && activeId in cloudSessionIds) {
            val uid = userId ?: return
            cachedMessagesBySessionId[activeId] = _uiState.value.sessions
                .firstOrNull { it.id == activeId }?.messages.orEmpty()
            viewModelScope.launch {
                cloudRepository.appendMessage(
                    userId = uid,
                    conversationId = activeId,
                    newTitle = null,
                    tool = _uiState.value.selectedTool,
                    message = msg,
                    sequenceIndex = nextIndex
                ).onFailure { error ->
                    _uiState.update { it.copy(cloudErrorMessage = error.message) }
                }
            }
        }
    }

    fun markMessageCopied(messageId: String) {
        _uiState.update { it.copy(copiedMessageId = messageId) }
        viewModelScope.launch {
            delay(2000L)
            _uiState.update { current ->
                if (current.copiedMessageId == messageId) current.copy(copiedMessageId = null) else current
            }
        }
    }

    fun sendMessage(overridePrompt: String? = null) {
        val snapshot = _uiState.value
        if (snapshot.isGenerating) return

        val rawPrompt = (overridePrompt ?: snapshot.inputText).trim()
        val attachedImage = snapshot.pendingImage

        if (rawPrompt.isEmpty() && attachedImage == null) {
            _uiState.update {
                it.copy(validationError = "Please enter a message or attach an image before sending.")
            }
            return
        }

        val effectivePrompt = if (rawPrompt.isEmpty() && attachedImage != null) {
            "Analyze this attached image and describe key details."
        } else {
            when (val validation = AiInputValidator.validatePrompt(rawPrompt)) {
                is AiInputValidator.Result.Invalid -> {
                    _uiState.update { it.copy(validationError = validation.errorMessage) }
                    return
                }
                is AiInputValidator.Result.Valid -> validation.sanitizedPrompt
            }
        }

        val activeTool = snapshot.selectedTool
            ?: if (attachedImage != null) AiTool.IMAGE_UNDERSTANDING else null

        val userMessage = ChatMessage(
            id = newId(),
            role = MessageRole.USER,
            text = effectivePrompt,
            timestampLabel = currentTimeLabel(),
            tool = activeTool,
            attachedImage = attachedImage,
            isSimulated = false
        )

        val targetSessionId = snapshot.activeSessionId ?: newId()
        val sessionTitle = deriveTitle(effectivePrompt, activeTool)
        var turnNumber = 1
        var userSequenceIndex = 0L
        var initialBatchMessages: List<ChatMessage> = listOf(userMessage)
        var titleForAppend: String? = null

        _uiState.update { state ->
            val existing = state.sessions.firstOrNull { it.id == targetSessionId }
            val updatedSessions = if (existing == null) {
                val created = ChatSession(
                    id = targetSessionId,
                    title = sessionTitle,
                    tool = activeTool,
                    messages = listOf(userMessage),
                    updatedLabel = "Just now",
                    isDemoSeeded = false
                )
                initialBatchMessages = created.messages
                userSequenceIndex = 0L
                listOf(created) + pruneEmptyUserSessions(state.sessions)
            } else {
                turnNumber = existing.messages.count { it.role == MessageRole.USER } + 1
                val updatedTitle = if (existing.messages.none { it.role == MessageRole.USER }) {
                    titleForAppend = sessionTitle
                    sessionTitle
                } else {
                    existing.title
                }
                val newMessages = existing.messages + userMessage
                initialBatchMessages = newMessages
                userSequenceIndex = existing.messages.size.toLong()
                state.sessions.map { s ->
                    if (s.id == targetSessionId) {
                        s.copy(
                            title = updatedTitle,
                            tool = activeTool ?: s.tool,
                            messages = newMessages,
                            updatedLabel = "Just now"
                        )
                    } else {
                        s
                    }
                }
            }
            state.copy(
                sessions = updatedSessions,
                activeSessionId = targetSessionId,
                selectedTool = activeTool,
                inputText = if (overridePrompt == null) "" else state.inputText,
                pendingImage = null,
                isGenerating = true,
                validationError = null
            )
        }
        persistLocalState()

        if (isCloudMode) {
            val uid = userId!!
            val updatedMessages = _uiState.value.sessions.firstOrNull { it.id == targetSessionId }?.messages.orEmpty()
            cachedMessagesBySessionId[targetSessionId] = updatedMessages
            val needsCreate = targetSessionId !in cloudSessionIds
            if (needsCreate) {
                cloudSessionIds.add(targetSessionId)
            }
            viewModelScope.launch {
                val result = if (needsCreate) {
                    val createdTitle = _uiState.value.sessions
                        .firstOrNull { it.id == targetSessionId }?.title ?: sessionTitle
                    cloudRepository.createConversationWithMessages(
                        userId = uid,
                        conversationId = targetSessionId,
                        title = createdTitle,
                        tool = activeTool,
                        demoSeeded = false,
                        initialMessages = initialBatchMessages
                    )
                } else {
                    cloudRepository.appendMessage(
                        userId = uid,
                        conversationId = targetSessionId,
                        newTitle = titleForAppend,
                        tool = activeTool,
                        message = userMessage,
                        sequenceIndex = userSequenceIndex
                    )
                }
                result.onFailure { error ->
                    _uiState.update { it.copy(cloudErrorMessage = error.message) }
                }
                observeMessagesForSession(targetSessionId)
            }
        }

        generateSimulatedReply(
            sessionId = targetSessionId,
            prompt = effectivePrompt,
            tool = activeTool,
            attachedImage = attachedImage,
            turnNumber = turnNumber
        )
    }

    fun retryFailedMessage(errorMessage: ChatMessage) {
        val snapshot = _uiState.value
        val sessionId = snapshot.activeSessionId ?: return
        val promptToRetry = errorMessage.retryPrompt ?: return

        _uiState.update { state ->
            val updatedSessions = state.sessions.map { session ->
                if (session.id == sessionId) {
                    session.copy(messages = session.messages.filterNot { it.id == errorMessage.id })
                } else {
                    session
                }
            }
            state.copy(
                sessions = updatedSessions,
                isGenerating = true,
                validationError = null
            )
        }
        persistLocalState()

        if (isCloudMode && sessionId in cloudSessionIds) {
            val uid = userId ?: return
            cachedMessagesBySessionId[sessionId] = _uiState.value.sessions
                .firstOrNull { it.id == sessionId }?.messages.orEmpty()
            viewModelScope.launch {
                cloudRepository.removeMessage(uid, sessionId, errorMessage.id).onFailure { error ->
                    _uiState.update { it.copy(cloudErrorMessage = error.message) }
                }
            }
        }

        val turnNumber = snapshot.activeSession?.messages?.count { it.role == MessageRole.USER }?.coerceAtLeast(1) ?: 1
        generateSimulatedReply(
            sessionId = sessionId,
            prompt = promptToRetry,
            tool = errorMessage.tool ?: snapshot.selectedTool,
            attachedImage = errorMessage.retryImage,
            turnNumber = turnNumber,
            bypassErrorToggle = true
        )
    }

    private fun generateSimulatedReply(
        sessionId: String,
        prompt: String,
        tool: AiTool?,
        attachedImage: AttachedImage?,
        turnNumber: Int,
        bypassErrorToggle: Boolean = false
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val shouldSimulateError = !bypassErrorToggle && (
                _uiState.value.simulateErrorMode ||
                    prompt.equals("/error", ignoreCase = true) ||
                    prompt.contains("simulate error", ignoreCase = true)
                )

            val historySnapshot = _uiState.value.sessions
                .firstOrNull { it.id == sessionId }
                ?.messages
                .orEmpty()
                .dropLast(1)

            val gatewayResponse = aiGatewayService.sendChatRequest(
                tool = tool,
                prompt = prompt,
                history = historySnapshot,
                attachedImage = attachedImage,
                turnNumber = turnNumber,
                simulateError = shouldSimulateError,
                fastMode = _uiState.value.fastResponseMode
            )

            val replyMessage = when (gatewayResponse) {
                is AiGatewayResponse.Success -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.replyText,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = false,
                    isSimulated = gatewayResponse.isSimulated
                )
                is AiGatewayResponse.RateLimited -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
                is AiGatewayResponse.Timeout -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
                is AiGatewayResponse.ServiceUnavailable -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
                is AiGatewayResponse.Unauthorized -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
                is AiGatewayResponse.ValidationError -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
                is AiGatewayResponse.Failed -> ChatMessage(
                    id = newId(),
                    role = MessageRole.ASSISTANT,
                    text = gatewayResponse.message,
                    timestampLabel = currentTimeLabel(),
                    tool = tool,
                    isError = true,
                    retryPrompt = prompt,
                    retryImage = attachedImage,
                    isSimulated = true
                )
            }

            var replyIndex = 0L
            _uiState.update { state ->
                val updatedSessions = state.sessions.map { session ->
                    if (session.id == sessionId) {
                        replyIndex = session.messages.size.toLong()
                        session.copy(
                            messages = session.messages + replyMessage,
                            updatedLabel = "Just now"
                        )
                    } else {
                        session
                    }
                }
                state.copy(
                    sessions = updatedSessions,
                    isGenerating = false,
                    usageSnapshot = aiGatewayService.currentUsageSnapshot()
                )
            }
            persistLocalState()

            if (isCloudMode && sessionId in cloudSessionIds) {
                val uid = userId!!
                cachedMessagesBySessionId[sessionId] = _uiState.value.sessions
                    .firstOrNull { it.id == sessionId }?.messages.orEmpty()
                cloudRepository.appendMessage(
                    userId = uid,
                    conversationId = sessionId,
                    newTitle = null,
                    tool = tool,
                    message = replyMessage,
                    sequenceIndex = replyIndex
                ).onFailure { error ->
                    _uiState.update { it.copy(cloudErrorMessage = error.message) }
                }
            }

            generationJob = null
        }
    }

    private fun buildWelcomeMessage(tool: AiTool): ChatMessage {
        val initialGreeting = when (tool) {
            AiTool.IMAGE_UNDERSTANDING ->
                "Welcome to **Image Understanding** mode! Upload a photo using the Android Photo Picker or load the built-in workspace demo image below to preview simulated visual analysis."
            else ->
                "**${tool.title}** mode active. ${tool.description} Pick a starter prompt below or type your message."
        }
        return ChatMessage(
            id = newId(),
            role = MessageRole.ASSISTANT,
            text = initialGreeting,
            timestampLabel = currentTimeLabel(),
            tool = tool,
            isSimulated = true
        )
    }

    private fun persistLocalState() {
        val current = _uiState.value
        if (isCloudMode) {
            // In cloud mode, persist only non-sensitive UI preferences locally; user chats stay isolated in Firestore
            val existing = storage.loadState()
            storage.saveState(
                PersistedChatState(
                    sessions = existing?.sessions ?: emptyList(),
                    activeSessionId = existing?.activeSessionId,
                    simulateErrorMode = current.simulateErrorMode,
                    fastResponseMode = current.fastResponseMode
                )
            )
            return
        }

        val persistedSessions = pruneEmptyUserSessions(
            sessions = current.sessions,
            preserveId = current.activeSessionId
        )
        storage.saveState(
            PersistedChatState(
                sessions = persistedSessions,
                activeSessionId = current.activeSessionId,
                simulateErrorMode = current.simulateErrorMode,
                fastResponseMode = current.fastResponseMode
            )
        )
    }

    private fun pruneEmptyUserSessions(
        sessions: List<ChatSession>,
        preserveId: String? = null
    ): List<ChatSession> =
        sessions.filter { session ->
            session.id == preserveId ||
                session.isDemoSeeded ||
                session.id in cloudSessionIds ||
                session.messages.any { it.role == MessageRole.USER }
        }

    private fun deriveTitle(prompt: String, tool: AiTool?): String {
        val cleaned = prompt.replace("\n", " ").trim()
        return when {
            cleaned.length <= 34 -> cleaned
            else -> cleaned.take(31).trimEnd() + "…"
        }.ifBlank { "${tool?.title ?: "Smart"} Chat" }
    }

    private fun currentTimeLabel(): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        fun provideFactory(
            storage: ChatHistoryStorage,
            cloudRepository: CloudChatRepository = NoOpCloudChatRepository(),
            aiGatewayService: AiGatewayService = SmartAiGatewayService(backendUrl = ""),
            userId: String? = null,
            userDisplayName: String = "Prototype User",
            userEmail: String? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SmartAiViewModel(
                        storage = storage,
                        cloudRepository = cloudRepository,
                        aiGatewayService = aiGatewayService,
                        userId = userId,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail
                    ) as T
                }
            }
    }
}
