package com.example.ai

import com.example.BuildConfig
import com.example.data.MockAiResponder
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.google.firebase.auth.FirebaseAuth
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

interface AiGatewayService {
    val backendMode: AiBackendMode
    val backendBaseUrl: String

    fun currentUsageSnapshot(): ClientUsageSnapshot

    suspend fun sendChatRequest(
        tool: AiTool?,
        prompt: String,
        history: List<ChatMessage>,
        attachedImage: AttachedImage?,
        turnNumber: Int,
        simulateError: Boolean,
        fastMode: Boolean
    ): AiGatewayResponse
}

fun interface IdTokenProvider {
    suspend fun getIdToken(): String?
}

fun interface BackendHttpTransport {
    suspend fun postJson(url: String, bearerToken: String, jsonBody: String): HttpTransportResult
}

data class HttpTransportResult(
    val statusCode: Int,
    val body: String
)

class FirebaseIdTokenProvider(
    private val auth: FirebaseAuth
) : IdTokenProvider {
    override suspend fun getIdToken(): String? {
        val user = auth.currentUser ?: return null
        return runCatching { user.getIdToken(false).await().token }.getOrNull()
    }
}

class HttpUrlConnectionBackendTransport(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000
) : BackendHttpTransport {
    override suspend fun postJson(
        url: String,
        bearerToken: String,
        jsonBody: String
    ): HttpTransportResult = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $bearerToken")
        }
        try {
            connection.outputStream.use { stream ->
                stream.write(jsonBody.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val input = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = input?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpTransportResult(statusCode = code, body = body)
        } finally {
            connection.disconnect()
        }
    }
}

