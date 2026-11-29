package com.example

import com.example.data.InMemoryChatHistoryStorage
import com.example.model.AiTool
import com.example.model.MessageRole
import com.example.viewmodel.SmartAiViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SmartAiViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selecting any of the 8 tools opens a chat workspace`() {
        val viewModel = SmartAiViewModel()
        assertTrue(viewModel.uiState.value.isHomeView)
        assertEquals(8, AiTool.entries.size)

        viewModel.selectToolAndOpenChat(AiTool.CODING)
        val state = viewModel.uiState.value
        assertFalse(state.isHomeView)
        assertEquals(AiTool.CODING, state.selectedTool)
        assertNotNull(state.activeSession)
        assertEquals(1, state.activeSession?.messages?.size)
    }

    @Test
    fun `empty send sets friendly validation error`() {
        val viewModel = SmartAiViewModel()
        viewModel.sendMessage()
        assertNotNull(viewModel.uiState.value.validationError)
        assertTrue(viewModel.uiState.value.isHomeView)
    }

    @Test
    fun `sending message appends user message and simulated assistant reply`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.selectToolAndOpenChat(AiTool.DEBUGGING)
        viewModel.updateInputText("Why is LazyColumn recomposing?")
        viewModel.sendMessage()

        assertTrue(viewModel.uiState.value.isGenerating)
        advanceTimeBy(500)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isGenerating)
        val messages = state.activeSession?.messages.orEmpty()
        assertEquals(3, messages.size)
        assertEquals(MessageRole.USER, messages[1].role)
        assertEquals(MessageRole.ASSISTANT, messages[2].role)
        assertTrue(messages[2].isSimulated)
        assertFalse(messages[2].isError)
    }

    @Test
    fun `error simulation creates friendly retryable error and retry succeeds`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.toggleSimulateErrorMode(true)
        viewModel.updateInputText("Explain OAuth 2.0")
        viewModel.sendMessage()

        advanceUntilIdle()
        val errorMsg = viewModel.uiState.value.activeSession?.messages?.lastOrNull()
        assertNotNull(errorMsg)
        assertTrue(errorMsg!!.isError)

        viewModel.retryFailedMessage(errorMsg)
        advanceUntilIdle()
        val recoveredMsg = viewModel.uiState.value.activeSession?.messages?.lastOrNull()
        assertNotNull(recoveredMsg)
        assertFalse(recoveredMsg!!.isError)
    }

    @Test
    fun `new chat returns to home while keeping conversation in history`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        val initialCount = viewModel.uiState.value.sessions.size

        viewModel.updateInputText("Outline a startup idea")
        viewModel.sendMessage()
        advanceUntilIdle()

        val sessionId = viewModel.uiState.value.activeSessionId
        assertNotNull(sessionId)
        assertEquals(initialCount + 1, viewModel.uiState.value.sessions.size)

        viewModel.startNewChat()
        assertTrue(viewModel.uiState.value.isHomeView)
        assertNull(viewModel.uiState.value.activeSessionId)
        assertEquals(initialCount + 1, viewModel.uiState.value.sessions.size)
    }

    @Test
    fun `attaching demo image switches to image understanding and responds`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.attachSampleDemoImage()
        viewModel.sendMessage()

        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(AiTool.IMAGE_UNDERSTANDING, state.selectedTool)
        val reply = state.activeSession?.messages?.lastOrNull()
        assertNotNull(reply)
        assertTrue(reply!!.text.contains("Simulated Image Analysis Demo"))
    }

    @Test
    fun `cancelling active generation stops loading and keeps session responsive`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.selectToolAndOpenChat(AiTool.WRITING)
        viewModel.updateInputText("Draft a launch post")
        viewModel.sendMessage()

        assertTrue(viewModel.uiState.value.isGenerating)
        viewModel.cancelGeneration()

        val state = viewModel.uiState.value
        assertFalse(state.isGenerating)
        val lastMessage = state.activeSession?.messages?.lastOrNull()
        assertNotNull(lastMessage)
        assertTrue(lastMessage!!.text.contains("cancelled"))
    }

    @Test
    fun `switching between tools without sending messages prunes empty sessions`() {
        val viewModel = SmartAiViewModel()
        val initialCount = viewModel.uiState.value.sessions.size

        viewModel.selectToolAndOpenChat(AiTool.CODING)
        assertEquals(initialCount + 1, viewModel.uiState.value.sessions.size)

        viewModel.selectToolAndOpenChat(AiTool.STUDY)
        assertEquals(initialCount + 1, viewModel.uiState.value.sessions.size)

        viewModel.startNewChat()
        assertEquals(initialCount, viewModel.uiState.value.sessions.size)
    }

    @Test
    fun `multi-turn conversation includes follow-up turn indicator`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.selectToolAndOpenChat(AiTool.STUDY)

        viewModel.updateInputText("Explain OAuth 2.0")
        viewModel.sendMessage()
        advanceUntilIdle()

        viewModel.updateInputText("Now give me flashcards for Big-O")
        viewModel.sendMessage()
        advanceUntilIdle()

        val reply = viewModel.uiState.value.activeSession?.messages?.lastOrNull()
        assertNotNull(reply)
        assertTrue(reply!!.text.contains("Turn #2"))
    }

    @Test
    fun `clearCurrentChat resets messages and title while preserving tool mode`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.selectToolAndOpenChat(AiTool.WEBSITE)
        viewModel.updateInputText("Build a responsive SaaS hero section")
        viewModel.sendMessage()
        advanceUntilIdle()

        assertEquals("Build a responsive SaaS hero se…", viewModel.uiState.value.activeSession?.title)
        assertEquals(3, viewModel.uiState.value.activeSession?.messages?.size)

        viewModel.clearCurrentChat()
        val cleared = viewModel.uiState.value.activeSession
        assertNotNull(cleared)
        assertEquals("Website Session", cleared!!.title)
        assertEquals(1, cleared.messages.size)
        assertEquals(AiTool.WEBSITE, viewModel.uiState.value.selectedTool)
    }

    @Test
    fun `chat history and active session persist across viewModel recreations`() = runTest {
        val sharedStorage = InMemoryChatHistoryStorage()
        val firstVm = SmartAiViewModel(sharedStorage)
        firstVm.toggleFastResponseMode(true)
        firstVm.selectToolAndOpenChat(AiTool.BUSINESS)
        firstVm.updateInputText("Compare freemium vs usage pricing")
        firstVm.sendMessage()
        advanceUntilIdle()

        val savedId = firstVm.uiState.value.activeSessionId
        assertNotNull(savedId)

        // Simulate app restart with a brand new ViewModel backed by the same local storage
        val restoredVm = SmartAiViewModel(sharedStorage)
        assertEquals(savedId, restoredVm.uiState.value.activeSessionId)
        assertEquals("Compare freemium vs usage pricing", restoredVm.uiState.value.activeSession?.title)
        assertEquals(3, restoredVm.uiState.value.activeSession?.messages?.size)
        assertEquals(AiTool.BUSINESS, restoredVm.uiState.value.selectedTool)
        assertTrue(restoredVm.uiState.value.fastResponseMode)
    }

    @Test
    fun `renameSession updates title and rejects empty names`() = runTest {
        val viewModel = SmartAiViewModel()
        viewModel.toggleFastResponseMode(true)
        viewModel.selectToolAndOpenChat(AiTool.CODING)
        viewModel.updateInputText("Write binary search")
        viewModel.sendMessage()
        advanceUntilIdle()

        val sessionId = viewModel.uiState.value.activeSessionId!!
        viewModel.renameSession(sessionId, "Binary Search Notes")
        assertEquals("Binary Search Notes", viewModel.uiState.value.activeSession?.title)

        viewModel.renameSession(sessionId, "   ")
        assertEquals("Binary Search Notes", viewModel.uiState.value.activeSession?.title)
        assertNotNull(viewModel.uiState.value.cloudErrorMessage)
    }

    @Test
    fun `cloud mode isolates sessions per user and persists create, rename, and delete`() = runTest {
        val fakeCloud = FakeCloudChatRepository()
        val aliceVm = SmartAiViewModel(
            storage = InMemoryChatHistoryStorage(),
            cloudRepository = fakeCloud,
            userId = "alice_uid",
            userDisplayName = "Alice",
            userEmail = "alice@example.com"
        )
        aliceVm.toggleFastResponseMode(true)
        advanceUntilIdle()
        assertEquals(0, aliceVm.uiState.value.sessions.size)

        aliceVm.selectToolAndOpenChat(AiTool.STUDY)
        aliceVm.updateInputText("Summarize OAuth 2.0")
        aliceVm.sendMessage()
        advanceUntilIdle()

        val aliceSessionId = aliceVm.uiState.value.activeSessionId!!
        assertEquals(1, aliceVm.uiState.value.sessions.size)
        assertEquals(3, fakeCloud.messagesFor("alice_uid", aliceSessionId).size)

        aliceVm.renameSession(aliceSessionId, "OAuth Study Guide")
        advanceUntilIdle()
        assertEquals("OAuth Study Guide", aliceVm.uiState.value.activeSession?.title)

        // Different user must not see Alice's cloud sessions
        val bobVm = SmartAiViewModel(
            storage = InMemoryChatHistoryStorage(),
            cloudRepository = fakeCloud,
            userId = "bob_uid",
            userDisplayName = "Bob",
            userEmail = "bob@example.com"
        )
        advanceUntilIdle()
        assertEquals(0, bobVm.uiState.value.sessions.size)

        aliceVm.deleteSession(aliceSessionId)
        advanceUntilIdle()
        assertEquals(0, aliceVm.uiState.value.sessions.size)
        assertTrue(fakeCloud.messagesFor("alice_uid", aliceSessionId).isEmpty())
    }

    @Test
    fun `gateway routes all 8 tools, validates inputs, enforces rate limits, and handles backend failures`() = runTest {
        // 1. Validate all 8 tools route uniquely
        val routeIds = AiTool.entries.map {
            com.example.ai.AiToolRouter.resolveRoute(it, hasImageAttachment = false).routeId
        }.toSet()
        assertEquals(8, routeIds.size)

        // 2. Oversized prompt fails validation
        val oversized = "a".repeat(4001)
        assertTrue(
            com.example.ai.AiInputValidator.validatePrompt(oversized)
                is com.example.ai.AiInputValidator.Result.Invalid
        )

        // 3. Rate limiter blocks after max requests
        val tightLimiter = com.example.ai.ClientRateLimiter(
            windowMs = 60_000L,
            maxRequestsPerWindow = 2,
            dailyQuota = 5,
            nowMsProvider = { 1_000_000L }
        )
        assertTrue(tightLimiter.tryConsume() is com.example.ai.ClientRateLimiter.Decision.Allowed)
        assertTrue(tightLimiter.tryConsume() is com.example.ai.ClientRateLimiter.Decision.Allowed)
        assertTrue(tightLimiter.tryConsume() is com.example.ai.ClientRateLimiter.Decision.Blocked)

        // 4. Remote gateway forwards Firebase ID token (not API key) and handles 504 timeout & 200 success
        var capturedAuthHeader = ""
        val remoteGateway = com.example.ai.SmartAiGatewayService(
            backendUrl = "https://smart-ai.example.run.app",
            rateLimiter = com.example.ai.ClientRateLimiter(maxRequestsPerWindow = 10, dailyQuota = 50),
            idTokenProvider = { "firebase-id-token-123" },
            transport = { _, bearerToken, _ ->
                capturedAuthHeader = bearerToken
                com.example.ai.HttpTransportResult(
                    statusCode = 200,
                    body = """{"ok":true,"routeId":"route_coding","reply":"Secure backend reply","simulated":false}"""
                )
            }
        )
        val okRes = remoteGateway.sendChatRequest(
            tool = AiTool.CODING,
            prompt = "Explain coroutines",
            history = emptyList(),
            attachedImage = null,
            turnNumber = 1,
            simulateError = false,
            fastMode = true
        )
        assertEquals("firebase-id-token-123", capturedAuthHeader)
        assertTrue(okRes is com.example.ai.AiGatewayResponse.Success)
        assertEquals("Secure backend reply", (okRes as com.example.ai.AiGatewayResponse.Success).replyText)

        val timeoutGateway = com.example.ai.SmartAiGatewayService(
            backendUrl = "https://smart-ai.example.run.app",
            idTokenProvider = { "firebase-id-token-123" },
            transport = { _, _, _ -> throw java.net.SocketTimeoutException("timeout") }
        )
        val timeoutRes = timeoutGateway.sendChatRequest(
            tool = AiTool.DEBUGGING,
            prompt = "Fix crash",
            history = emptyList(),
            attachedImage = null,
            turnNumber = 1,
            simulateError = false,
            fastMode = true
        )
        assertTrue(timeoutRes is com.example.ai.AiGatewayResponse.Timeout)
    }
}

private class FakeCloudChatRepository : com.example.data.CloudChatRepository {
    override val isEnabled: Boolean = true

    private val conversationsByUser = mutableMapOf<String, kotlinx.coroutines.flow.MutableStateFlow<List<com.example.model.ChatSession>>>()
    private val messagesByKey = mutableMapOf<Pair<String, String>, kotlinx.coroutines.flow.MutableStateFlow<List<com.example.model.ChatMessage>>>()

    private fun convFlow(userId: String) =
        conversationsByUser.getOrPut(userId) { kotlinx.coroutines.flow.MutableStateFlow(emptyList()) }

    private fun msgFlow(userId: String, conversationId: String) =
        messagesByKey.getOrPut(userId to conversationId) { kotlinx.coroutines.flow.MutableStateFlow(emptyList()) }

    fun messagesFor(userId: String, conversationId: String): List<com.example.model.ChatMessage> =
        msgFlow(userId, conversationId).value

    override fun observeConversations(userId: String): kotlinx.coroutines.flow.Flow<com.example.data.CloudConversationsSnapshot> =
        kotlinx.coroutines.flow.flow {
            convFlow(userId).collect { list ->
                emit(com.example.data.CloudConversationsSnapshot(conversations = list, isLoading = false))
            }
        }

    override fun observeMessages(userId: String, conversationId: String): kotlinx.coroutines.flow.Flow<com.example.data.CloudMessagesSnapshot> =
        kotlinx.coroutines.flow.flow {
            msgFlow(userId, conversationId).collect { list ->
                emit(com.example.data.CloudMessagesSnapshot(conversationId = conversationId, messages = list, isLoading = false))
            }
        }

    override suspend fun createConversationWithMessages(
        userId: String,
        conversationId: String,
        title: String,
        tool: AiTool?,
        demoSeeded: Boolean,
        initialMessages: List<com.example.model.ChatMessage>
    ): Result<Unit> {
        val created = com.example.model.ChatSession(
            id = conversationId,
            title = title,
            tool = tool,
            messages = emptyList(),
            updatedLabel = "Just now",
            isDemoSeeded = demoSeeded
        )
        convFlow(userId).value = listOf(created) + convFlow(userId).value
        msgFlow(userId, conversationId).value = initialMessages
        return Result.success(Unit)
    }

    override suspend fun appendMessage(
        userId: String,
        conversationId: String,
        newTitle: String?,
        tool: AiTool?,
        message: com.example.model.ChatMessage,
        sequenceIndex: Long
    ): Result<Unit> {
        msgFlow(userId, conversationId).value = msgFlow(userId, conversationId).value + message
        if (newTitle != null || tool != null) {
            convFlow(userId).value = convFlow(userId).value.map {
                if (it.id == conversationId) it.copy(title = newTitle ?: it.title, tool = tool ?: it.tool) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun renameConversation(userId: String, conversationId: String, newTitle: String): Result<Unit> {
        convFlow(userId).value = convFlow(userId).value.map {
            if (it.id == conversationId) it.copy(title = newTitle) else it
        }
        return Result.success(Unit)
    }

    override suspend fun updateConversationTool(userId: String, conversationId: String, tool: AiTool?): Result<Unit> {
        convFlow(userId).value = convFlow(userId).value.map {
            if (it.id == conversationId) it.copy(tool = tool) else it
        }
        return Result.success(Unit)
    }

    override suspend fun removeMessage(userId: String, conversationId: String, messageId: String): Result<Unit> {
        msgFlow(userId, conversationId).value = msgFlow(userId, conversationId).value.filterNot { it.id == messageId }
        return Result.success(Unit)
    }

    override suspend fun clearConversationMessages(
        userId: String,
        conversationId: String,
        newTitle: String,
        replacementWelcome: com.example.model.ChatMessage?
    ): Result<Unit> {
        msgFlow(userId, conversationId).value = listOfNotNull(replacementWelcome)
        convFlow(userId).value = convFlow(userId).value.map {
            if (it.id == conversationId) it.copy(title = newTitle) else it
        }
        return Result.success(Unit)
    }

    override suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
        convFlow(userId).value = convFlow(userId).value.filterNot { it.id == conversationId }
        msgFlow(userId, conversationId).value = emptyList()
        return Result.success(Unit)
    }

    override suspend fun deleteAllConversations(userId: String): Result<Unit> {
        convFlow(userId).value.forEach { msgFlow(userId, it.id).value = emptyList() }
        convFlow(userId).value = emptyList()
        return Result.success(Unit)
    }
}

