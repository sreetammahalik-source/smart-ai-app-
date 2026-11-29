package com.example

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AndroidAiImageRequestPreparer
import com.example.ai.FirebaseIdTokenProvider
import com.example.ai.IdTokenProvider
import com.example.ai.SmartAiGatewayService
import com.example.data.CloudChatRepository
import com.example.data.FirestoreChatRepository
import com.example.data.NoOpCloudChatRepository
import com.example.data.SharedPreferencesChatHistoryStorage
import com.example.model.LocalUserProfile
import com.example.ui.components.ChatComposer
import com.example.ui.components.ChatHistorySidebar
import com.example.ui.components.SettingsModalSheet
import com.example.ui.components.SmartAiLogoMark
import com.example.ui.components.SmartAiTopBar
import com.example.ui.components.ToolSelectorModalSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SmartAiTheme
import com.example.ui.theme.SmartAiThemeTokens
import com.example.viewmodel.SmartAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            SmartAiTheme {
                SmartAiApp()
            }
        }
    }
}

private fun resolveFirebaseAuthSafely(context: android.content.Context): Result<FirebaseAuth> {
    return runCatching {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        Firebase.auth
    }.onFailure { throwable ->
        Log.e("SmartAiStartup", "FirebaseAuth initialization failed", throwable)
    }
}