class SmartAiGatewayService(
    backendUrl: String = BuildConfig.SMART_AI_BACKEND_URL,
    private val imagePreparer: AiImageRequestPreparer = NoOpAiImageRequestPreparer(),
    private val rateLimiter: ClientRateLimiter = ClientRateLimiter(),
    private val idTokenProvider: IdTokenProvider = IdTokenProvider { null },
    private val transport: BackendHttpTransport = HttpUrlConnectionBackendTransport()
) : AiGatewayService {

    override val backendBaseUrl: String = backendUrl.trim().trimEnd('/')

    override val backendMode: AiBackendMode =
        if (backendBaseUrl.isNotEmpty()) AiBackendMode.REMOTE_BACKEND_CONFIGURED
        else AiBackendMode.LOCAL_ARCHITECTURE_ONLY

    override fun currentUsageSnapshot(): ClientUsageSnapshot = rateLimiter.snapshot()

    override suspend fun sendChatRequest(
        tool: AiTool?,
        prompt: String,
        history: List<ChatMessage>,
        attachedImage: AttachedImage?,
        turnNumber: Int,
        simulateError: Boolean,
        fastMode: Boolean
    ): AiGatewayResponse {
        // 1. Input validation
        val sanitizedPrompt = when (val validation = AiInputValidator.validatePrompt(prompt)) {
            is AiInputValidator.Result.Invalid ->
                return AiGatewayResponse.ValidationError(validation.errorMessage)
            is AiInputValidator.Result.Valid -> validation.sanitizedPrompt
        }

        // 2. Image payload preparation (never calls paid image AI APIs)
        val preparedImageResult = imagePreparer.prepare(attachedImage)
        if (preparedImageResult.isFailure) {
            return AiGatewayResponse.ValidationError(
                preparedImageResult.exceptionOrNull()?.message
                    ?: "Could not prepare the attached image."
            )
        }
        val preparedImage = preparedImageResult.getOrNull()
        val imageValidationError = AiInputValidator.validatePreparedImage(preparedImage)
        if (imageValidationError != null) {
            return AiGatewayResponse.ValidationError(imageValidationError)
        }

        // 3. Route across the 8 specialized AI tools
        val route = AiToolRouter.resolveRoute(
            tool = tool,
            hasImageAttachment = preparedImage != null
        )

        // 4. Rate limit & daily usage quota check
        val usageAfterConsume = when (val rateDecision = rateLimiter.tryConsume()) {
            is ClientRateLimiter.Decision.Blocked -> {
                return AiGatewayResponse.RateLimited(
                    retryAfterSeconds = rateDecision.retryAfterSeconds,
                    message = rateDecision.message,
                    usage = rateDecision.usage
                )
            }
            is ClientRateLimiter.Decision.Allowed -> rateDecision.usage
        }

        // 5. Local architecture mode when remote backend URL has not been deployed yet
        if (backendMode == AiBackendMode.LOCAL_ARCHITECTURE_ONLY) {
            delay(if (fastMode) 450L else 950L)

            if (simulateError) {
                return AiGatewayResponse.ServiceUnavailable(
                    message = "I couldn't complete that simulated request right now. Check your prototype settings or tap Retry below to regenerate this response.",
                    code = "SIMULATED_ERROR"
                )
            }

            val simulatedReply = MockAiResponder.generateReply(
                prompt = sanitizedPrompt,
                tool = tool,
                attachedImage = attachedImage,
                turnNumber = turnNumber
            )
            return AiGatewayResponse.Success(
                replyText = simulatedReply,
                routeId = route.routeId,
                isSimulated = true,
                usage = usageAfterConsume
            )
        }

        // 6. Remote secure backend call (never includes private AI API keys on device)
        if (!isAllowedBackendUrl(backendBaseUrl)) {
            return AiGatewayResponse.ValidationError(
                "Backend URL must use HTTPS (except localhost/10.0.2.2 during local development)."
            )
        }

        val idToken = idTokenProvider.getIdToken()
        if (idToken.isNullOrBlank()) {
            return AiGatewayResponse.Unauthorized(
                "Please sign in again so the backend can verify your account."
            )
        }

        val requestJson = buildRequestJson(
            route = route,
            prompt = sanitizedPrompt,
            history = history,
            preparedImage = preparedImage
        )

        return try {
            val httpResult = transport.postJson(
                url = "$backendBaseUrl/api/v1/ai/chat",
                bearerToken = idToken,
                jsonBody = requestJson
            )
            parseRemoteResponse(httpResult, route.routeId, usageAfterConsume)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            AiGatewayResponse.Timeout(
                "The AI backend timed out before replying. Please try again with a shorter prompt."
            )
        } catch (_: IOException) {
            AiGatewayResponse.ServiceUnavailable(
                message = "Could not reach the AI backend server. Check your internet connection or server deployment.",
                code = "NETWORK_UNAVAILABLE"
            )
        } catch (e: Exception) {
            AiGatewayResponse.Failed(
                e.localizedMessage ?: "Unexpected error while calling the AI backend."
            )
        }
    }

    private fun buildRequestJson(
        route: AiToolRoute,
        prompt: String,
        history: List<ChatMessage>,
        preparedImage: PreparedImagePayload?
    ): String {
        val trimmedHistory = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(AiInputValidator.MAX_HISTORY_MESSAGES)

        return buildString {
            append("{")
            append("\"toolId\":\"").append(escapeJson(route.toolId)).append("\",")
            append("\"prompt\":\"").append(escapeJson(prompt)).append("\",")
            append("\"history\":[")
            trimmedHistory.forEachIndexed { index, msg ->
                if (index > 0) append(",")
                append("{\"role\":\"").append(escapeJson(msg.role.name)).append("\",")
                append("\"text\":\"").append(escapeJson(msg.text.take(AiInputValidator.MAX_PROMPT_LENGTH))).append("\"}")
            }
            append("]")
            if (preparedImage != null) {
                append(",\"imageAttachment\":{")
                append("\"label\":\"").append(escapeJson(preparedImage.label)).append("\",")
                when (preparedImage) {
                    is PreparedImagePayload.EncodedBytes -> {
                        append("\"mimeType\":\"").append(escapeJson(preparedImage.mimeType)).append("\",")
                        append("\"base64Data\":\"").append(escapeJson(preparedImage.base64Data)).append("\"")
                    }
                    is PreparedImagePayload.SampleAsset -> {
                        append("\"sampleAssetKey\":\"").append(escapeJson(preparedImage.sampleAssetKey)).append("\"")
                    }
                }
                append("}")
            }
            append("}")
        }
    }

    private fun parseRemoteResponse(
        httpResult: HttpTransportResult,
        fallbackRouteId: String,
        fallbackUsage: ClientUsageSnapshot
    ): AiGatewayResponse {
        val parsed = SimpleJsonReader.parseObject(httpResult.body)
        val serverMessage = parsed["message"] as? String
        val serverCode = (parsed["code"] as? String)?.takeIf { it.isNotBlank() }
            ?: "HTTP_${httpResult.statusCode}"

        return when (httpResult.statusCode) {
            in 200..299 -> {
                val reply = (parsed["reply"] as? String)?.trim().orEmpty()
                if (reply.isEmpty()) {
                    AiGatewayResponse.Failed("The AI backend returned an empty reply.")
                } else {
                    @Suppress("UNCHECKED_CAST")
                    val usageMap = parsed["usage"] as? Map<String, Any?>
                    val remainingWindow = (usageMap?.get("remainingWindow") as? Number)?.toInt()
                        ?: fallbackUsage.remainingWindow
                    val remainingDaily = (usageMap?.get("remainingDaily") as? Number)?.toInt()
                        ?: fallbackUsage.remainingDaily
                    AiGatewayResponse.Success(
                        replyText = reply,
                        routeId = (parsed["routeId"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackRouteId,
                        isSimulated = (parsed["simulated"] as? Boolean) ?: false,
                        usage = ClientUsageSnapshot(
                            remainingWindow = remainingWindow,
                            maxWindow = fallbackUsage.maxWindow,
                            remainingDaily = remainingDaily,
                            maxDaily = fallbackUsage.maxDaily
                        )
                    )
                }
            }
            400, 413, 415 -> AiGatewayResponse.ValidationError(
                serverMessage ?: "Your request failed backend input validation."
            )
            401, 403 -> AiGatewayResponse.Unauthorized(
                serverMessage ?: "Your session could not be verified. Please sign in again."
            )
            429 -> AiGatewayResponse.RateLimited(
                retryAfterSeconds = (parsed["retryAfterSeconds"] as? Number)?.toInt() ?: 30,
                message = serverMessage ?: "Rate limit reached. Please wait a moment and retry.",
                usage = fallbackUsage
            )
            504 -> AiGatewayResponse.Timeout(
                serverMessage ?: "The AI request timed out on the backend server."
            )
            502, 503 -> AiGatewayResponse.ServiceUnavailable(
                message = serverMessage ?: "The AI service is currently unavailable.",
                code = serverCode
            )
            else -> AiGatewayResponse.Failed(
                serverMessage ?: "Backend request failed (HTTP ${httpResult.statusCode})."
            )
        }
    }

    private fun isAllowedBackendUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return scheme == "https" ||
            (scheme == "http" && (host == "10.0.2.2" || host == "127.0.0.1" || host == "localhost"))
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
    }
}

private object SimpleJsonReader {
    fun parseObject(json: String): Map<String, Any?> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val parser = Parser(json)
            parser.skipWhitespace()
            if (parser.peek() == '{') parser.readObject() else emptyMap()
        }.getOrDefault(emptyMap())
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun peek(): Char? = if (pos < src.length) src[pos] else null

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun readObject(): Map<String, Any?> {
            val map = mutableMapOf<String, Any?>()
            pos++ // '{'
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                if (peek() == ':') pos++
                skipWhitespace()
                map[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> return map
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            val list = mutableListOf<Any?>()
            pos++ // '['
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                skipWhitespace()
                list.add(readValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> return list
                }
            }
            return list
        }

        private fun readValue(): Any? {
            skipWhitespace()
            return when (peek()) {
                '"' -> readString()
                '{' -> readObject()
                '[' -> readArray()
                't' -> {
                    if (src.startsWith("true", pos)) { pos += 4; true } else null
                }
                'f' -> {
                    if (src.startsWith("false", pos)) { pos += 5; false } else null
                }
                'n' -> {
                    if (src.startsWith("null", pos)) { pos += 4; null } else null
                }
                else -> readNumber()
            }
        }

        private fun readString(): String {
            if (peek() != '"') return ""
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> if (pos < src.length) {
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun readNumber(): Number? {
            val start = pos
            while (pos < src.length && src[pos] in "0123456789.-+eE") pos++
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
        }
    }
}
