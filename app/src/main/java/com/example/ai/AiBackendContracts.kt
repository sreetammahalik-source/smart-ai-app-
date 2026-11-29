package com.example.ai

import com.example.model.AiTool

enum class AiBackendMode {
    LOCAL_ARCHITECTURE_ONLY,
    REMOTE_BACKEND_CONFIGURED
}

data class AiToolRoute(
    val toolId: String,
    val routeId: String,
    val displayName: String,
    val supportsImages: Boolean
)

object AiToolRouter {
    fun resolveRoute(tool: AiTool?, hasImageAttachment: Boolean): AiToolRoute {
        val effectiveTool = if (hasImageAttachment) AiTool.IMAGE_UNDERSTANDING else tool
        return when (effectiveTool) {
            AiTool.CODING -> AiToolRoute("coding", "route_coding", "Coding", false)
            AiTool.WEBSITE -> AiToolRoute("website", "route_website", "Website", false)
            AiTool.APP_DEVELOPMENT -> AiToolRoute("app_development", "route_app_development", "App Development", false)
            AiTool.IMAGE_UNDERSTANDING -> AiToolRoute("image_understanding", "route_image_understanding", "Image Understanding", true)
            AiTool.WRITING -> AiToolRoute("writing", "route_writing", "Writing", false)
            AiTool.STUDY -> AiToolRoute("study", "route_study", "Study", false)
            AiTool.BUSINESS -> AiToolRoute("business", "route_business", "Business", false)
            AiTool.DEBUGGING -> AiToolRoute("debugging", "route_debugging", "Debugging", false)
            null -> AiToolRoute("general", "route_general", "General Assistant", false)
        }
    }
}

sealed interface PreparedImagePayload {
    val label: String
    val mimeType: String
    val byteSize: Int

    data class EncodedBytes(
        override val label: String,
        override val mimeType: String,
        override val byteSize: Int,
        val base64Data: String
    ) : PreparedImagePayload

    data class SampleAsset(
        override val label: String,
        val sampleAssetKey: String,
        override val mimeType: String = "image/jpeg",
        override val byteSize: Int = 0
    ) : PreparedImagePayload
}

data class ClientUsageSnapshot(
    val remainingWindow: Int = 20,
    val maxWindow: Int = 20,
    val remainingDaily: Int = 100,
    val maxDaily: Int = 100
)

sealed interface AiGatewayResponse {
    data class Success(
        val replyText: String,
        val routeId: String,
        val isSimulated: Boolean,
        val usage: ClientUsageSnapshot
    ) : AiGatewayResponse

    data class ValidationError(
        val message: String
    ) : AiGatewayResponse

    data class RateLimited(
        val retryAfterSeconds: Int,
        val message: String,
        val usage: ClientUsageSnapshot
    ) : AiGatewayResponse

    data class Timeout(
        val message: String
    ) : AiGatewayResponse

    data class ServiceUnavailable(
        val message: String,
        val code: String
    ) : AiGatewayResponse

    data class Unauthorized(
        val message: String
    ) : AiGatewayResponse

    data class Failed(
        val message: String
    ) : AiGatewayResponse
}
