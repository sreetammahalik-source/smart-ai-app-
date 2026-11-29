import crypto from 'node:crypto';

const FIREBASE_JWKS_URL =
  'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com';

let cachedJwks = { keys: [], expiresAtMs: 0 };

export async function verifyFirebaseIdToken(authHeader, { projectId, fetchFn = fetch, nowSecondsFn = () => Math.floor(Date.now() / 1000) }) {
  if (typeof authHeader !== 'string' || !authHeader.startsWith('Bearer ')) {
    return { ok: false, status: 401, error: 'Missing Bearer authentication token.' };
  }

  const token = authHeader.slice('Bearer '.length).trim();
  const parts = token.split('.');
  if (parts.length !== 3) {
    return { ok: false, status: 401, error: 'Malformed authentication token.' };
  }

  let header;
  let claims;
  try {
    header = JSON.parse(decodeBase64Url(parts[0]).toString('utf8'));
    claims = JSON.parse(decodeBase64Url(parts[1]).toString('utf8'));
  } catch {
    return { ok: false, status: 401, error: 'Unable to parse authentication token.' };
  }

  if (header.alg !== 'RS256' || typeof header.kid !== 'string' || !header.kid) {
    return { ok: false, status: 401, error: 'Unsupported token algorithm or key ID.' };
  }

  const nowSeconds = nowSecondsFn();
  const expectedIssuer = `https://securetoken.google.com/${projectId}`;

  if (claims.aud !== projectId || claims.iss !== expectedIssuer) {
    return { ok: false, status: 401, error: 'Token project or issuer mismatch.' };
  }
  if (typeof claims.sub !== 'string' || claims.sub.trim().length === 0 || claims.sub.length > 128) {
    return { ok: false, status: 401, error: 'Token subject is missing.' };
  }
  if (typeof claims.exp !== 'number' || claims.exp <= nowSeconds) {
    return { ok: false, status: 401, error: 'Authentication token has expired.' };
  }
  if (typeof claims.iat !== 'number' || claims.iat > nowSeconds + 300) {
    return { ok: false, status: 401, error: 'Authentication token issue time is invalid.' };
  }

  try {
    const jwk = await findJwkByKid(header.kid, fetchFn);
    if (!jwk) {
      return { ok: false, status: 401, error: 'Unknown signing key for authentication token.' };
    }

    const publicKey = crypto.createPublicKey({ key: jwk, format: 'jwk' });
    const signingInput = Buffer.from(`${parts[0]}.${parts[1]}`, 'utf8');
    const signature = decodeBase64Url(parts[2]);

    const verified = crypto.verify('RSA-SHA256', signingInput, publicKey, signature);
    if (!verified) {
      return { ok: false, status: 401, error: 'Invalid authentication token signature.' };
    }

    return {
      ok: true,
      uid: claims.sub,
      email: typeof claims.email === 'string' ? claims.email : null,
    };
  } catch {
    return { ok: false, status: 503, error: 'Authentication verification service is temporarily unavailable.' };
  }
}

async function findJwkByKid(kid, fetchFn) {
  const nowMs = Date.now();
  if (cachedJwks.expiresAtMs > nowMs && cachedJwks.keys.length > 0) {
    const hit = cachedJwks.keys.find((key) => key.kid === kid);
    if (hit) return hit;
  }

  const response = await fetchFn(FIREBASE_JWKS_URL, {
    method: 'GET',
    signal: AbortSignal.timeout(5000),
  });
  if (!response.ok) {
    throw new Error(`JWKS HTTP ${response.status}`);
  }

  const body = await response.json();
  const keys = Array.isArray(body?.keys) ? body.keys : [];
  const cacheControl = response.headers?.get?.('cache-control') || '';
  const maxAgeMatch = cacheControl.match(/max-age=(\d+)/i);
  const ttlMs = maxAgeMatch ? Number.parseInt(maxAgeMatch[1], 10) * 1000 : 3_600_000;

  cachedJwks = {
    keys,
    expiresAtMs: nowMs + Math.max(60_000, ttlMs),
  };

  return keys.find((key) => key.kid === kid) || null;
}

function decodeBase64Url(segment) {
  const normalized = segment.replace(/-/g, '+').replace(/_/g, '/');
  const padLength = (4 - (normalized.length % 4)) % 4;
  return Buffer.from(normalized + '='.repeat(padLength), 'base64');
}
