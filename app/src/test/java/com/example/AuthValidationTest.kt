package com.example

import com.example.model.SignUpValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `empty form flags all four fields with clear error messages`() {
        val result = SignUpValidator.validateSignUpForm(
            fullName = "",
            email = "",
            password = "",
            confirmPassword = ""
        )
        assertFalse(result.isValid)
        assertEquals("Full name is required.", result.fullNameError)
        assertEquals("Email address is required.", result.emailError)
        assertEquals("Password is required.", result.passwordError)
        assertEquals("Please confirm your password.", result.confirmPasswordError)
    }

    @Test
    fun `short full name and invalid email produce specific validation errors`() {
        val result = SignUpValidator.validateSignUpForm(
            fullName = "A",
            email = "not-an-email",
            password = "123",
            confirmPassword = "123"
        )
        assertFalse(result.isValid)
        assertNotNull(result.fullNameError)
        assertEquals("Please enter a valid email address.", result.emailError)
        assertEquals("Password must be at least 6 characters.", result.passwordError)
        assertNull(result.confirmPasswordError)
    }

    @Test
    fun `mismatched confirm password fails validation`() {
        val result = SignUpValidator.validateSignUpForm(
            fullName = "Alex Morgan",
            email = "alex@example.com",
            password = "secretPassword1",
            confirmPassword = "differentPassword"
        )
        assertFalse(result.isValid)
        assertNull(result.fullNameError)
        assertNull(result.emailError)
        assertNull(result.passwordError)
        assertEquals("Passwords do not match.", result.confirmPasswordError)
    }

    @Test
    fun `valid trimmed sign up inputs pass validation`() {
        val result = SignUpValidator.validateSignUpForm(
            fullName = "  Alex Morgan  ",
            email = "  alex.morgan@example.com  ",
            password = "password123",
            confirmPassword = "password123"
        )
        assertTrue(result.isValid)
        assertNull(result.fullNameError)
        assertNull(result.emailError)
        assertNull(result.passwordError)
        assertNull(result.confirmPasswordError)
    }
}
