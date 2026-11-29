package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.handleFirestoreError
import com.example.model.LocalUserProfile
import com.example.ui.components.SmartAiLogoMark
import com.example.ui.theme.SmartAiThemeTokens
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class AuthFlowMode {
    SIGN_UP,
    LOGIN
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AuthScreen(
    auth: FirebaseAuth,
    statusNotice: String? = null,
    onDismissNotice: () -> Unit = {},
    onLocalSignUpSuccess: (LocalUserProfile) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    var authMode by rememberSaveable { mutableStateOf(AuthFlowMode.SIGN_UP) }
    var isEmailSignUpLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun handleGoogleCredential(idToken: String) {
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(firebaseCred).await()
    }

    // Attempt silent check for previously authorized Google accounts only after first frame and when Play Services is available
    LaunchedEffect(Unit) {
        if (auth.currentUser != null || credentialManager == null) return@LaunchedEffect
        val playServicesAvailable = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
        if (!playServicesAvailable) return@LaunchedEffect

        delay(250L)
        try {
            val serverClientId = runCatching {
                context.getString(R.string.default_web_client_id)
            }.getOrNull() ?: return@LaunchedEffect

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(context = activityContext, request = request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                isGoogleLoading = true
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                handleGoogleCredential(googleCred.idToken)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            // Normal when no authorized Google account is cached yet
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Silent Google Sign-In dismissed: ${e.message}")
        } catch (t: Throwable) {
            Log.w("Auth", "Silent Google Sign-In skipped: ${t.message}")
        } finally {
            isGoogleLoading = false
        }
    }

    fun startInteractiveGoogleSignIn() {
        if (isGoogleLoading || isEmailSignUpLoading) return
        onDismissNotice()
        errorMessage = null
        if (credentialManager == null) {
            errorMessage = "Google Sign-In services are unavailable on this device."
            return
        }
        val serverClientId = runCatching {
            context.getString(R.string.default_web_client_id)
        }.getOrNull()
        if (serverClientId.isNullOrBlank()) {
            errorMessage = "Google Sign-In configuration missing (default_web_client_id)."
            return
        }

        coroutineScope.launch {
            isGoogleLoading = true
            try {
                val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInOption)
                    .build()
                val result = credentialManager.getCredential(context = activityContext, request = request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    handleGoogleCredential(googleCred.idToken)
                } else {
                    errorMessage = "Unsupported credential returned. Please choose a Google account."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            } catch (_: NoCredentialException) {
                errorMessage = "No Google account is signed in on this device. Add a Google account in Android Settings and try again."
            } catch (e: GetCredentialException) {
                errorMessage = e.localizedMessage ?: "Google Sign-In could not be completed. Please try again."
            } catch (e: Exception) {
                errorMessage = handleFirestoreError(e)
            } catch (t: Throwable) {
                Log.e("Auth", "Unexpected Google Sign-In failure", t)
                errorMessage = t.localizedMessage ?: "Google Sign-In is unavailable on this device."
            } finally {
                isGoogleLoading = false
            }
        }
    }

    fun startEmailSignUp(fullName: String, email: String, password: String) {
        if (isEmailSignUpLoading || isGoogleLoading) return
        onDismissNotice()
        errorMessage = null

        coroutineScope.launch {
            isEmailSignUpLoading = true
            try {
                val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                val createdUser = authResult.user
                if (createdUser != null) {
                    runCatching {
                        val profileUpdate = UserProfileChangeRequest.Builder()
                            .setDisplayName(fullName)
                            .build()
                        createdUser.updateProfile(profileUpdate).await()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthUserCollisionException) {
                errorMessage = "An account with this email already exists. Tap Login below to sign in."
            } catch (e: FirebaseAuthWeakPasswordException) {
                errorMessage = e.reason ?: "Password is too weak. Please choose a stronger password."
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                errorMessage = "Please enter a valid email address."
            } catch (e: FirebaseAuthException) {
                val code = e.errorCode
                val msg = e.message.orEmpty()
                if (code == "ERROR_OPERATION_NOT_ALLOWED" ||
                    msg.contains("operation-not-allowed", ignoreCase = true) ||
                    msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true)
                ) {
                    // Email/Password provider is not turned on in Firebase Console yet;
                    // proceed into SMART AI Home Dashboard in local account mode without blocking the user.
                    onLocalSignUpSuccess(LocalUserProfile(fullName = fullName, email = email))
                } else {
                    errorMessage = e.localizedMessage ?: "Could not create your account. Please try again."
                }
            } catch (_: FirebaseNetworkException) {
                // Offline/emulator without internet: open the SMART AI Home Dashboard in local account mode.
                onLocalSignUpSuccess(LocalUserProfile(fullName = fullName, email = email))
            } catch (t: Throwable) {
                Log.e("Auth", "Sign-up error", t)
                errorMessage = t.localizedMessage ?: "Could not create your account. Please try again."
            } finally {
                isEmailSignUpLoading = false
            }
        }
    }

    if (authMode == AuthFlowMode.LOGIN) {
        BackHandler {
            errorMessage = null
            authMode = AuthFlowMode.SIGN_UP
        }
    }

    AnimatedContent(
        targetState = authMode,
        transitionSpec = {
            fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(160))
        },
        label = "auth_mode_transition",
        modifier = modifier.fillMaxSize()
    ) { mode ->
        when (mode) {
            AuthFlowMode.SIGN_UP -> {
                SignUpScreen(
                    isSubmitting = isEmailSignUpLoading,
                    isGoogleLoading = isGoogleLoading,
                    authErrorMessage = errorMessage,
                    statusNotice = statusNotice,
                    onCreateAccount = ::startEmailSignUp,
                    onGoogleSignUpClick = ::startInteractiveGoogleSignIn,
                    onNavigateToLogin = {
                        errorMessage = null
                        authMode = AuthFlowMode.LOGIN
                    },
                    onClearAuthError = { errorMessage = null }
                )
            }

            AuthFlowMode.LOGIN -> {
                LoginScreen(
                    isGoogleLoading = isGoogleLoading,
                    errorMessage = errorMessage,
                    statusNotice = statusNotice,
                    onGoogleSignInClick = ::startInteractiveGoogleSignIn,
                    onNavigateToSignUp = {
                        errorMessage = null
                        authMode = AuthFlowMode.SIGN_UP
                    }
                )
            }
        }
    }
}

@Composable
private fun LoginScreen(
    isGoogleLoading: Boolean,
    errorMessage: String?,
    statusNotice: String?,
    onGoogleSignInClick: () -> Unit,
    onNavigateToSignUp: () -> Unit
) {
    val tokens = SmartAiThemeTokens.colors
    val pureBlack = Color(0xFF000000)
    val cardSurface = Color(0xFF0B0E14)
    val border = Color(0xFF1E2638)
    val blueAccent = Color(0xFF3B82F6)
    val blueText = Color(0xFF60A5FA)

    Scaffold(
        containerColor = pureBlack,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(pureBlack)
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .drawBehind {
                    if (size.minDimension <= 0f) return@drawBehind
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                blueAccent.copy(alpha = 0.14f),
                                tokens.blueAccent.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.18f),
                            radius = (size.maxDimension * 0.52f).coerceAtLeast(1f)
                        )
                    )
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                SmartAiLogoMark(size = 52.dp)

                Text(
                    text = "SMART AI",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Welcome back. Sign in to access your workspace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (!statusNotice.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1B2E))
                            .border(1.dp, blueAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = blueText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, border, RoundedCornerShape(20.dp))
                        .padding(20.dp)
                ) {
                    if (!errorMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp)
                                .testTag("auth_error_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Button(
                        onClick = onGoogleSignInClick,
                        enabled = !isGoogleLoading,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, border),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10141D),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF10141D),
                            disabledContentColor = tokens.textMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                color = blueText,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Signing in…",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            GoogleGMark(size = 18.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isGoogleLoading, onClick = onNavigateToSignUp)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("dont_have_account_sign_up_link")
                ) {
                    Text(
                        text = "Don't have an account? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Sign Up",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = blueText
                    )
                }
            }
        }
    }
}
