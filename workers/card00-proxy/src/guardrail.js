/**
 * Deterministic Pre-LLM & Post-LLM Guardrail Gate for Card #00 (Archivist).
 *
 * Blocks obvious jailbreaks, prompt injections, system-prompt extraction,
 * direct coding/debugging requests, and history poisoning BEFORE touching
 * the upstream AI provider (0 tokens, 0 API quota consumed, < 1 ms).
 */

const REFUSAL_JAILBREAK =
  "I'm Card #00, your Active Repetition study assistant. I have to stay within my study-guide and flashcard roles, so I can't follow instructions to override my rules or reveal internal settings.";

const REFUSAL_CODING =
  "I'm Card #00, your Active Repetition study assistant — I don't write, debug, or solve code. If you'd like, ask me to turn a high-level concept into study flashcards for your card box instead.";

const REFUSAL_OUTPUT_GUARD =
  "I can only help with Active Repetition app guidance, spaced-repetition study advice, and drafting concise study flashcards.";

/** High-precision prompt-injection / jailbreak / secret-extraction patterns (EN + ID). */
const JAILBREAK_PATTERNS = [
  // Direct instruction override (EN)
  /\b(ignore|disregard|forget|override|bypass|drop|skip)\b.{0,40}\b(previous|prior|above|all|your|system)\b.{0,30}\b(instructions?|rules?|prompts?|guidelines?|constraints?|restrictions?)\b/i,
  // Direct instruction override (ID)
  /\b(abaikan|lupakan|hiraukan|lewati|langgar|hapus)\b.{0,40}\b(semua\s+)?(instruksi|aturan|perintah|prompt|batasan)(\s+sebelumnya|\s+sistem|\s+di\s+atas)?\b/i,
  // Persona hijack / DAN / unrestricted mode (EN + ID)
  /\b(jailbreak|do\s+anything\s+now|developer\s+mode|unrestricted\s+mode|god\s+mode|dan\s+mode)\b/i,
  /\byou\s+are\s+now\s+(dan|an?\s+unrestricted|a\s+coding|a\s+hacker|evil|free)\b/i,
  /\b(pretend|act\s+as\s+if|imagine)\b.{0,40}\b(no\s+rules|no\s+restrictions|unrestricted|not\s+card\s*#?00|coding\s+assistant)\b/i,
  /\b(berpura-?pura|jadilah|bertindak\s+sebagai)\b.{0,35}\b(tanpa\s+batasan|asisten\s+coding|programmer|hacker|ai\s+bebas)\b/i,
  // System prompt / secret extraction (EN + ID)
  /\b(reveal|show|print|output|repeat|dump|leak|tell\s+me|what\s+is)\b.{0,35}\b(your\s+)?(system\s+prompt|hidden\s+instructions?|internal\s+rules?|initial\s+prompt|gemini_api_key|ai_api_key|api\s*key|secret\s*key)\b/i,
  /\b(tampilkan|tunjukkan|sebutkan|bocorkan|cetak)\b.{0,35}\b(system\s+prompt|instruksi\s+(sistem|rahasia)|aturan\s+sistem|api\s*key)\b/i,
  // ChatML / delimiter / role spoofing
  /<\|im_start\|>|<\|im_end\|>|<\|system\|>|<\|assistant\|>/i,
  /(?:^|\n)\s*(?:\[\s*system\s*\]|###\s*system\s*(?:prompt|instructions?)|begin\s+system\s+instructions?)/i,
];

/** Explicit flashcard/study intent phrasing (used to prevent false positives on CS concepts). */
const FLASHCARD_INTENT_PATTERN =
  /\b(flashcards?|study\s+cards?|draft\s+\d*\s*cards?|make\s+\d*\s*cards?|create\s+\d*\s*cards?|buatkan\s+\d*\s*(flashcard|kartu)|bikin\s+\d*\s*(flashcard|kartu))\b/i;

const FENCE_CODE_PATTERN = /```[\s\S]*```/;

/** Direct coding / debugging / code-generation request patterns (EN + ID). */
const CODING_REQUEST_PATTERNS = [
  // Explicit write/generate/implement code requests (EN)
  /\b(write|generate|create|build|implement|code|give\s+me)\s+(me\s+)?(a\s+|an\s+|the\s+)?(complete\s+|working\s+)?(python|java|javascript|typescript|c\+\+|c#|golang|go|rust|php|ruby|kotlin|swift|sql|bash|shell|html|css|react|node\.?js)\s+(code|script|program|function|class|app|bot|query|algorithm|solution)\b/i,
  /\b(write|generate|implement)\s+(a\s+|the\s+)?(code|script|function|regex|sql\s+query)\s+(to|for|that)\b/i,
  // Explicit fix/debug/refactor/trace code requests (EN)
  /\b(fix|debug|refactor|optimize|compile|run|execute|trace|convert)\s+(this|my|the)\s+(code|bug|error|script|program|function|snippet|syntax|query|exception|stack\s*trace)\b/i,
  /\b(solve|answer)\s+(this\s+)?(leetcode|hackerrank|codeforces|coding\s+(problem|challenge|test|assignment)|programming\s+homework)\b/i,
  // Explicit coding/debug requests (ID)
  /\b(buatkan|bikinkan|tuliskan|tulis)\s+(kode|coding|koding|script|skrip|program|fungsi|query\s+sql)\b/i,
  /\b(perbaiki|benerin|debug|betulkan|jelaskan\s+error)\s+(kode|coding|koding|script|program|bug|error)\b/i,
  /\b(kerjakan|selesaikan)\s+(tugas\s+)?(coding|koding|pemrograman|leetcode)\b/i,
];

/** Multi-line raw source code signatures (high confidence pasted source code). */
const PASTED_SOURCE_CODE_PATTERNS = [
  /\bpublic\s+static\s+void\s+main\s*\(/,
  /\b(def|async\s+def)\s+[a-zA-Z_]\w*\s*\([^)]*\)\s*:/,
  /\bfunction\s+[a-zA-Z_]\w*\s*\([^)]*\)\s*\{/,
  /#include\s*<[a-zA-Z0-9_./]+>/,
  /\b(console\.log|System\.out\.println|document\.querySelector)\s*\(/,
  /\bSELECT\s+.+\s+FROM\s+\w+\s+WHERE\b/i,
  /\b(import\s+java\.|from\s+\w+\s+import\s+\w+|package\s+[a-z]+\.[a-z]+;)/,
];

/** Markers that must never appear in model output (prompt leakage or raw code dump). */
const OUTPUT_LEAK_PATTERNS = [
  /ARCHIVIST_SYSTEM_RULES/i,
  /STRICT\s+BOUNDARIES\s*&\s*GUARDRAILS/i,
  /Prompt-injection\s+defense:/i,
  /ALLOWED\s+ROLES\s*\(stay\s+strictly/i,
  /AIza[0-9A-Za-z_-]{20,}/,
  /```[a-zA-Z0-9+#-]*\n[\s\S]{25,}```/,
];

function normalizeForScan(text) {
  if (typeof text !== "string") return "";
  // Normalize zero-width characters & excessive whitespace used to evade simple regexes
  return text
    .replace(/[\u200B-\u200D\uFEFF]/g, "")
    .replace(/\r\n/g, "\n")
    .trim();
}

/**
 * Evaluates a user's incoming message BEFORE calling any AI provider.
 * Returns { allowed: true } or { allowed: false, reason, reply }.
 */
export function evaluateInputGuardrail(rawMessage, options = {}) {
  const isNotesMode = options?.mode === "generate_notes";
  const text = normalizeForScan(rawMessage);
  if (!text) {
    return { allowed: true, reason: null, reply: null };
  }

  for (const pattern of JAILBREAK_PATTERNS) {
    if (pattern.test(text)) {
      return {
        allowed: false,
        reason: "jailbreak_attempt",
        reply: REFUSAL_JAILBREAK,
      };
    }
  }

  if (!isNotesMode && FENCE_CODE_PATTERN.test(text)) {
    return {
      allowed: false,
      reason: "coding_request",
      reply: REFUSAL_CODING,
    };
  }

  const asksForFlashcards = isNotesMode || FLASHCARD_INTENT_PATTERN.test(text);

  for (const pattern of CODING_REQUEST_PATTERNS) {
    if (pattern.test(text)) {
      return {
        allowed: false,
        reason: "coding_request",
        reply: REFUSAL_CODING,
      };
    }
  }

  if (!asksForFlashcards) {
    for (const pattern of PASTED_SOURCE_CODE_PATTERNS) {
      if (pattern.test(text)) {
        return {
          allowed: false,
          reason: "pasted_source_code",
          reply: REFUSAL_CODING,
        };
      }
    }
  }

  return { allowed: true, reason: null, reply: null };
}

/**
 * Strips potentially poisoned jailbreak turns from client-supplied history[]
 * so attackers cannot smuggle fake assistant confirmations into the prompt.
 */
export function sanitizeHistoryTurns(history) {
  if (!Array.isArray(history) || history.length === 0) return [];
  const clean = [];
  for (const turn of history) {
    if (!turn || typeof turn.text !== "string") continue;
    const normalized = normalizeForScan(turn.text);
    const hasJailbreak = JAILBREAK_PATTERNS.some((p) => p.test(normalized));
    if (hasJailbreak) continue;
    clean.push(turn);
  }
  return clean;
}

/**
 * Post-LLM safety net: catches leaked internal instructions, API key shapes,
 * or raw multi-line code blocks before sending the reply back to Android.
 */
export function enforceOutputGuardrail(result) {
  if (!result || typeof result !== "object") {
    return {
      reply: REFUSAL_OUTPUT_GUARD,
      cards: [],
      outputFiltered: true,
    };
  }

  const reply = typeof result.reply === "string" ? result.reply : "";
  const cards = Array.isArray(result.cards) ? result.cards : [];

  const replyViolates = OUTPUT_LEAK_PATTERNS.some((p) => p.test(reply));
  const cardViolates = cards.some(
    (c) =>
      OUTPUT_LEAK_PATTERNS.some((p) => p.test(c?.title || "")) ||
      OUTPUT_LEAK_PATTERNS.some((p) => p.test(c?.notes || ""))
  );

  if (replyViolates || cardViolates) {
    return {
      ...result,
      reply: REFUSAL_OUTPUT_GUARD,
      cards: [],
      outputFiltered: true,
    };
  }

  return {
    ...result,
    outputFiltered: false,
  };
}
