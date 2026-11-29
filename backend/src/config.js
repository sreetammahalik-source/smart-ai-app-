export function loadConfig(env = process.env) {
  const allowedOrigins = (env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);

  return Object.freeze({
    port: parsePositiveInt(env.PORT, 8080),
    firebaseProjectId: (env.FIREBASE_PROJECT_ID || 'gen-lang-client-0297971995').trim(),
    aiProviderApiKey: (env.AI_PROVIDER_API_KEY || '').trim(),
    aiProviderBaseUrl: (env.AI_PROVIDER_BASE_URL || '').trim(),
    allowedOrigins,
    rateLimitWindowMs: parsePositiveInt(env.RATE_LIMIT_WINDOW_MS, 60_000),
    rateLimitMaxRequests: parsePositiveInt(env.RATE_LIMIT_MAX_REQUESTS, 20),
    dailyUserQuota: parsePositiveInt(env.DAILY_USER_QUOTA, 100),
    requestTimeoutMs: parsePositiveInt(env.REQUEST_TIMEOUT_MS, 15_000),
    maxBodyBytes: parsePositiveInt(env.MAX_BODY_BYTES, 3 * 1024 * 1024),
    enablePaidImageAi: String(env.ENABLE_PAID_IMAGE_AI || 'false').toLowerCase() === 'true',
  });
}

function parsePositiveInt(raw, fallback) {
  const parsed = Number.parseInt(String(raw || ''), 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}
