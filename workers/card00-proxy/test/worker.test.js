import test from "node:test";
import assert from "node:assert/strict";

import { createWorkerHandler } from "../src/index.js";
import { createFirebaseTokenVerifier, AuthError } from "../src/firebaseAuth.js";
import { createRateLimiter } from "../src/rateLimit.js";
import { parseChatRequest, buildGeminiRequestBody, normalizeArchivistOutput } from "../src/prompt.js";
import {
  sanitizeApiKey,
  rankDiscoveredModels,
  clearDiscoveredModelCache,
} from "../src/gemini.js";

function toBase64Url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function encodeJson(obj) {
  return toBase64Url(new TextEncoder().encode(JSON.stringify(obj)));
}

async function generateTestKeyPair(kid = "test-kid-1") {
  const keyPair = await crypto.subtle.generateKey(
    {
      name: "RSASSA-PKCS1-v1_5",
      modulusLength: 2048,
      publicExponent: new Uint8Array([1, 0, 1]),
      hash: "SHA-256",
    },
    true,
    ["sign", "verify"]
  );
  const publicJwk = await crypto.subtle.exportKey("jwk", keyPair.publicKey);
  return {
    kid,
    privateKey: keyPair.privateKey,
    publicJwk: { ...publicJwk, kid, use: "sig", alg: "RS256" },
  };
}

async function signJwt(privateKey, header, payload) {
  const headerB64 = encodeJson(header);
  const payloadB64 = encodeJson(payload);
  const signingInput = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", privateKey, signingInput);
  return `${headerB64}.${payloadB64}.${toBase64Url(new Uint8Array(sig))}`;
}

function makeValidClaims(nowSec, overrides = {}) {
  return {
    iss: "https://securetoken.google.com/active-repetition",
    aud: "active-repetition",
    sub: "uid_alice_123",
    iat: nowSec - 60,
    auth_time: nowSec - 60,
    exp: nowSec + 3600,
    email: "Alice.Student@gmail.com",
    email_verified: true,
    name: "Alice",
    firebase: {
      sign_in_provider: "google.com",
    },
    ...overrides,
  };
}

function jsonHttpResponse(obj, status = 200, headers = {}) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "Content-Type": "application/json", ...headers },
  });
}

test("Firebase ID Token verifier accepts valid Google @gmail.com token and rejects invalid ones", async () => {
  const nowSec = 1_800_000_000;
  const key1 = await generateTestKeyPair("kid-1");
  const key2 = await generateTestKeyPair("kid-2");

  let jwksCallCount = 0;
  let serveSecondKey = false;
  const fakeFetch = async () => {
    jwksCallCount += 1;
    const keys = serveSecondKey ? [key1.publicJwk, key2.publicJwk] : [key1.publicJwk];
    return jsonHttpResponse({ keys }, 200, { "Cache-Control": "public, max-age=3600" });
  };

  const verifier = createFirebaseTokenVerifier({
    projectId: "active-repetition",
    fetchFn: fakeFetch,
    nowSecFn: () => nowSec,
  });

  // 1. Valid token
  const validToken = await signJwt(
    key1.privateKey,
    { alg: "RS256", kid: "kid-1", typ: "JWT" },
    makeValidClaims(nowSec)
  );
  const user = await verifier.verify(validToken);
  assert.equal(user.uid, "uid_alice_123");
  assert.equal(user.email, "alice.student@gmail.com");
  assert.equal(jwksCallCount, 1);

  // 2. Cached JWKS reused on second valid call
  await verifier.verify(validToken);
  assert.equal(jwksCallCount, 1);

  // 3. Key rotation forces single JWKS refresh and succeeds
  serveSecondKey = true;
  const rotatedToken = await signJwt(
    key2.privateKey,
    { alg: "RS256", kid: "kid-2", typ: "JWT" },
    makeValidClaims(nowSec)
  );
  const rotatedUser = await verifier.verify(rotatedToken);
  assert.equal(rotatedUser.uid, "uid_alice_123");
  assert.equal(jwksCallCount, 2);

  // 4. Expired token rejected
  const expiredToken = await signJwt(
    key1.privateKey,
    { alg: "RS256", kid: "kid-1" },
    makeValidClaims(nowSec, { exp: nowSec - 1 })
  );
  await assert.rejects(() => verifier.verify(expiredToken), (err) => {
    assert.ok(err instanceof AuthError);
    assert.equal(err.code, "token_expired");
    assert.equal(err.status, 401);
    return true;
  });

  // 5. Non-gmail email rejected
  const nonGmailToken = await signJwt(
    key1.privateKey,
    { alg: "RS256", kid: "kid-1" },
    makeValidClaims(nowSec, { email: "alice@outlook.com" })
  );
  await assert.rejects(() => verifier.verify(nonGmailToken), (err) => {
    assert.equal(err.code, "gmail_only");
    assert.equal(err.status, 403);
    return true;
  });

  // 6. Unverified email rejected
  const unverifiedToken = await signJwt(
    key1.privateKey,
    { alg: "RS256", kid: "kid-1" },
    makeValidClaims(nowSec, { email_verified: false })
  );
  await assert.rejects(() => verifier.verify(unverifiedToken), (err) => {
    assert.equal(err.code, "email_unverified");
    assert.equal(err.status, 403);
    return true;
  });

  // 7. Non-google provider rejected
  const passwordProviderToken = await signJwt(
    key1.privateKey,
    { alg: "RS256", kid: "kid-1" },
    makeValidClaims(nowSec, { firebase: { sign_in_provider: "password" } })
  );
  await assert.rejects(() => verifier.verify(passwordProviderToken), (err) => {
    assert.equal(err.code, "provider_not_allowed");
    assert.equal(err.status, 403);
    return true;
  });

  // 8. Tampered signature rejected
  const parts = validToken.split(".");
  const tamperedPayload = encodeJson(makeValidClaims(nowSec, { sub: "uid_attacker" }));
  await assert.rejects(
    () => verifier.verify(`${parts[0]}.${tamperedPayload}.${parts[2]}`),
    (err) => {
      assert.equal(err.code, "invalid_signature");
      assert.equal(err.status, 401);
      return true;
    }
  );
});