@Composable
fun SmartAiApp() {
    val context = LocalContext.current
    var initAttempt by remember { mutableIntStateOf(0) }
    val authResult = remember(context, initAttempt) { resolveFirebaseAuthSafely(context) }
    val auth = authResult.getOrNull()

    if (auth == null) {
        StartupRecoveryScreen(
            errorMessage = authResult.exceptionOrNull()?.localizedMessage
                ?: "Firebase services could not be initialized on this device.",
            onRetry = { initAttempt++ }
        )
        return
    }

    var currentUser by remember(auth) { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val coroutineScope = rememberCoroutineScope()
    var authNotice by remember { mutableStateOf<String?>(null) }
    var localSignedUpProfile by remember { mutableStateOf<LocalUserProfile?>(null) }

    val user = currentUser
    if (user != null && localSignedUpProfile != null) {
        localSignedUpProfile = null
    }

    if (user == null && localSignedUpProfile == null) {
        AuthScreen(
            auth = auth,
            statusNotice = authNotice,
            onDismissNotice = { authNotice = null },
            onLocalSignUpSuccess = { profile ->
                authNotice = null
                localSignedUpProfile = profile
            }
        )
    } else {
        val workspaceKey = user?.uid ?: "local:${localSignedUpProfile?.email.orEmpty()}"
        key(workspaceKey) {
            AuthenticatedSmartAiWorkspace(
                auth = auth,
                user = user,
                localProfile = localSignedUpProfile,
                onSignOut = {
                    coroutineScope.launch {
                        withContext(NonCancellable) {
                            runCatching {
                                CredentialManager.create(context)
                                    .clearCredentialState(ClearCredentialStateRequest())
                            }
                            runCatching { auth.signOut() }
                        }
                        localSignedUpProfile = null
                        authNotice = "Signed out safely."
                    }
                }
            )
        }
    }
}

@Composable
private fun StartupRecoveryScreen(
    errorMessage: String,
    onRetry: () -> Unit
) {
    val tokens = SmartAiThemeTokens.colors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(tokens.cardSurface)
                    .border(1.dp, tokens.border, RoundedCornerShape(22.dp))
                    .padding(22.dp)
            ) {
                SmartAiLogoMark(size = 44.dp)
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "SMART AI couldn't start Firebase",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.indigoAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("startup_retry_button")
                ) {
                    Text("Retry Startup")
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSmartAiWorkspace(
    auth: FirebaseAuth,
    user: FirebaseUser?,
    localProfile: LocalUserProfile? = null,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val storage = remember(context) { SharedPreferencesChatHistoryStorage(context.applicationContext) }
    val cloudInitNotice = remember(user?.uid, localProfile?.email) {
        mutableStateOf(
            if (user == null && localProfile != null) {
                "Welcome, ${localProfile.fullName}! Signed in locally (enable Email/Password in Firebase Console or use Google for cloud sync)."
            } else {
                null
            }
        )
    }
    val cloudRepository: CloudChatRepository = remember(context, user?.uid) {
        if (user == null) {
            NoOpCloudChatRepository()
        } else {
            runCatching<CloudChatRepository> {
                FirestoreChatRepository(context.applicationContext)
            }.getOrElse { err ->
                Log.e("SmartAiStartup", "Firestore initialization failed; falling back to local mode", err)
                cloudInitNotice.value = "Cloud Firestore unavailable on this device. Using local chat storage."
                NoOpCloudChatRepository()
            }
        }
    }
    val aiGatewayService = remember(context, auth) {
        SmartAiGatewayService(
            backendUrl = BuildConfig.SMART_AI_BACKEND_URL,
            imagePreparer = AndroidAiImageRequestPreparer(context.applicationContext),
            idTokenProvider = IdTokenProvider {
                runCatching { FirebaseIdTokenProvider(auth).getIdToken() }.getOrNull()
            }
        )
    }
    val displayName = remember(user, localProfile) {
        user?.displayName?.takeIf { it.isNotBlank() }
            ?: localProfile?.fullName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: localProfile?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "SMART AI User"
    }
    val resolvedEmail = user?.email ?: localProfile?.email
    val workspaceKey = user?.uid ?: "local:${localProfile?.email.orEmpty()}"
    val viewModel: SmartAiViewModel = viewModel(
        key = workspaceKey,
        factory = SmartAiViewModel.provideFactory(
            storage = storage,
            cloudRepository = cloudRepository,
            aiGatewayService = aiGatewayService,
            userId = user?.uid,
            userDisplayName = displayName,
            userEmail = resolvedEmail
        )
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val tokens = SmartAiThemeTokens.colors

    LaunchedEffect(cloudInitNotice.value) {
        val msg = cloudInitNotice.value
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudInitNotice.value = null
        }
    }

    LaunchedEffect(uiState.cloudErrorMessage, uiState.cloudSuccessMessage) {
        val error = uiState.cloudErrorMessage
        val success = uiState.cloudSuccessMessage
        if (!error.isNullOrBlank()) {
            snackbarHostState.showSnackbar(error)
            viewModel.clearCloudMessages()
        } else if (!success.isNullOrBlank()) {
            snackbarHostState.showSnackbar(success)
            viewModel.clearCloudMessages()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveDisplayName(context, uri)
            viewModel.attachPickedImage(uri.toString(), fileName)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("No photo selected")
            }
        }
    }

    val launchPhotoPicker: () -> Unit = {
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Photo picker is unavailable on this device.")
            }
        }
    }

    if (!uiState.isHomeView) {
        BackHandler {
            viewModel.startNewChat()
        }
    }

    if (drawerState.isOpen) {
        BackHandler {
            coroutineScope.launch { drawerState.close() }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 840.dp

        val mainWorkspaceContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    SmartAiTopBar(
                        showMenuButton = !isWideLayout,
                        isHomeView = uiState.isHomeView,
                        onOpenMenu = {
                            coroutineScope.launch { drawerState.open() }
                        },
                        onNewChat = {
                            viewModel.startNewChat()
                        },
                        onOpenSettings = {
                            viewModel.setSettingsSheetVisible(true)
                        }
                    )
                },
                bottomBar = {
                    ChatComposer(
                        inputText = uiState.inputText,
                        selectedTool = uiState.selectedTool,
                        pendingImage = uiState.pendingImage,
                        isGenerating = uiState.isGenerating,
                        validationError = uiState.validationError,
                        onInputChange = viewModel::updateInputText,
                        onSend = { viewModel.sendMessage() },
                        onCancelGeneration = viewModel::cancelGeneration,
                        onOpenToolSelector = { viewModel.setToolSelectorVisible(true) },
                        onClearTool = { viewModel.switchToolInWorkspace(null) },
                        onPickPhoto = launchPhotoPicker,
                        onClearImage = viewModel::clearPendingImage,
                        onDismissError = viewModel::dismissValidationError
                    )
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = uiState.activeSession,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                    },
                    label = "workspace_transition",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) { activeSession ->
                    if (activeSession == null) {
                        HomeScreen(
                            onSelectTool = { tool ->
                                viewModel.selectToolAndOpenChat(tool)
                            }
                        )
                    } else {
                        ChatScreen(
                            session = activeSession,
                            selectedTool = uiState.selectedTool,
                            pendingImage = uiState.pendingImage,
                            isGenerating = uiState.isGenerating,
                            copiedMessageId = uiState.copiedMessageId,
                            onSwitchTool = { viewModel.setToolSelectorVisible(true) },
                            onClearChat = {
                                viewModel.clearCurrentChat()
                            },
                            onPickPhoto = launchPhotoPicker,
                            onLoadDemoImage = {
                                viewModel.attachSampleDemoImage()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Demo workspace image attached")
                                }
                            },
                            onStarterPromptClick = { prompt ->
                                viewModel.sendMessage(overridePrompt = prompt)
                            },
                            onCopyMessage = { message ->
                                clipboard.setText(AnnotatedString(message.text))
                                viewModel.markMessageCopied(message.id)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Response copied to clipboard")
                                }
                            },
                            onRetryError = viewModel::retryFailedMessage
                        )
                    }
                }
            }
        }

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                ChatHistorySidebar(
                    sessions = uiState.sessions,
                    activeSessionId = uiState.activeSessionId,
                    userDisplayName = uiState.userDisplayName,
                    userEmail = uiState.userEmail,
                    isCloudSyncEnabled = uiState.isCloudSyncEnabled,
                    isCloudLoading = uiState.isCloudLoading,
                    onNewChat = { viewModel.startNewChat() },
                    onSelectSession = { id -> viewModel.openSession(id) },
                    onRenameSession = { id, newTitle -> viewModel.renameSession(id, newTitle) },
                    onDeleteSession = { id -> viewModel.deleteSession(id) },
                    onSelectTool = { tool -> viewModel.selectToolAndOpenChat(tool) },
                    onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                    modifier = Modifier.width(284.dp)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(tokens.borderSubtle)
                )
                Box(modifier = Modifier.weight(1f)) {
                    mainWorkspaceContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = tokens.sidebarSurface,
                        modifier = Modifier.width(304.dp)
                    ) {
                        ChatHistorySidebar(
                            sessions = uiState.sessions,
                            activeSessionId = uiState.activeSessionId,
                            userDisplayName = uiState.userDisplayName,
                            userEmail = uiState.userEmail,
                            isCloudSyncEnabled = uiState.isCloudSyncEnabled,
                            isCloudLoading = uiState.isCloudLoading,
                            onNewChat = {
                                viewModel.startNewChat()
                                coroutineScope.launch { drawerState.close() }
                            },
                            onSelectSession = { id ->
                                viewModel.openSession(id)
                                coroutineScope.launch { drawerState.close() }
                            },
                            onRenameSession = { id, newTitle -> viewModel.renameSession(id, newTitle) },
                            onDeleteSession = { id -> viewModel.deleteSession(id) },
                            onSelectTool = { tool ->
                                viewModel.selectToolAndOpenChat(tool)
                                coroutineScope.launch { drawerState.close() }
                            },
                            onOpenSettings = {
                                coroutineScope.launch { drawerState.close() }
                                viewModel.setSettingsSheetVisible(true)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                content = mainWorkspaceContent
            )
        }
    }

    if (uiState.showSettingsSheet) {
        SettingsModalSheet(
            userDisplayName = uiState.userDisplayName,
            userEmail = uiState.userEmail,
            isCloudSyncEnabled = uiState.isCloudSyncEnabled,
            backendMode = uiState.backendMode,
            usageSnapshot = uiState.usageSnapshot,
            simulateErrorMode = uiState.simulateErrorMode,
            fastResponseMode = uiState.fastResponseMode,
            sessionCount = uiState.sessions.size,
            onToggleSimulateError = viewModel::toggleSimulateErrorMode,
            onToggleFastResponse = viewModel::toggleFastResponseMode,
            onClearHistory = {
                viewModel.clearAllHistory()
            },
            onSignOut = {
                viewModel.setSettingsSheetVisible(false)
                onSignOut()
            },
            onDismiss = { viewModel.setSettingsSheetVisible(false) }
        )
    }

    if (uiState.showToolSelectorSheet) {
        ToolSelectorModalSheet(
            selectedTool = uiState.selectedTool,
            onSelectTool = { tool ->
                if (uiState.isHomeView && tool != null) {
                    viewModel.selectToolAndOpenChat(tool)
                } else {
                    viewModel.switchToolInWorkspace(tool)
                }
            },
            onDismiss = { viewModel.setToolSelectorVisible(false) }
        )
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull() ?: "Selected Photo"
}
