# Active Repetition — Final Project Report (`v2.5.0`)

---

## 0. Cover & Release Baseline Comparison

| Field | Value |
| :--- | :--- |
| **Project Title** | Active Repetition — Active Recall & SM-2 Spaced Repetition Android Application |
| **Course & Semester** | Mobile Application Development — Semester `20261` |
| **Group** | Group 1 (`Fhutka Hiban Dairoby — 001202500055`, `Muhammad Ghiffari — 001202500212`, `Radithia Ary Winata — 001202500044`) |
| **Repository URL** | `https://github.com/hicesse/ActiveRepetition` |
| **Release URL** | `https://github.com/hicesse/ActiveRepetition/releases` *(v2.5.0 release tag pending user publish)* |
| **Version Demonstrated at Pitch** | `v2.4.0` baseline commit `a3f9e2b` on `main` *(pitch slides reflected the `v2.3.5` pre-AI UI snapshot with `6` Activities and `53` unit tests; `v2.4.0` subsequently merged Card #00 AI Chat as the `7th` Activity and `68` Android + `12` Worker tests)* |
| **Version Submitted** | **`v2.5.0`** (`versionCode 8`, release branch `release/2.5.0`) |
| **Live Environment Pre-Publish Note** | `docs/firestore.rules` (F1/F2/F5/F7 deltas) and `workers/card00-proxy` (F4/F7 updates) are completed and tested locally; Firebase Console publishing and Cloudflare Worker deployment remain `TODO(user)` outside this repository (`[SCREENSHOT S24]`, `[SCREENSHOT S25]`). |

### What Changed After the Pitch (`v2.4.0` `a3f9e2b` -> `v2.5.0`)

| Area | Change Summary (`v2.5.0`) | Verification Impact |
| :--- | :--- | :--- |
| **F1 — Rubric Card Form & Attributes** | Always-visible Subject `Spinner`, Difficulty `RadioGroup` (`Easy` = `2.70`, `Normal` = `2.50`, `Hard` = `2.10`), and **Star this card** `MaterialCheckBox` in `bottom_sheet_task.xml`; optional `difficulty` & `starred` card attributes; star & difficulty row cues | `+6` unit tests (`CardDifficultyTest`), `Sm2Algorithm.java` untouched |
| **F2 — Search, Filters, Bulk & Undo** | Case-insensitive search, 5 filter chips (`All`, `Due`, `Overdue`, `New`, `Starred`), long-press multi-select Move/Delete (`<= 450`-op batches), and 6-second **Undo** Snackbar restoring exact document IDs & SM-2 state | `+4` unit tests (`CardFilterEngineTest`) |
| **F3 — Session Summary & Statistics** | End-of-review accuracy % (`q >= 3`), streak, next due date, `0–5` `RatingDistributionBarView`; new 8th Activity `StatisticsActivity` with `DueForecastBarChartView`, 12-week `ReviewHeatmapView`, and bounded 12-week `review_log` query + session cache | `+5` unit tests (`StatsCalculatorTest`), `8th` Activity |
| **F4 — AI Notes-to-Cards (Card #00)** | New 9th Activity `NotesToCardsActivity` (`30..4,000` chars, `3–15` editable drafts, explicit pre-send privacy notice, `null` deck snapshot, atomic batch save, manual fallback); Worker `generate_notes` mode + EN/ID response matching | `+6` Android tests (`NotesGenerationPolicyTest`), `+3` Worker tests, `9th` Activity |
| **F5 — CSV Import / Export (SAF)** | RFC-4180 `CsvCardCodec` (`1 MiB` / `1,000`-row cap, OWASP formula-injection escaping), OS document pickers via implicit `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT` (`0` storage permissions), preview dialog, chunked cascade delete | `+5` unit tests (`CsvCardCodecTest`), `docs/CSV_FORMAT.md` |
| **F7 — Verified Google Sign-In Policy** | Replaced `@gmail.com`-only check with verified Google Sign-In (`sign_in_provider == "google.com"`, `email_verified == true`) + synchronized 29-domain disposable email denylist across Android, Worker, and `docs/firestore.rules` | `+1` Worker test (`16/16`), updated `GmailValidatorTest` |
| **F6 — Indonesian Localization (`values-in`)** | Full EN/ID externalization (`625` translatable `<string>` + `2` `<string-array>` entries, `0` `HardcodedText`), Settings Language picker via `AppCompatDelegate.setApplicationLocales`, `Locale.US` Gregorian `YYYY-MM-DD` stability | `+5` unit tests (`LocalizationParityTest`, `LocaleCalendarTest`) |
| **Phase 3–5 Hardening & Docs** | `allowBackup` / D2D exclusions for Study Lock & local AI chat cache, `48dp` touch-target fixes, rotation state preservation, `1.3x` font & landscape polish, `MainFlowsInstrumentedTest` (`8` tests, `NOT RUN`), device/usability kits, `versionCode 8` release prep | **`100/100`** unit tests (`17` suites), **`0`** lint errors, **`16/16`** Worker tests |

---

## 1. Executive Summary

Active Repetition is a native Android study application (`Java 17`, Cloud Firestore, SM-2 spaced repetition) built to help university students retain technical material without manual scheduling overhead. Following the `v2.4.0` course pitch, `v2.5.0` completes the product without altering the verified SM-2 formulas: adding a full rubric card-creation form (Difficulty radios and card starring), live search/filtering with bulk Undo recovery, an analytics dashboard with three custom Canvas views, privacy-minimized AI Notes-to-Cards generation via a stateless Cloudflare Worker, RFC-4180 CSV backup/import over Android Storage Access Framework implicit Intents, a 29-domain disposable-email guard for verified Google Sign-In, full English/Bahasa Indonesia localization, and backup hardening. Automated checks on `release/2.5.0` verify `100/100` Android unit tests (`17` suites), `16/16` Worker tests, and `0` Android Lint errors; real-device tests and screenshots remain `TODO(user)`.

---

## 2. Problem Statement and Simulated Client

> **Transparency Label — Simulated Client (Scenario-Based):** Consistent with course guidelines, no external commercial partner was contracted; the problem definition and client needs below originate directly from our project pitch deck (`docs/_inputs/ActiveRepetition_Presentation.pdf.pdf`, Slides 02–03). No invented survey statistics or fabricated user pain metrics are used.

### Scenario Persona
**University STEM Student** managing **4–6 technical courses per semester** (such as *Mobile Application Development*, *Data Structures*, and *Operating Systems*) across a 14-week academic term on a personal Android smartphone.

### Observed Workflow Pain Points
1. **Arbitrary Review Timing:** Manual re-reading wastes time reviewing well-known concepts too early while forgetting high-difficulty definitions right before exams.
2. **Passive Note Review:** Traditional to-do apps and static PDF notes show answers immediately instead of enforcing active recall before revealing notes.
3. **Distracting & Fragmented Study Tools:** Generic note apps mix flashcards across unstructured folders, lack daily due queues, and require paid cloud tiers or complex desktop setups.
4. **Slow Card Entry & Data Lock-In:** Typing lecture notes one card at a time discourages regular deck maintenance, while proprietary formats trap study progress.

### Client Needs & Success Criteria

| Need ID | Client Requirement | Measurable Success Criterion |
| :--- | :--- | :--- |
| **`CN-1`** | Color-coded subject decks with instant mastery overview | User creates color-accented subjects and reads 4-stage SM-2 progress without opening each deck |
| **`CN-2`** | Automatic, scientifically grounded review scheduling (`0–5` recall ratings) | `Sm2Algorithm` schedules intervals deterministically (`1d -> 6d -> round(I * EF)`) and enforces one review per card per day |
| **`CN-3`** | Focused daily dashboard and long-term consistency feedback | Today tab surfaces due count, progress arc, active streak, and 12-week review trends |
| **`CN-4`** | Distraction-free active-recall card desk | Prompt renders alone before reveal; `0–5` rating buttons activate only after notes are inspected |
| **`CN-5`** | Cross-device cloud persistence paired with seamless offline review | Cards sync per authenticated Google account, while offline reviews advance smoothly via SDK cache |
| **`CN-6`** | Guided first-run onboarding | Interactive zero-Firestore sample card teaches reveal + `0–5` recall rating immediately after first sign-in |
| **`CN-7`** | Timely daily reminders and lightweight local Study Lock | Daily notification fires only when signed in and due count `> 0`; optional passcode locks app re-entry |
| **`CN-8`** | Fast card retrieval, bulk organization, and safe mistake recovery (`v2.5.0`) | Live keyword search, status chips (`All`/`Due`/`Overdue`/`New`/`Starred`), multi-select Move/Delete, and Undo restoration |
| **`CN-9`** | Accelerated card drafting from lecture notes with strict privacy (`v2.5.0`) | User pastes explicit notes (`<= 4,000` chars), reviews/edits generated drafts, and saves selectively in one batch |
| **`CN-10`** | Portable spreadsheet backup without storage permissions (`v2.5.0`) | Standard `.csv` export/import works via OS document picker with formula-injection protection |
| **`CN-11`** | Accessible bilingual experience for Indonesian university students (`v2.5.0`) | Complete in-app switch between **English** and **Bahasa Indonesia** while preserving calendar integrity |

---

## 3. Solution Mapping (Need -> Feature)

| Client Need | Implemented Application Feature | Primary Artifact / Class |
| :--- | :--- | :--- |
| **`CN-1`** | Subjects tab (`SubjectsFragment`), 8-color accent palette, `StageDistributionBarView` | `SubjectsFragment.java`, `SubjectDialogHelper.java` |
| **`CN-2`** | Pure SM-2 scheduler + initial ease presets (`Easy 2.70`, `Normal 2.50`, `Hard 2.10`) | `Sm2Algorithm.java`, `CardDifficulty.java`, `TaskDialogHelper.java` |
| **`CN-3`** | Today dashboard (`DailyProgressArcView`, streak chip, weekly strip) + **Statistics** screen | `HomeFragment.java`, `StatisticsActivity.java`, `StatsCalculator.java` |
| **`CN-4`** | Active Recall card desk (`ReviewActivity`) with pre-reveal lock, info drawer, and session summary | `ReviewActivity.java`, `RatingDistributionBarView.java` |
| **`CN-5`** | Per-user Cloud Firestore tree + offline-first `submitReview` + verified Google auth (`F7`) | `FirestoreRepository.java`, `GoogleSignInHelper.java`, `GmailValidator.java` |
| **`CN-6`** | First-run & Settings-replayable Card #00 interactive overlay with zero-Firestore sample card | `OnboardingOverlayController.java` |
| **`CN-7`** | `AlarmManager` daily reminder + `BootReceiver` + salted `SHA-256` Study Lock passcode | `ReminderScheduler.java`, `AppLockSessionTracker.java`, `StudyLockPolicy.java` |
| **`CN-8`** | Live search + 5 filter chips + multi-select Move/Delete + 6s exact-ID **Undo** Snackbar (`F2`) | `SubjectTasksActivity.java`, `CardFilterEngine.java`, `LedgerRowAdapter.java` |
| **`CN-9`** | Card #00 AI Chat (`v2.4.0`) + **Notes to Cards** batch draft editor & manual fallback (`F4`) | `ArchivistChatActivity.java`, `NotesToCardsActivity.java`, `NotesGenerationPolicy.java` |
| **`CN-10`** | SAF RFC-4180 CSV export/import preview (`F5`) + spreadsheet formula sanitization | `CsvCardCodec.java`, `CsvTransferHelper.java`, `docs/CSV_FORMAT.md` |
| **`CN-11`** | 625-string EN/ID localization (`values-in`), Settings Language picker, `Locale.US` date guard (`F6`) | `SettingsFragment.java`, `HumanCopyFormatter.java`, `DateUtils.java` |

---

## 4. Requirement Compliance Matrix

### 4.1 Activities and Intents Inventory (`9` Activities, Explicit + Implicit Intents)

| Requirement Category | Implementation Detail | Verified Evidence (`file:line`) | Screenshot ID |
| :--- | :--- | :--- | :--- |
| **Activity 1 (Launcher)** | `LoginActivity` (`exported="true"`): Credential Manager Google OAuth & offline/update gate; explicit transition `LoginActivity -> MainActivity` (`NEW_TASK \| CLEAR_TASK`) | `AndroidManifest.xml:21-29`, `LoginActivity.java:270-273` | `[SCREENSHOT S01]` |
| **Activity 2 (Main Host)** | `MainActivity` (`exported="false"`): hosts 4 tabs, shared listeners, floating dock badge, onboarding overlay, Card #00 pill; explicit transitions -> `ReviewActivity` (`mode=overdue`), `LoginActivity` | `AndroidManifest.xml:31-33`, `MainActivity.java:46-95,149-151,630-633` | `[SCREENSHOT S02]`, `[SCREENSHOT S03]` |
| **Activity 3 (Card Deck)** | `SubjectTasksActivity` (`exported="false"`): launched from `SubjectsFragment` with `"subject_id"`, `"subject_title"`, `"subject_desc"`, `"subject_color"` extras | `AndroidManifest.xml:35-37`, `SubjectsFragment.java:90-95`, `SubjectTasksActivity.java:78-81` | `[SCREENSHOT S06]`, `[SCREENSHOT S07]` |
| **Activity 4 (Calendar)** | `CalendarActivity` (`exported="false"`): launched from `HomeFragment`/`ReviewFragment` with `"reviewed_dates"` extra; launches `ReviewActivity` (`mode=single_date`, `"date"`) | `AndroidManifest.xml:39-41`, `HomeFragment.java:197-202`, `CalendarActivity.java:109,179-183` | `[SCREENSHOT S12]` |
| **Activity 5 (Recall Desk)** | `ReviewActivity` (`exported="false"`): active-recall card flip, `0–5` ratings, Session Summary; launched from `HomeFragment`/`ReviewFragment`/`CalendarActivity`/`DailyReminderReceiver` | `AndroidManifest.xml:43-45`, `HomeFragment.java:189-191`, `ReviewActivity.java:144-147,640-738` | `[SCREENSHOT S08]`, `[SCREENSHOT S09]`, `[SCREENSHOT S10]` |
| **Activity 6 (Analytics — `v2.5.0`)** | `StatisticsActivity` (`exported="false"`): launched explicitly from `HomeFragment` `cardHomeStatistics` click listener | `AndroidManifest.xml:47-49`, `HomeFragment.java:207-212`, `StatisticsActivity.java:32-295` | `[SCREENSHOT S11]` |
| **Activity 7 (AI Chat)** | `ArchivistChatActivity` (`exported="false"`, Reveal theme): launched from `MainActivity` / `SubjectTasksActivity` with 11 `card00_*` compact context extras & reveal coords | `AndroidManifest.xml:51-55`, `ArchivistChatActivity.java:100-124,625-645` | `[SCREENSHOT S19]` |
| **Activity 8 (Notes-to-Cards — `v2.5.0`)** | `NotesToCardsActivity` (`exported="false"`): launched via `NotesToCardsActivity.createIntent(...)` from `ArchivistChatActivity` and `TaskDialogHelper` (card sheet shortcut) | `AndroidManifest.xml:57-60`, `NotesToCardsActivity.java:36-426`, `ArchivistChatActivity.java:630`, `TaskDialogHelper.java:112` | `[SCREENSHOT S16]`, `[SCREENSHOT S17]`, `[SCREENSHOT S18]` |
| **Activity 9 (Study Lock)** | `AppLockActivity` (`exported="false"`, `singleTop`): launched globally by `AppLockSessionTracker` after inactivity timeout; launches `LoginActivity` on forgot-passcode sign-out | `AndroidManifest.xml:62-66`, `AppLockSessionTracker.java:142-144`, `AppLockActivity.java:144-146` | `[SCREENSHOT S15]` |
| **Implicit Activity Intents (SAF & Web)** | (1) `Intent.ACTION_CREATE_DOCUMENT` (`text/csv`) for CSV Export; (2) `Intent.ACTION_OPEN_DOCUMENT` for CSV Import; (3) `Intent.ACTION_VIEW` for allowlisted GitHub release updates | `CsvTransferHelper.java:52-75`, `AppUpdateChecker.java:214-219` | `[SCREENSHOT S20]`, `[SCREENSHOT S21]` |
| **Broadcast Receivers & Service** | `DailyReminderReceiver` (alarm `PendingIntent` -> notification tap opens `ReviewActivity`/`LoginActivity`), `BootReceiver` (`ACTION_BOOT_COMPLETED`), `AppLocalesMetadataHolderService` (`autoStoreLocales`) | `AndroidManifest.xml:68-86`, `ReminderScheduler.java:85-92`, `DailyReminderReceiver.java:58-70` | — |

### 4.2 Form Components, Custom Views & System Components

| Assignment Rubric Item | Exact Component(s) in `v2.5.0` | Verified Evidence (`file:line`) | Screenshot ID |
| :--- | :--- | :--- | :--- |
| **Text Inputs** | Card prompt (`edtSheetTaskTitle`) & notes (`edtSheetTaskNotes`); subject name/desc; display name; Study Lock hint; Card #00 chat input; Notes-to-Cards paste editor & editable draft rows | `bottom_sheet_task.xml:60-88`, `bottom_sheet_subject.xml:31-58`, `activity_notes_to_cards.xml:215-260`, `item_editable_draft_card.xml` | `[SCREENSHOT S05]`, `[SCREENSHOT S16]`, `[SCREENSHOT S17]` |
| **Password Inputs** | Masked passcode fields (`inputType="textPassword"`, Material `password_toggle`) on Study Lock setup (`edtStudyLockCurrentPasscode`, `edtStudyLockPasscode`) and Unlock gate (`edtAppLockPasscode`) | `bottom_sheet_study_lock.xml:40-76`, `activity_app_lock.xml:126-141` | `[SCREENSHOT S15]` |
| **Selection Widgets** | Subject `Spinner` (`spinnerSheetSubject`, always visible in card sheet), Study Lock timeout `Spinner`, `DatePickerDialog`, `TimePickerDialog`, 8-color swatch picker, Language & Theme bottom sheets, AI card-count slider (`3–15`) | `bottom_sheet_task.xml:52-56`, `TaskDialogHelper.java:85-107,280-349`, `SettingsFragment.java:336-358,541-608`, `bottom_sheet_language.xml:1-176` | `[SCREENSHOT S05]`, `[SCREENSHOT S13]` |
| **Radio & Checkbox / Switch** | `rgSheetDifficulty` (`RadioGroup` + 3 `MaterialRadioButton`s: `Easy`/`Normal`/`Hard`) + `cbSheetStarred` (`MaterialCheckBox`) on main Card sheet; `chkStudyLockShowHint`; `SwitchCompat` reminder toggle; draft selection checkboxes | `bottom_sheet_task.xml:31-160`, `TaskDialogHelper.java:88-237`, `bottom_sheet_study_lock.xml:120-130`, `fragment_settings.xml:200-207`, `EditableDraftAdapter.java:20-164` | `[SCREENSHOT S05]`, `[SCREENSHOT S15]`, `[SCREENSHOT S17]` |
| **Buttons & Chips** | `MaterialButton`s across 14+ layouts (`Continue with Google`, `Begin review`, `0–5` recall buttons, `Save`, `Move`/`Delete`), `48dp` `ImageButton`s, `5` filter `Chip`s (`All`, `Due`, `Overdue`, `New`, `Starred`) | `activity_login.xml:166-177`, `activity_review.xml:106-284`, `activity_subject_tasks.xml:65-350` | `[SCREENSHOT S01]`, `[SCREENSHOT S06]`, `[SCREENSHOT S09]` |
| **Custom Canvas Views (6)** | Reused v2.4.0 (`DailyProgressArcView`, `SegmentedTickBarView`, `StageDistributionBarView`) + new v2.5.0 (`RatingDistributionBarView`, `DueForecastBarChartView`, `ReviewHeatmapView`) — zero external charting libraries | `DailyProgressArcView.java:23-163`, `RatingDistributionBarView.java:22-150`, `DueForecastBarChartView.java:21-164`, `ReviewHeatmapView.java:22-165` | `[SCREENSHOT S03]`, `[SCREENSHOT S10]`, `[SCREENSHOT S11]` |

### 4.3 Database Choice with Reasoning

The backend persists user study data in **Cloud Firestore** under `/users/{uid}/...` rather than a local-only **SQLite / Room** database or a self-managed **SQL/REST backend (e.g., Supabase Postgres)**.

| Evaluation Criterion | Cloud Firestore *(Chosen)* | Local SQLite / Room | Managed Postgres / REST *(e.g., Supabase)* |
| :--- | :--- | :--- | :--- |
| **Multi-device cloud sync** | **Built-in**: real-time snapshot listeners (`MainActivity`) sync changes across devices signed into the same Google account automatically | **None built-in**: data stays trapped on one phone unless a custom sync API and conflict engine are written | **Good**, via REST/Realtime subscriptions, though client-side optimistic cache requires manual wiring or third-party SDKs |
| **Offline persistence** | **Built-in SDK cache**: Firebase BoM `33.16.0` SQLite local cache allows `submitReview` and cached reads to work seamlessly offline | **Native**: full synchronous/async local disk control with zero network dependency | **Extra work**: browser/REST clients do not provide transparent offline write queues out of the box |
| **Auth integration** | **Native**: Firebase Auth Google ID tokens integrate directly with Firestore Security Rules (`request.auth.uid == uid`) and Worker JWT verification | **Manual**: Room has no server-side identity layer | **Good**: Supabase Auth integrates with Postgres RLS, adding separate provider configuration alongside Google Credential Manager |
| **Setup & ops cost** | **Zero server ops**: Spark/managed serverless Console configuration with zero server hosting or schema migration scripts | **Zero cloud ops**, zero server cost, trivial Gradle dependency | **Low-to-medium**: free tier pauses on inactivity (`7` days) and requires SQL migrations + RLS setup |
| **Query & schema fit** | **Strong for hierarchical user docs**: `/users/{uid}/subjects`, `/tasks`, `/review_log` need no `JOIN`s; range query `reviewedDate >= cutoff` serves 12-week stats cleanly | **Superior relational queries**: arbitrary SQL aggregations (`GROUP BY`, `COUNT`, `AVG`) happen inside SQLite without document read fan-out | **Superior relational queries** (`SQL` views/rollups) |
| **Privacy & rules control** | **Per-UID declarative rules** (`docs/firestore.rules`): enforces ownership, verified non-disposable Google claims, SM-2 numeric bounds, and `1000`–`5000` char caps server-side | **Highest physical locality** (never leaves phone), unless unencrypted cloud backup is enabled | **Strong via Postgres RLS**, requires maintaining SQL policies |

**Honest Trade-Offs and Verified Limitations of Cloud Firestore in This Project:**
1. **No server-side `GROUP BY` / `COUNT` across subcollections in Java client code:** `StatsCalculator` computes per-subject mastery and 12-week heatmaps on the client after loading user `tasks` and bounding `review_log` queries via `whereGreaterThanOrEqualTo("reviewedDate", startDateStr).limit(5000)` paired with an in-memory session cache (`ReviewLogStatsCache`).
2. **Batch commit ceiling (`500` ops):** Bulk operations (`deleteSubjectCascade`, `deleteTasksBatch`, `moveTasksToSubjectBatch`, `importCsvCardsBatch`, account deletion) must be explicitly chunked into sequential `<= 450`-operation `WriteBatch` commits (`FirestoreRepository.java`).
3. **Server-Ack Dialog Coupling:** While active-recall `submitReview` advances optimistically offline, edit dialogs (`TaskDialogHelper`, `SubjectDialogHelper`, display-name dialog) await Firestore `.addOnSuccessListener` server acknowledgment before closing (`TaskDialogHelper.java:163-194`), keeping the Save button disabled until connectivity returns.
4. **Google/Firebase Ecosystem Coupling:** Re-pointing the app to another backend would require rewriting `FirestoreRepository` and replacing Firebase ID token checks in `workers/card00-proxy`.

### 4.4 Workflow & Aesthetic Alignment

Every workflow follows strict active-recall ergonomics: cards scheduled for future dates remain visible in Calendar/Subject lists as read-only (`isReviewableOn(today)` guard), prompt hides notes until flipped, and double-reviewing on the same day is prevented. Visually, `v2.5.0` maintains the **Archival Card Catalog** aesthetic using 49 semantic `?attr/ar*` tokens over warm cream (`#FDF4EA` Light) / deep espresso (`#1F1301` Dark) surfaces paired with bundled `Fraunces`, `DM Sans`, and `JetBrains Mono` typography (`assets/licenses/OFL_FONTS.txt`).

---

## 5. System Architecture

### 5.1 High-Level Component Architecture

```mermaid
flowchart TD
    UI["Android Client (Java 17 / XML Views / 9 Activities)"] --> Auth["Firebase Auth (Credential Manager + Verified Google OAuth)"]
    UI --> Dom["Pure Domain Engine (Sm2Algorithm, CardDifficulty, CardFilterEngine, StatsCalculator, CsvCardCodec)"]
    UI --> Repo["FirestoreRepository (Offline SDK Cache + Bounded Queries)"]
    Repo --> FS["Cloud Firestore (/users/{uid}/... & /app_config/android)"]
    UI --> SAF["Android SAF Implicit Intents (ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT)"]
    UI --> Lock["Study Lock (Salted SHA-256 + AppLockSessionTracker)"]
    UI --> AI["ArchivistApiClient (Data-Minimized JSON + Bearer ID Token)"]
    AI --> Worker["Cloudflare Worker Proxy (JWT Auth + Rate Limit + Guardrails)"]
    Worker --> LLM["Gemini API (with OpenAI-Compatible Failover)"]
```

### 5.2 User Flow Sequence (Active Recall & AI Notes-to-Cards)

```mermaid
sequenceDiagram
    participant U as Student
    participant App as Android Client
    participant Dom as Domain Layer (SM-2 / Policy)
    participant DB as Cloud Firestore
    participant Proxy as Cloudflare Worker -> Gemini

    U->>App: Open Today -> Begin Review
    App->>U: Show prompt only (notes hidden, 0-5 locked)
    U->>App: Tap card to reveal notes + rate q in 0..5
    App->>Dom: Sm2Algorithm.calculate(ef, interval, reps, q, today)
    Dom-->>App: Next interval + updated easeFactor
    App->>DB: Atomic WriteBatch (update task + create review_log)
    App-->>U: Show enriched Session Summary (accuracy, streak, next due)
    U->>App: Open Notes to Cards -> review notice -> paste notes (30..4000 chars)
    App->>Proxy: POST /v1/chat (mode=generate_notes, Bearer ID Token, null deck snapshot)
    Proxy-->>App: Draft cards JSON (cards[]) matched to input language
    U->>App: Edit / uncheck drafts -> Save selected batch
    App->>DB: Batch create NewCardDraft documents
```

### 5.3 Data Model & Verified SM-2 Scheduling Worked Example

Firestore stores all personal study state strictly under per-UID isolation:
- `/users/{uid}` -> `{ id, email, displayName, createdAt }`
- `/users/{uid}/subjects/{subjectId}` -> `{ id, name, description, colorHex, createdAt }`
- `/users/{uid}/tasks/{taskId}` -> `{ id, subjectId, title, notes, nextReview, createdAt, easeFactor, intervalDays, repetitions, lastReviewedDate, difficulty, starred }` (`difficulty` defaults `"normal"`, `starred` defaults `false` when loading older `v2.4.0` documents)
- `/users/{uid}/review_log/{logId}` -> `{ id, taskId, subjectId, reviewedDate, quality }`
- `/app_config/android` *(read-only global config)* -> `{ min_version_code, latest_version_code, latest_version_name, update_url, update_message, ai_enabled, ai_proxy_url }`

#### SM-2 Algorithm (`Sm2Algorithm.java`, `0`-Byte Diff vs `main`)

Starting defaults: `EF = 2.50` (`Normal`; `F1` optionally initializes new unreviewed cards at `2.70` for `Easy` or `2.10` for `Hard`), minimum `EF = 1.30`, initial interval `I = 1`, `repetitions = 0`. For rating `q` in `0..5`:
- Ease adjustment: `EF' = max(1.30, EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))`, stored rounded to 2 decimal places (`unroundedEf` used for interval step `n >= 3`).
- If `q >= 3`: `n = 0 -> I = 1`, `n = 1 -> I = 6`, `n >= 2 -> I = round(I * unroundedEf)`, and `n' = n + 1`.
- If `q < 3`: `n' = 0` and `I' = 1`, while keeping the reduced `EF'`.
- `nextReview` is anchored to actual `reviewDate + I' days` via `DateUtils` (`Locale.US` Gregorian `YYYY-MM-DD`).

**Verified Execution Output (`Sm2Algorithm` executed on OpenJDK `17.0.21.1+2` `jshell`):**

```text
STEP 1 | date=2026-12-01 | q=4 (Good)     | in(ef=2.50, n=0, I=1)  -> out(ef=2.50, n=1, I=1,  next=2026-12-02)
STEP 2 | date=2026-12-02 | q=4 (Good)     | in(ef=2.50, n=1, I=1)  -> out(ef=2.50, n=2, I=6,  next=2026-12-08)
STEP 3 | date=2026-12-08 | q=5 (Perfect)  | in(ef=2.50, n=2, I=6)  -> out(ef=2.60, n=3, I=16, next=2026-12-24)
STEP 4 | date=2026-12-24 | q=2 (Familiar) | in(ef=2.60, n=3, I=16) -> out(ef=2.28, n=0, I=1,  next=2026-12-25)
STEP 5 | date=2026-12-25 | q=3 (Hard)     | in(ef=2.28, n=0, I=1)  -> out(ef=2.14, n=1, I=1,  next=2026-12-26)
```

### 5.4 AI Architecture & Data Minimization (`workers/card00-proxy`)

- **Explicit User Control & Pre-Send Disclosure:** In `ArchivistChatActivity` (`archivist_local_cache_note`) and `NotesToCardsActivity` (`[SCREENSHOT S16]`), a clear notice informs the student before sending that selected text goes to the Card #00 proxy (Gemini), chat cache stays local, and AI keys never live in the APK.
- **Strict Payload Minimization:**
  - *Chat mode (`ArchivistChatActivity`):* Sends explicit `message` (`<= 1,200` chars), up to `8` recent local turns (`<= 600` chars each), and `StudyContextSnapshot` (`screen`, `activeSubject`, `<= 20` subject titles, `4` aggregate counts, `<= 5` sample due titles clipped to `<= 120` chars) — **never** card back notes or review history (`ArchivistApiClient.java:37-39,138-227`).
  - *Notes-to-Cards mode (`NotesToCardsActivity`, F4):* Passes **`null` `StudyContextSnapshot`** and zero chat history (`NotesToCardsActivity.java:36-426`); only the user-pasted excerpt (`30..4,000` chars), target subject name, and requested count (`3–15`) leave the device.
- **Stateless Worker & Bilingual Support (`NOT YET DEPLOYED`):** `workers/card00-proxy` authenticates the Firebase RS256 ID token against Google JWKS, enforces F7 non-disposable verified Google claims, rate-limits per UID (`6/min`, `40/day`), runs deterministic Pre-LLM & Post-LLM guardrails (`guardrail.js`), invokes Gemini via server-side secret `x-goog-api-key` (with OpenAI-compatible failover), matches English or Indonesian output to the student's note language, and uses **zero** persistent Cloudflare storage (`KV`/`D1`/`R2`/`DO` absent in `wrangler.toml`).

### 5.5 Security, Privacy & Backup Hygiene

- **Firestore Rules Alignment (`docs/firestore.rules` — PROPOSED, NOT YET DEPLOYED):** Restricts every read/write to `request.auth.uid == userId`, rejects unverified or `29`-domain disposable email providers (plus subdomains), keeps `v2.4.0` fields valid while validating optional `difficulty` (`easy`/`normal`/`hard`) and `starred` (`bool`), and enforces bounds (`120`/`500`/`5,000` chars, `EF` `1.3..10.0`).
- **Study Lock & `allowBackup` Hardening:** Passcodes (`4..32` chars) are hashed with a `16`-byte `SecureRandom` salt via `SHA-256` and compared in constant time via `MessageDigest.isEqual` (`StudyLockPolicy.java:17-144`). Phase 3 added `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` to exclude `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, and `filesDir` (`card00_chat_*.json`) from Android Auto Backup and device-to-device transfer (`[SCREENSHOT S15]`). SAF export/import launches use `AppLockSessionTracker.suppressNextBackgroundLock()` so system file pickers never lock out users mid-export.
- **CSV Injection Protection (F5):** `CsvCardCodec.sanitizeForSpreadsheetExport` prepends a single quote (`'`) before export cells beginning with `=`, `+`, `-`, `@`, `|`, raw `\t`/`\r`, or leading whitespace/control chars preceding those triggers (`CsvCardCodec.java:140-169`).
- **Re-Authenticated Account Deletion:** Requires matching Google re-authentication (`AccountDeletionGuard`) before deleting `review_log`, `tasks`, `subjects`, `users/{uid}` in `<= 450`-op batches, wiping local Study Lock & chat cache, and deleting the Firebase Auth account.

### 5.6 Verified Offline & Sync Behavior

- Cloud Firestore runs with Firebase SDK default local SQLite persistence (`FirestoreRepository.java:53-56`). Previously synced subjects/cards remain readable offline, and `submitReview` invokes its completion callback optimistically after queuing the 2-op `WriteBatch` so flashcard reviews progress seamlessly offline and sync on reconnect.
- In-memory caching (`ReviewLogStatsCache`) reduces duplicate Firestore reads during Statistics browsing and resets on sign-out or account deletion (`FirestoreRepository.java:70-74,638`).
- Documented limitation: CRUD bottom sheets (`TaskDialogHelper`, `SubjectDialogHelper`) wait for `.addOnSuccessListener` server confirmation before closing dialogs (`TaskDialogHelper.java:163-194`).

---

## 6. Application Walkthrough

### 6.1 Onboarding & Core Study Loop

[SCREENSHOT S01: LoginActivity displaying verified non-disposable Google Sign-In]
Signing in uses Credential Manager (`GoogleSignInHelper`) backed by Firebase Auth. `GmailValidator` enforces verified Google accounts while rejecting disposable email domains before launching `MainActivity` or showing the offline status banner cleanly.

[SCREENSHOT S02: Interactive Card #00 Onboarding Overlay and Demo Card]
First-time accounts launch `OnboardingOverlayController` directly atop `MainActivity`. Students dialogue with Card #00, flip a zero-Firestore demo card, rate recall from `0–5`, and see how active recall schedules the next due date.

[SCREENSHOT S03: Today Dashboard with DailyProgressArcView, Streak, and Statistics Entry]
The Today tab (`HomeFragment`) summarizes daily progress via the `250°` `DailyProgressArcView`, current streak pill, compact 7-day strip, a quick **Study Statistics** card, and today's overdue/due agenda (`S03`).

[SCREENSHOT S04: Subjects Tab with Color-Coded Decks and 4-Stage Mastery Bars]
`SubjectsFragment` organizes courses using an 8-color accent palette and reuses `StageDistributionBarView` to display New, Learning, Familiar, and Mastered proportions across every deck.

### 6.2 Card Authoring, Organization & Active Recall

[SCREENSHOT S05: New/Edit Card Bottom Sheet with Subject Spinner, Difficulty Radios, Star Checkbox, and Save Button]
Tapping **+ New** opens `bottom_sheet_task.xml` containing every rubric form component in one place: Subject `Spinner`, Title & Notes fields, Difficulty `RadioGroup` (`Easy`, `Normal`, `Hard`), **Star this card** `MaterialCheckBox`, Due Date picker, a shortcut to AI Notes-to-Cards, and `MaterialButton` actions.

[SCREENSHOT S06: Card List Live Search and 5 Filter Chips in SubjectTasksActivity]
Inside any subject, live case-insensitive search pairs with five count-badged chips (`All`, `Due`, `Overdue`, `New`, `Starred`) so students isolate weak or starred cards instantly. Rows indicate starred status and `EASY` / `HARD` attributes without clutter.

[SCREENSHOT S07: Long-Press Multi-Select Bulk Bar and 6-Second Undo Snackbar]
Long-pressing any card enters multi-select mode (`Select all`, `Move`, `Delete`). Moving cards to another subject or deleting single/multiple cards executes chunked `<= 450`-op batches and offers a 6-second **Undo** Snackbar that restores the original document IDs and SM-2 state.

[SCREENSHOT S08: Active Recall Front Prompt with Hidden Notes]
During `ReviewActivity`, only the card prompt and `SegmentedTickBarView` session progress bar appear at first, while the `0–5` rating dock remains muted until the student commits to an answer attempt.

[SCREENSHOT S09: Revealed Card Notes, 0–5 SM-2 Ratings, and Info Drawer]
Tapping the card smoothly reveals the stored notes and activates the `0–5` recall buttons. An optional info drawer toggles `INTERVAL · EF · REPS · DUE`, while `Sm2Algorithm` schedules the next date once per calendar day.

### 6.3 Summary, Statistics & Calendar

[SCREENSHOT S10: End-of-Review Session Summary with Accuracy and Rating Distribution]
Completing all queued cards transitions cleanly to the in-screen Session Summary displaying cards reviewed, accuracy (`q >= 3`), current streak, next upcoming due date, and the custom 6-bar `RatingDistributionBarView`.

[SCREENSHOT S11: Study Statistics Dashboard with Due Forecast and 12-Week Heatmap]
Launching `StatisticsActivity` from Today renders six KPI tiles, whole-deck mastery, `DueForecastBarChartView` (`Today` + next 6 days), an 84-day Mon–Sun `ReviewHeatmapView`, and per-subject breakdowns computed from a bounded 12-week `review_log` cache.

[SCREENSHOT S12: Calendar Schedule Showing Completed Dots and Future Card Lock]
`CalendarActivity` visualizes scheduled due cards and historical review activity on a 7-column Gregorian grid. Future-dated cards remain inspectable but locked against premature review.

### 6.4 Settings, Bahasa Indonesia Localization & Study Lock

[SCREENSHOT S13: Settings Screen and In-App Language Picker Bottom Sheet]
`SettingsFragment` centralizes Theme (`Light` / `Dark` / `System`), Daily Reminder alarms, **Language** selection (`System default` / `English` / `Bahasa Indonesia` via `AppCompatDelegate.setApplicationLocales`), Study Lock, Card #00 chat retention, CSV Backup, and Re-Authenticated Account Deletion.

[SCREENSHOT S14: Bahasa Indonesia Interface Tested Under 1.3x System Font Scale]
Switching to **Bahasa Indonesia** translates navigation tabs (`Hari Ini`, `Ulasan`, `Subjek`, `Setelan`), onboarding, notifications, and chart labels while keeping internal storage dates pinned to `Locale.US` Gregorian `YYYY-MM-DD`.

[SCREENSHOT S15: Study Lock Setup Sheet and Passcode Unlock Gate]
Study Lock provides `textPassword` fields with eye toggles, optional hint visibility, and `0`/`1`/`5`-minute timeouts (`AppLockActivity`), automatically exempting system SAF pickers (`suppressNextBackgroundLock`) from spurious re-locks.

### 6.5 AI Assistant (Card #00) & CSV Portability

[SCREENSHOT S16: NotesToCardsActivity Input, Limits, and Pre-Send Privacy Notice]
From Card #00 or the New Card sheet, `NotesToCardsActivity` clearly notifies students before sending that pasted text goes to the Card #00 proxy (Gemini), caps excerpts at `30..4,000` characters, and omits existing deck snapshots.

[SCREENSHOT S17: Editable Draft Cards Review and Selective Batch Save]
Returned drafts appear in `EditableDraftAdapter`, allowing students to rewrite front prompts or back notes inline, uncheck unwanted drafts, and save the rest atomically into Firestore.

[SCREENSHOT S18: Batch Save Confirmation or Manual Fallback Banner When Offline]
If connectivity drops or AI is unavailable, students see an informative status banner with **Retry** and **Add card manually** actions so study preparation never stalls.

[SCREENSHOT S19: Card #00 AI Chat with Contextual Prompt and Save-to-Subject Chips]
In `ArchivistChatActivity`, students can ask concise study questions accompanied only by compact context metadata (`<= 120`-char sample titles, never back notes) and save suggested cards directly into any subject.

[SCREENSHOT S20: Android Files Picker Launched via ACTION_CREATE_DOCUMENT for CSV Export]
Choosing **Export all cards** or subject export triggers `Intent.ACTION_CREATE_DOCUMENT` (`CsvTransferHelper`), writing RFC-4180 UTF-8 CSV files with formula-injection protection without requesting storage permissions.

[SCREENSHOT S21: CSV Import Confirmation Preview Dialog via ACTION_OPEN_DOCUMENT]
Selecting a `.csv` file via `Intent.ACTION_OPEN_DOCUMENT` previews detected card count, new subjects to create, sample rows, and skipped malformed lines before committing chunked `<= 450`-op Firestore batches.

### 6.6 Console & Repository Verification Targets

[SCREENSHOT S23: Firebase Console Collections and Tasks Document Schema]
Verify `/users/{uid}/subjects`, `/tasks`, and `/review_log` structure and optional `difficulty`/`starred` fields inside Firebase Console once published.

[SCREENSHOT S24: Firebase Console Published Security Rules]
Verify live Firestore Rules match [`docs/firestore.rules`](../firestore.rules).

[SCREENSHOT S25: GitHub Repository and v2.5.0 Release Page]
Capture repository & release overview at `https://github.com/hicesse/ActiveRepetition` after publishing the tag/release.

---

## 7. UI/UX, Design System & Accessibility

- **2-Layer Design Token Architecture:** All colors route through 75 primitives (`palette_colors.xml`) into 49 semantic `?attr/ar*` theme attributes (`attrs.xml`), supporting warm archival Light (`#FDF4EA` background / `#FFFBF5` paper / `#C07F5A` terracotta accent) and Deep Espresso Dark (`#1F1301` background / `#2D1C04` card / `#FFA800` amber accent) modes (`colors.xml`, `values-night/colors.xml`).
- **Typography:** Six bundled SIL OFL font weights (`Fraunces` for card prompts & headers, `DM Sans` for UI copy & actions, `JetBrains Mono` for metrics & badges; `assets/licenses/OFL_FONTS.txt`) establish visual hierarchy without system-font inconsistencies.
- **Verified Accessibility & Responsive Hardening:**
  - `10/10` `ImageButton`s and `33/33` `ImageView`s declare `contentDescription` (`0` missing).
  - `100%` of XML text sizes use scalable `sp` units (`0` `dp` text sizes).
  - `ColorUtils.contrastTextColor` dynamically switches ink luminance across custom subject colors; animations honor `ANIMATOR_DURATION_SCALE` and TalkBack `isTouchExplorationEnabled()`.
  - Phase 3 upgraded every sub-`48dp` interactive control (`btnArchivistDismissError`, `btnSubjectTasksCard00`, `btnEditDisplayName`, `btnSaveDraftCard`, review filter tabs) to `@dimen/touch_target_min` (`48dp`), added `1.3x` font-scale axis fitting to custom forecast/heatmap charts, and added `res/values-land/dimens.xml` for landscape review screens (`[SCREENSHOT S14]`, `[SCREENSHOT S22]`).
- **UX Rationale Highlights:** Hiding `0–5` rating labels before flipping cards reinforces genuine recall instead of impulsive tapping; placing an editable review step in `NotesToCardsActivity` ensures AI remains an assistant rather than an unverified auto-writer.

---

## 8. Testing, Verification & Quality Assurance

### 8.1 Automated Unit Tests, Worker Tests & Android Lint (`release/2.5.0`)

Executed directly on OpenJDK `17.0.21.1+2` / Android SDK API 34 (`./gradlew testDebugUnitTest lint` and `npm test` in `workers/card00-proxy`):

| Suite (`app/src/test/...`) | Tests | Passed | Scope Covered |
| :--- | :---: | :---: | :--- |
| `AccountDeletionGuardTest` | `6` | `6` | Re-authentication email & UID verification before destructive deletion |
| `ArchivistBubbleCatalogTest` | `3` | `3` | Non-repeating overdue coach prompt catalog behavior |
| `ArchivistConfigAndApiTest` | `5` | `5` | Endpoint sanitization, payload caps, compact snapshot bounds |
| `CardDifficultyTest` *(new `v2.5.0`)* | `6` | `6` | Easy/Normal/Hard initial EF mapping (`2.70` / `2.50` / `2.10`) & review lock |
| `CardFilterEngineTest` *(new `v2.5.0`)* | `4` | `4` | Live search, 5 filter chip predicates, count tallying |
| `ChatCachePolicyTest` | `7` | `7` | `200`-message cap, retention pruning (`7/14/30/90` days / Never) |
| `CsvCardCodecTest` *(new `v2.5.0`)* | `5` | `5` | RFC-4180 quotes/newlines/BOM, `1 MiB`/`1,000` caps, formula-injection escaping |
| `GmailValidatorTest` *(updated F7)* | `10` | `10` | Syntax checks, `Locale.US`, 29 disposable domains + subdomains |
| `HomeDailyProgressTest` | `7` | `7` | Daily arc ratios, overdue/due tallies, Today copy state |
| `LocaleCalendarTest` *(updated F6)* | `3` | `3` | `Locale.US` Gregorian `YYYY-MM-DD` invariance under `id-ID` / `in-ID` |
| `LocalizationParityTest` *(new `v2.5.0`)* | `5` | `5` | `625/625` EN/ID `<string>` + `2/2` array parity, format specifiers, backup exclusions |
| `NotesGenerationPolicyTest` *(new `v2.5.0`)* | `6` | `6` | `30..4,000` char validation, `3–15` clamping, non-blank draft filtering |
| `Sm2AlgorithmTest` *(unchanged)* | `8` | `8` | Canonical SM-2 intervals, EF floor `1.30`, lapse resets (`q < 3`) |
| `StatsCalculatorTest` *(new `v2.5.0`)* | `5` | `5` | Empty/single/multi-card rollups, `30d` accuracy, `7d` forecast, `12wk` heatmap |
| `StreakCalculatorTest` | `5` | `5` | ISO date deduplication, today/yesterday streak anchoring |
| `StudyLockPolicyTest` | `7` | `7` | Salt/SHA-256 verification, timeout expiry, clock-rollback lock |
| `UpdatePolicyTest` | `8` | `8` | Optional/forced version gating & strict GitHub release URL allowlist |
| **Total Android Unit Tests (`17` suites)** | **`100`** | **`100`** | **`0` failed, `0` skipped (`testDebugUnitTest` exit `0`)** |
| **Cloudflare Worker (`npm test`)** | **`16`** | **`16`** | JWT verification, F7 domain denylist, `generate_notes` mode, rate limits, guardrails |
| **Android Lint (`./gradlew lint`)** | — | **`0` errors** | **`136` warnings** (`0` `HardcodedText`, `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `FullBackupContent`) |

[SCREENSHOT S26: Terminal Verification Output of 100/100 JUnit Tests, Lint, and 16/16 Worker Tests]

### 8.2 Instrumented Android Tests (`NOT RUN`)

- Added `app/src/androidTest/java/com/hicesse/activerepetition/MainFlowsInstrumentedTest.java` (`8` UI instrumentation checks built solely on Android SDK `android.test.runner`/`android.test.base`, requiring zero new Maven dependencies).
- Compiled cleanly via `./gradlew assembleDebugAndroidTest` (`app-debug-androidTest.apk`, `170,732` bytes), and is **explicitly reported as `NOT RUN`** because no Android emulator or physical USB device was attached in the WSL2 environment (`adb.exe devices -l` empty).

### 8.3 Manual Device Testing & Usability Evaluation Status (`TODO(user)`)

- **Manual Device Test Plan ([`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md)):** Defines `30` end-to-end device test cases (`TC-01`–`TC-30`) covering sign-in, onboarding, rubric card attributes (`F1`), search/filter/Undo (`F2`), Statistics (`F3`), AI Notes-to-Cards (`F4`), CSV SAF export/import (`F5`), Bahasa Indonesia & `1.3x` font scale (`F6`), F7 disposable-domain block, Study Lock + SAF interaction, rotation, offline sync, and account deletion. All `Actual Result` / `Status` / `Defect Log` fields remain intentionally blank (`TODO(user)`) awaiting physical device execution.
- **Usability Study ([`USABILITY_KIT.md`](USABILITY_KIT.md)):** A complete 15-minute 5-task protocol + Brooke (1996) SUS questionnaire has been prepared for `3–5` external university students. **No external participant study has been conducted yet**; participant tables remain blank (`TODO(user)`), and Section 6 of `USABILITY_KIT.md` provides an explicitly labelled Internal Team Heuristic Review fallback if external sessions cannot be completed before submission.

### 8.4 Known Issues & Pre-Submission Deployment Prerequisites

1. **Firestore Rules Pending Console Publish (`S24`):** `docs/firestore.rules` (enforcing F7 29-domain denylist and F1/F2/F5 field bounds) must be published in Firebase Console before live F1/F7 checks.
2. **Cloudflare Worker Pending Deployment:** `workers/card00-proxy` updates (F4 `generate_notes` mode + F7 domain guard) pass `16/16` local tests and must be deployed via Wrangler by the Worker owner.
3. **Device Config (`app/google-services.json`):** The local build environment used a gitignored compile-only placeholder; a final APK built against the target Firebase project's real `google-services.json` (with SHA-1 fingerprint registered) is required for live Google Sign-In on device.
4. **CRUD Sheet Offline Behavior:** Flashcard reviews (`submitReview`) succeed offline, whereas edit sheets (`TaskDialogHelper`, `SubjectDialogHelper`) keep Save disabled until server ack.

---

## 9. Team Contributions & Transparency

### 9.1 Roles and Responsibilities (Pitch Baseline)

| Member Name | Student ID | Role | Slides Owned | Primary Responsibility Areas |
| :--- | :--- | :--- | :--- | :--- |
| **Radithia Ary Winata** | `001202500044` | Product & UX Lead | `1, 2, 3, 9, 10` | Led client framing, problem definition, design system, accessibility direction, onboarding narrative, and Today/Add Card presentation |
| **Fhutka Hiban Dairoby** | `001202500055` | Lead Android Developer | `4, 5, 6, 11, 12` | Responsible for core Android architecture, Activities/Intents, forms, Study Lock, client test suite, and live pitch demo (`v2.3.5` / `v2.4.0`) |
| **Muhammad Ghiffari** | `001202500212` | Backend & Data Lead | `7, 8` | Responsible for SM-2 scheduling logic, Cloud Firestore schema/rules, sync/offline data model, privacy guardrails, and backend/AI narrative |

### 9.2 Post-Presentation Integration & Delivery (`v2.5.0`)

- **Muhammad Ghiffari (`001202500212`) — Project integration and delivery (`v2.5.0`):** Feature completion (`F1` rubric card difficulty & starring, `F2` search/filter/bulk Undo, `F3` session summary & Statistics dashboard, `F4` AI Notes-to-Cards & bilingual Worker mode, `F5` SAF CSV import/export, `F6` Bahasa Indonesia localization, `F7` verified non-disposable Google sign-in guard), Phase 3 security and accessibility hardening (`allowBackup` exclusion rules, `48dp` targets, chart localization, rotation persistence), quality assurance (`100/100` unit tests, `0` lint errors, manual test & usability kits), release engineering (`versionCode 8`), technical documentation, and the final project report.
- *Member confirmation note:* `TODO(user): member to confirm` *(any additional post-pitch contributions outside Git history).*

### 9.3 AI-Assisted Development Disclosure

Consistent with academic transparency approved at Gate A, an AI coding assistant was utilized during the post-pitch `v2.4.0 -> v2.5.0` cycle for structured codebase auditing, boilerplate generation, UI localization drafting (`values-in/strings.xml`), unit-test expansion, and report/deck formatting. All architecture choices, security boundaries (`docs/firestore.rules`, backup exclusion rules, CSV sanitization), `Sm2Algorithm` preservation, command execution (`./gradlew testDebugUnitTest`, `lint`, `npm test`), and factual verification against source files were reviewed directly against real repository outputs.

---

## 10. Limitations and Future Work

1. **Live Console Publishing & Device Run (Immediate Priority):** Publish `docs/firestore.rules`, deploy `workers/card00-proxy`, rebuild with live `google-services.json`, and complete [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) (`TC-01`–`TC-30`) + screenshots (`S01`–`S26`).
2. **External Usability Validation:** Execute the 15-minute SUS protocol in [`USABILITY_KIT.md`](USABILITY_KIT.md) with `3–5` university students outside Group 1.
3. **Offline CRUD Optimistic Dismiss:** Allow `TaskDialogHelper` and `SubjectDialogHelper` sheets to queue local Firestore writes optimistically offline just like `submitReview`.
4. **Release Signing Keystore:** Provision a dedicated release keystore (`signingConfigs.release`) before any public Google Play distribution (`v2.5.0` remains debug-signed for academic sideloading).
5. **Multimodal & Widget Enhancements (Stretch):** Add camera/image notes extraction inside Card #00, Anki `.apkg` deck parsing, and a Jetpack Glance home-screen due-count widget.

---

## 11. Conclusion

Active Repetition `v2.5.0` delivers a complete, privacy-conscious mobile spaced-repetition platform tailored to university STEM study workflows. Building directly on the verified `v2.4.0` SM-2 engine (`0`-byte algorithm diff), `v2.5.0` unifies full rubric form controls, bulk card recovery, client-side statistics, data-minimized AI card drafting, permissionless CSV portability, non-disposable Google auth validation, Bahasa Indonesia localization, and backup hardening across nine Activities. Automated builds pass cleanly (`100/100` unit tests, `16/16` Worker tests, `0` Lint errors), leaving real-device execution, Console deployment, and external SUS collection clearly tracked for final submission.

---

## Appendix A: Build, Checksums & Installation

### Toolchain & Build Commands
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lint
(cd workers/card00-proxy && npm test)
```

### Verified Artifact Digests (`v2.5.0`, `versionCode 8`, Compile-Only Placeholder Build)

| Artifact | Size | SHA-256 Digest | Notes |
| :--- | :---: | :--- | :--- |
| `app-release.apk` | `9,507,279` bytes (`9.07 MiB`) | `2bcc6c034abdad81eb9f156a33739fb35b948cb3c1aa82d713dc7a3bfab71bcb` | Signed by `CN=Android Debug` (`SHA-256: f558ed922d6e3de1d2d7a620aa7bce2993fb7f1c3a6d35bed189eb3555275357`) |
| `app-debug.apk` | `11,557,972` bytes (`11.02 MiB`) | `8bd24424858f377546ff5ffb2dbc253a315d46e856e2325af84037a73db5dcfc` | Debuggable APK for device testing |
| `app-debug-androidTest.apk` | `170,732` bytes | — | `8` tests (`MainFlowsInstrumentedTest`, `NOT RUN`) |

> **Pre-Release Reminder:** Recompute APK SHA-256 digests after placing the live project's real `app/google-services.json` before attaching binaries to the GitHub `v2.5.0` Release.

---

## Appendix B: Screenshot Capture Index Summary

Complete exact-state descriptions, privacy steps, and ADB capture commands for `S01`–`S26` are maintained in [`docs/final-report/SCREENSHOTS.md`](SCREENSHOTS.md) (all currently `TODO(user)`).

---

## Appendix C: Repository Activity (`git shortlog -sne`)

- **Commit Date Range:** `2026-11-26` to `2026-12-09`
- **Branch State:** `main` at `a3f9e2b` (`v2.4.0`); active work on `release/2.5.0`

```text
    51	hicesse <fhutka3180@gmail.com>
    29	Muhammad Ghiffari <143304062+muhammadghiffari@users.noreply.github.com>
     1	Cocoa <fhutka3180@gmail.com>
```

---

## Appendix D: Technical References

1. [`README.md`](../../README.md) — Project overview, verified `v2.5.0` capabilities, architecture, and build instructions.
2. [`docs/CHANGELOG.md`](../CHANGELOG.md) — Chronological `v2.4.0` -> `v2.5.0` change log.
3. [`docs/RELEASE_NOTES_v2.5.0.md`](../RELEASE_NOTES_v2.5.0.md) — Release notes, security prerequisites, and APK checksums.
4. [`docs/CSV_FORMAT.md`](../CSV_FORMAT.md) — RFC-4180 CSV specification and spreadsheet formula-injection sanitization rules.
5. [`docs/firestore.rules`](../firestore.rules) — Proposed `v2.5.0` Firestore Security Rules (*NOT YET DEPLOYED*).
6. [`docs/final-report/RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) — Line-by-line delta guide for Firebase Console rules deployment.
7. [`docs/final-report/PHASE3_HARDENING.md`](PHASE3_HARDENING.md) — Security, privacy, lifecycle, and accessibility audit fixes.
8. [`docs/final-report/MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) & [`docs/final-report/USABILITY_KIT.md`](USABILITY_KIT.md) — Physical device & SUS evaluation instruments.
9. Wozniak, P. A. (1990). *Optimization of learning* (SM-2 algorithm specification); Brooke, J. (1996). *SUS — A quick and dirty usability scale*; OWASP CSV Injection Prevention Cheat Sheet.