test("parseChatRequest and buildGeminiRequestBody enforce strict token budgets", () => {
  const longHistory = Array.from({ length: 14 }, (_, idx) => ({
    role: idx % 2 === 0 ? "user" : "assistant",
    text: `Turn ${idx}`,
  }));

  const parsed = parseChatRequest(
    {
      message: "  Buatkan 3 flashcard tentang TCP 3-way handshake  ",
      history: longHistory,
      context: {
        screen: "subject_tasks",
        activeSubject: "Computer Networks",
        subjects: ["Computer Networks", "Operating Systems"],
        dueTodayCount: 4,
        overdueCount: 1,
        totalCards: 32,
        streakDays: 7,
      },
    },
    { maxUserMessageChars: 1200, maxHistoryTurns: 8 }
  );

  assert.equal(parsed.history.length, 8);
  assert.equal(parsed.history[0].text, "Turn 6");
  assert.equal(parsed.history[1].role, "model");

  const geminiReq = buildGeminiRequestBody({ ...parsed, maxOutputTokens: 700 });
  assert.equal(geminiReq.generationConfig.maxOutputTokens, 700);
  assert.equal(geminiReq.generationConfig.responseMimeType, "application/json");
  assert.equal("thinkingConfig" in geminiReq.generationConfig, false);
  assert.equal("tools" in geminiReq, false);
  assert.match(geminiReq.systemInstruction.parts[0].text, /Active subject: Computer Networks/);
  assert.match(geminiReq.systemInstruction.parts[0].text, /Always reply strictly in clear, concise English/);
  assert.match(geminiReq.systemInstruction.parts[0].text, /NEVER act as a coding assistant/);
  assert.equal(geminiReq.contents.length, 9);

  assert.throws(
    () => parseChatRequest({ message: "x".repeat(1201) }, { maxUserMessageChars: 1200 }),
    /message_too_long|exceeds/i
  );
});

test("normalizeArchivistOutput caps cards to 6 and handles code-fenced JSON", () => {
  const manyCards = Array.from({ length: 9 }, (_, i) => ({
    title: `Card ${i + 1}`,
    notes: `Answer ${i + 1}`,
    suggestedSubject: "Algorithms",
  }));
  const raw = "```json\n" + JSON.stringify({ reply: "Siap, ini drafnya.", cards: manyCards }) + "\n```";
  const normalized = normalizeArchivistOutput(raw);
  assert.equal(normalized.reply, "Siap, ini drafnya.");
  assert.equal(normalized.cards.length, 6);
  assert.equal(normalized.cards[0].suggestedSubject, "Algorithms");
});

