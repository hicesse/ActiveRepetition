# Card #00 · Archivist Proxy (Cloudflare Worker)

Secure, zero-cost proxy between the **Active Repetition** Android app and the **Gemini Developer API (Free Tier)**.

## What this Worker protects

- Keeps `GEMINI_API_KEY` out of the public GitHub repository and out of the Android APK (stored only as an encrypted Cloudflare Worker Secret).
- Verifies **Firebase ID Tokens** (`RS256` against Google's official JWKS) for project `active-repetition`, enforcing `google.com` Sign-In + `email_verified: true` + `@gmail.com` (matching `firestore.rules`).
- Enforces per-UID sliding-minute (`6/min`) and daily (`40/day`) rate limits, input/history length caps, `maxOutputTokens: 700`, and `thinkingBudget: 0` to stay comfortably inside Gemini Free Tier limits (`gemini-2.5-flash-lite` with optional `gemini-2.5-flash` fallback).
- Returns strict structured JSON (`{ reply, cards: [{ title, notes, suggestedSubject }], meta }`) ready for 1-tap flashcard saving in Android.

## Endpoints

- `GET /health` — Public health check (`{ ok, service, aiEnabled, model }`).
- `POST /v1/chat` — Requires `Authorization: Bearer <firebase_id_token>`.

## Local Development & Tests

```bash
cd workers/card00-proxy
npm install
npm test
```

To run locally with your Gemini API key:

```bash
cp .dev.vars.example .dev.vars
# Paste your GEMINI_API_KEY into .dev.vars (gitignored)
# Or generate it directly from your shell env:
# printf 'GEMINI_API_KEY="%s"\n' "$GEMINI_API_KEY" > .dev.vars

npm run dev
# Health check:
curl http://127.0.0.1:8787/health
```

## Deploy to Cloudflare Workers (Free Tier)

1. Login once in your browser:
   ```bash
   npx wrangler login
   ```
2. Upload your `GEMINI_API_KEY` as an encrypted Worker secret (never stored in `wrangler.toml`):
   ```bash
   printf '%s' "$GEMINI_API_KEY" | npx wrangler secret put GEMINI_API_KEY
   # Or run interactively: npx wrangler secret put GEMINI_API_KEY
   ```
3. Deploy:
   ```bash
   npm run deploy
   ```
4. Verify your live Worker URL:
   ```bash
   curl https://active-repetition-card00.<your-subdomain>.workers.dev/health
   ```
