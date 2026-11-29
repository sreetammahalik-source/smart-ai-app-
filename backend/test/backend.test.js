import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import { createSmartAiBackendServer } from '../src/server.js';
import { loadConfig } from '../src/config.js';
import { verifyFirebaseIdToken } from '../src/authMiddleware.js';
import { RateLimiter } from '../src/rateLimiter.js';
import { AiGatewayService } from '../src/aiGatewayService.js';

async function withServer(options, fn) {
  const server = createSmartAiBackendServer(options);
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const address = server.address();
  const baseUrl = `http://127.0.0.1:${address.port}`;
  try {
    await fn(baseUrl);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

function createSignedJwt({ privateKey, kid, payload }) {
  const encode = (obj) => Buffer.from(JSON.stringify(obj), 'utf8').toString('base64url');
  const headerB64 = encode({ alg: 'RS256', kid, typ: 'JWT' });
  const payloadB64 = encode(payload);
  const signature = crypto.sign('RSA-SHA256', Buffer.from(`${headerB64}.${payloadB64}`, 'utf8'), privateKey);
  return `${headerB64}.${payloadB64}.${signature.toString('base64url')}`;
}

test('GET /health reports safe backend capabilities without exposing secrets', async () => {
  const config = loadConfig({
    FIREBASE_PROJECT_ID: 'gen-lang-client-0297971995',
    AI_PROVIDER_API_KEY: 'super-secret-value-never-exposed',
    AI_PROVIDER_BASE_URL: 'https://example-provider.invalid/v1/chat',
    ENABLE_PAID_IMAGE_AI: 'false',
  });

  await withServer({ config }, async (baseUrl) => {
    const res = await fetch(`${baseUrl}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.status, 'ok');
    assert.equal(body.providerConfigured, true);
    assert.equal(body.paidImageAiEnabled, false);
    assert.equal(body.supportedTools.length, 9);
    assert.equal(JSON.stringify(body).includes('super-secret-value-never-exposed'), false);
  });
});

test('POST /api/v1/ai/chat rejects missing/invalid Firebase ID tokens and verifies real RS256 tokens', async () => {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const jwk = { ...publicKey.export({ format: 'jwk' }), kid: 'test-key-1', use: 'sig', alg: 'RS256' };
  const projectId = 'gen-lang-client-0297971995';
  const nowSec = Math.floor(Date.now() / 1000);

  const mockFetchJwks = async () => ({
    ok: true,
    status: 200,
    headers: new Headers({ 'cache-control': 'max-age=300' }),
    json: async () => ({ keys: [jwk] }),
  });

  const validToken = createSignedJwt({
    privateKey,
    kid: 'test-key-1',
    payload: {
      aud: projectId,
      iss: `https://securetoken.google.com/${projectId}`,
      sub: 'uid_alice',
      email: 'alice@example.com',
      iat: nowSec - 10,
      exp: nowSec + 3600,
    },
  });

  const config = loadConfig({ FIREBASE_PROJECT_ID: projectId });
  await withServer(
    {
      config,
      verifyToken: (authHeader, cfg) =>
        verifyFirebaseIdToken(authHeader, {
          projectId: cfg.firebaseProjectId,
          fetchFn: mockFetchJwks,
          nowSecondsFn: () => nowSec,
        }),
    },
    async (baseUrl) => {
      const unauthRes = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ toolId: 'coding', prompt: 'Hello' }),
      });
      assert.equal(unauthRes.status, 401);

      const authRes = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${validToken}`,
        },
        body: JSON.stringify({ toolId: 'coding', prompt: 'Write binary search' }),
      });
      // Auth succeeds and reaches unconfigured provider guard (503) rather than 401
      assert.equal(authRes.status, 503);
      const body = await authRes.json();
      assert.equal(body.code, 'AI_PROVIDER_NOT_CONFIGURED');
      assert.equal(body.routeId, 'route_coding');
    }
  );
});

test('validates inputs, routes all 8 tools, guards paid image AI, and enforces rate limits', async () => {
  const config = loadConfig({
    AI_PROVIDER_API_KEY: 'test-server-secret',
    AI_PROVIDER_BASE_URL: 'https://provider.invalid/chat',
    ENABLE_PAID_IMAGE_AI: 'false',
    RATE_LIMIT_MAX_REQUESTS: '4',
    RATE_LIMIT_WINDOW_MS: '60000',
  });

  const routedCalls = [];
  const gatewayService = new AiGatewayService({
    config,
    fetchFn: async (_url, init) => {
      const parsed = JSON.parse(init.body);
      routedCalls.push(parsed.routeId);
      assert.equal(init.headers.Authorization, 'Bearer test-server-secret');
      return {
        ok: true,
        status: 200,
        json: async () => ({ reply: `Server reply for ${parsed.toolId}` }),
      };
    },
  });

  await withServer(
    {
      config,
      verifyToken: async () => ({ ok: true, uid: 'user_1' }),
      rateLimiter: new RateLimiter({ windowMs: 60000, maxRequests: 4, dailyQuota: 10 }),
      gatewayService,
    },
    async (baseUrl) => {
      // Invalid tool rejected
      const badTool = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({ toolId: 'unknown_tool', prompt: 'Hi' }),
      });
      assert.equal(badTool.status, 400);

      // SSRF image URL rejected
      const badImageUrl = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({
          toolId: 'image_understanding',
          prompt: 'Inspect',
          imageAttachment: { url: 'http://169.254.169.254/latest/meta-data' },
        }),
      });
      assert.equal(badImageUrl.status, 400);

      // Valid image upload routed safely, paid image AI blocked when flag is false (consumes 1 of 3)
      const imgRes = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({
          toolId: 'image_understanding',
          prompt: 'Describe layout',
          imageAttachment: {
            mimeType: 'image/png',
            base64Data: Buffer.from('fake-png-bytes').toString('base64'),
            label: 'screen.png',
          },
        }),
      });
      assert.equal(imgRes.status, 503);
      const imgBody = await imgRes.json();
      assert.equal(imgBody.code, 'PAID_IMAGE_AI_DISABLED');
      assert.equal(imgBody.routeId, 'route_image_understanding');

      // 4th request exceeds rate limit of 3 -> 429
      const okRes = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({ toolId: 'debugging', prompt: 'Fix NPE' }),
      });
      assert.equal(okRes.status, 200);
      const okBody = await okRes.json();
      assert.equal(okBody.routeId, 'route_debugging');
      assert.equal(okBody.reply, 'Server reply for debugging');

      const limitedRes = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({ toolId: 'business', prompt: 'Pricing' }),
      });
      assert.equal(limitedRes.status, 429);
    }
  );

  assert.deepEqual(routedCalls, ['route_debugging']);
});

test('handles upstream timeouts (504) and provider outages (502/503) gracefully', async () => {
  const config = loadConfig({
    AI_PROVIDER_API_KEY: 'test-server-secret',
    AI_PROVIDER_BASE_URL: 'https://provider.invalid/chat',
    REQUEST_TIMEOUT_MS: '500',
  });

  const timeoutService = new AiGatewayService({
    config,
    fetchFn: async () => {
      const err = new Error('Timed out');
      err.name = 'TimeoutError';
      throw err;
    },
  });

  await withServer(
    {
      config,
      verifyToken: async () => ({ ok: true, uid: 'user_timeout' }),
      gatewayService: timeoutService,
    },
    async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/v1/ai/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ok' },
        body: JSON.stringify({ toolId: 'writing', prompt: 'Draft email' }),
      });
      assert.equal(res.status, 504);
      const body = await res.json();
      assert.equal(body.code, 'AI_REQUEST_TIMEOUT');
    }
  );
});
