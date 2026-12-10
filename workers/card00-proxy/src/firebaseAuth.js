const DEFAULT_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const CLOCK_SKEW_SECONDS = 300;
const DOMAIN_LABEL_REGEX = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/;
const TLD_REGEX = /^[a-z]{2,}$/;

/**
 * Canonical 29-domain disposable / throwaway email denylist synced with Android GmailValidator
 * and docs/final-report/RULES_CHANGES_NEEDED.md.
 */
export const DISPOSABLE_EMAIL_DOMAINS = new Set([
  "10minutemail.com",
  "10minutemail.net",
  "burnermail.io",
  "discard.email",
  "dispostable.com",
  "fakeinbox.com",
  "getairmail.com",
  "getnada.com",
  "guerrillamail.com",
  "guerrillamail.net",
  "guerrillamail.org",
  "harakirimail.com",
  "maildrop.cc",
  "mailesia.com",
  "mailinator.com",
  "mailnesia.com",
  "mohmal.com",
  "mytemp.email",
  "sharklasers.com",
  "spam4.me",
  "temp-mail.io",
  "temp-mail.org",
  "tempmail.com",
  "tempmailo.com",
  "throwawaymail.com",
  "trashmail.com",
  "yopmail.com",
  "yopmail.fr",
  "yopmail.net",
]);

export function isAllowedGoogleEmail(rawEmail) {
  if (typeof rawEmail !== "string") {
    return false;
  }
  const normalized = rawEmail.trim().toLowerCase();
  if (normalized.length < 5 || normalized.length > 254 || /\s/.test(normalized)) {
    return false;
  }
  const atIdx = normalized.indexOf("@");
  if (atIdx <= 0 || atIdx !== normalized.lastIndexOf("@") || atIdx === normalized.length - 1) {
    return false;
  }
  const local = normalized.slice(0, atIdx);
  const domain = normalized.slice(atIdx + 1);
  if (!local || !domain) {
    return false;
  }
  const labels = domain.split(".");
  if (labels.length < 2) {
    return false;
  }
  for (const label of labels) {
    if (!DOMAIN_LABEL_REGEX.test(label)) {
      return false;
    }
  }
  if (!TLD_REGEX.test(labels[labels.length - 1])) {
    return false;
  }
  for (const blocked of DISPOSABLE_EMAIL_DOMAINS) {
    if (domain === blocked || domain.endsWith(`.${blocked}`)) {
      return false;
    }
  }
  return true;
}

export class AuthError extends Error {
  constructor(code, message, status = 401) {
    super(message);
    this.name = "AuthError";
    this.code = code;
    this.status = status;
  }
}