test("Rate limiter enforces per-minute and per-day limits and resets next UTC day", () => {
  let nowMs = Date.UTC(2026, 11, 1, 10, 0, 0);
  const limiter = createRateLimiter({
    perMinute: 2,
    perDay: 3,
    nowMsFn: () => nowMs,
  });

  assert.equal(limiter.consume("u1").allowed, true);
  assert.equal(limiter.consume("u1").allowed, true);

  const minuteBlocked = limiter.consume("u1");
  assert.equal(minuteBlocked.allowed, false);
  assert.equal(minuteBlocked.reason, "minute_limit");
  assert.ok(minuteBlocked.retryAfterSeconds > 0);

  // Advance 61s: minute window clears, 3rd daily message allowed
  nowMs += 61_000;
  assert.equal(limiter.consume("u1").allowed, true);

  // 4th daily message blocked by daily limit
  const dayBlocked = limiter.consume("u1");
  assert.equal(dayBlocked.allowed, false);
  assert.equal(dayBlocked.reason, "daily_limit");

  // Advance to next UTC day: daily count resets
  nowMs = Date.UTC(2026, 11, 2, 0, 0, 5);
  assert.equal(limiter.consume("u1").allowed, true);
});

test("Worker end-to-end: /health, auth check, kill switch, Gemini header key, and 429 fallback", async () => {
  const nowSec = 1_800_000_000;
  const nowMs = nowSec * 1000;
  const key = await generateTestKeyPair("kid-e2e");
  const validToken = await signJwt(
    key.privateKey,
    { alg: "RS256", kid: "kid-e2e" },
    makeValidClaims(nowSec)
  );

  const geminiCalls = [];
  let failPrimaryWith429 = false;

  const fakeFetch = async (url, init = {}) => {
    if (String(url).includes("googleapis.com/service_accounts")) {
      return jsonHttpResponse({ keys: [key.publicJwk] });
    }
    if (String(url).includes("generativelanguage.googleapis.com")) {
      geminiCalls.push({ url: String(url), headers: init.headers });
      // Ensure API key is NEVER in the URL query string
      assert.equal(String(url).includes("key="), false);
      assert.equal(init.headers["x-goog-api-key"], "test-secret-key");

      if (failPrimaryWith429 && String(url).includes("gemini-2.5-flash-lite")) {
        return jsonHttpResponse({ error: { message: "Quota exceeded" } }, 429);
      }

      return jsonHttpResponse({
        candidates: [
          {
            finishReason: "STOP",
            content: {
              parts: [
                {
                  text: JSON.stringify({
                    reply: "Ini 1 draf kartu untukmu.",
                    cards: [
                      {
                        title: "What is SM-2 ease factor?",
                        notes: "Multiplier starting at 2.5 that adjusts interval growth based on recall quality.",
                        suggestedSubject: "Study Skills",
                      },
                    ],
                  }),
                },
              ],
            },
          },
        ],
      });
    }
    throw new Error(`Unexpected fetch URL: ${url}`);
  };

  const worker = createWorkerHandler({
    fetchFn: fakeFetch,
    nowSecFn: () => nowSec,
    nowMsFn: () => nowMs,
  });

  const baseEnv = {
    FIREBASE_PROJECT_ID: "active-repetition",
    GEMINI_API_KEY: "test-secret-key",
    GEMINI_MODEL: "gemini-2.5-flash-lite",
    GEMINI_FALLBACK_MODEL: "gemini-2.5-flash",
    AI_ENABLED: "true",
    RATE_LIMIT_PER_MINUTE: "6",
    RATE_LIMIT_PER_DAY: "40",
  };

  // 1. Health endpoint
  const healthRes = await worker.fetch(new Request("https://worker.test/health"), baseEnv);
  assert.equal(healthRes.status, 200);
  const healthJson = await healthRes.json();
  assert.equal(healthJson.ok, true);
  assert.equal(healthJson.model, "gemini-2.5-flash-lite");

  // 2. Missing auth rejected
  const unauthRes = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message: "Halo" }),
    }),
    baseEnv
  );
  assert.equal(unauthRes.status, 401);

  // 3. Kill switch pauses AI cleanly
  const pausedRes = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "Halo" }),
    }),
    { ...baseEnv, AI_ENABLED: "false" }
  );
  assert.equal(pausedRes.status, 503);

  // 4. Happy path with structured flashcard response
  const okRes = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "Buatkan 1 kartu soal SM-2" }),
    }),
    baseEnv
  );
  assert.equal(okRes.status, 200);
  const okJson = await okRes.json();
  assert.equal(okJson.reply, "Ini 1 draf kartu untukmu.");
  assert.equal(okJson.cards.length, 1);
  assert.equal(okJson.meta.model, "gemini-2.5-flash-lite");

  // 5. Fallback model kicks in when primary returns 429
  failPrimaryWith429 = true;
  const fallbackRes = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "Coba fallback" }),
    }),
    baseEnv
  );
  assert.equal(fallbackRes.status, 200);
  const fallbackJson = await fallbackRes.json();
  assert.equal(fallbackJson.meta.model, "gemini-2.5-flash");
  assert.equal(geminiCalls.length, 3);
});

