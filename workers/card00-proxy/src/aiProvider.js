import { generateArchivistReply as generateGeminiReply, sanitizeApiKey, UpstreamAiError } from "./gemini.js";
import { generateOpenAiCompatReply } from "./openaiCompat.js";

export function normalizeProviderName(raw) {
  const lower = String(raw || "").trim().toLowerCase();
  if (!lower) return "";
  if (lower === "gemini" || lower === "google") return "gemini";
  if (lower === "openai-compatible" || lower === "openai" || lower === "openai_compatible") {
    return "openai-compatible";
  }
  return lower;
}

/**
 * Resolves primary and optional fallback provider slots from Worker env bindings.
 * Keeps full backward compatibility with GEMINI_API_KEY and GEMINI_MODEL.
 */
export function resolveProviderConfigs(env = {}) {
  const primaryProvider = normalizeProviderName(env.AI_PROVIDER || "gemini");
  const primaryModel = String(env.AI_MODEL || env.GEMINI_MODEL || "auto").trim();
  const primaryBaseUrl = String(env.AI_BASE_URL || "").trim();
  const primaryKey = sanitizeApiKey(
    env.AI_API_KEY || (primaryProvider === "gemini" ? env.GEMINI_API_KEY : "")
  );

  const primary = {
    provider: primaryProvider,
    apiKey: primaryKey,
    baseUrl: primaryBaseUrl,
    model: primaryModel,
    geminiFallbackModel: String(env.GEMINI_FALLBACK_MODEL || "").trim(),
  };

  const fallbackProvider = normalizeProviderName(env.FALLBACK_AI_PROVIDER || "");
  const fallbackBaseUrl = String(env.FALLBACK_AI_BASE_URL || "").trim();
  const fallbackModel = String(
    env.FALLBACK_AI_MODEL || (fallbackProvider === "gemini" ? "auto" : "")
  ).trim();
  const fallbackKey = sanitizeApiKey(
    env.FALLBACK_AI_API_KEY || (fallbackProvider === "gemini" ? env.GEMINI_API_KEY : "")
  );

  const fallbackReady =
    Boolean(fallbackProvider) &&
    Boolean(fallbackKey) &&
    (fallbackProvider === "gemini" || (Boolean(fallbackBaseUrl) && Boolean(fallbackModel)));

  const fallback = fallbackReady
    ? {
        provider: fallbackProvider,
        apiKey: fallbackKey,
        baseUrl: fallbackBaseUrl,
        model: fallbackModel,
        geminiFallbackModel: "",
      }
    : null;

  return { primary, fallback };
}

async function invokeSlot(
  slot,
  { message, image = null, history, context, mode, targetCardCount, targetSubject, maxCards, maxOutputTokens, fetchFn }
) {
  if (slot.provider === "gemini") {
    const result = await generateGeminiReply({
      apiKey: slot.apiKey,
      primaryModel: slot.model || "auto",
      fallbackModel: slot.geminiFallbackModel,
      message,
      image,
      history,
      context,
      mode,
      targetCardCount,
      targetSubject,
      maxCards,
      maxOutputTokens,
      fetchFn,
    });
    return { ...result, provider: "gemini" };
  }

  if (slot.provider === "openai-compatible") {
    const result = await generateOpenAiCompatReply({
      apiKey: slot.apiKey,
      baseUrl: slot.baseUrl,
      model: slot.model,
      message,
      history,
      context,
      mode,
      targetCardCount,
      targetSubject,
      maxCards,
      maxOutputTokens,
      fetchFn,
    });
    return { ...result, provider: "openai-compatible" };
  }

  throw new UpstreamAiError(
    "server_misconfigured",
    `Unsupported AI_PROVIDER: ${slot.provider}`,
    500
  );
}

/**
 * Executes primary provider and automatically fails over to optional secondary provider
 * if primary encounters quota/rate limits, server errors, or auth/availability failures.
 */
export async function generateWithFailover({
  env,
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
  const { primary, fallback } = resolveProviderConfigs(env);

  if (!primary.apiKey) {
    if (fallback) {
      const fb = await invokeSlot(fallback, {
        message,
        image,
        history,
        context,
        mode,
        targetCardCount,
        targetSubject,
        maxCards,
        maxOutputTokens,
        fetchFn,
      });
      return { ...fb, usedFallback: true };
    }
    throw new UpstreamAiError(
      "server_misconfigured",
      "No AI API key configured on the server (set AI_API_KEY or GEMINI_API_KEY).",
      500
    );
  }

  try {
    const res = await invokeSlot(primary, {
      message,
      image,
      history,
      context,
      mode,
      targetCardCount,
      targetSubject,
      maxCards,
      maxOutputTokens,
      fetchFn,
    });
    return { ...res, usedFallback: false };
  } catch (primaryErr) {
    if (!fallback) {
      throw primaryErr;
    }

    console.warn("Card00 primary provider failed, trying fallback provider", {
      primaryProvider: primary.provider,
      fallbackProvider: fallback.provider,
      reason: primaryErr?.code || primaryErr?.message,
    });

    const fb = await invokeSlot(fallback, {
      message,
      image,
      history,
      context,
      mode,
      targetCardCount,
      targetSubject,
      maxCards,
      maxOutputTokens,
      fetchFn,
    });
    return { ...fb, usedFallback: true };
  }
}