function base64UrlToBytes(input) {
  if (typeof input !== "string" || input.length === 0 || !/^[A-Za-z0-9_-]+$/.test(input)) {
    throw new AuthError("invalid_token", "Malformed token encoding");
  }
  const padded = input + "=".repeat((4 - (input.length % 4)) % 4);
  const base64 = padded.replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeJsonSegment(segment) {
  try {
    const bytes = base64UrlToBytes(segment);
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch (err) {
    if (err instanceof AuthError) throw err;
    throw new AuthError("invalid_token", "Malformed token JSON");
  }
}

function parseMaxAgeSeconds(cacheControl) {
  if (!cacheControl || typeof cacheControl !== "string") return 300;
  const match = cacheControl.match(/max-age=(\d+)/i);
  if (!match) return 300;
  const parsed = Number.parseInt(match[1], 10);
  if (!Number.isFinite(parsed) || parsed < 60) return 60;
  return Math.min(parsed, 86400);
}

/**
 * Creates a Firebase ID Token verifier using Google's official JWKS endpoint
 * and Web Crypto RSASSA-PKCS1-v1_5 (SHA-256). Compatible with Cloudflare Workers and Node 20+.
 */
export function createFirebaseTokenVerifier({
  projectId,
  fetchFn = globalThis.fetch.bind(globalThis),
  jwksUrl = DEFAULT_JWKS_URL,
  nowSecFn = () => Math.floor(Date.now() / 1000),
} = {}) {
  let cachedKeys = new Map();
  let cacheExpiresAtSec = 0;

  async function loadJwks(forceRefresh = false) {
    const nowSec = nowSecFn();
    if (!forceRefresh && cachedKeys.size > 0 && nowSec < cacheExpiresAtSec) {
      return cachedKeys;
    }

    const res = await fetchFn(jwksUrl, {
      method: "GET",
      headers: { Accept: "application/json" },
    });
    if (!res.ok) {
      throw new AuthError("jwks_unavailable", "Unable to fetch Google signing keys", 503);
    }

    const body = await res.json();
    if (!body || !Array.isArray(body.keys)) {
      throw new AuthError("jwks_invalid", "Invalid JWKS payload from Google", 503);
    }

    const nextKeys = new Map();
    for (const jwk of body.keys) {
      if (jwk && typeof jwk.kid === "string" && jwk.kty === "RSA") {
        nextKeys.set(jwk.kid, jwk);
      }
    }

    const maxAge = parseMaxAgeSeconds(res.headers?.get?.("cache-control"));
    cachedKeys = nextKeys;
    cacheExpiresAtSec = nowSec + maxAge;
    return cachedKeys;
  }

  async function findJwk(kid) {
    let keys = await loadJwks(false);
    let jwk = keys.get(kid);
    if (!jwk) {
      keys = await loadJwks(true);
      jwk = keys.get(kid);
    }
    return jwk || null;
  }

  async function verify(idToken) {
    if (!projectId) {
      throw new AuthError("server_misconfigured", "FIREBASE_PROJECT_ID is not set", 500);
    }
    if (typeof idToken !== "string" || idToken.trim().length === 0) {
      throw new AuthError("missing_token", "Missing Firebase ID token");
    }

    const parts = idToken.trim().split(".");
    if (parts.length !== 3) {
      throw new AuthError("invalid_token", "Token must have three JWT segments");
    }

    const [headerB64, payloadB64, signatureB64] = parts;
    const header = decodeJsonSegment(headerB64);
    const payload = decodeJsonSegment(payloadB64);

    if (header.alg !== "RS256" || typeof header.kid !== "string" || header.kid.length === 0) {
      throw new AuthError("invalid_token", "Unsupported token algorithm or missing key id");
    }

    const nowSec = nowSecFn();
    const expectedIssuer = `https://securetoken.google.com/${projectId}`;

    if (payload.iss !== expectedIssuer) {
      throw new AuthError("invalid_issuer", "Token issuer mismatch");
    }
    if (payload.aud !== projectId) {
      throw new AuthError("invalid_audience", "Token audience mismatch");
    }
    if (typeof payload.sub !== "string" || payload.sub.length === 0 || payload.sub.length > 128) {
      throw new AuthError("invalid_subject", "Invalid token subject");
    }
    if (typeof payload.exp !== "number" || payload.exp <= nowSec) {
      throw new AuthError("token_expired", "Firebase ID token has expired");
    }
    if (typeof payload.iat !== "number" || payload.iat > nowSec + CLOCK_SKEW_SECONDS) {
      throw new AuthError("invalid_iat", "Token issued-at time is in the future");
    }
    if (typeof payload.auth_time !== "number" || payload.auth_time > nowSec + CLOCK_SKEW_SECONDS) {
      throw new AuthError("invalid_auth_time", "Token auth_time is in the future");
    }

    // Match ActiveRepetition Firestore Rules: Google sign-in + verified non-disposable email
    const signInProvider = payload.firebase?.sign_in_provider;
    if (signInProvider !== "google.com") {
      throw new AuthError("provider_not_allowed", "Only Google Sign-In accounts are permitted", 403);
    }
    if (payload.email_verified !== true) {
      throw new AuthError("email_unverified", "Email address must be verified", 403);
    }
    if (!isAllowedGoogleEmail(payload.email)) {
      throw new AuthError(
        "email_domain_blocked",
        "Please use a valid, non-disposable Google account",
        403
      );
    }

    const jwk = await findJwk(header.kid);
    if (!jwk) {
      throw new AuthError("unknown_kid", "Signing key not recognized");
    }

    const cryptoKey = await crypto.subtle.importKey(
      "jwk",
      jwk,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"]
    );

    const signatureBytes = base64UrlToBytes(signatureB64);
    const signingInput = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
    const valid = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5",
      cryptoKey,
      signatureBytes,
      signingInput
    );

    if (!valid) {
      throw new AuthError("invalid_signature", "Token signature verification failed");
    }

    return {
      uid: payload.sub,
      email: payload.email.trim().toLowerCase(),
      name: typeof payload.name === "string" ? payload.name : "",
    };
  }

  return { verify };
}
