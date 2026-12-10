# Feature Design Specification — F4: AI Flashcard Generation from Pasted Study Notes

## 1. User Story

As a **student studying lecture slides or reading notes**, I want to paste a block of study text (up to 4,000 characters), choose a target **Subject** and desired card count (**3–15 cards**), see a clear privacy consent notice before sending, **review/edit/deselect** the AI-drafted cards before saving, and receive responses matching my input language (**English or Indonesian**)—with a graceful fallback to manual card creation whenever the AI service is offline or unavailable.

---

## 2. Baseline Context (`v2.4.0`)

- `ArchivistChatActivity` (`app/src/main/java/com/hicesse/activerepetition/ui/ArchivistChatActivity.java`) sends `POST /v1/chat` via `ArchivistApiClient` (`CONNECT_TIMEOUT_MS = 12_000`, `READ_TIMEOUT_MS = 28_000`) to `workers/card00-proxy`.
- Six baseline `v2.4.0` constraints identified in Audit A3:
  1. Composer `EditText` caps input at `1,200` chars (`activity_archivist_chat.xml:324`) and Worker `MAX_USER_MESSAGE_CHARS` defaults to `1,200` (`wrangler.toml:26`, `index.js:145`, `prompt.js:39,49-54`).
  2. Worker caps drafted cards to `MAX_CARDS_PER_RESPONSE = 6` (`prompt.js:7,117,172,268`).
  3. Worker caps `maxOutputTokens` to `700` (with hardcoded `Math.min(..., 1200)` ceiling in `prompt.js:219` and `openaiCompat.js:44`), which truncates 15-card JSON responses.
  4. `ARCHIVIST_SYSTEM_RULES` (`prompt.js:110`) forces English-only replies even when the user writes in Indonesian.
  5. `guardrail.js:44` (`CODING_REQUEST_PATTERNS`) unconditionally blocks triple-backtick markdown fences (```` ``` ````), and `PASTED_SOURCE_CODE_PATTERNS` (`guardrail.js:58-66`) can reject technical CS/SQL notes pasted without conversational wrapper words.
  6. `ArchivistChatAdapter` / `DraftCard` only supports read-only 1-by-1 saving (`repo.createTask(...)`), with no editing, deselection checkboxes, or atomic batch save.

---

## 3. Acceptance Criteria

1. **Dual Entry Points:**
   - From **Card #00 (`ArchivistChatActivity`)**: prominent **"Generate from notes"** action button/chip in the header or composer bar.
   - From **New Card Sheet (`TaskDialogHelper` / `bottom_sheet_task.xml`)** & **Subject Cards (`SubjectTasksActivity`)**: secondary **"Generate from notes (#00)"** action (hidden if `ArchivistConfigPreferences.isAiEnabled(ctx) == false`).
2. **Input & Privacy Consent Sheet / Screen (`GenerateCardsSheetHelper` or dedicated BottomSheet/Activity):**
   - **Explicit In-App Privacy Notice (Hard Rule 7):** Visible banner directly above the Generate button stating clearly:
     - Only the text pasted in this box and the selected subject name/card count are sent over HTTPS to the Card #00 AI proxy (powered by Gemini / configured AI provider) to draft flashcards.
     - Existing flashcards and notes are never uploaded, and pasted notes are **not stored server-side** by Active Repetition.
   - **Pasted Notes Input:** Multi-line `TextInputLayout` / `TextInputEditText` with live character counter (`0 / 4000`) and hard cap **`4,000` characters** (minimum `30` non-whitespace chars to avoid empty/trivial calls).
   - **Target Subject Picker (`Spinner`):** Pre-selected to active subject (or first subject).
   - **Desired Card Count Selector:** `3` to `15` cards (e.g., discrete `Slider` / `ChipGroup` or stepper `3..15`, default `5`).
3. **Draft Review, Inline Edit, Deselect & Batch Save:**
   - Displays returned draft cards in a review list where **every card is selected (`MaterialCheckBox` checked) by default**.
   - User can **check/uncheck** individual cards (plus "Select all / Deselect all"), **edit `title` (front) and `notes` (back)** inline or via tap-to-edit before saving, and pick optional **Difficulty** (default `Normal`).
   - Primary CTA **"Save X selected cards"** commits all selected valid cards (`title` non-empty) to `/users/{uid}/tasks/{taskId}` in **one atomic Firestore `WriteBatch`** (`<= 15` ops << `500` limit).
4. **Graceful Failure Handling:**
   - Offline, HTTP `429`/`503`/timeout, `ai_disabled`, or invalid response shows a calm, actionable state: *"AI unavailable right now — you can retry or add cards manually"* with a 1-tap **"Add card manually"** button opening `TaskDialogHelper`.
5. **Cloudflare Worker Backward-Compatible Upgrade (`workers/card00-proxy`):**
   - Supports optional request fields on `POST /v1/chat`:
     - `mode`: `"chat"` (default, `<= 1,200` chars, `<= 6` cards — preserving **100% APK `v2.4.0` behavior**) or `"generate_notes"` (`<= 4,000` chars, `targetCount` clamped `3..15`, `history` ignored/empty to save token budget, `maxOutputTokens` raised up to `2,600`).
   - **JSON Response Shape Unchanged:** Still returns `{ reply: string, cards: [{ title, notes, suggestedSubject }], meta: { ... } }` so APK `v2.4.0` clients never break!
   - **Bilingual Language Rule (EN / ID):** Updates `ARCHIVIST_SYSTEM_RULES` so Card #00 replies and drafts flashcards in **Indonesian** when the user's message/notes are predominantly in Indonesian, and in **English** when in English (defaulting to English if ambiguous), while keeping all anti-jailbreak and anti-coding-assistant guardrails intact!
   - **Guardrail Refinement for `generate_notes`:** Jailbreak patterns (`JAILBREAK_PATTERNS`) and explicit *"write/debug/solve my code/homework"* requests remain blocked with `0` upstream AI calls, while pasted technical study notes (including CS concepts, SQL snippets, or markdown formatting in `generate_notes` mode) are permitted to be turned into conceptual active-recall flashcards (with Post-LLM guardrail still blocking raw multi-line code-dump answers).
   - `cd workers/card00-proxy && npm test` passes 100% locally. **Never deployed by the agent (Hard Rule 3).**

---

## 4. Data & Schema Impact

- **Firestore Schema:** No new collections. Saved cards use `StudyTask` (`users/{uid}/tasks/{taskId}`) with F1 defaults (`difficulty = "normal"`, `starred = false`, `easeFactor = 2.5`, `intervalDays = 1`, `repetitions = 0`, `nextReview = tomorrow` or user choice, `createdAt = now`).
- **`FirestoreRepository.java`:** Adds `createTasksBatch(String subjectId, List<NewCardSpec> cards, Callback<Integer> cb)` committing a single `WriteBatch` (with `<= 450` chunking helper shared with F5).

---

## 5. Firestore Rules Impact

- None beyond standard `/users/{uid}/tasks/{taskId}` `allow create` in [`docs/final-report/RULES_CHANGES_NEEDED.md`](../RULES_CHANGES_NEEDED.md) (and F7 auth rule if using non-`@gmail.com` account).

---

## 6. Security & Privacy Impact (Hard Rule 7 Compliance)

- **(a) Explicit User Choice:** Only text explicitly pasted by the user into the notes field is transmitted; zero background scraping of existing decks/notes.
- **(b) Pre-Send Notice:** Prominent in-app privacy disclosure shown directly before submission.
- **(c) Strict Size Caps:** Client enforces `<= 4,000` chars and `3..15` cards; Worker independently enforces `MAX_NOTES_MODE_CHARS = 4000`, `targetCount` `3..15`, `title <= 120`, `notes <= 500`, per-UID rate limits (`6/min`, `40/day`), and `READ_TIMEOUT_MS` (`35_000 ms` for notes batch generation).
- **(d) Zero Server-Side Storage:** Worker remains 100% stateless (no KV/D1/R2/Firestore logging of prompts or generated cards). API keys stay strictly in Cloudflare Worker secrets (`x-goog-api-key` header).

---

## 7. Test Plan

1. **Android Unit Tests (`NotesGenerationPolicyTest.java` & `ArchivistConfigAndApiTest.java`):**
   - Input validation: `< 30` chars rejected, `4,000` chars accepted, `4,001` chars rejected/clamped; card count clamped to `[3, 15]`.
   - Request JSON builder includes `"mode": "generate_notes"`, `"targetCardCount": N`, `"targetSubject": "..."`, empty `history`, and parses up to `15` draft cards.
   - Draft selection/edit model: deselecting cards, editing title/notes, trimming blank titles before batch save.
2. **Cloudflare Worker Unit Tests (`workers/card00-proxy/test/worker.test.js`):**
   - Default `"chat"` mode keeps `1,200`-char cap and `6`-card cap (APK `v2.4.0` backward compatibility).
   - `"generate_notes"` mode accepts up to `4,000` chars, rejects `4,001` chars (`400 message_too_long`), allocates higher `maxOutputTokens`, and returns up to `15` normalized cards.
   - System prompt instructs language matching (English or Indonesian) while blocking prompt injection and code-writing requests.
   - Jailbreak inside `generate_notes` still triggers Pre-LLM gate with `0` upstream AI calls.

---

## 8. Rollback Plan

- Developed on `feat/f4-ai-notes-cards`.
- Because Worker response JSON `{ reply, cards, meta }` and Firestore `StudyTask` documents remain backward-compatible, reverting `feat/f4-ai-notes-cards` cleanly restores `v2.4.0` chat-only Card #00 behavior without data migration.
