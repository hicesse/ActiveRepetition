# Card #00 · Archivist Proxy (Cloudflare Worker)

Secure, zero-cost **multi-provider** proxy between the **Active Repetition** Android app and your AI provider(s) (**Gemini** and/or any **OpenAI-compatible** provider such as Groq, OpenRouter, OpenAI, DeepSeek, or Upstage).

## What this Worker protects

- Keeps all AI API keys out of the public GitHub repository and Android APK (stored only as encrypted Cloudflare Worker Secrets).
- Verifies **Firebase ID Tokens** (`RS256` against Google's official JWKS) for project `active-repetition`, enforcing `google.com` Sign-In + `email_verified: true` + non-disposable Google email denylist check (29 throwaway domains, matching `firestore.rules`).
- Enforces per-UID sliding-minute (`6/min`) and daily (`40/day`) rate limits, input/history length caps, `maxOutputTokens: 700`, strict English-only + anti-coding role guardrails (`src/prompt.js`), and automatic failover between Primary and optional Secondary providers.
- Always returns one consistent structured JSON shape (`{ reply, cards: [{ title, notes, suggestedSubject }], meta }`) so switching providers NEVER requires rebuilding the Android APK.

## Endpoints

- `GET /health` — Public health check (`{ ok, service, aiEnabled, provider, model, fallbackConfigured }`).
- `POST /v1/chat` — Requires `Authorization: Bearer <firebase_id_token>`.

## Supported Multi-Provider Setups

### Option A — Gemini Primary Only (Default)
Already configured in `wrangler.toml`:
```toml
AI_PROVIDER = "gemini"
AI_MODEL = "auto"
```
Upload your Gemini key once (supports either `AI_API_KEY` or `GEMINI_API_KEY`):
```bash
npx wrangler secret put GEMINI_API_KEY
npm run deploy
```

### Option B — Two Keys Simultaneously (Primary Gemini + Automatic Fallback Provider)
Keep Gemini as Primary and add any OpenAI-compatible provider (e.g. Groq, OpenRouter, OpenAI, DeepSeek, Upstage) as automatic failover whenever Gemini hits `429` / `503`:
1. Edit `wrangler.toml`:
   ```toml
   AI_PROVIDER = "gemini"
   AI_MODEL = "auto"

   FALLBACK_AI_PROVIDER = "openai-compatible"
   FALLBACK_AI_BASE_URL = "https://api.groq.com/openai/v1"
   FALLBACK_AI_MODEL = "llama-3.3-70b-versatile"
   ```
2. Upload the second secret & deploy:
   ```bash
   npx wrangler secret put FALLBACK_AI_API_KEY
   npm run deploy
   ```

### Option C — Switch Primary to Any OpenAI-Compatible Provider
1. Edit `wrangler.toml`:
   ```toml
   AI_PROVIDER = "openai-compatible"
   AI_BASE_URL = "https://openrouter.ai/api/v1"
   AI_MODEL = "openai/gpt-4o-mini"
   ```
2. Upload `AI_API_KEY` & deploy:
   ```bash
   npx wrangler secret put AI_API_KEY
   npm run deploy
   ```

## Local Tests & Deployment

```bash
cd workers/card00-proxy
npm install
npm test
npm run deploy
```
