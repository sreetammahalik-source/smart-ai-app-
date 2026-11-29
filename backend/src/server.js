import http from 'node:http';
import { pathToFileURL } from 'node:url';
import { loadConfig } from './config.js';
import { verifyFirebaseIdToken } from './authMiddleware.js';
import { RateLimiter } from './rateLimiter.js';
import { validateAiChatRequest } from './validation.js';
import { getSupportedToolSummaries, routeToolRequest } from './toolRouter.js';
import { AiGatewayService } from './aiGatewayService.js';

export function createSmartAiBackendServer({
  config = loadConfig(),
  verifyToken = (authHeader, cfg) => verifyFirebaseIdToken(authHeader, { projectId: cfg.firebaseProjectId }),
  rateLimiter = new RateLimiter({
    windowMs: config.rateLimitWindowMs,
    maxRequests: config.rateLimitMaxRequests,
    dailyQuota: config.dailyUserQuota,
  }),
  gatewayService = new AiGatewayService({ config }),
} = {}) {
  return http.createServer(async (req, res) => {
    try {
      applySecurityAndCorsHeaders(req, res, config);

      if (req.method === 'OPTIONS') {
        res.statusCode = 204;
        res.end();
        return;
      }

      const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);

      if (req.method === 'GET' && url.pathname === '/health') {
        sendJson(res, 200, {
          status: 'ok',
          service: 'smart-ai-backend',
          providerConfigured: Boolean(config.aiProviderApiKey && config.aiProviderBaseUrl),
          paidImageAiEnabled: config.enablePaidImageAi,
          supportedTools: getSupportedToolSummaries(),
        });
        return;
      }

      if (req.method === 'POST' && url.pathname === '/api/v1/ai/chat') {
        const authResult = await verifyToken(req.headers.authorization, config);
        if (!authResult.ok) {
          sendJson(res, authResult.status || 401, {
            ok: false,
            code: 'UNAUTHORIZED',
            message: authResult.error || 'Authentication required.',
          });
          return;
        }

        const quotaResult = rateLimiter.consume(authResult.uid);
        if (!quotaResult.allowed) {
          res.setHeader('Retry-After', String(quotaResult.retryAfterSeconds));
          sendJson(res, 429, {
            ok: false,
            code: quotaResult.reason === 'daily_quota' ? 'DAILY_QUOTA_EXCEEDED' : 'RATE_LIMIT_EXCEEDED',
            retryAfterSeconds: quotaResult.retryAfterSeconds,
            message: quotaResult.message,
          });
          return;
        }

        const rawBodyResult = await readJsonBody(req, config.maxBodyBytes);
        if (!rawBodyResult.ok) {
          sendJson(res, rawBodyResult.status, {
            ok: false,
            code: rawBodyResult.code,
            message: rawBodyResult.error,
          });
          return;
        }

        const validation = validateAiChatRequest(rawBodyResult.value);
        if (!validation.ok) {
          sendJson(res, 400, {
            ok: false,
            code: 'VALIDATION_ERROR',
            message: validation.error,
          });
          return;
        }

        const routed = routeToolRequest(validation.value);
        const gatewayResult = await gatewayService.handleRequest(routed, { uid: authResult.uid });

        sendJson(res, gatewayResult.status, {
          ...gatewayResult.body,
          usage: {
            remainingWindow: quotaResult.remainingWindow,
            remainingDaily: quotaResult.remainingDaily,
          },
        });
        return;
      }

      sendJson(res, 404, {
        ok: false,
        code: 'NOT_FOUND',
        message: 'Endpoint not found.',
      });
    } catch {
      sendJson(res, 500, {
        ok: false,
        code: 'INTERNAL_SERVER_ERROR',
        message: 'Unexpected server error. Please try again.',
      });
    }
  });
}

function applySecurityAndCorsHeaders(req, res, config) {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Cache-Control', 'no-store');

  const origin = req.headers.origin;
  if (origin && config.allowedOrigins.includes(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
  }
}

function sendJson(res, statusCode, payload) {
  const serialized = JSON.stringify(payload);
  res.statusCode = statusCode;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.end(serialized);
}

async function readJsonBody(req, maxBytes) {
  const contentType = String(req.headers['content-type'] || '').toLowerCase();
  if (!contentType.includes('application/json')) {
    return {
      ok: false,
      status: 415,
      code: 'UNSUPPORTED_MEDIA_TYPE',
      error: 'Content-Type must be application/json.',
    };
  }

  return new Promise((resolve) => {
    let totalBytes = 0;
    const chunks = [];
    let settled = false;

    req.on('data', (chunk) => {
      if (settled) return;
      totalBytes += chunk.length;
      if (totalBytes > maxBytes) {
        settled = true;
        resolve({
          ok: false,
          status: 413,
          code: 'PAYLOAD_TOO_LARGE',
          error: 'Request payload exceeds size limit.',
        });
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });

    req.on('end', () => {
      if (settled) return;
      settled = true;
      try {
        const text = Buffer.concat(chunks).toString('utf8');
        const parsed = JSON.parse(text);
        resolve({ ok: true, value: parsed });
      } catch {
        resolve({
          ok: false,
          status: 400,
          code: 'INVALID_JSON',
          error: 'Request body contains invalid JSON.',
        });
      }
    });

    req.on('error', () => {
      if (settled) return;
      settled = true;
      resolve({
        ok: false,
        status: 400,
        code: 'READ_ERROR',
        error: 'Unable to read request body.',
      });
    });
  });
}

const isDirectRun =
  process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (isDirectRun) {
  const config = loadConfig();
  const server = createSmartAiBackendServer({ config });
  server.listen(config.port, () => {
    console.log(`SMART AI backend listening on port ${config.port}`);
  });
}
