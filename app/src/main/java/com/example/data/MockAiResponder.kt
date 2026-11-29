package com.example.data

import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.MessageRole

object MockAiResponder {

    fun createSeededDemoSessions(): List<ChatSession> = listOf(
        ChatSession(
            id = "demo_coding",
            title = "Debounced Search in Kotlin",
            tool = AiTool.CODING,
            updatedLabel = "Demo • Today",
            isDemoSeeded = true,
            messages = listOf(
                ChatMessage(
                    id = "demo_c_1",
                    role = MessageRole.USER,
                    text = "Write a clean debounced search flow in Kotlin.",
                    timestampLabel = "10:14 AM",
                    tool = AiTool.CODING
                ),
                ChatMessage(
                    id = "demo_c_2",
                    role = MessageRole.ASSISTANT,
                    text = """
                        Here is a clean, lifecycle-safe debounced search pattern using Kotlin `StateFlow` operators:

                        ```kotlin
                        @OptIn(FlowPreview::class)
                        val searchResults = queryFlow
                            .debounce(300L)
                            .map { it.trim() }
                            .distinctUntilChanged()
                            .flatMapLatest { query ->
                                if (query.isEmpty()) flowOf(emptyList())
                                else repository.search(query)
                            }
                            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
                        ```

                        **Why this works well:**
                        - `debounce(300L)` avoids triggering work on every keystroke.
                        - `distinctUntilChanged()` skips duplicate consecutive queries.
                        - `flatMapLatest` cancels stale in-flight searches automatically.

                        _Prototype note: Simulated response generated locally without a live AI API._
                    """.trimIndent(),
                    timestampLabel = "10:14 AM",
                    tool = AiTool.CODING,
                    isSimulated = true
                )
            )
        ),
        ChatSession(
            id = "demo_website",
            title = "Responsive SaaS Hero Section",
            tool = AiTool.WEBSITE,
            updatedLabel = "Demo • Yesterday",
            isDemoSeeded = true,
            messages = listOf(
                ChatMessage(
                    id = "demo_w_1",
                    role = MessageRole.USER,
                    text = "Build a responsive dark hero section layout.",
                    timestampLabel = "Yesterday",
                    tool = AiTool.WEBSITE
                ),
                ChatMessage(
                    id = "demo_w_2",
                    role = MessageRole.ASSISTANT,
                    text = """
                        Here is a mobile-first CSS Grid & Flexbox hero block with subtle obsidian depth:

                        ```html
                        <section class="hero">
                          <span class="pill">Public Beta</span>
                          <h1>Ship smarter interfaces faster.</h1>
                          <p>Clean dark components built for speed and clarity.</p>
                          <div class="cta-row">
                            <button class="btn-primary">Get Started</button>
                            <button class="btn-ghost">Live Demo</button>
                          </div>
                        </section>
                        ```

                        - Keep the headline under 8 words for crisp mobile wrapping.
                        - Use `clamp(2rem, 5vw, 3.75rem)` for fluid responsive scaling.

                        _Prototype note: Simulated response generated locally without a live AI API._
                    """.trimIndent(),
                    timestampLabel = "Yesterday",
                    tool = AiTool.WEBSITE,
                    isSimulated = true
                )
            )
        ),
        ChatSession(
            id = "demo_business",
            title = "90-Day SaaS Launch Plan",
            tool = AiTool.BUSINESS,
            updatedLabel = "Demo • Nov 26",
            isDemoSeeded = true,
            messages = listOf(
                ChatMessage(
                    id = "demo_b_1",
                    role = MessageRole.USER,
                    text = "Outline a 90-day SaaS launch roadmap.",
                    timestampLabel = "Nov 26",
                    tool = AiTool.BUSINESS
                ),
                ChatMessage(
                    id = "demo_b_2",
                    role = MessageRole.ASSISTANT,
                    text = """
                        ### 90-Day Focused Launch Roadmap

                        **Days 1–30: Validation & Core Loop**
                        - Interview 12 target users and lock one painful workflow.
                        - Ship a lean interactive prototype to gather usability feedback.

                        **Days 31–60: Private Beta & Instrumentation**
                        - Onboard 25 design partners with weekly check-ins.
                        - Track activation rate and time-to-first-value.

                        **Days 61–90: Public Launch & Distribution**
                        - Publish 3 concrete case studies and a transparent pricing page.
                        - Launch onboarding emails tuned to drop-off points.

                        _Prototype note: Simulated response generated locally without a live AI API._
                    """.trimIndent(),
                    timestampLabel = "Nov 26",
                    tool = AiTool.BUSINESS,
                    isSimulated = true
                )
            )
        )
    )

