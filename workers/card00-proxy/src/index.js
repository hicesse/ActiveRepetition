import { AuthError, createFirebaseTokenVerifier } from "./firebaseAuth.js";
import { createRateLimiter } from "./rateLimit.js";
import { parseChatRequest, ValidationError } from "./prompt.js";
import { UpstreamAiError } from "./gemini.js";
import { generateWithFailover, resolveProviderConfigs } from "./aiProvider.js";
import {
  evaluateInputGuardrail,
  sanitizeHistoryTurns,
  enforceOutputGuardrail,
} from "./guardrail.js";

function jsonResponse(payload, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

function errorResponse(code, message, status = 400, extraHeaders = {}) {
  return jsonResponse({ error: { code, message } }, status, extraHeaders);
}

function parseIntEnv(value, fallback) {
  const parsed = Number.parseInt(String(value ?? ""), 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function extractBearerToken(request) {
  const authHeader = request.headers.get("Authorization") || "";
  const match = authHeader.match(/^Bearer\s+(.+)$/i);
  return match ? match[1].trim() : "";
}

/**
 * Factory allowing isolated dependency injection in unit tests.
 */
export function createWorkerHandler({
  fetchFn = globalThis.fetch.bind(globalThis),
  nowSecFn = () => Math.floor(Date.now() / 1000),
  nowMsFn = () => Date.now(),
  jwksUrl,
} = {}) {
  const verifiersByProject = new Map();
  const rateLimiter = createRateLimiter({ nowMsFn });

  function getVerifier(projectId) {
    let verifier = verifiersByProject.get(projectId);
    if (!verifier) {
      verifier = createFirebaseTokenVerifier({
        projectId,
        fetchFn,
        jwksUrl,
        nowSecFn,
      });
      verifiersByProject.set(projectId, verifier);
    }
    return verifier;
  }

  async function handleFetch(request, env = {}) {
    const url = new URL(request.url);
    const pathname = url.pathname;
    const aiEnabled = String(env.AI_ENABLED ?? "true").toLowerCase() !== "false";
    const { primary, fallback } = resolveProviderConfigs(env);

    if (pathname === "/health") {
      if (request.method !== "GET") {
        return errorResponse("method_not_allowed", "Use GET /health", 405, { Allow: "GET" });
      }
      return jsonResponse({
        ok: true,
        service: "active-repetition-card00",
        aiEnabled,
        provider: primary.provider,
        model: primary.model,
        fallbackConfigured: Boolean(fallback),
      });
    }

    if (pathname !== "/v1/chat") {
      return errorResponse("not_found", "Endpoint not found", 404);
    }

    if (request.method !== "POST") {
      return errorResponse("method_not_allowed", "Use POST /v1/chat", 405, { Allow: "POST" });
    }

    if (!aiEnabled) {
      return errorResponse(
        "ai_disabled",
        "Card #00 AI assistant is temporarily paused. Please try again later.",
        503
      );
    }

    if (!primary.apiKey && !fallback) {
      return errorResponse(
        "server_misconfigured",
        "AI proxy key is not configured on the server.",
        500
      );
    }

    const projectId = env.FIREBASE_PROJECT_ID || "activerepetition";
    const idToken = extractBearerToken(request);

    let user;
    try {
      user = await getVerifier(projectId).verify(idToken);
    } catch (err) {
      if (err instanceof AuthError) {
        return errorResponse(err.code, err.message, err.status);
      }
      return errorResponse("auth_failed", "Authentication failed", 401);
    }

    const perMinute = parseIntEnv(env.RATE_LIMIT_PER_MINUTE, 6);
    const perDay = parseIntEnv(env.RATE_LIMIT_PER_DAY, 40);
    const quota = rateLimiter.consume(user.uid, { perMinute, perDay });

    if (!quota.allowed) {
      const msg =
        quota.reason === "daily_limit"
          ? "Daily Card #00 message limit reached. Come back tomorrow!"
          : `You're sending messages too quickly. Try again in ${quota.retryAfterSeconds}s.`;
      return errorResponse("rate_limited", msg, 429, {
        "Retry-After": String(quota.retryAfterSeconds),
      });
    }

    let rawBody;
    try {
      rawBody = await request.json();
    } catch {
      return errorResponse("invalid_json", "Request body must be valid JSON", 400);
    }

    let chatInput;
    try {
      chatInput = parseChatRequest(rawBody, {
        maxUserMessageChars: parseIntEnv(env.MAX_USER_MESSAGE_CHARS, 1200),
        maxNotesChars: parseIntEnv(env.MAX_NOTES_MODE_CHARS, 4000),
        maxHistoryTurns: parseIntEnv(env.MAX_HISTORY_TURNS, 8),
      });
    } catch (err) {
      if (err instanceof ValidationError) {
        return errorResponse(err.code, err.message, err.status);
      }
      return errorResponse("invalid_request", "Invalid chat payload", 400);
    }

    // Pre-LLM Guardrail Gate: block jailbreaks & direct coding requests locally (0 tokens, 0 AI calls)
    const inputGuard = evaluateInputGuardrail(chatInput.message, { mode: chatInput.mode });
    if (!inputGuard.allowed) {
      return jsonResponse({
        reply: inputGuard.reply,
        cards: [],
        meta: {
          provider: "guardrail",
          model: "local-gate",
          blocked: true,
          blockReason: inputGuard.reason,
          usedFallback: false,
          remainingMinute: quota.remainingMinute,
          remainingDay: quota.remainingDay,
        },
      });
    }

    const safeHistory = sanitizeHistoryTurns(chatInput.history);

    const isNotesMode = chatInput.mode === "generate_notes";
    const maxOutputTokens = isNotesMode
      ? parseIntEnv(env.MAX_NOTES_OUTPUT_TOKENS, 2600)
      : parseIntEnv(env.MAX_OUTPUT_TOKENS, 700);
    const maxCards = isNotesMode ? (chatInput.targetCardCount || 15) : 6;

    try {
      const rawResult = await generateWithFailover({
        env,
        message: chatInput.message,
        image: chatInput.image,
        history: safeHistory,
        context: chatInput.context,
        mode: chatInput.mode,
        targetCardCount: chatInput.targetCardCount,
        targetSubject: chatInput.targetSubject,
        maxCards,
        maxOutputTokens,
        fetchFn,
      });

      const result = enforceOutputGuardrail(rawResult);

      return jsonResponse({
        reply: result.reply,
        cards: result.cards,
        meta: {
          provider: result.provider,
          model: result.model,
          blocked: Boolean(result.outputFiltered),
          usedFallback: Boolean(result.usedFallback),
          remainingMinute: quota.remainingMinute,
          remainingDay: quota.remainingDay,
        },
      });
    } catch (err) {
      if (err instanceof UpstreamAiError) {
        console.error("Card00 upstream error", {
          code: err.code,
          httpStatus: err.httpStatus,
          reason: err.upstreamReason,
          model: err.model,
          message: err.message,
        });

        let publicMessage;
        if (err.code === "invalid_api_key") {
          publicMessage =
            "Server AI API key is invalid. Please update AI_API_KEY / GEMINI_API_KEY in Cloudflare Workers.";
        } else if (err.status === 429) {
          publicMessage =
            "Card #00 is busy right now (provider quota reached). Please try again in a minute.";
        } else if (err.httpStatus === 403) {
          publicMessage =
            "AI API access was denied (HTTP 403). Check API key restrictions or region.";
        } else if (err.httpStatus === 404) {
          publicMessage = `Selected AI model (${err.model || primary.model}) is unavailable (HTTP 404).`;
        } else if (err.httpStatus === 400) {
          const safeHint = String(err.message || "").slice(0, 120);
          publicMessage = safeHint
            ? `AI request rejected (HTTP 400): ${safeHint}`
            : "AI request was rejected (HTTP 400).";
        } else {
          publicMessage = `Card #00 couldn't reach the AI service right now (HTTP ${err.httpStatus || err.status}). Please try again.`;
        }
        return errorResponse(err.code, publicMessage, err.status);
      }
      console.error("Card00 unexpected error", err);
      return errorResponse("internal_error", "Unexpected server error", 500);
    }
  }

  return { fetch: handleFetch };
}

const defaultWorker = createWorkerHandler();

export default {
  fetch(request, env, ctx) {
    return defaultWorker.fetch(request, env, ctx);
  },
};
