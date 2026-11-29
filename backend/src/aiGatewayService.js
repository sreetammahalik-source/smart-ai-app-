export class AiGatewayService {
  constructor({ config, fetchFn = fetch }) {
    this.config = config;
    this.fetchFn = fetchFn;
  }

  async handleRequest(routedRequest, { uid }) {
    if (routedRequest.imageAttachment && !this.config.enablePaidImageAi) {
      return {
        status: 503,
        body: {
          ok: false,
          code: 'PAID_IMAGE_AI_DISABLED',
          routeId: routedRequest.routeId,
          message:
            'Image payload validated and routed safely, but paid image AI APIs are disabled on the server (ENABLE_PAID_IMAGE_AI=false).',
          imageSummary: {
            kind: routedRequest.imageAttachment.kind,
            mimeType: routedRequest.imageAttachment.mimeType,
            byteSize: routedRequest.imageAttachment.byteSize,
            label: routedRequest.imageAttachment.label,
          },
        },
      };
    }

    if (!this.config.aiProviderApiKey || !this.config.aiProviderBaseUrl) {
      return {
        status: 503,
        body: {
          ok: false,
          code: 'AI_PROVIDER_NOT_CONFIGURED',
          routeId: routedRequest.routeId,
          message:
            'AI backend route is ready, but server-side AI provider credentials are not configured yet.',
        },
      };
    }

    const upstreamPayload = {
      routeId: routedRequest.routeId,
      toolId: routedRequest.toolId,
      systemInstruction: routedRequest.systemInstruction,
      temperature: routedRequest.temperature,
      maxOutputTokens: routedRequest.maxOutputTokens,
      prompt: routedRequest.prompt,
      history: routedRequest.history,
      userReference: uid,
      imageAttachment: routedRequest.imageAttachment
        ? {
            kind: routedRequest.imageAttachment.kind,
            mimeType: routedRequest.imageAttachment.mimeType,
            base64Data: routedRequest.imageAttachment.base64Data || null,
            sampleAssetKey: routedRequest.imageAttachment.sampleAssetKey || null,
          }
        : null,
    };

    try {
      const response = await this.fetchFn(this.config.aiProviderBaseUrl, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${this.config.aiProviderApiKey}`,
        },
        body: JSON.stringify(upstreamPayload),
        signal: AbortSignal.timeout(this.config.requestTimeoutMs),
      });

      if (response.status === 429) {
        return {
          status: 429,
          body: {
            ok: false,
            code: 'UPSTREAM_RATE_LIMITED',
            routeId: routedRequest.routeId,
            message: 'The upstream AI service is temporarily rate limited. Please retry shortly.',
          },
        };
      }

      if (!response.ok) {
        return {
          status: 502,
          body: {
            ok: false,
            code: 'UPSTREAM_PROVIDER_ERROR',
            routeId: routedRequest.routeId,
            message: 'The AI service returned an error. Please try again in a moment.',
          },
        };
      }

      const data = await response.json();
      const replyText = typeof data?.reply === 'string' ? data.reply.trim() : '';
      if (!replyText) {
        return {
          status: 502,
          body: {
            ok: false,
            code: 'EMPTY_AI_RESPONSE',
            routeId: routedRequest.routeId,
            message: 'The AI service returned an empty response. Please try again.',
          },
        };
      }

      return {
        status: 200,
        body: {
          ok: true,
          routeId: routedRequest.routeId,
          toolId: routedRequest.toolId,
          reply: replyText,
          simulated: false,
        },
      };
    } catch (err) {
      if (err && (err.name === 'TimeoutError' || err.name === 'AbortError')) {
        return {
          status: 504,
          body: {
            ok: false,
            code: 'AI_REQUEST_TIMEOUT',
            routeId: routedRequest.routeId,
            message: 'The AI request timed out before finishing. Please try a shorter prompt.',
          },
        };
      }

      return {
        status: 503,
        body: {
          ok: false,
          code: 'AI_SERVICE_UNAVAILABLE',
          routeId: routedRequest.routeId,
          message: 'The AI backend could not reach the upstream AI service right now.',
        },
      };
    }
  }
}