    fun generateReply(
        prompt: String,
        tool: AiTool?,
        attachedImage: AttachedImage?,
        turnNumber: Int = 1
    ): String {
        val cleanPrompt = prompt.trim()
        val lower = cleanPrompt.lowercase()
        val followUpPrefix = if (turnNumber > 1) {
            "_Follow-up (Turn #$turnNumber) in ${tool?.title ?: "General"} mode:_\n\n"
        } else {
            ""
        }

        if (attachedImage != null || tool == AiTool.IMAGE_UNDERSTANDING) {
            return followUpPrefix + buildImageUnderstandingReply(cleanPrompt, lower, attachedImage)
        }

        val body = when (tool) {
            AiTool.CODING -> buildCodingReply(cleanPrompt, lower)
            AiTool.WEBSITE -> buildWebsiteReply(cleanPrompt, lower)
            AiTool.APP_DEVELOPMENT -> buildAppDevReply(cleanPrompt, lower)
            AiTool.WRITING -> buildWritingReply(cleanPrompt, lower)
            AiTool.STUDY -> buildStudyReply(cleanPrompt, lower)
            AiTool.BUSINESS -> buildBusinessReply(cleanPrompt, lower)
            AiTool.DEBUGGING -> buildDebuggingReply(cleanPrompt, lower)
            null -> buildGeneralReply(cleanPrompt)
            AiTool.IMAGE_UNDERSTANDING -> buildImageUnderstandingReply(cleanPrompt, lower, attachedImage)
        }
        return followUpPrefix + body
    }

    private fun buildCodingReply(prompt: String, lower: String): String {
        return when {
            lower.contains("binary") || lower.contains("search") && !lower.contains("debounce") -> """
                ### Binary Search Helper (Kotlin)
                Iterative, overflow-safe implementation for **"$prompt"**:

                ```kotlin
                fun binarySearchIndex(sorted: IntArray, target: Int): Int {
                    var low = 0
                    var high = sorted.lastIndex
                    while (low <= high) {
                        val mid = low + (high - low) / 2
                        when {
                            sorted[mid] == target -> return mid
                            sorted[mid] < target -> low = mid + 1
                            else -> high = mid - 1
                        }
                    }
                    return -1
                }
                ```

                - **Time Complexity:** `O(log n)`
                - **Space Complexity:** `O(1)`
                - **Safety:** `low + (high - low) / 2` prevents integer overflow on large ranges.

                _Simulated prototype output — verify and adapt for production._
            """.trimIndent()

            lower.contains("async") || lower.contains("callback") || lower.contains("coroutine") -> """
                ### Async/Await vs Callbacks
                Comparing both patterns for **"$prompt"**:

                ```kotlin
                // Structured concurrency avoids nested callback pyramids
                suspend fun loadProfile(userId: String): Profile = coroutineScope {
                    val user = async { api.fetchUser(userId) }
                    val stats = async { api.fetchStats(userId) }
                    Profile(user.await(), stats.await())
                }
                ```

                - **Readability:** Sequential control flow (`try/catch`, loops) replaces nested closures.
                - **Cancellation:** Structured scopes automatically cancel child tasks when a screen closes.

                _Simulated prototype output — no live AI model was queried._
            """.trimIndent()

            else -> """
                ### Coding Prototype Solution
                Modular Kotlin pattern for **"$prompt"**:

                ```kotlin
                sealed interface ResultState<out T> {
                    data object Loading : ResultState<Nothing>
                    data class Success<T>(val data: T) : ResultState<T>
                    data class Error(val message: String) : ResultState<Nothing>
                }

                suspend fun <T> safeCall(block: suspend () -> T): ResultState<T> =
                    try {
                        ResultState.Success(block())
                    } catch (ex: Exception) {
                        ResultState.Error(ex.message ?: "Unexpected error")
                    }
                ```

                - **Explicit States:** `ResultState` prevents ambiguous null states in UI layers.
                - **Testable:** Keep pure logic isolated so JVM unit tests run instantaneously.

                _Simulated prototype output — no live AI model was queried._
            """.trimIndent()
        }
    }

