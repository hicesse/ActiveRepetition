import { buildGeminiRequestBody, normalizeArchivistOutput } from "./prompt.js";

const GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";
const MODEL_CACHE_TTL_MS = 60 * 60 * 1000; // 1 hour
const EXCLUDED_MODEL_PATTERNS = [
  /image/i,
  /tts/i,
  /audio/i,
  /live/i,
  /embedding/i,
  /aqa/i,
  /veo/i,
  /imagen/i,
  /robotics/i,
  /computer-use/i,
  /deep-research/i,
  /gemma/i,
];

let cachedDiscoveredModels = [];
let cachedDiscoveredAtMs = 0;

export class UpstreamAiError extends Error {
  constructor(code, message, status = 502, { httpStatus = 0, upstreamReason = "", model = "" } = {}) {
    super(message);
    this.name = "UpstreamAiError";
    this.code = code;
    this.status = status;
    this.httpStatus = httpStatus;
    this.upstreamReason = upstreamReason;
    this.model = model;
  }
}

export function sanitizeApiKey(rawKey) {
  if (typeof rawKey !== "string") return "";
  return rawKey.trim().replace(/^["']+|["']+$/g, "").trim();
}

export function clearDiscoveredModelCache() {
  cachedDiscoveredModels = [];
  cachedDiscoveredAtMs = 0;
}

function parseVersionScore(modelId) {
  const match = modelId.match(/^gemini-(\d+)(?:\.(\d+))?/i);
  if (!match) return 0;
  const major = Number.parseInt(match[1], 10) || 0;
  const minor = Number.parseInt(match[2] || "0", 10) || 0;
  return major * 100 + minor;
}

/**
 * Ranks available Gemini text models favoring stable free-tier flash-lite -> flash -> general.
 */
export function rankDiscoveredModels(modelsPayload) {
  const items = Array.isArray(modelsPayload?.models) ? modelsPayload.models : [];
  const candidates = [];

  for (const item of items) {
    if (!item || typeof item.name !== "string") continue;
    const methods = Array.isArray(item.supportedGenerationMethods)
      ? item.supportedGenerationMethods
      : [];
    if (!methods.includes("generateContent")) continue;

    const id = item.name.replace(/^models\//, "").trim();
    if (!id.toLowerCase().startsWith("gemini-")) continue;
    if (EXCLUDED_MODEL_PATTERNS.some((re) => re.test(id))) continue;

    const lower = id.toLowerCase();
    const isLite = lower.includes("flash-lite");
    const isFlash = lower.includes("flash");
    const isPreviewOrExp = lower.includes("preview") || lower.includes("exp");
    const isLatestAlias = lower === "gemini-flash-lite-latest" || lower === "gemini-flash-latest";
    const versionScore = parseVersionScore(lower);

    let tierScore = 0;
    if (lower === "gemini-flash-lite-latest") {
      tierScore = 5000;
    } else if (isLite && !isPreviewOrExp) {
      tierScore = 4000 + versionScore;
    } else if (lower === "gemini-flash-latest") {
      tierScore = 3500;
    } else if (isFlash && !isPreviewOrExp) {
      tierScore = 3000 + versionScore;
    } else if (isLite) {
      tierScore = 2500 + versionScore;
    } else if (isFlash) {
      tierScore = 2000 + versionScore;
    } else if (!isPreviewOrExp && !isLatestAlias) {
      tierScore = 1000 + versionScore;
    } else {
      tierScore = 500 + versionScore;
    }

    candidates.push({ id, tierScore });
  }

  candidates.sort((a, b) => b.tierScore - a.tierScore);
  return candidates.map((c) => c.id);
}

async function discoverFlashCandidates({ apiKey, fetchFn, forceRefresh = false }) {
  const now = Date.now();
  if (!forceRefresh && cachedDiscoveredModels.length > 0 && now - cachedDiscoveredAtMs < MODEL_CACHE_TTL_MS) {
    return cachedDiscoveredModels;
  }

  const res = await fetchFn(`${GEMINI_API_BASE}?pageSize=100`, {
    method: "GET",
    headers: {
      Accept: "application/json",
      "x-goog-api-key": apiKey,
    },
  });

  if (!res.ok) {
    let upstreamMessage = "";
    let upstreamReason = "";
    try {
      const errJson = await res.json();
      upstreamMessage = errJson?.error?.message || "";
      upstreamReason = errJson?.error?.details?.[0]?.reason || errJson?.error?.status || "";
    } catch {
      // ignore
    }
    const code = upstreamReason === "API_KEY_INVALID" ? "invalid_api_key" : `upstream_http_${res.status}`;
    throw new UpstreamAiError(
      code,
      upstreamMessage || `Gemini models list returned HTTP ${res.status}`,
      res.status === 429 ? 429 : res.status >= 500 ? 503 : 502,
      { httpStatus: res.status, upstreamReason, model: "auto" }
    );
  }

  const json = await res.json();
  const ranked = rankDiscoveredModels(json);
  if (ranked.length === 0) {
    throw new UpstreamAiError(
      "no_models_available",
      "No compatible Gemini text models were returned for this API key",
      502,
      { httpStatus: 404, model: "auto" }
    );
  }

  cachedDiscoveredModels = ranked;
  cachedDiscoveredAtMs = now;
  return ranked;
}

function extractTextFromGeminiResponse(payload) {
  const candidates = payload?.candidates;
  if (!Array.isArray(candidates) || candidates.length === 0) {
    return "";
  }
  const parts = candidates[0]?.content?.parts;
  if (!Array.isArray(parts)) return "";
  return parts
    .map((p) => (typeof p?.text === "string" ? p.text : ""))
    .join("")
    .trim();
}

async function invokeModel({ apiKey, model, requestBody, maxCards, fetchFn }) {
  const url = `${GEMINI_API_BASE}/${encodeURIComponent(model)}:generateContent`;
  const response = await fetchFn(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": apiKey,
    },
    body: JSON.stringify(requestBody),
  });

  if (!response.ok) {
    let upstreamMessage = "";
    let upstreamReason = "";
    try {
      const errJson = await response.json();
      upstreamMessage = errJson?.error?.message || "";
      upstreamReason =
        errJson?.error?.details?.[0]?.reason ||
        errJson?.error?.status ||
        "";
    } catch {
      // ignore parse failure
    }

    const code =
      upstreamReason === "API_KEY_INVALID"
        ? "invalid_api_key"
        : response.status === 429
          ? "upstream_rate_limited"
          : `upstream_http_${response.status}`;

    throw new UpstreamAiError(
      code,
      upstreamMessage || `Gemini API returned HTTP ${response.status}`,
      response.status === 429 ? 429 : response.status >= 500 ? 503 : 502,
      { httpStatus: response.status, upstreamReason, model }
    );
  }

  const json = await response.json();
  const rawText = extractTextFromGeminiResponse(json);
  const finishReason = json?.candidates?.[0]?.finishReason || "";

  if (!rawText) {
    if (finishReason === "SAFETY") {
      return {
        reply: "I can't help with that request. Try asking about your study topics or flashcards.",
        cards: [],
        model,
      };
    }
    throw new UpstreamAiError(
      "empty_upstream_response",
      "Gemini returned an empty response",
      502,
      { model }
    );
  }

  const normalized = normalizeArchivistOutput(rawText, { maxCards });
  return {
    ...normalized,
    model,
  };
}

/**
 * Calls Gemini with automatic model discovery ("auto") or explicit primary + fallback models.
 * Automatically falls back on 404/429/503 across up to 3 candidate models so deprecations never break chat.
 */
export async function generateArchivistReply({
  apiKey,
  primaryModel = "auto",
  fallbackModel = "",
  message,
  image = null,
  history,
  context,
  mode = "chat",
  targetCardCount = null,
  targetSubject = null,
  maxCards = 6,
  maxOutputTokens = 700,
  fetchFn = globalThis.fetch.bind(globalThis),
}) {
  const cleanKey = sanitizeApiKey(apiKey);
  if (!cleanKey) {
    throw new UpstreamAiError("server_misconfigured", "GEMINI_API_KEY is not configured", 500);
  }

  const requestBody = buildGeminiRequestBody({
    message,
    image,
    history,
    context,
    mode,
    targetCardCount,
    targetSubject,
    maxOutputTokens,
    includeThinkingConfig: false,
  });

  const orderedCandidates = [];
  const wantsAuto = !primaryModel || primaryModel.trim().toLowerCase() === "auto";

  if (!wantsAuto) {
    orderedCandidates.push(primaryModel.trim());
    if (fallbackModel && fallbackModel.trim() && fallbackModel.trim() !== primaryModel.trim()) {
      orderedCandidates.push(fallbackModel.trim());
    }
  } else {
    const discovered = await discoverFlashCandidates({ apiKey: cleanKey, fetchFn });
    orderedCandidates.push(...discovered.slice(0, 3));
  }

  let lastError = null;
  let triedDiscovery = wantsAuto;

  for (let i = 0; i < orderedCandidates.length && i < 3; i += 1) {
    const model = orderedCandidates[i];
    try {
      return await invokeModel({
        apiKey: cleanKey,
        model,
        requestBody,
        maxCards,
        fetchFn,
      });
    } catch (err) {
      lastError = err;
      if (!(err instanceof UpstreamAiError)) {
        throw err;
      }
      if (err.code === "invalid_api_key" || err.httpStatus === 403) {
        throw err;
      }

      const retryable = err.httpStatus === 404 || err.httpStatus === 429 || err.httpStatus === 503;
      if (!retryable) {
        throw err;
      }

      // If an explicit model returned 404 and no more explicit fallbacks remain, auto-discover live models once
      if (err.httpStatus === 404 && !triedDiscovery && i === orderedCandidates.length - 1) {
        triedDiscovery = true;
        try {
          const discovered = await discoverFlashCandidates({
            apiKey: cleanKey,
            fetchFn,
            forceRefresh: true,
          });
          for (const d of discovered) {
            if (!orderedCandidates.includes(d)) {
              orderedCandidates.push(d);
            }
          }
        } catch {
          // Keep original error if discovery also fails
        }
      }
    }
  }

  throw lastError || new UpstreamAiError("upstream_error", "No Gemini model succeeded", 502);
}
