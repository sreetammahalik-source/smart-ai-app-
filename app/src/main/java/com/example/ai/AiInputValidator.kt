package com.example.ai

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AiInputValidator {
    const val MAX_PROMPT_LENGTH = 4000
    const val MAX_HISTORY_MESSAGES = 12
    const val MAX_IMAGE_BYTES = 2 * 1024 * 1024

    sealed interface Result {
        data class Valid(val sanitizedPrompt: String) : Result
        data class Invalid(val errorMessage: String) : Result
    }

    fun validatePrompt(rawPrompt: String): Result {
        val cleaned = rawPrompt
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]"), "")
            .trim()
        return when {
            cleaned.isEmpty() -> Result.Invalid("Please enter a message or attach an image before sending.")
            cleaned.length > MAX_PROMPT_LENGTH -> Result.Invalid(
                "Message is too long (${cleaned.length}/$MAX_PROMPT_LENGTH characters)."
            )
            else -> Result.Valid(cleaned)
        }
    }

    fun validatePreparedImage(image: PreparedImagePayload?): String? {
        if (image == null) return null
        if (image is PreparedImagePayload.EncodedBytes) {
            if (image.byteSize <= 0 || image.byteSize > MAX_IMAGE_BYTES) {
                return "Image exceeds the 2 MB upload limit."
            }
            if (image.mimeType !in setOf("image/jpeg", "image/png", "image/webp")) {
                return "Unsupported image format. Please choose a JPEG, PNG, or WebP image."
            }
        }
        return null
    }
}

class ClientRateLimiter(
    private val windowMs: Long = 60_000L,
    private val maxRequestsPerWindow: Int = 20,
    private val dailyQuota: Int = 100,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val timestamps = ArrayDeque<Long>()
    private var currentDayKey: String = dayKey(nowMsProvider())
    private var dailyCount: Int = 0

    sealed interface Decision {
        data class Allowed(val usage: ClientUsageSnapshot) : Decision
        data class Blocked(
            val retryAfterSeconds: Int,
            val message: String,
            val usage: ClientUsageSnapshot
        ) : Decision
    }

    @Synchronized
    fun tryConsume(): Decision {
        val now = nowMsProvider()
        pruneWindow(now)
        rollDayIfNeeded(now)

        if (timestamps.size >= maxRequestsPerWindow) {
            val oldest = timestamps.first()
            val retryAfterSec = (((windowMs - (now - oldest)) + 999L) / 1000L).toInt().coerceAtLeast(1)
            val snapshot = snapshotInternal()
            return Decision.Blocked(
                retryAfterSeconds = retryAfterSec,
                message = "Too many requests in a short time ($maxRequestsPerWindow/min limit). Please wait ${retryAfterSec}s.",
                usage = snapshot
            )
        }

        if (dailyCount >= dailyQuota) {
            return Decision.Blocked(
                retryAfterSeconds = 3600,
                message = "Daily usage limit ($dailyQuota requests/day) reached for this session.",
                usage = snapshotInternal()
            )
        }

        timestamps.addLast(now)
        dailyCount += 1
        return Decision.Allowed(snapshotInternal())
    }

    @Synchronized
    fun snapshot(): ClientUsageSnapshot {
        val now = nowMsProvider()
        pruneWindow(now)
        rollDayIfNeeded(now)
        return snapshotInternal()
    }

    private fun pruneWindow(now: Long) {
        while (timestamps.isNotEmpty() && now - timestamps.first() >= windowMs) {
            timestamps.removeFirst()
        }
    }

    private fun rollDayIfNeeded(now: Long) {
        val today = dayKey(now)
        if (today != currentDayKey) {
            currentDayKey = today
            dailyCount = 0
        }
    }

    private fun snapshotInternal(): ClientUsageSnapshot = ClientUsageSnapshot(
        remainingWindow = (maxRequestsPerWindow - timestamps.size).coerceAtLeast(0),
        maxWindow = maxRequestsPerWindow,
        remainingDaily = (dailyQuota - dailyCount).coerceAtLeast(0),
        maxDaily = dailyQuota
    )

    private fun dayKey(nowMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
}