    private fun buildWebsiteReply(prompt: String, lower: String): String {
        return when {
            lower.contains("vital") || lower.contains("speed") || lower.contains("seo") -> """
                ### Core Web Vitals Optimization
                Practical speed checklist for **"$prompt"**:

                - **LCP (< 2.5s):** Preload your primary hero image and inline critical above-the-fold CSS.
                - **INP (< 200ms):** Break up long JavaScript tasks and defer non-essential analytics.
                - **CLS (< 0.1):** Always specify explicit `width`/`height` or `aspect-ratio` on media slots.

                ```html
                <img src="hero.webp" width="1200" height="675" fetchpriority="high" alt="Hero" />
                ```

                _Simulated prototype output — frontend web guidance preview._
            """.trimIndent()

            lower.contains("pricing") -> """
                ### Dark SaaS Pricing Grid
                Responsive 3-column mobile-first layout for **"$prompt"**:

                ```css
                .pricing-grid {
                  display: grid;
                  grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
                  gap: 1.25rem;
                }
                .plan-featured {
                  background: linear-gradient(160deg, #1a1e2e, #121420);
                  border: 1px solid #7c6bff;
                  border-radius: 18px;
                }
                ```

                - Highlight one recommended tier with an electric indigo border and clear CTA contrast.

                _Simulated prototype output — frontend web guidance preview._
            """.trimIndent()

            else -> """
                ### Website Architecture & Responsive UI
                Starter layout for **"$prompt"**:

                ```css
                .smart-grid {
                  display: grid;
                  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
                  gap: 1.25rem;
                  padding: clamp(1rem, 3vw, 2.5rem);
                  background: #0e1018;
                  color: #f4f6fb;
                }

                .smart-card {
                  background: #151824;
                  border: 1px solid #282e45;
                  border-radius: 16px;
                  padding: 1.5rem;
                }
                ```

                - Use `minmax(260px, 1fr)` so cards stack cleanly on Android viewports and expand on desktop.
                - Keep tap targets at `48px` minimum across mobile navigation and CTAs.

                _Simulated prototype output — frontend web guidance preview._
            """.trimIndent()
        }
    }

    private fun buildAppDevReply(prompt: String, lower: String): String {
        return when {
            lower.contains("mvvm") || lower.contains("stateflow") -> """
                ### MVVM + StateFlow Pattern
                Clean unidirectional state setup for **"$prompt"**:

                ```kotlin
                class WorkspaceViewModel : ViewModel() {
                    private val _uiState = MutableStateFlow(WorkspaceUiState())
                    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

                    fun onSubmit(text: String) {
                        _uiState.update { it.copy(isLoading = true, error = null) }
                    }
                }
                ```

                - Collect with `collectAsStateWithLifecycle()` so background tabs never waste CPU.
                - Model loading, content, and error explicitly in a single immutable state class.

                _Simulated prototype output — no live AI API connected._
            """.trimIndent()

            else -> """
                ### Mobile App Architecture (Jetpack Compose)
                Recommended structure for **"$prompt"**:

                ```kotlin
                @Composable
                fun FeatureScreen(
                    uiState: FeatureUiState,
                    onAction: (FeatureAction) -> Unit
                ) {
                    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                        Box(Modifier.padding(padding).fillMaxSize()) {
                            // Render stateless Compose UI driven by StateFlow
                        }
                    }
                }
                ```

                - **Edge-to-edge:** Respect `WindowInsets.ime` and `navigationBars` so bottom bars never clip.
                - **Touch Targets:** Ensure interactive chips and buttons meet `48.dp` minimum sizing.

                _Simulated prototype output — no live AI API connected._
            """.trimIndent()
        }
    }

