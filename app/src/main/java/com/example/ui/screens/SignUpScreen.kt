package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.SignUpValidationResult
import com.example.model.SignUpValidator
import com.example.ui.components.SmartAiLogoMark
import com.example.ui.theme.SmartAiThemeTokens

private val PureBlackBackground = Color(0xFF000000)
private val SignUpCardSurface = Color(0xFF0B0E14)
private val SignUpFieldSurface = Color(0xFF10141D)
private val SignUpBorder = Color(0xFF1E2638)
private val SubtleBlueAccent = Color(0xFF3B82F6)
private val SubtleBlueText = Color(0xFF60A5FA)

@Composable
fun SignUpScreen(
    isSubmitting: Boolean,
    isGoogleLoading: Boolean,
    authErrorMessage: String?,
    statusNotice: String?,
    onCreateAccount: (fullName: String, email: String, password: String) -> Unit,
    onGoogleSignUpClick: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onClearAuthError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors
    val focusManager = LocalFocusManager.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var showConfirmPassword by rememberSaveable { mutableStateOf(false) }
    var validationResult by remember { mutableStateOf(SignUpValidationResult()) }
    var hasAttemptedSubmit by rememberSaveable { mutableStateOf(false) }

    val isBusy = isSubmitting || isGoogleLoading

    fun submitSignUp() {
        if (isBusy) return
        onClearAuthError()
        hasAttemptedSubmit = true
        val result = SignUpValidator.validateSignUpForm(
            fullName = fullName,
            email = email,
            password = password,
            confirmPassword = confirmPassword
        )
        validationResult = result
        if (result.isValid) {
            focusManager.clearFocus()
            onCreateAccount(fullName.trim(), email.trim(), password)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SignUpFieldSurface,
        unfocusedContainerColor = SignUpFieldSurface,
        errorContainerColor = SignUpFieldSurface,
        focusedBorderColor = SubtleBlueAccent,
        unfocusedBorderColor = SignUpBorder,
        errorBorderColor = MaterialTheme.colorScheme.error,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        errorTextColor = Color.White,
        cursorColor = SubtleBlueAccent,
        focusedLeadingIconColor = SubtleBlueText,
        unfocusedLeadingIconColor = tokens.textMuted,
        focusedTrailingIconColor = SubtleBlueText,
        unfocusedTrailingIconColor = tokens.textMuted,
        focusedPlaceholderColor = tokens.textMuted,
        unfocusedPlaceholderColor = tokens.textMuted,
        focusedLabelColor = SubtleBlueText,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        errorLabelColor = MaterialTheme.colorScheme.error
    )

    Scaffold(
        containerColor = PureBlackBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlackBackground)
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .drawBehind {
                    if (size.minDimension <= 0f) return@drawBehind
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SubtleBlueAccent.copy(alpha = 0.14f),
                                tokens.blueAccent.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.14f),
                            radius = (size.maxDimension * 0.52f).coerceAtLeast(1f)
                        )
                    )
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                // SMART AI Logo & Title Header
                SmartAiLogoMark(size = 50.dp)

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "SMART AI",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Create your account",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                if (!statusNotice.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1B2E))
                            .border(1.dp, SubtleBlueAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = SubtleBlueText,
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

                // Minimalist Sign Up Form Card
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SignUpCardSurface)
                        .border(1.dp, SignUpBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    AnimatedVisibility(visible = !authErrorMessage.isNullOrBlank()) {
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
                                text = authErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    // Full Name Input
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { updated ->
                            fullName = updated
                            onClearAuthError()
                            if (hasAttemptedSubmit) {
                                validationResult = validationResult.copy(
                                    fullNameError = SignUpValidator.validateFullName(updated)
                                )
                            }
                        },
                        enabled = !isBusy,
                        singleLine = true,
                        label = { Text("Full Name") },
                        placeholder = { Text("Alex Morgan") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        isError = validationResult.fullNameError != null,
                        supportingText = validationResult.fullNameError?.let { errorMsg ->
                            {
                                Text(
                                    text = errorMsg,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("signup_full_name_error")
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_full_name_input")
                    )

                    // Email Input
                    OutlinedTextField(
                        value = email,
                        onValueChange = { updated ->
                            email = updated
                            onClearAuthError()
                            if (hasAttemptedSubmit) {
                                validationResult = validationResult.copy(
                                    emailError = SignUpValidator.validateEmail(updated)
                                )
                            }
                        },
                        enabled = !isBusy,
                        singleLine = true,
                        label = { Text("Email") },
                        placeholder = { Text("you@example.com") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MailOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        isError = validationResult.emailError != null,
                        supportingText = validationResult.emailError?.let { errorMsg ->
                            {
                                Text(
                                    text = errorMsg,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("signup_email_error")
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_email_input")
                    )

                    // Password Input
                    OutlinedTextField(
                        value = password,
                        onValueChange = { updated ->
                            password = updated
                            onClearAuthError()
                            if (hasAttemptedSubmit) {
                                validationResult = validationResult.copy(
                                    passwordError = SignUpValidator.validatePassword(updated),
                                    confirmPasswordError = if (confirmPassword.isNotEmpty()) {
                                        SignUpValidator.validateConfirmPassword(updated, confirmPassword)
                                    } else {
                                        validationResult.confirmPasswordError
                                    }
                                )
                            }
                        },
                        enabled = !isBusy,
                        singleLine = true,
                        label = { Text("Password") },
                        placeholder = { Text("At least 6 characters") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("signup_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        isError = validationResult.passwordError != null,
                        supportingText = validationResult.passwordError?.let { errorMsg ->
                            {
                                Text(
                                    text = errorMsg,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("signup_password_error")
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_password_input")
                    )

                    // Confirm Password Input
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { updated ->
                            confirmPassword = updated
                            onClearAuthError()
                            if (hasAttemptedSubmit) {
                                validationResult = validationResult.copy(
                                    confirmPasswordError = SignUpValidator.validateConfirmPassword(password, updated)
                                )
                            }
                        },
                        enabled = !isBusy,
                        singleLine = true,
                        label = { Text("Confirm Password") },
                        placeholder = { Text("Re-enter password") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showConfirmPassword = !showConfirmPassword },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("signup_confirm_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showConfirmPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showConfirmPassword) "Hide confirm password" else "Show confirm password"
                                )
                            }
                        },
                        visualTransformation = if (showConfirmPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        isError = validationResult.confirmPasswordError != null,
                        supportingText = validationResult.confirmPasswordError?.let { errorMsg ->
                            {
                                Text(
                                    text = errorMsg,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("signup_confirm_password_error")
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitSignUp() }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_confirm_password_input")
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Create Account Button
                    Button(
                        onClick = { submitSignUp() },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SubtleBlueAccent,
                            contentColor = Color.White,
                            disabledContainerColor = SignUpFieldSurface,
                            disabledContentColor = tokens.textMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("create_account_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Creating account…",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Text(
                                text = "Create Account",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }

                    // Minimal Divider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        HorizontalDivider(
                            color = SignUpBorder,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "or",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        HorizontalDivider(
                            color = SignUpBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Google Sign Up Button UI
                    OutlinedButton(
                        onClick = onGoogleSignUpClick,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SignUpBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SignUpFieldSurface,
                            contentColor = Color.White,
                            disabledContainerColor = SignUpFieldSurface.copy(alpha = 0.6f),
                            disabledContentColor = tokens.textMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_up_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                color = SubtleBlueText,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Connecting Google…",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            GoogleGMark(size = 18.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign up with Google",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Already have an account? Login link
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isBusy, onClick = onNavigateToLogin)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("already_have_account_login_link")
                ) {
                    Text(
                        text = "Already have an account? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Login",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SubtleBlueText
                    )
                }
            }
        }
    }
}

@Composable
internal fun GoogleGMark(size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val strokeWidth = w * 0.2f
        val inset = strokeWidth / 2f
        val arcSize = Size(w - strokeWidth, h - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue arc (right) + horizontal bar
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 45f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.52f, h * 0.5f),
            end = Offset(w - inset, h * 0.5f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
