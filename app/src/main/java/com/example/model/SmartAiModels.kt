package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ai.AiBackendMode
import com.example.ai.ClientUsageSnapshot
import com.example.ui.theme.ToolAppDevAccent
import com.example.ui.theme.ToolBusinessAccent
import com.example.ui.theme.ToolCodingAccent
import com.example.ui.theme.ToolDebuggingAccent
import com.example.ui.theme.ToolImageAccent
import com.example.ui.theme.ToolStudyAccent
import com.example.ui.theme.ToolWebsiteAccent
import com.example.ui.theme.ToolWritingAccent

enum class AiTool(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accentColor: Color,
    val inputPlaceholder: String,
    val starterPrompts: List<String>
) {
    CODING(
        id = "coding",
        title = "Coding",
        description = "Generate and explain code.",
        icon = Icons.Rounded.Code,
        accentColor = ToolCodingAccent,
        inputPlaceholder = "Ask for algorithms, functions, or code explanations…",
        starterPrompts = listOf(
            "Write a debounced search flow in Kotlin",
            "Explain async/await vs callbacks cleanly",
            "Generate a binary search helper with tests"
        )
    ),
    WEBSITE(
        id = "website",
        title = "Website",
        description = "Help build websites.",
        icon = Icons.Rounded.Language,
        accentColor = ToolWebsiteAccent,
        inputPlaceholder = "Describe a landing page, layout, or UI component…",
        starterPrompts = listOf(
            "Build a responsive SaaS hero section",
            "Create a dark pricing grid in CSS/HTML",
            "How do I optimize Core Web Vitals?"
        )
    ),
    APP_DEVELOPMENT(
        id = "app_development",
        title = "App Development",
        description = "Help develop mobile apps.",
        icon = Icons.Rounded.PhoneAndroid,
        accentColor = ToolAppDevAccent,
        inputPlaceholder = "Ask about Jetpack Compose, navigation, or mobile UX…",
        starterPrompts = listOf(
            "Design a Compose bottom sheet pattern",
            "Structure MVVM state with StateFlow",
            "Best practices for offline-first mobile apps"
        )
    ),
    IMAGE_UNDERSTANDING(
        id = "image_understanding",
        title = "Image Understanding",
        description = "Image upload interface and image analysis demo.",
        icon = Icons.Rounded.ImageSearch,
        accentColor = ToolImageAccent,
        inputPlaceholder = "Upload an image above or describe what to inspect…",
        starterPrompts = listOf(
            "Analyze colors, layout, and objects",
            "Extract UI improvement suggestions",
            "Summarize key details in this photo"
        )
    ),
    WRITING(
        id = "writing",
        title = "Writing",
        description = "Writing and content assistance.",
        icon = Icons.Rounded.EditNote,
        accentColor = ToolWritingAccent,
        inputPlaceholder = "Paste a draft, email, or topic to write about…",
        starterPrompts = listOf(
            "Polish a product launch announcement",
            "Write a concise executive follow-up email",
            "Rewrite this copy to sound more confident"
        )
    ),
    STUDY(
        id = "study",
        title = "Study",
        description = "Educational explanations and notes.",
        icon = Icons.Rounded.AutoStories,
        accentColor = ToolStudyAccent,
        inputPlaceholder = "Ask to simplify a concept or create study notes…",
        starterPrompts = listOf(
            "Explain neural networks like I'm new to CS",
            "Summarize key concepts of OAuth 2.0",
            "Create flashcards for Big-O notation"
        )
    ),
    BUSINESS(
        id = "business",
        title = "Business",
        description = "Business planning and ideas.",
        icon = Icons.Rounded.BusinessCenter,
        accentColor = ToolBusinessAccent,
        inputPlaceholder = "Explore go-to-market plans, pricing, or startup ideas…",
        starterPrompts = listOf(
            "Outline a 90-day SaaS launch roadmap",
            "Compare freemium vs usage-based pricing",
            "Draft a lean canvas for an AI study app"
        )
    ),
    DEBUGGING(
        id = "debugging",
        title = "Debugging",
        description = "Code error analysis and solutions.",
        icon = Icons.Rounded.BugReport,
        accentColor = ToolDebuggingAccent,
        inputPlaceholder = "Paste an error log, stack trace, or buggy snippet…",
        starterPrompts = listOf(
            "Fix NullPointerException in coroutine scope",
            "Why is my LazyColumn recomposing every frame?",
            "Resolve CORS error on local dev server"
        )
    )
}

sealed interface AttachedImage {
    val label: String

    data class PickedUri(
        val uriString: String,
        override val label: String
    ) : AttachedImage

    data class SampleAsset(
        override val label: String,
        val assetKey: String
    ) : AttachedImage
}

enum class MessageRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestampLabel: String,
    val tool: AiTool? = null,
    val attachedImage: AttachedImage? = null,
    val isError: Boolean = false,
    val retryPrompt: String? = null,
    val retryImage: AttachedImage? = null,
    val isSimulated: Boolean = true
)

data class ChatSession(
    val id: String,
    val title: String,
    val tool: AiTool?,
    val messages: List<ChatMessage>,
    val updatedLabel: String,
    val isDemoSeeded: Boolean = false
)

data class SmartAiUiState(
    val sessions: List<ChatSession> = emptyList(),
    val activeSessionId: String? = null,
    val selectedTool: AiTool? = null,
    val inputText: String = "",
    val pendingImage: AttachedImage? = null,
    val isGenerating: Boolean = false,
    val validationError: String? = null,
    val simulateErrorMode: Boolean = false,
    val fastResponseMode: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showToolSelectorSheet: Boolean = false,
    val copiedMessageId: String? = null,
    val userDisplayName: String = "Prototype User",
    val userEmail: String? = null,
    val isCloudSyncEnabled: Boolean = false,
    val isCloudLoading: Boolean = false,
    val isCloudMutating: Boolean = false,
    val cloudErrorMessage: String? = null,
    val cloudSuccessMessage: String? = null,
    val backendMode: AiBackendMode = AiBackendMode.LOCAL_ARCHITECTURE_ONLY,
    val usageSnapshot: ClientUsageSnapshot = ClientUsageSnapshot()
) {
    val activeSession: ChatSession?
        get() = sessions.firstOrNull { it.id == activeSessionId }

    val isHomeView: Boolean
        get() = activeSessionId == null
}