    private fun buildImageUnderstandingReply(
        prompt: String,
        lower: String,
        attachedImage: AttachedImage?
    ): String {
        return when (attachedImage) {
            is AttachedImage.SampleAsset -> """
                ### Simulated Image Analysis Demo
                **Inspected Image:** `${attachedImage.label}` (Demo Asset)
                ${if (prompt.isNotBlank()) "**Prompt:** _\"$prompt\"_\n" else ""}
                **Simulated Visual Breakdown:**
                - **Scene & Objects:** Dark developer desk with an ultrawide monitor showing a code editor, mechanical keyboard, and subtle ambient LED backlighting.
                - **Palette & Contrast:** Obsidian charcoal (`#0E1018`), indigo-violet (`#7C6BFF`), and cyan-blue (`#38BDF8`) highlights with high foreground legibility.
                - **UX / Design Takeaway:** Strong hierarchy and dark-mode contrast; ideal reference for developer product heroes or workspace themes.

                _Prototype disclosure: This is a simulated visual analysis demo—no computer vision API is running._
            """.trimIndent()

            is AttachedImage.PickedUri -> """
                ### Simulated Image Analysis Demo
                **Inspected Photo:** `${attachedImage.label}`
                ${if (prompt.isNotBlank()) "**Prompt:** _\"$prompt\"_\n" else ""}
                **Prototype Inspection Summary:**
                - **Attachment Verified:** Loaded safely via the zero-permission Android Photo Picker (`${attachedImage.uriString.take(36)}…`).
                - **Detected Pipeline Checks:** Framing, contrast balance, and aspect-ratio readiness passed in local prototype mode.
                - **Next Step:** Connect a multimodal vision endpoint later to inspect live pixel details and OCR text.

                _Prototype disclosure: Mock response for UI demonstration—actual image pixels are not sent to a live AI model._
            """.trimIndent()

            null -> """
                ### Image Understanding Workspace
                Attach an image using the **Upload Photo** or **Demo Image** buttons above (or the photo icon in the input bar):
                - **Upload Photo:** Opens the native Android Photo Picker without broad storage permissions.
                - **Demo Image:** Attaches the bundled dark workspace sample so you can test analysis in one tap.

                ${if (lower.isNotBlank()) "Received prompt: _\"$prompt\"_ — attach an image and send again to inspect it." else ""}

                _Simulated prototype guidance — no live vision API connected._
            """.trimIndent()
        }
    }

    private fun buildWritingReply(prompt: String, lower: String): String {
        return when {
            lower.contains("email") || lower.contains("executive") -> """
                ### Concise Executive Follow-Up Email
                Draft for **"$prompt"**:

                > **Subject:** Next steps & key milestones from today's sync
                >
                > Hi team — thanks for the focused discussion today. We aligned on shipping the mobile prototype this week, validating the 8 core workflows with early users, and keeping scope tight around speed and clarity.
                >
                > Let me know if you'd like to review the test build before Friday.

                - **Tone:** Direct, outcome-focused, under 70 words for instant mobile reading.

                _Simulated prototype output — local writing assistance demo._
            """.trimIndent()

            else -> """
                ### Polished Draft & Editorial Notes
                Copy suggestion for **"$prompt"**:

                > **Clarity at Speed: Turning Complex Workflows into Effortless Action**
                > Great products respect people's time. SMART AI organizes coding, website building, writing, studying, and debugging into focused workspaces built for immediate momentum.

                **3 Quick Improvements:**
                - Lead with the user benefit in the opening sentence.
                - Replace filler words with active, concrete verbs.
                - Keep mobile paragraphs to 2–3 lines max.

                _Simulated prototype output — local writing assistance demo._
            """.trimIndent()
        }
    }

    private fun buildStudyReply(prompt: String, lower: String): String {
        return when {
            lower.contains("oauth") -> """
                ### Study Notes: OAuth 2.0 Simplified
                Quick breakdown for **"$prompt"**:

                - **What it solves:** Lets an app access specific user data *without* ever seeing the user's password.
                - **Key Roles:** Resource Owner (User), Client (App), Authorization Server (Login/Consent), Resource Server (API).
                - **Best Practice on Mobile:** Always use **Authorization Code Flow with PKCE** so intercepted redirects cannot steal tokens.

                _Simulated prototype output — educational study notes demo._
            """.trimIndent()

            lower.contains("big-o") || lower.contains("flashcard") -> """
                ### Study Flashcards: Big-O Notation
                Quick review deck for **"$prompt"**:

                - **O(1) — Constant:** Hash map lookup by key (speed stays flat as `n` grows).
                - **O(log n) — Logarithmic:** Binary search on a sorted list (cuts problem in half each step).
                - **O(n) — Linear:** Single pass through an array.
                - **O(n log n) — Linearithmic:** Efficient sorting like Merge Sort or Timsort.

                _Simulated prototype output — educational study notes demo._
            """.trimIndent()

            else -> """
                ### Structured Study Notes
                Topic: **"$prompt"**

                **1. Core Mental Model**
                Break the concept into three steps: **Input**, **Transformation**, and **Verification**. Tracing what crosses each boundary makes edge cases clear.

                **2. Key Principles**
                - **Invariant:** A rule that remains true before and after every step.
                - **Trade-off:** Balancing speed, memory, and simplicity for your constraints.

                **3. Quick Self-Test**
                - **Q:** What fails first when input size grows 10x?
                - **A:** Unbounded loops, unindexed lookups, and blocking main-thread calls.

                _Simulated prototype output — educational study notes demo._
            """.trimIndent()
        }
    }

