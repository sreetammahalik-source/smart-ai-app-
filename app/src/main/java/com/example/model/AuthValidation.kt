package com.example.model

data class LocalUserProfile(
    val fullName: String,
    val email: String
)

data class SignUpValidationResult(
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null
) {
    val isValid: Boolean
        get() = fullNameError == null &&
            emailError == null &&
            passwordError == null &&
            confirmPasswordError == null
}

object SignUpValidator {
    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    fun validateFullName(fullName: String): String? {
        val trimmed = fullName.trim()
        return when {
            trimmed.isEmpty() -> "Full name is required."
            trimmed.length < 2 -> "Full name must be at least 2 characters."
            else -> null
        }
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(trimmed) -> "Please enter a valid email address."
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.isBlank() -> "Password cannot be only spaces."
            password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isEmpty() -> "Please confirm your password."
            confirmPassword != password -> "Passwords do not match."
            else -> null
        }
    }

    fun validateSignUpForm(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): SignUpValidationResult {
        return SignUpValidationResult(
            fullNameError = validateFullName(fullName),
            emailError = validateEmail(email),
            passwordError = validatePassword(password),
            confirmPasswordError = validateConfirmPassword(password, confirmPassword)
        )
    }
}
