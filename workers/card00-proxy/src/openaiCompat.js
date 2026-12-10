import { buildSystemInstruction, normalizeArchivistOutput } from "./prompt.js";
import { sanitizeApiKey, UpstreamAiError } from "./gemini.js";

function normalizeBaseUrl(rawUrl) {
  if (typeof rawUrl !== "string") return "";
  let trimmed = rawUrl.trim();
  while (trimmed.endsWith("/")) {
    trimmed = trimmed.slice(0, -1);
  }
  return trimmed;
}

export function buildOpenAiRequestBody({
  model,
  message,
  history,
  context,
  mode = "chat",
  targetCardCount = null,
  targetSubject = null,
  maxOutputTokens = 700,
  includeJsonResponseFormat = true,
}) {
  const messages = [
    {
      role: "system",
      content: buildSystemInstruction(context, { mode, targetCardCount, targetSubject }),
    },
  ];

  for (const turn of history) {
    messages.push({
      role: turn.role === "model" ? "assistant" : "user",
      content: turn.text,
    });
  }

  messages.push({
    role: "user",
    content: message,
  });

  const tokenCap = mode === "generate_notes" ? 3000 : 1200;
  const body = {
    model,
    messages,
    temperature: 0.4,
    max_tokens: Math.max(128, Math.min(Number(maxOutputTokens) || 700, tokenCap)),
  };

  if (includeJsonResponseFormat) {
    body.response_format = { type: "json_object" };
  }

  return body;
}

async function invokeOpenAiCompat({ apiKey, baseUrl, requestBody, maxCards, fetchFn }) {
  const url = `${baseUrl}/chat/completions`;
  const response = await fetchFn(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Bearer ${apiKey}`,
    },
    body: JSON.stringify(requestBody),
  });

  if (!response.ok) {
    let upstreamMessage = "";
    let upstreamReason = "";
    try {
      const errJson = await response.json();
      upstreamMessage = errJson?.error?.message || "";
      upstreamReason = errJson?.error?.code || errJson?.error?.type || "";
    } catch {
      // ignore parse failure
    }

    const code =
      response.status === 401
        ? "invalid_api_key"
        : response.status === 429
          ? "upstream_rate_limited"
          : `upstream_http_${response.status}`;

    throw new UpstreamAiError(
      code,
      upstreamMessage || `OpenAI-compatible API returned HTTP ${response.status}`,
      response.status === 429 ? 429 : response.status >= 500 ? 503 : 502,
      { httpStatus: response.status, upstreamReason, model: requestBody.model }
    );
  }

  const json = await response.json();
  const content = json?.choices?.[0]?.message?.content;
  let rawText = "";
  if (typeof content === "string") {
    rawText = content.trim();
  } else if (Array.isArray(content)) {
    rawText = content
      .map((part) => (typeof part?.text === "string" ? part.text : ""))
      .join("")
      .trim();
  }

  if (!rawText) {
    throw new UpstreamAiError(
      "empty_upstream_response",
      "Upstream model returned an empty response",
      502,
      { model: requestBody.model }
    );
  }

  const normalized = normalizeArchivistOutput(rawText, { maxCards });
  return {
    ...normalized,
    model: json?.model || requestBody.model,
  };
}

/**
 * Calls any OpenAI-compatible Chat Completions endpoint (OpenAI, Groq, OpenRouter,
 * DeepSeek, Upstage, Together, Mistral, etc.). Retries once without response_format
 * if the provider rejects json_object mode with HTTP 400.
 */
export async function generateOpenAiCompatReply({
  apiKey,
  baseUrl,
  model,
  message,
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
  const cleanBaseUrl = normalizeBaseUrl(baseUrl);
  const cleanModel = typeof model === "string" ? model.trim() : "";

  if (!cleanKey) {
    throw new UpstreamAiError("server_misconfigured", "OpenAI-compatible API key is not configured", 500);
  }
  if (!cleanBaseUrl || !/^https:\/\//i.test(cleanBaseUrl)) {
    throw new UpstreamAiError(
      "server_misconfigured",
      "AI_BASE_URL must be a valid https:// URL for openai-compatible provider",
      500
    );
  }
  if (!cleanModel) {
    throw new UpstreamAiError(
      "server_misconfigured",
      "AI_MODEL must be set for openai-compatible provider",
      500
    );
  }

  const bodyWithFormat = buildOpenAiRequestBody({
    model: cleanModel,
    message,
    history,
    context,
    mode,
    targetCardCount,
    targetSubject,
    maxOutputTokens,
    includeJsonResponseFormat: true,
  });

  try {
    return await invokeOpenAiCompat({
      apiKey: cleanKey,
      baseUrl: cleanBaseUrl,
      requestBody: bodyWithFormat,
      maxCards,
      fetchFn,
    });
  } catch (err) {
    if (
      err instanceof UpstreamAiError &&
      err.httpStatus === 400 &&
      /response_format|json_object/i.test(err.message || "")
    ) {
      const bodyPlain = buildOpenAiRequestBody({
        model: cleanModel,
        message,
        history,
        context,
        mode,
        targetCardCount,
        targetSubject,
        maxOutputTokens,
        includeJsonResponseFormat: false,
      });
      return await invokeOpenAiCompat({
        apiKey: cleanKey,
        baseUrl: cleanBaseUrl,
        requestBody: bodyPlain,
        maxCards,
        fetchFn,
      });
    }
    throw err;
  }
}