    private fun buildBusinessReply(prompt: String, lower: String): String {
        return when {
            lower.contains("pricing") || lower.contains("freemium") -> """
                ### Pricing Strategy Comparison
                Analysis for **"$prompt"**:

                - **Freemium:** Maximizes top-of-funnel adoption and word-of-mouth; works best when free users cost almost nothing to serve and upgrade triggers are clear.
                - **Usage-Based:** Aligns price with delivered value and scales naturally with power users, though revenue is less predictable month-to-month.
                - **Hybrid Recommendation:** Offer a generous free sandbox + predictable monthly Pro tier with included usage credits.

                _Simulated prototype output — local business planning demo._
            """.trimIndent()

            else -> """
                ### Strategic Business Brief
                Focus Area: **"$prompt"**

                **Value Proposition Matrix:**
                - **Target Segment:** Mobile-first builders and solo operators seeking fast daily leverage.
                - **Core Wedge:** Solve one high-frequency workflow 3x faster than scattered notes or spreadsheets.
                - **Monetization Path:** Free prototype tier → Pro workspace with cloud sync & team history.

                **Next 3 Validation Experiments:**
                - Run a 5-user clickable prototype test without giving hints.
                - Measure activation rate on the primary workflow within 2 minutes.
                - Anchor pricing against hours saved per week.

                _Simulated prototype output — local business planning demo._
            """.trimIndent()
        }
    }

    private fun buildDebuggingReply(prompt: String, lower: String): String {
        return when {
            lower.contains("lazycolumn") || lower.contains("recompos") -> """
                ### Fixing Excessive LazyColumn Recompositions
                Diagnostic plan for **"$prompt"**:

                ```kotlin
                LazyColumn {
                    items(
                        items = uiState.messages,
                        key = { it.id } // Stable unique key prevents full-list redraws
                    ) { message ->
                        MessageRow(message = message)
                    }
                }
                ```

                - **Root Cause:** Missing `key` parameters or unstable lambda/list instances force Compose to re-measure unchanged rows.
                - **Fix:** Provide stable `key` IDs, mark state classes `@Immutable`, and hoist `remember` callbacks.

                _Simulated prototype output — local debugging walkthrough._
            """.trimIndent()

            lower.contains("cors") -> """
                ### Resolving Local CORS Errors
                Checklist for **"$prompt"**:

                - **Why it happens:** The browser blocks cross-origin requests when frontend port (e.g. `5173`) differs from backend port (e.g. `8080`) without matching headers.
                - **Fix:** Configure `Access-Control-Allow-Origin` on the server or proxy `/api` through your dev server config.
                - **Reminder:** Preflight `OPTIONS` requests must return HTTP `200`/`204` before `POST` with custom headers succeeds.

                _Simulated prototype output — local debugging walkthrough._
            """.trimIndent()

            else -> """
                ### Error Analysis & Fix Plan
                Analyzing: **"$prompt"**

                **Likely Root Cause:**
                - State mutation happening across an unguarded async boundary or reading an uninitialized reference after lifecycle cancellation.

                ```kotlin
                viewModelScope.launch {
                    runCatching { performWork() }
                        .onSuccess { data -> _uiState.update { it.copy(data = data, error = null) } }
                        .onFailure { err -> _uiState.update { it.copy(error = err.localizedMessage) } }
                }
                ```

                **Verification Steps:**
                - Reproduce deterministically in a unit test.
                - Ensure `CancellationException` is never swallowed silently.
                - Confirm the UI exposes a clean Retry path.

                _Simulated prototype output — local debugging walkthrough._
            """.trimIndent()
        }
    }

    private fun buildGeneralReply(prompt: String): String {
        return """
            Here is a simulated SMART AI prototype response for **"$prompt"**:

            **Suggested Next Steps:**
            - Pick one of the **8 specialized workspaces** (Coding, Website, App Development, Image Understanding, Writing, Study, Business, or Debugging) for tailored formatting.
            - Use the **Copy response** button below to copy any output, or tap **New Chat** to start fresh.

            _Transparency notice: Local simulated prototype response—no live AI API or API key is used._
        """.trimIndent()
    }
}