test("sanitizeApiKey strips accidental quotes and whitespace", () => {
  assert.equal(sanitizeApiKey('  "AIzaTestKey123"\n'), "AIzaTestKey123");
  assert.equal(sanitizeApiKey("'AIzaTestKey123'"), "AIzaTestKey123");
  assert.equal(sanitizeApiKey("  AIzaTestKey123  "), "AIzaTestKey123");
});

test("rankDiscoveredModels filters non-text models and prefers flash-lite then flash", () => {
  const ranked = rankDiscoveredModels({
    models: [
      { name: "models/gemini-3.5-flash-image", supportedGenerationMethods: ["generateContent"] },
      { name: "models/gemini-embedding-001", supportedGenerationMethods: ["embedContent"] },
      { name: "models/gemini-3.8-flash", supportedGenerationMethods: ["generateContent"] },
      { name: "models/gemini-3.5-flash-lite", supportedGenerationMethods: ["generateContent"] },
      { name: "models/gemini-flash-lite-latest", supportedGenerationMethods: ["generateContent"] },
      { name: "models/gemma-3-27b-it", supportedGenerationMethods: ["generateContent"] },
    ],
  });

  assert.deepEqual(ranked, [
    "gemini-flash-lite-latest",
    "gemini-3.5-flash-lite",
    "gemini-3.8-flash",
  ]);
});

test("Worker auto-discovers live model when GEMINI_MODEL is auto", async () => {
  clearDiscoveredModelCache();
  const nowSec = 1_800_000_000;
  const key = await generateTestKeyPair("kid-auto");
  const validToken = await signJwt(
    key.privateKey,
    { alg: "RS256", kid: "kid-auto" },
    makeValidClaims(nowSec)
  );

  const fakeFetch = async (url) => {
    const s = String(url);
    if (s.includes("googleapis.com/service_accounts")) {
      return jsonHttpResponse({ keys: [key.publicJwk] });
    }
    if (s.includes("/v1beta/models?pageSize=100")) {
      return jsonHttpResponse({
        models: [
          { name: "models/gemini-3.5-flash-lite", supportedGenerationMethods: ["generateContent"] },
          { name: "models/gemini-3.8-flash", supportedGenerationMethods: ["generateContent"] },
        ],
      });
    }
    if (s.includes("models/gemini-3.5-flash-lite:generateContent")) {
      return jsonHttpResponse({
        candidates: [
          {
            finishReason: "STOP",
            content: {
              parts: [{ text: JSON.stringify({ reply: "Halo dari auto model!", cards: [] }) }],
            },
          },
        ],
      });
    }
    throw new Error(`Unexpected URL: ${s}`);
  };

  const worker = createWorkerHandler({
    fetchFn: fakeFetch,
    nowSecFn: () => nowSec,
    nowMsFn: () => nowSec * 1000,
  });

  const res = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "Halo" }),
    }),
    {
      FIREBASE_PROJECT_ID: "active-repetition",
      GEMINI_API_KEY: "test-key",
      GEMINI_MODEL: "auto",
      AI_ENABLED: "true",
    }
  );

  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.reply, "Halo dari auto model!");
  assert.equal(body.meta.model, "gemini-3.5-flash-lite");
  assert.equal(body.meta.provider, "gemini");
  assert.equal(body.meta.usedFallback, false);
});

