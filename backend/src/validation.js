export const SUPPORTED_TOOL_IDS = new Set([
  'coding',
  'website',
  'app_development',
  'image_understanding',
  'writing',
  'study',
  'business',
  'debugging',
  'general',
]);

const ALLOWED_IMAGE_MIME_TYPES = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
]);

const ALLOWED_SAMPLE_ASSET_KEYS = new Set([
  'img_sample_workspace',
]);

const MAX_PROMPT_LENGTH = 4000;
const MAX_HISTORY_ITEMS = 12;
const MAX_HISTORY_TEXT_LENGTH = 4000;
const MAX_IMAGE_BASE64_BYTES = 2 * 1024 * 1024; // 2 MB decoded cap

export function validateAiChatRequest(payload) {
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return { ok: false, error: 'Request body must be a JSON object.' };
  }

  const rawToolId = payload.toolId == null ? 'general' : payload.toolId;
  if (typeof rawToolId !== 'string') {
    return { ok: false, error: 'toolId must be a string.' };
  }
  const toolId = rawToolId.trim().toLowerCase() || 'general';
  if (!SUPPORTED_TOOL_IDS.has(toolId)) {
    return { ok: false, error: 'Unsupported AI tool selected.' };
  }

  if (typeof payload.prompt !== 'string') {
    return { ok: false, error: 'Prompt must be a string.' };
  }
  const prompt = sanitizeText(payload.prompt);
  if (prompt.length === 0) {
    return { ok: false, error: 'Please enter a message before sending.' };
  }
  if (prompt.length > MAX_PROMPT_LENGTH) {
    return {
      ok: false,
      error: `Message is too long (maximum ${MAX_PROMPT_LENGTH} characters).`,
    };
  }

  const historyResult = validateHistory(payload.history);
  if (!historyResult.ok) {
    return historyResult;
  }

  const imageResult = validateImageAttachment(payload.imageAttachment);
  if (!imageResult.ok) {
    return imageResult;
  }

  return {
    ok: true,
    value: {
      toolId,
      prompt,
      history: historyResult.value,
      imageAttachment: imageResult.value,
    },
  };
}

function validateHistory(rawHistory) {
  if (rawHistory == null) {
    return { ok: true, value: [] };
  }
  if (!Array.isArray(rawHistory)) {
    return { ok: false, error: 'Conversation history must be an array.' };
  }
  if (rawHistory.length > MAX_HISTORY_ITEMS) {
    return { ok: false, error: `History cannot exceed ${MAX_HISTORY_ITEMS} messages.` };
  }

  const normalized = [];
  for (const item of rawHistory) {
    if (!item || typeof item !== 'object' || Array.isArray(item)) {
      return { ok: false, error: 'Each history entry must be an object.' };
    }
    const role = typeof item.role === 'string' ? item.role.trim().toUpperCase() : '';
    if (role !== 'USER' && role !== 'ASSISTANT') {
      return { ok: false, error: 'History role must be USER or ASSISTANT.' };
    }
    if (typeof item.text !== 'string') {
      return { ok: false, error: 'History text must be a string.' };
    }
    const text = sanitizeText(item.text);
    if (text.length === 0 || text.length > MAX_HISTORY_TEXT_LENGTH) {
      return { ok: false, error: 'History message length is invalid.' };
    }
    normalized.push({ role, text });
  }

  return { ok: true, value: normalized };
}

function validateImageAttachment(rawImage) {
  if (rawImage == null) {
    return { ok: true, value: null };
  }
  if (typeof rawImage !== 'object' || Array.isArray(rawImage)) {
    return { ok: false, error: 'Image attachment must be an object.' };
  }

  const label = typeof rawImage.label === 'string'
    ? sanitizeText(rawImage.label).slice(0, 120)
    : 'Attached Image';

  // Reject arbitrary external URLs to prevent SSRF
  if (rawImage.url != null || rawImage.uri != null) {
    return {
      ok: false,
      error: 'External image URLs are not accepted; upload validated image bytes or a demo key.',
    };
  }

  if (rawImage.sampleAssetKey != null) {
    if (typeof rawImage.sampleAssetKey !== 'string' || !ALLOWED_SAMPLE_ASSET_KEYS.has(rawImage.sampleAssetKey)) {
      return { ok: false, error: 'Unsupported sample image key.' };
    }
    return {
      ok: true,
      value: {
        kind: 'sample_asset',
        sampleAssetKey: rawImage.sampleAssetKey,
        mimeType: 'image/jpeg',
        byteSize: 0,
        label,
      },
    };
  }

  const mimeType = typeof rawImage.mimeType === 'string' ? rawImage.mimeType.trim().toLowerCase() : '';
  if (!ALLOWED_IMAGE_MIME_TYPES.has(mimeType)) {
    return { ok: false, error: 'Unsupported image format. Use JPEG, PNG, or WebP.' };
  }

  if (typeof rawImage.base64Data !== 'string' || rawImage.base64Data.trim().length === 0) {
    return { ok: false, error: 'Image payload is missing base64 image bytes.' };
  }

  const cleanBase64 = rawImage.base64Data.trim();
  if (!/^[A-Za-z0-9+/=]+$/.test(cleanBase64)) {
    return { ok: false, error: 'Invalid base64 image encoding.' };
  }

  const decodedBytes = Buffer.byteLength(cleanBase64, 'base64');
  if (decodedBytes <= 0 || decodedBytes > MAX_IMAGE_BASE64_BYTES) {
    return {
      ok: false,
      error: 'Image exceeds the 2 MB server upload limit.',
    };
  }

  return {
    ok: true,
    value: {
      kind: 'uploaded_bytes',
      mimeType,
      base64Data: cleanBase64,
      byteSize: decodedBytes,
      label,
    },
  };
}

function sanitizeText(value) {
  // Strip null bytes and non-printable control characters except newlines/tabs
  return value.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, '').trim();
}