test("Worker supports OpenAI-compatible primary and retries without response_format on HTTP 400", async () => {
  const nowSec = 1_800_000_000;
  const key = await generateTestKeyPair("kid-oai");
  const validToken = await signJwt(
    key.privateKey,
    { alg: "RS256", kid: "kid-oai" },
    makeValidClaims(nowSec)
  );

  const calls = [];
  const fakeFetch = async (url, init = {}) => {
    const s = String(url);
    if (s.includes("googleapis.com/service_accounts")) {
      return jsonHttpResponse({ keys: [key.publicJwk] });
    }
    if (s === "https://api.groq.com/openai/v1/chat/completions") {
      assert.equal(init.headers.Authorization, "Bearer gsk_test_123");
      const reqBody = JSON.parse(init.body);
      calls.push(reqBody);
      if (reqBody.response_format) {
        return jsonHttpResponse(
          { error: { message: "response_format json_object not supported on this tier" } },
          400
        );
      }
      return jsonHttpResponse({
        model: "llama-3.3-70b-versatile",
        choices: [
          {
            message: {
              content: JSON.stringify({
                reply: "Here is 1 flashcard for your deck.",
                cards: [
                  {
                    title: "What is active recall?",
                    notes: "Retrieving information from memory rather than passively re-reading.",
                    suggestedSubject: "Study Skills",
                  },
                ],
              }),
            },
          },
        ],
      });
    }
    throw new Error(`Unexpected URL: ${s}`);
  };

  const worker = createWorkerHandler({
    fetchFn: fakeFetch,
    nowSecFn: () => nowSec,
    nowMsFn: () => nowSec * 1000,
  });

  const env = {
    FIREBASE_PROJECT_ID: "active-repetition",
    AI_PROVIDER: "openai-compatible",
    AI_BASE_URL: "https://api.groq.com/openai/v1/",
    AI_MODEL: "llama-3.3-70b-versatile",
    AI_API_KEY: "gsk_test_123",
    AI_ENABLED: "true",
  };

  const health = await worker.fetch(new Request("https://worker.test/health"), env);
  const healthBody = await health.json();
  assert.equal(healthBody.provider, "openai-compatible");
  assert.equal(healthBody.model, "llama-3.3-70b-versatile");
  assert.equal(healthBody.fallbackConfigured, false);

  const res = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "Draft 1 card about active recall" }),
    }),
    env
  );

  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.reply, "Here is 1 flashcard for your deck.");
  assert.equal(body.cards.length, 1);
  assert.equal(body.meta.provider, "openai-compatible");
  assert.equal(body.meta.model, "llama-3.3-70b-versatile");
  assert.equal(body.meta.usedFallback, false);
  assert.equal(calls.length, 2);
  assert.equal("response_format" in calls[0], true);
  assert.equal("response_format" in calls[1], false);
});

test("Worker auto-fails over from Gemini primary (429) to OpenAI-compatible fallback", async () => {
  clearDiscoveredModelCache();
  const nowSec = 1_800_000_000;
  const key = await generateTestKeyPair("kid-failover");
  const validToken = await signJwt(
    key.privateKey,
    { alg: "RS256", kid: "kid-failover" },
    makeValidClaims(nowSec)
  );

  const fakeFetch = async (url, init = {}) => {
    const s = String(url);
    if (s.includes("googleapis.com/service_accounts")) {
      return jsonHttpResponse({ keys: [key.publicJwk] });
    }
    if (s.includes("generativelanguage.googleapis.com")) {
      return jsonHttpResponse({ error: { message: "Quota exceeded" } }, 429);
    }
    if (s === "https://openrouter.ai/api/v1/chat/completions") {
      assert.equal(init.headers.Authorization, "Bearer sk-or-fallback-999");
      return jsonHttpResponse({
        model: "meta-llama/llama-3.3-70b-instruct:free",
        choices: [
          {
            message: {
              content: JSON.stringify({
                reply: "Recovered seamlessly via fallback provider.",
                cards: [],
              }),
            },
          },
        ],
      });
    }
    throw new Error(`Unexpected URL: ${s}`);
  };

  const worker = createWorkerHandler({
    fetchFn: fakeFetch,
    nowSecFn: () => nowSec,
    nowMsFn: () => nowSec * 1000,
  });

  const env = {
    FIREBASE_PROJECT_ID: "active-repetition",
    AI_PROVIDER: "gemini",
    AI_MODEL: "gemini-3.5-flash-lite",
    GEMINI_API_KEY: "AIzaPrimaryKey",
    FALLBACK_AI_PROVIDER: "openai-compatible",
    FALLBACK_AI_BASE_URL: "https://openrouter.ai/api/v1",
    FALLBACK_AI_MODEL: "meta-llama/llama-3.3-70b-instruct:free",
    FALLBACK_AI_API_KEY: "sk-or-fallback-999",
    AI_ENABLED: "true",
  };

  const health = await worker.fetch(new Request("https://worker.test/health"), env);
  const healthBody = await health.json();
  assert.equal(healthBody.fallbackConfigured, true);

  const res = await worker.fetch(
    new Request("https://worker.test/v1/chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${validToken}`,
      },
      body: JSON.stringify({ message: "How does SM-2 work?" }),
    }),
    env
  );

  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.reply, "Recovered seamlessly via fallback provider.");
  assert.equal(body.meta.provider, "openai-compatible");
  assert.equal(body.meta.usedFallback, true);
});



