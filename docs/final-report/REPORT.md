# Active Repetition — Final Project Report (`v2.5.0`)

---

## 0. Cover & Release Baseline Comparison

| Field | Value |
| :--- | :--- |
| **Project Title** | Active Repetition — Active Recall & SM-2 Spaced Repetition Android Application |
| **Course & Semester** | Mobile Application Development — Semester `20261` |
| **Group** | Group 1 (`Fhutka Hiban Dairoby (@hicesse) — 001202500055`, `Muhammad Ghiffari (@muhammadghiffari) — 001202500212`, `Radithia Ary Winata (@Catalna) — 001202500044`) |
| **Repository URL** | `https://github.com/hicesse/ActiveRepetition` |
| **Release URL** | `https://github.com/muhammadghiffari/ActiveRepetition/releases/tag/v2.5.0` *(published on `@muhammadghiffari` fork with `ActiveRepetition-v2.5.0.apk`; PR opened to `hicesse/ActiveRepetition:main`)* |
| **Version Demonstrated at Pitch** | `v2.4.0` baseline commit `a3f9e2b` on `main` *(pitch slides reflected the `v2.3.5` pre-AI UI snapshot with `6` Activities and `53` unit tests; `v2.4.0` merged Card #00 AI Chat as the `7th` Activity and `68` Android + `12` Worker tests)* |
| **Version Submitted** | **`v2.5.0`** (`versionCode 8`, release branch `release/2.5.0`, code commit `562c18f`) |
| **Live Infrastructure Status** | Self-managed Firebase project (`activerepetition`) rules published & Console screenshots captured (`S23`–`S24`), Cloudflare Worker `active-repetition-card00` live at `https://active-repetition-card00.activerepetition.workers.dev` (Version `325a7a35-7aec-4440-8551-4c46efc1a462`), and `v2.5.0` Release live on `muhammadghiffari/ActiveRepetition` (`S25`–`S26` captures remain `TODO(user)`). |

### What Changed After the Pitch (`v2.4.0` `a3f9e2b` -> `v2.5.0`)

| Area | Change Summary (`v2.5.0`) | Verification Impact |
| :--- | :--- | :--- |
| **F1 — Rubric Card Form & Attributes** | Always-visible Subject `Spinner`, Difficulty `RadioGroup` (`Easy = 2.70`, `Normal = 2.50`, `Hard = 2.10`), and **Star this card** `MaterialCheckBox` in `bottom_sheet_task.xml`; optional `difficulty` & `starred` fields; list badges | `+6` unit tests (`CardDifficultyTest`), `Sm2Algorithm.java` untouched |
| **F2 — Search, Filters, Bulk & Undo** | Case-insensitive search, 5 filter chips (`All`, `Due`, `Overdue`, `New`, `Starred`), long-press multi-select Move/Delete (`<= 450`-op batches), and 6-second **Undo** Snackbar restoring exact document IDs & SM-2 state | `+4` unit tests (`CardFilterEngineTest`) |
| **F3 — Session Summary & Statistics** | End-of-review accuracy % (`q >= 3`), streak, next due date, `0–5` `RatingDistributionBarView`; 8th Activity `StatisticsActivity` with `DueForecastBarChartView`, 12-week `ReviewHeatmapView`, and bounded cached `review_log` query | `+5` unit tests (`StatsCalculatorTest`), `8th` Activity |
| **F4 — AI Notes-to-Cards (Card #00)** | 9th Activity `NotesToCardsActivity` (`30..4,000` chars, `3–15` editable drafts, explicit pre-send privacy notice, `null` deck snapshot, atomic batch save, manual fallback); Worker `generate_notes` mode + EN/ID matching | `+6` Android tests (`NotesGenerationPolicyTest`), `+3` Worker tests, `9th` Activity |
| **F5 — CSV Import / Export (SAF)** | RFC-4180 `CsvCardCodec` (`1 MiB` / `1,000`-row cap, OWASP formula-injection escaping), OS document pickers via implicit `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT` (`0` storage permissions), preview dialog, chunked cascade delete | `+5` unit tests (`CsvCardCodecTest`), `docs/CSV_FORMAT.md` |
| **F7 — Verified Google Sign-In Policy** | Replaced `@gmail.com`-only check with explicit Google button flow (`GetSignInWithGoogleOption`) + verified Google OAuth (`email_verified == true`) and synchronized 29-domain disposable email denylist across Android, Worker, and rules | `+1` Worker test, updated `GmailValidatorTest` (`10` tests) |
| **F6 — Indonesian Localization (`values-in`)** | Full EN/ID externalization (`668` translatable `<string>` + `2` `<string-array>` entries, `0` `HardcodedText`), Settings Language picker via `AppCompatDelegate.setApplicationLocales`, `Locale.US` Gregorian `YYYY-MM-DD` invariance | `+5` unit tests (`LocalizationParityTest`, `LocaleCalendarTest`) |
| **Toolchain & Modern Tactile UI/UX** | Upgraded to `Gradle 9.1.0`, `AGP 9.0.1`, `compileSdk/targetSdk 36`, `Firebase BoM 35.2.0`; unified Warm Stone Light / Obsidian Dark tactile UI (`126` primitives -> `49` `?attr/ar*` tokens), RGBA PNG logo, and 5 WAV micro-interaction SFX | `+4` unit tests (`TactileSoundPolicyTest`), `+1` `ArchivistConfigAndApiTest` |
| **S1 — Secure Document Import (`$0`)** | On-device text extraction for `.pdf`, `.pptx`, `.docx`, `.md`, and `.txt` via SAF `ACTION_OPEN_DOCUMENT` (`DocumentImportHelper`, `DocumentTextExtractor`) with ZIP-bomb, XXE, and character caps (`0` external libraries) | `+11` unit tests (`DocumentTextExtractorTest`) |
| **S2 — AI Multimodal Photo/PDF (`$0`)** | EXIF-stripped JPEG downscaling (`<= 1280px`, `<= 900 KB`) in `StudyImageHelper` + `ImageAttachmentPolicy` for handwritten notes & scanned PDFs via Gemini multimodal Worker (`deployed`) | `+3` Android tests (`ImageAttachmentPolicyTest`), `+2` Worker tests (`18/18`) |
| **S3 & S4 — On-Device TTS & Card Images (`$0`)** | Locale-aware `TextToSpeech` card reading in `ReviewActivity` (`CardSpeechFormatter`) + private on-device EXIF-stripped card illustrations under `filesDir/card_images/` (`CardImageStore`, zero Firebase Storage) | `+6` unit tests (`CardSpeechFormatterTest`, `CardImagePathPolicyTest`) |
| **S5 & Hardening — Home Widget & Backup** | Resizable `4x2` `DueCardsWidgetProvider` reading local `WidgetSnapshotStore` (`zero` extra Firestore reads); Android Auto Backup / D2D exclusions, `48dp` touch targets, rotation state, and `MainFlowsInstrumentedTest` (`8/8 PASS` on `Infinix X6815B`) | `+5` unit tests (`WidgetDueSummaryTest`); **`130/130`** unit (`23` suites), **`8/8`** UI, **`0`** lint errors |

---

## 1. Executive Summary

Active Repetition is a native Android study application (`Java 17`, Cloud Firestore, SM-2 spaced repetition) designed to help university students retain technical coursework without manual scheduling overhead. Building on the `v2.4.0` course pitch while keeping `Sm2Algorithm` unchanged (`0`-byte diff), `v2.5.0` completes the product on a zero-cost infrastructure footprint: adding a full rubric card form (Difficulty radios, starring, private on-device illustrations, `.pdf`/`.pptx`/`.docx`/`.md` import), live search/filtering with bulk Undo, a custom-Canvas Statistics dashboard, privacy-minimized text and photo Notes-to-Cards drafting via a stateless Cloudflare Worker, permissionless SAF CSV portability, on-device Text-to-Speech, a zero-read Home Widget, verified non-disposable Google Sign-In, full EN/ID localization, and backup hardening. Automated checks verify `130/130` unit tests (`23` suites), `8/8` instrumented UI tests, `18/18` Worker tests, and `0` Lint errors; physical-device testing passes `34/34` cases (`24/26` screenshots captured), leaving `S25`–`S26` and external SUS.

---

## 2. Problem Statement and Simulated Client

> **Transparency Label — Simulated Client (Scenario-Based):** Consistent with course guidelines, no external commercial partner was contracted; the problem definition and client needs below originate directly from our project pitch deck (`docs/_inputs/ActiveRepetition_Presentation.pdf.pdf`, Slides 02–03). No invented survey statistics or fabricated user pain metrics are used.

### Scenario Persona
**University STEM Student** managing **4–6 technical courses per semester** (such as *Mobile Application Development*, *Data Structures*, and *Operating Systems*) across a 14-week academic term on a personal Android smartphone.

### Observed Workflow Pain Points
1. **Arbitrary Review Timing:** Manual re-reading wastes time reviewing well-known concepts too early while forgetting high-difficulty definitions right before exams.
2. **Passive Note Review:** Traditional to-do apps and static PDF/slide decks show answers immediately instead of enforcing active recall before revealing notes.
3. **Distracting & Fragmented Study Tools:** Generic note apps mix flashcards across unstructured folders, lack daily due queues or home-screen visibility, and require paid cloud tiers.
4. **Slow Card Entry & Data Lock-In:** Typing lecture slides or handwritten notes one card at a time discourages deck maintenance, while proprietary formats trap study progress.

### Client Needs & Success Criteria

| Need ID | Client Requirement | Measurable Success Criterion |
| :--- | :--- | :--- |
| **`CN-1`** | Color-coded subject decks with instant mastery overview | User creates color-accented subjects and reads 4-stage SM-2 progress without opening each deck |
| **`CN-2`** | Automatic, scientifically grounded review scheduling (`0–5` recall ratings) | `Sm2Algorithm` schedules intervals deterministically (`1d -> 6d -> round(I * EF)`) and enforces one review per card per day |
| **`CN-3`** | Focused daily dashboard, home-screen glanceability, and trend feedback | Today tab surfaces due count, progress arc, active streak, 12-week statistics, and a zero-read home-screen widget |
| **`CN-4`** | Distraction-free multimodal active-recall card desk | Prompt renders alone before reveal; `0–5` ratings activate after reveal, supported by on-device TTS and optional local diagrams |
| **`CN-5`** | Cross-device cloud persistence paired with seamless offline review | Cards sync per authenticated Google account, while offline reviews advance smoothly via SDK cache |
| **`CN-6`** | Guided first-run onboarding | Interactive zero-Firestore sample card teaches reveal + `0–5` recall rating immediately after first sign-in |
| **`CN-7`** | Timely daily reminders and lightweight local Study Lock | Daily notification fires only when signed in and due count `> 0`; optional passcode locks app re-entry |
| **`CN-8`** | Fast card retrieval, bulk organization, and safe mistake recovery (`v2.5.0`) | Live keyword search, status chips (`All`/`Due`/`Overdue`/`New`/`Starred`), multi-select Move/Delete, and Undo restoration |
| **`CN-9`** | Accelerated card drafting from slides, docs, or photos with strict privacy (`v2.5.0`) | User pastes notes or imports `.pdf`/`.pptx`/`.docx`/`.md`/photos locally, edits generated drafts, and batch-saves selectively |
| **`CN-10`** | Portable spreadsheet backup without storage permissions (`v2.5.0`) | Standard `.csv` export/import works via OS document picker with formula-injection protection |
| **`CN-11`** | Accessible bilingual experience for Indonesian university students (`v2.5.0`) | Complete in-app switch between **English** and **Bahasa Indonesia** while preserving calendar integrity |

---

## 3. Solution Mapping (Need -> Feature)

| Client Need | Implemented Application Feature | Primary Artifact / Class |
| :--- | :--- | :--- |
| **`CN-1`** | Subjects tab (`SubjectsFragment`), 8-color accent palette, `StageDistributionBarView` | `SubjectsFragment.java`, `SubjectDialogHelper.java` |
| **`CN-2`** | Pure SM-2 scheduler + initial ease presets (`Easy 2.70`, `Normal 2.50`, `Hard 2.10`) | `Sm2Algorithm.java`, `CardDifficulty.java`, `TaskDialogHelper.java` |
| **`CN-3`** | Today dashboard (`DailyProgressArcView`), **Statistics** screen (`F3`), and Home Widget (`S5`) | `HomeFragment.java`, `StatisticsActivity.java`, `DueCardsWidgetProvider.java` |
| **`CN-4`** | Active Recall desk (`ReviewActivity`), on-device TTS (`S3`), private card illustrations (`S4`), session summary | `ReviewActivity.java`, `CardSpeechFormatter.java`, `CardImageStore.java` |
| **`CN-5`** | Per-user Cloud Firestore tree + offline-first `submitReview` + verified Google auth (`F7`) | `FirestoreRepository.java`, `GoogleSignInHelper.java`, `GmailValidator.java` |
| **`CN-6`** | First-run & Settings-replayable Card #00 interactive overlay with zero-Firestore sample card | `OnboardingOverlayController.java` |
| **`CN-7`** | `AlarmManager` daily reminder + `BootReceiver` + salted `SHA-256` Study Lock passcode | `ReminderScheduler.java`, `AppLockSessionTracker.java`, `StudyLockPolicy.java` |
| **`CN-8`** | Live search + 5 filter chips + multi-select Move/Delete + 6s exact-ID **Undo** Snackbar (`F2`) | `SubjectTasksActivity.java`, `CardFilterEngine.java`, `LedgerRowAdapter.java` |
| **`CN-9`** | Card #00 AI Chat + **Notes to Cards** (`F4`), secure `.pdf/.pptx/.docx/.md` import (`S1`), photo/scan AI (`S2`) | `NotesToCardsActivity.java`, `DocumentTextExtractor.java`, `StudyImageHelper.java` |
| **`CN-10`** | SAF RFC-4180 CSV export/import preview (`F5`) + spreadsheet formula sanitization | `CsvCardCodec.java`, `CsvTransferHelper.java`, `docs/CSV_FORMAT.md` |
| **`CN-11`** | `668`-string EN/ID localization (`values-in`), Settings Language picker, `Locale.US` date guard (`F6`) | `SettingsFragment.java`, `HumanCopyFormatter.java`, `DateUtils.java` |

---

## 4. Requirement Compliance Matrix

### 4.1 Activities and Intents Inventory (`9` Activities, Explicit + Implicit Intents)

| Requirement Category | Implementation Detail | Verified Evidence (`file:line`) | Screenshot ID |
| :--- | :--- | :--- | :--- |
| **Activity 1 (Launcher)** | `LoginActivity` (`exported="true"`): Credential Manager explicit Google picker (`GetSignInWithGoogleOption` + fallback) & update gate; explicit transition `LoginActivity -> MainActivity` | `AndroidManifest.xml:28-36`, `LoginActivity.java:300-303`, `GoogleSignInHelper.java:50-135` | `[SCREENSHOT S01]` |
| **Activity 2 (Main Host)** | `MainActivity` (`exported="false"`): hosts 4 tabs, shared listeners, floating dock badge, widget snapshot sync, onboarding overlay, Card #00 pill; explicit transitions -> `ReviewActivity`, `LoginActivity` | `AndroidManifest.xml:38-40`, `MainActivity.java:47-120,151,546-548,650` | `[SCREENSHOT S02]`, `[SCREENSHOT S03]` |
| **Activity 3 (Card Deck)** | `SubjectTasksActivity` (`exported="false"`): launched from `SubjectsFragment` with `"subject_id"`, `"subject_title"`, `"subject_desc"`, `"subject_color"` extras; launches `ArchivistChatActivity` | `AndroidManifest.xml:42-44`, `SubjectsFragment.java:90-95`, `SubjectTasksActivity.java:347` | `[SCREENSHOT S06]`, `[SCREENSHOT S07]` |
| **Activity 4 (Calendar)** | `CalendarActivity` (`exported="false"`): launched from `HomeFragment`/`ReviewFragment` with `"reviewed_dates"` extra; launches `ReviewActivity` (`mode=single_date`, `"date"`) | `AndroidManifest.xml:46-48`, `HomeFragment.java:200`, `CalendarActivity.java:54,182` | `[SCREENSHOT S12]` |
| **Activity 5 (Recall Desk)** | `ReviewActivity` (`exported="false"`): active-recall card flip, on-device TTS (`S3`), private card image preview (`S4`), `0–5` ratings, Session Summary | `AndroidManifest.xml:50-52`, `HomeFragment.java:191`, `ReviewActivity.java:127,264,821-835` | `[SCREENSHOT S08]`, `[SCREENSHOT S09]`, `[SCREENSHOT S10]` |
| **Activity 6 (Analytics — `v2.5.0`)** | `StatisticsActivity` (`exported="false"`): launched explicitly from `HomeFragment` `cardHomeStatistics` click listener | `AndroidManifest.xml:54-56`, `HomeFragment.java:215`, `StatisticsActivity.java:35-312` | `[SCREENSHOT S11]` |
| **Activity 7 (AI Chat)** | `ArchivistChatActivity` (`exported="false"`, Reveal theme): launched from `MainActivity` / `SubjectTasksActivity` with compact context extras & reveal coords | `AndroidManifest.xml:58-62`, `ArchivistChatActivity.java:92-125,632` | `[SCREENSHOT S19]` |
| **Activity 8 (Notes-to-Cards — `v2.5.0`)** | `NotesToCardsActivity` (`exported="false"`): launched via `NotesToCardsActivity.createIntent(...)` from `ArchivistChatActivity` and `TaskDialogHelper`; supports text, `.pdf/.pptx/.docx/.md` (`S1`), and photo (`S2`) | `AndroidManifest.xml:64-67`, `NotesToCardsActivity.java:49-753`, `ArchivistChatActivity.java:632`, `TaskDialogHelper.java:313` | `[SCREENSHOT S16]`, `[SCREENSHOT S17]`, `[SCREENSHOT S18]` |
| **Activity 9 (Study Lock)** | `AppLockActivity` (`exported="false"`, `singleTop`): launched globally by `AppLockSessionTracker` after inactivity timeout; clears reminders/widget & launches `LoginActivity` on reset | `AndroidManifest.xml:69-73`, `AppLockSessionTracker.java:142`, `AppLockActivity.java:133-147` | `[SCREENSHOT S15]` |
| **Implicit Intents (SAF, Web & TTS)** | (1) `ACTION_CREATE_DOCUMENT` (`text/csv` export); (2) `ACTION_OPEN_DOCUMENT` (CSV import, S1 `.pdf/.pptx/.docx/.md/.txt` import, S2 study photo/PDF import, S4 private card image picker); (3) `ACTION_VIEW` (allowlisted GitHub release URL); (4) `<queries>` `TTS_SERVICE` | `CsvTransferHelper.java:54,66`, `DocumentImportHelper.java:62`, `StudyImageHelper.java:88`, `AppUpdateChecker.java:215`, `AndroidManifest.xml:10-14` | `[SCREENSHOT S05]`, `[SCREENSHOT S16]`, `[SCREENSHOT S20]`, `[SCREENSHOT S21]` |
| **Broadcast Receivers (3) & Service** | `DailyReminderReceiver` (alarm `PendingIntent` -> `ReviewActivity`), `BootReceiver` (`ACTION_BOOT_COMPLETED`), `DueCardsWidgetProvider` (`ACTION_APPWIDGET_UPDATE` -> `LoginActivity` `PendingIntent`), `AppLocalesMetadataHolderService` (`autoStoreLocales`) | `AndroidManifest.xml:75-106`, `ReminderScheduler.java:88`, `DailyReminderReceiver.java:60`, `DueCardsWidgetProvider.java:78-89` | — |

### 4.2 Form Components, Custom Views & System Components

| Assignment Rubric Item | Exact Component(s) in `v2.5.0` | Verified Evidence (`file:line`) | Screenshot ID |
| :--- | :--- | :--- | :--- |
| **Text Inputs** | Card prompt (`edtSheetTaskTitle`) & notes (`edtSheetTaskNotes`); subject name/desc; display name; Study Lock hint; Card #00 chat input; Notes-to-Cards paste editor & editable draft rows | `bottom_sheet_task.xml:72,87`, `bottom_sheet_subject.xml:31-58`, `activity_notes_to_cards.xml`, `item_editable_draft_card.xml` | `[SCREENSHOT S05]`, `[SCREENSHOT S16]`, `[SCREENSHOT S17]` |
| **Password Inputs** | Masked passcode fields (`inputType="textPassword"`, Material `password_toggle`) on Study Lock setup (`edtStudyLockPasscode`) and Unlock gate (`edtAppLockPasscode`) | `bottom_sheet_study_lock.xml:70`, `activity_app_lock.xml:182` | `[SCREENSHOT S15]` |
| **Selection Widgets** | Subject `Spinner` (`spinnerSheetSubject`, always visible in card sheet), Study Lock timeout `Spinner`, `DatePickerDialog`, `TimePickerDialog`, 8-color swatch picker, Language & Theme bottom sheets, AI card-count slider (`3–15`) | `bottom_sheet_task.xml:56`, `TaskDialogHelper.java:366-378`, `SettingsFragment.java:336-358,541-608`, `bottom_sheet_language.xml` | `[SCREENSHOT S05]`, `[SCREENSHOT S13]` |
| **Radio & Checkbox / Switch** | `rgSheetDifficulty` (`RadioGroup` + 3 `MaterialRadioButton`s: `Easy`/`Normal`/`Hard`) + `cbSheetStarred` (`MaterialCheckBox`) on main Card sheet; `chkStudyLockShowHint`; `SwitchCompat` reminder toggle (`switchDailyReminder`); draft checkboxes | `bottom_sheet_task.xml:172,221`, `bottom_sheet_study_lock.xml:121`, `fragment_settings.xml:265`, `EditableDraftAdapter.java` | `[SCREENSHOT S05]`, `[SCREENSHOT S15]`, `[SCREENSHOT S17]` |
| **Buttons & Chips** | `MaterialButton`s across layouts (`btnContinueWithGoogle`, `Begin review`, `0–5` recall buttons, `Import document`, `Attach illustration`, `Save`, `Move`/`Delete`), `48dp` `ImageButton`s (including TTS speaker), `5` filter `Chip`s | `activity_login.xml:197-210`, `activity_review.xml`, `activity_subject_tasks.xml` | `[SCREENSHOT S01]`, `[SCREENSHOT S06]`, `[SCREENSHOT S09]` |
| **Custom Canvas Views (6) & AppWidget** | Reused `v2.4.0` (`DailyProgressArcView`, `SegmentedTickBarView`, `StageDistributionBarView`) + `v2.5.0` (`RatingDistributionBarView`, `DueForecastBarChartView`, `ReviewHeatmapView`) + `RemoteViews` Home Widget (`widget_due_cards.xml`) | `DailyProgressArcView.java`, `RatingDistributionBarView.java`, `DueForecastBarChartView.java`, `ReviewHeatmapView.java`, `widget_due_cards.xml:1-134` | `[SCREENSHOT S03]`, `[SCREENSHOT S10]`, `[SCREENSHOT S11]` |

### 4.3 Database Choice with Reasoning

The backend persists user study data in **Cloud Firestore** under `/users/{uid}/...` (paired with strictly device-local private storage for optional S4 card illustrations and S5 widget snapshots so cloud infrastructure stays permanently on the `$0` free tier) rather than a local-only **SQLite / Room** database or a self-managed **SQL/REST backend (e.g., Supabase Postgres)**.

| Evaluation Criterion | Cloud Firestore *(Chosen)* | Local SQLite / Room | Managed Postgres / REST *(e.g., Supabase)* |
| :--- | :--- | :--- | :--- |
| **Multi-device cloud sync** | **Built-in**: real-time snapshot listeners (`MainActivity`) sync changes across devices signed into the same Google account automatically | **None built-in**: data stays trapped on one phone unless a custom sync API and conflict engine are written | **Good**, via REST/Realtime subscriptions, though client-side optimistic cache requires manual wiring or third-party SDKs |
| **Offline persistence** | **Built-in SDK cache**: Firebase BoM `35.2.0` SQLite local cache allows `submitReview` and cached reads to work seamlessly offline | **Native**: full synchronous/async local disk control with zero network dependency | **Extra work**: browser/REST clients do not provide transparent offline write queues out of the box |
| **Auth integration** | **Native**: Firebase Auth Google ID tokens integrate directly with Firestore Security Rules (`request.auth.uid == uid`) and Worker JWT verification | **Manual**: Room has no server-side identity layer | **Good**: Supabase Auth integrates with Postgres RLS, adding separate provider configuration alongside Google Credential Manager |
| **Setup & ops cost** | **Flat `$0` Spark tier**: managed serverless Console configuration with zero server hosting, zero paid Storage buckets, and zero migration scripts | **Zero cloud ops**, zero server cost, trivial Gradle dependency | **Low-to-medium**: free tier pauses on inactivity (`7` days) and requires SQL migrations + RLS setup |
| **Query & schema fit** | **Strong for hierarchical user docs**: `/users/{uid}/subjects`, `/tasks`, `/review_log` need no `JOIN`s; range query `reviewedDate >= cutoff` serves 12-week stats cleanly | **Superior relational queries**: arbitrary SQL aggregations (`GROUP BY`, `COUNT`, `AVG`) happen inside SQLite without document read fan-out | **Superior relational queries** (`SQL` views/rollups) |
| **Privacy & rules control** | **Per-UID declarative rules** (`docs/firestore.rules`): enforces ownership, verified non-disposable Google claims, SM-2 numeric bounds, and `1000`–`5000` char caps server-side | **Highest physical locality** (never leaves phone), unless unencrypted cloud backup is enabled | **Strong via Postgres RLS**, requires maintaining SQL policies |

**Honest Trade-Offs and Verified Limitations of Cloud Firestore in This Project:**
1. **No server-side `GROUP BY` / `COUNT` across subcollections in Java client code:** `StatsCalculator` computes per-subject mastery and 12-week heatmaps on the client after loading user `tasks` and bounding `review_log` queries via `whereGreaterThanOrEqualTo("reviewedDate", startDateStr).limit(5000)` paired with an in-memory session cache (`ReviewLogStatsCache`, `FirestoreRepository.java:94,859-900`).
2. **Batch commit ceiling (`500` ops):** Bulk operations (`deleteSubjectCascade`, `deleteTasksBatch`, `moveTasksToSubjectBatch`, `importCsvCardsBatch`, account deletion) must be explicitly chunked into sequential `<= 450`-operation `WriteBatch` commits (`FirestoreRepository.java:968-974`).
3. **Server-Ack Dialog Coupling:** While active-recall `submitReview` advances optimistically offline, edit dialogs (`TaskDialogHelper`, `SubjectDialogHelper`, display-name dialog) await Firestore callback completion before closing (`TaskDialogHelper.java:403-418`), keeping Save disabled until connectivity returns.
4. **Device-Local Media Trade-Off (`$0` Guarantee):** To avoid enabling pay-per-use Firebase Cloud Storage (Blaze plan), S4 card illustrations reside strictly in private on-device storage (`filesDir/card_images/`) and do not sync across multiple phones.

### 4.4 Workflow & Aesthetic Alignment

Every workflow follows strict active-recall ergonomics: future-dated cards remain visible in Calendar/Subject lists as read-only (`isReviewableOn(today)` guard), prompts hide notes until flipped, and double-reviewing on the same cycle day is prevented. Visually, `v2.5.0` implements the **Modern Tactile Card Catalog** design system (`126` primitives in `palette_colors.xml` -> `49` semantic `?attr/ar*` tokens in `attrs.xml`), pairing Warm Stone Light (`#F6F1EA` surface / `#FFFFFF` elevated cards / `#FF6432` coral accent) and Obsidian Dark (`#101012` background / `#18181B` charcoal card / `#F5B971` warm amber accent) with bundled `Fraunces`, `DM Sans`, and `JetBrains Mono` fonts (`assets/licenses/OFL_FONTS.txt`) plus subtle procedural WAV micro-interactions (`TactileFeedback`, `TactileSoundPolicy`).

---

## 5. System Architecture

### 5.1 High-Level Component Architecture

```mermaid
flowchart TD
    UI["Android Client (Java 17 / XML Views / 9 Activities)"] --> Auth["Firebase Auth (Credential Manager + Verified Google OAuth)"]
    UI --> Dom["Pure Domain Layer (Sm2Algorithm, CardDifficulty, CardFilterEngine, StatsCalculator, CsvCardCodec, DocumentTextExtractor, WidgetDueSummary)"]
    UI --> Local["On-Device Zero-Cost Features (TextToSpeech S3, Private CardImageStore S4, DueCardsWidgetProvider S5)"]
    UI --> Repo["FirestoreRepository (Offline SDK Cache + Bounded Queries)"]
    Repo --> FS["Cloud Firestore (/users/{uid}/... & /app_config/android)"]
    UI --> SAF["Android SAF Implicit Intents (CSV F5, Docs S1, Study Photo S2, Card Image S4)"]
    UI --> Lock["Study Lock (Salted SHA-256 + AppLockSessionTracker)"]
    UI --> AI["ArchivistApiClient (Data-Minimized Text/JPEG + Bearer ID Token)"]
    AI --> Worker["Cloudflare Worker Proxy (JWT Auth + Rate Limit + Guardrails)"]
    Worker --> LLM["Gemini Multimodal/Text API (with OpenAI-Compatible Failover)"]
```

### 5.2 User Flow Sequence (Active Recall & Multimodal Notes-to-Cards)

```mermaid
sequenceDiagram
    participant U as Student
    participant App as Android Client
    participant Dom as Domain Layer (SM-2 / Extractors)
    participant DB as Cloud Firestore
    participant Proxy as Cloudflare Worker -> Gemini

    U->>App: Open Today (or tap Home Widget) -> Begin Review
    App->>U: Show prompt + optional local image/TTS (notes hidden, 0-5 locked)
    U->>App: Tap card to reveal notes + rate q in 0..5
    App->>Dom: Sm2Algorithm.calculate(ef, interval, reps, q, today)
    Dom-->>App: Next interval + updated easeFactor
    App->>DB: Atomic WriteBatch (update task + create review_log)
    App-->>U: Sync WidgetSnapshotStore + show Session Summary
    U->>App: Open Notes to Cards -> import .pdf/.pptx/.docx/.md or photo
    App->>Dom: Extract local text (S1) or strip EXIF & downscale JPEG <= 900 KB (S2)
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

- **Explicit User Control & Pre-Send Disclosure:** In `ArchivistChatActivity` and `NotesToCardsActivity` (`[SCREENSHOT S16]`), a clear notice informs the student before sending that only user-selected text or attached study image goes to the Card #00 proxy (Gemini), chat cache stays local, and AI keys never live in the APK.
- **Strict Payload Minimization:**
  - *Chat mode (`ArchivistChatActivity`):* Sends explicit `message` (`<= 1,200` chars), up to `8` recent local turns (`<= 600` chars each), and `StudyContextSnapshot` (`screen`, `activeSubject`, `<= 20` subject titles, `4` aggregate counts, `<= 5` sample due titles clipped to `<= 120` chars) — **never** card back notes or review history (`ArchivistApiClient.java:37-44`).
  - *Document Import (`S1`):* `.pdf`, `.pptx`, `.docx`, `.md`, and `.txt` files are parsed **100% locally on-device** (`DocumentTextExtractor.java`); raw binary files never leave the phone, and the extracted plain text populates the editable notes box for user inspection prior to any AI request.
  - *Notes & Multimodal Photo/Scan mode (`NotesToCardsActivity`, F4 + S2):* Passes **`null` `StudyContextSnapshot`** and zero chat history (`NotesToCardsActivity.java:49-753`); optional study photos/scanned PDF pages are re-encoded locally into fresh EXIF-stripped JPEGs (`<= 1280px`, `<= 900 KB`, `StudyImageHelper.java`, `ImageAttachmentPolicy.java`) so GPS/camera metadata never leaves the device.
- **Stateless Deployed Worker & Bilingual Support:** Deployed at `https://active-repetition-card00.activerepetition.workers.dev` (Version `325a7a35-7aec-4440-8551-4c46efc1a462`), `workers/card00-proxy` authenticates Firebase RS256 ID tokens (`FIREBASE_PROJECT_ID = "activerepetition"`), enforces F7 non-disposable verified Google claims, rate-limits per UID (`6/min`, `40/day`), runs Pre-LLM & Post-LLM guardrails (`guardrail.js`), invokes Gemini via server-side `x-goog-api-key`, matches English or Indonesian output, and uses **zero** persistent Cloudflare storage (`KV`/`D1`/`R2`/`DO` absent in `wrangler.toml`).

### 5.5 Security, Privacy & Backup Hygiene

- **Firestore Rules Alignment (`docs/firestore.rules` — READY FOR CONSOLE VERIFICATION):** Restricts every read/write to `request.auth.uid == userId`, rejects unverified or `29`-domain disposable email providers (plus subdomains), keeps `v2.4.0` fields valid while validating optional `difficulty` (`easy`/`normal`/`hard`) and `starred` (`bool`), and enforces bounds (`120`/`500`/`5,000` chars, `EF` `1.3..10.0`). S1–S5 add zero new Firestore fields or collections.
- **Study Lock, Private Files & `allowBackup` Hardening:** Passcodes (`4..32` chars) are hashed with a `16`-byte `SecureRandom` salt via `SHA-256` and compared in constant time via `MessageDigest.isEqual` (`StudyLockPolicy.java:107`). `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, `ar_widget_snapshot_prefs.xml`, and `filesDir` (`card00_chat_*.json` and `card_images/`) from Android Auto Backup and device-to-device transfer. SAF pickers call `AppLockSessionTracker.suppressNextBackgroundLock()` (`AppLockSessionTracker.java:65`) to prevent false lockouts.
- **Archive, Path & CSV Sanitization (`F5`, `S1`, `S4`):** `CsvCardCodec.sanitizeForSpreadsheetExport` neutralizes `=`, `+`, `-`, `@`, `|`, and leading control characters (`CsvCardCodec.java:140-181`); `DocumentTextExtractor` disables XML external entities (XXE) and enforces ZIP entry count/ratio ceilings against ZIP bombs; `CardImagePathPolicy` strictly allowlists `[A-Za-z0-9_-]` filenames (`CardImageStore.java:82`).
- **Re-Authenticated Account Deletion:** Requires matching Google re-authentication (`AccountDeletionGuard`) before deleting `review_log`, `tasks`, `subjects`, `users/{uid}` in `<= 450`-op batches, wiping local Study Lock, chat cache, private card images (`CardImageStore.clearAllForUser`), and widget snapshots (`DueCardsWidgetProvider.clearAndRefresh`, `SettingsFragment.java:816-823`), and deleting the Firebase Auth user.

### 5.6 Verified Offline & Sync Behavior

- Cloud Firestore runs with Firebase SDK default local SQLite persistence (`FirestoreRepository.java:79`). Previously synced subjects/cards remain readable offline, and `submitReview` invokes its completion callback optimistically after queuing the 2-op `WriteBatch` so flashcard reviews progress seamlessly offline and sync on reconnect.
- In-memory caching (`ReviewLogStatsCache`, `FirestoreRepository.java:94,859-900,983`) reduces duplicate Firestore reads during Statistics browsing, while `WidgetSnapshotStore` serves the home-screen widget purely from local `SharedPreferences` (`0` background Firestore reads).
- Documented limitation: CRUD bottom sheets (`TaskDialogHelper`, `SubjectDialogHelper`) wait for Firestore completion callbacks before closing dialogs (`TaskDialogHelper.java:403-418`).

---

## 6. Application Walkthrough

### 6.1 Onboarding & Core Study Loop

[SCREENSHOT S01: LoginActivity displaying verified non-disposable Google Sign-In]
Signing in uses Credential Manager (`GoogleSignInHelper`) with an explicit Google account picker (`GetSignInWithGoogleOption` + automatic fallback) on an edge-to-edge tactile login screen. `GmailValidator` enforces verified Google accounts while rejecting 29 disposable email domains before launching `MainActivity`.

[SCREENSHOT S02: Interactive Card #00 Onboarding Overlay and Demo Card]
First-time accounts launch `OnboardingOverlayController` directly atop `MainActivity`. Students dialogue with Card #00, flip a zero-Firestore demo card, rate recall from `0–5`, and see how active recall schedules the next due date.

[SCREENSHOT S03: Today Dashboard with DailyProgressArcView, Streak, and Statistics Entry]
The Today tab (`HomeFragment`) summarizes daily progress via the `250°` `DailyProgressArcView`, current streak pill, compact 7-day strip, **Study Statistics** card, and today's overdue/due agenda—and automatically syncs the on-device **Active Repetition Due** home-screen widget (`DueCardsWidgetProvider`).

[SCREENSHOT S04: Subjects Tab with Color-Coded Decks and 4-Stage Mastery Bars]
`SubjectsFragment` organizes courses using an 8-color accent palette and reuses `StageDistributionBarView` to display New, Learning, Familiar, and Mastered proportions across every deck.

### 6.2 Card Authoring, Organization & Active Recall

[SCREENSHOT S05: New/Edit Card Bottom Sheet with Subject Spinner, Difficulty Radios, Star Checkbox, Document/Image Attachments, and Save Button]
Tapping **+ New** opens `bottom_sheet_task.xml` exposing all rubric form controls: Subject `Spinner`, Title & Notes inputs (plus secure `.pdf/.pptx/.docx/.md/.txt` definition import and private on-device card illustration attachment), Difficulty `RadioGroup` (`Easy`, `Normal`, `Hard`), **Star this card** `MaterialCheckBox`, Due Date picker, AI Notes shortcut, and `MaterialButton` actions.

[SCREENSHOT S06: Card List Live Search and 5 Filter Chips in SubjectTasksActivity]
Inside any subject, live case-insensitive search pairs with five count-badged chips (`All`, `Due`, `Overdue`, `New`, `Starred`) so students isolate weak or starred cards instantly. Rows indicate starred status and `EASY` / `HARD` attributes cleanly.

[SCREENSHOT S07: Long-Press Multi-Select Bulk Bar and 6-Second Undo Snackbar]
Long-pressing any card enters multi-select mode (`Select all`, `Move`, `Delete`). Moving cards to another subject or deleting single/multiple cards executes chunked `<= 450`-op batches and offers a 6-second **Undo** Snackbar restoring original document IDs and SM-2 state.

[SCREENSHOT S08: Active Recall Front Prompt with TTS Speaker and Hidden Notes]
During `ReviewActivity`, only the card prompt, on-device Text-to-Speech speaker action (`S3`), and `SegmentedTickBarView` session progress bar appear at first, while the `0–5` rating dock remains locked until the student commits to an answer attempt.

[SCREENSHOT S09: Revealed Card Notes, Private Illustration, 0–5 SM-2 Ratings, and Info Drawer]
Tapping the card reveals stored notes (plus any attached on-device diagram `S4`, tap-to-zoomable) and activates the `0–5` recall buttons with subtle acoustic feedback. An optional info drawer toggles `INTERVAL · EF · REPS · DUE`.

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
Switching to **Bahasa Indonesia** translates all `668` UI strings (`Hari Ini`, `Ulasan`, `Subjek`, `Setelan`, widget labels, onboarding, notifications, and chart axes) while keeping internal storage dates pinned to `Locale.US` Gregorian `YYYY-MM-DD`.

[SCREENSHOT S15: Study Lock Setup Sheet and Passcode Unlock Gate]
Study Lock provides `textPassword` fields with eye toggles, optional hint visibility, and `0`/`1`/`5`-minute timeouts (`AppLockActivity`), automatically exempting system SAF pickers (`suppressNextBackgroundLock`) from spurious re-locks.

### 6.5 AI Assistant (Card #00) & CSV Portability

[SCREENSHOT S16: NotesToCardsActivity Input, Document/Photo Import, Limits, and Pre-Send Privacy Notice]
From Card #00 or the New Card sheet, `NotesToCardsActivity` notifies students before sending that selected text or EXIF-stripped study images go to the Card #00 proxy (Gemini), supports `.pdf/.pptx/.docx/.md/.txt` extraction (`30..4,000` chars) and photo/scanned-PDF attachment (`<= 900 KB`), and omits existing deck snapshots.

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
Verify `/users/{uid}/subjects`, `/tasks`, and `/review_log` structure and optional `difficulty`/`starred` fields inside the `activerepetition` Firebase Console.

[SCREENSHOT S24: Firebase Console Published Security Rules]
Verify live Firestore Rules match [`docs/firestore.rules`](../firestore.rules).

[SCREENSHOT S25: GitHub Repository and v2.5.0 Release Page]
Capture repository & release overview at `https://github.com/hicesse/ActiveRepetition` after publishing the tag/release.

---

## 7. UI/UX, Design System & Accessibility

- **2-Layer Modern Tactile Design Token Architecture:** All colors route through `126` primitives (`palette_colors.xml`) into `49` semantic `?attr/ar*` theme attributes (`attrs.xml`), supporting Warm Stone Light (`#F6F1EA` background / `#FFFFFF` elevated card surface / `#FF6432` coral accent) and Obsidian Dark (`#101012` background / `#18181B` charcoal surface / `#FF6432` coral & `#F5B971` warm amber accents) (`colors.xml`, `values-night/colors.xml`). The home-screen widget uses explicit obsidian hex tokens (`#141416`, `#FF6432`, `#F5B971`) so launchers outside app themes render reliably.
- **Typography & Micro-Interactions:** Six bundled SIL OFL font weights (`Fraunces`, `DM Sans`, `JetBrains Mono`; `assets/licenses/OFL_FONTS.txt`) pair with 5 synthesized WAV micro-interaction cues (`TactileFeedback`, gated by `TactileSoundPolicy` so Silent/Vibrate ringer modes and zero media volume stay silent).
- **Verified Accessibility & Responsive Hardening:**
  - `17/17` `ImageButton`s and `54/54` `ImageView`s declare `contentDescription` or `importantForAccessibility="no"` (`0` missing).
  - `100%` of XML text sizes use scalable `sp` units (`0` `dp` text sizes), and root containers enforce `clipChildren="true"` frame safety.
  - `ColorUtils.contrastTextColor` dynamically switches ink luminance across custom subject colors; animations honor `ANIMATOR_DURATION_SCALE` and TalkBack `isTouchExplorationEnabled()`; `ReviewActivity` adds one-tap on-device TTS playback (`S3`).
  - Interactive controls meet `@dimen/touch_target_min` (`48dp`), custom forecast/heatmap charts auto-fit `1.3x` localized weekday labels, and `res/values-land/dimens.xml` adapts landscape review cards (`[SCREENSHOT S14]`, `[SCREENSHOT S22]`).

---

## 8. Testing, Verification & Quality Assurance

### 8.1 Automated Unit Tests, Worker Tests & Android Lint (`release/2.5.0`)

Executed directly on OpenJDK `17.0.21.1+2` / Gradle `9.1.0` / AGP `9.0.1` (`./gradlew clean testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lint --no-daemon` and `npm test` in `workers/card00-proxy`):

| Suite (`app/src/test/...`) | Tests | Passed | Scope Covered |
| :--- | :---: | :---: | :--- |
| `AccountDeletionGuardTest` | `6` | `6` | Re-authentication email & UID verification before destructive deletion |
| `ArchivistBubbleCatalogTest` | `3` | `3` | Non-repeating overdue coach prompt catalog behavior |
| `ArchivistConfigAndApiTest` *(updated S2)* | `6` | `6` | Endpoint sanitization, payload caps, compact snapshot & multimodal bounds |
| `CardDifficultyTest` *(new `F1`)* | `6` | `6` | Easy/Normal/Hard initial EF mapping (`2.70` / `2.50` / `2.10`) & review lock |
| `CardFilterEngineTest` *(new `F2`)* | `4` | `4` | Live search, 5 filter chip predicates, count tallying |
| `CardImagePathPolicyTest` *(new `S4`)* | `3` | `3` | Path-traversal rejection & per-UID/task safe filename generation |
| `CardSpeechFormatterTest` *(new `S3`)* | `3` | `3` | Pre-reveal vs post-reveal TTS speech script & locale selection |
| `ChatCachePolicyTest` | `7` | `7` | `200`-message cap, retention pruning (`7/14/30/90` days / Never) |
| `CsvCardCodecTest` *(new `F5`)* | `5` | `5` | RFC-4180 quotes/newlines/BOM, `1 MiB`/`1,000` caps, formula-injection escaping |
| `DocumentTextExtractorTest` *(new `S1`)* | `11` | `11` | `.txt`/`.md`/`.docx`/`.pptx`/`.pdf` extraction, XXE/ZIP-bomb rejection, size caps |
| `GmailValidatorTest` *(updated `F7`)* | `10` | `10` | Syntax checks, `Locale.US`, 29 disposable domains + subdomains |
| `HomeDailyProgressTest` | `7` | `7` | Daily arc ratios, overdue/due tallies, Today copy state |
| `ImageAttachmentPolicyTest` *(new `S2`)* | `3` | `3` | MIME allowlist, downscale dimensions (`<= 1280px`), `900 KB` JPEG cap |
| `LocaleCalendarTest` *(updated `F6`)* | `3` | `3` | `Locale.US` Gregorian `YYYY-MM-DD` invariance under `id-ID` / `in-ID` |
| `LocalizationParityTest` *(new `F6`)* | `5` | `5` | `668/668` EN/ID `<string>` + `2/2` array parity, format specifiers, backup exclusions |
| `NotesGenerationPolicyTest` *(new `F4`)* | `6` | `6` | `30..4,000` char validation, `3–15` clamping, multimodal/text draft filtering |
| `Sm2AlgorithmTest` *(unchanged)* | `8` | `8` | Canonical SM-2 intervals, EF floor `1.30`, lapse resets (`q < 3`) |
| `StatsCalculatorTest` *(new `F3`)* | `5` | `5` | Empty/single/multi-card rollups, `30d` accuracy, `7d` forecast, `12wk` heatmap |
| `StreakCalculatorTest` | `5` | `5` | ISO date deduplication, today/yesterday streak anchoring |
| `StudyLockPolicyTest` | `7` | `7` | Salt/SHA-256 verification, timeout expiry, clock-rollback lock |
| `TactileSoundPolicyTest` *(new UI/SFX)* | `4` | `4` | Ringer-mode, media-volume, and cooldown gating for tactile audio feedback |
| `UpdatePolicyTest` | `8` | `8` | Optional/forced version gating & strict GitHub release URL allowlist |
| `WidgetDueSummaryTest` *(new `S5`)* | `5` | `5` | Due/overdue counts, earliest-card preview (`<= 80` chars), streak, stale-date detection |
| **Total Android Unit Tests (`23` suites)** | **`130`** | **`130`** | **`0` failed, `0` skipped (`testDebugUnitTest` exit `0`)** |
| **Cloudflare Worker (`npm test`)** | **`18`** | **`18`** | JWT auth, F7 denylist, F4 `generate_notes`, S2 multimodal `inlineData`, guardrails |
| **Android Lint (`./gradlew lint`)** | — | **`0` errors** | **`228` warnings** (`0` `HardcodedText`, `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `FullBackupContent`) |

[SCREENSHOT S26: Terminal Verification Output of 130/130 JUnit Tests, Lint, and 18/18 Worker Tests]

### 8.2 Instrumented Android Tests (`8/8 PASS` on `Infinix X6815B`)

- `app/src/androidTest/java/com/hicesse/activerepetition/MainFlowsInstrumentedTest.java` defines `8` UI instrumentation checks built solely on Android SDK `android.test.runner`/`android.test.base` (`0` new Maven dependencies, runtime `<uses-library>` declared in `app/src/androidTest/AndroidManifest.xml`).
- Executed directly via `./gradlew connectedDebugAndroidTest --no-daemon` over ADB Wireless Debugging on **`Infinix X6815B` (`Android 12`, API `31`)**, recording **`8 / 8 PASS` (`0` failures, `0` errors, `0` skipped, `6.845s`)** in `TEST-Infinix X6815B - 12-_app-.xml` across `testLoginScreenInflatesWithAccessibleGoogleCta`, `testStudyLockRoundTripAndUnlockFormComponents`, `testF1CardFormExposesAllRubricControls`, `testF2SubjectTasksSearchFilterChipsAndBulkBar`, `testF3StatisticsCustomViewsPopulateAccessibilityDescriptions`, `testF4NotesToCardsDisplaysPreSendPrivacyNotice`, `testF5CsvSafImplicitIntentsRequireNoStoragePermissions`, and `testF6IndonesianLocaleAndLargeFontScaleResolveCleanly`.

### 8.3 Manual Device Testing (`34/34 PASS`) & Usability Evaluation Status

- **Manual Device Test Plan ([`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md)):** Executed end-to-end by **Muhammad Ghiffari (`@muhammadghiffari`)** on **`Infinix_X6815B`** (`2026-12-10`), passing **`34/34`** test cases (`TC-01`–`TC-34`: verified Google sign-in, onboarding, F1 rubric attributes, F2 search/filter/Undo, F3 Statistics, F4 AI Notes-to-Cards, F5 SAF CSV export/import, F6 Bahasa Indonesia & `1.3x` font scale, F7 disposable-domain block, Study Lock + SAF interaction, rotation, offline sync, account deletion, plus S1–S5 document import, photo-to-cards, TTS, private card illustrations, and home widget) with **`24/26` screenshots captured** (`S01`–`S24`). Only **`S25`** and **`S26`** remain `TODO(user)`.
- **Usability Study ([`USABILITY_KIT.md`](USABILITY_KIT.md)):** A complete 15-minute 5-task protocol + Brooke (1996) SUS questionnaire is ready for `3–5` external university students. **No external participant study has been conducted yet**; participant tables remain blank (`TODO(user)`), with an explicitly labelled Internal Team Heuristic Review fallback in Section 6 of `USABILITY_KIT.md`.

### 8.4 Known Issues & Pre-Submission Verification Notes

1. **Firestore Rules Console Verification (`S24`):** Ensure [`docs/firestore.rules`](../firestore.rules) is published verbatim in the `activerepetition` Firebase Console (`Firestore Database -> Rules`) and capture `[SCREENSHOT S24]`.
2. **Cloudflare Worker Live Status:** `workers/card00-proxy` (`18/18` tests) is deployed at `https://active-repetition-card00.activerepetition.workers.dev` (Version ID `325a7a35-7aec-4440-8551-4c46efc1a462`).
3. **CRUD Sheet Offline Behavior:** Flashcard reviews (`submitReview`) succeed offline, whereas edit sheets (`TaskDialogHelper`, `SubjectDialogHelper`) keep Save disabled until Firestore callback completion.
4. **Device-Local Card Illustrations (`S4`):** Card illustrations stay in private on-device storage (`filesDir/card_images/`) rather than cloud buckets to guarantee zero Firebase Storage billing.

---

## 9. Team Contributions & Transparency

### 9.1 Roles and Responsibilities (Pitch Baseline)

| Member Name | Student ID | GitHub | Role | Slides Owned | Primary Responsibility Areas |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Radithia Ary Winata** | `001202500044` | `@Catalna` | Product & UX Lead | `1, 2, 3, 9, 10` | Led client framing, problem definition, design system, accessibility direction, onboarding narrative, and Today/Add Card presentation |
| **Fhutka Hiban Dairoby** | `001202500055` | `@hicesse` | Lead Android Developer | `4, 5, 6, 11, 12` | Responsible for core Android architecture, Activities/Intents, forms, Study Lock, client test suite, and live pitch demo (`v2.3.5` / `v2.4.0`) |
| **Muhammad Ghiffari** | `001202500212` | `@muhammadghiffari` | Backend & Data Lead | `7, 8` | Responsible for SM-2 scheduling logic, Cloud Firestore schema/rules, sync/offline data model, privacy guardrails, and backend/AI narrative |

### 9.2 Post-Presentation Integration & Delivery (`v2.5.0`)

- **Muhammad Ghiffari (`@muhammadghiffari`, `001202500212`) — Project integration and delivery (`v2.5.0`):** Feature completion (`F1` rubric card difficulty & starring, `F2` search/filter/bulk Undo, `F3` session summary & Statistics dashboard, `F4` AI Notes-to-Cards & bilingual Worker mode, `F5` SAF CSV import/export, `F6` Bahasa Indonesia localization, `F7` verified non-disposable Google sign-in guard, `S1` secure `.pdf`/`.pptx`/`.docx`/`.md` import, `S2` multimodal photo/scanned-PDF card generation, `S3` on-device Text-to-Speech, `S4` private on-device card illustrations, `S5` on-device home-screen widget), Modern Tactile UI/UX & Gradle `9.1.0` / SDK `36` modernization, self-managed `activerepetition` Firebase & Cloudflare Worker deployment, Phase 3 security/accessibility hardening, quality assurance (`130/130` Android unit tests, `18/18` Worker tests, `0` lint errors), release engineering (`versionCode 8`), technical documentation, and the final project report.
- *Member confirmation note:* `TODO(user): member to confirm` *(any additional post-pitch contributions outside Git history).*

### 9.3 AI-Assisted Development Disclosure

Consistent with academic transparency approved at Gate A, an AI coding assistant was utilized during the post-pitch `v2.4.0 -> v2.5.0` cycle for structured codebase auditing, UI/UX & feature implementation assistance, Indonesian string localization (`values-in/strings.xml`), unit-test expansion, and report/deck formatting. All architecture decisions, zero-cost (`$0`) privacy boundaries (`docs/firestore.rules`, backup exclusion rules, CSV/ZIP/XXE sanitization), `Sm2Algorithm` preservation, command execution (`./gradlew`, `npm test`, Wrangler deploy), and factual verification against source files were reviewed directly against real outputs.

---

## 10. Limitations and Future Work

1. **Remaining Web/Terminal Captures & Upstream PR Merge:** Capture `S25` (GitHub Release UI) and `S26` (terminal verification output) in `docs/_inputs/screenshots/`; merge PR `#2` (`release/2.5.0 -> main`) on `hicesse/ActiveRepetition` once approved by `@hicesse`.
2. **External Usability Validation:** Conduct the 15-minute SUS evaluation in [`USABILITY_KIT.md`](USABILITY_KIT.md) with `3–5` university students outside Group 1.
3. **Offline CRUD Optimistic Dismiss:** Allow `TaskDialogHelper` and `SubjectDialogHelper` sheets to queue local Firestore writes optimistically offline just like `submitReview`.
4. **Dedicated Release Signing Keystore:** Provision a production upload keystore (`signingConfigs.release`) prior to any Google Play Store listing (`v2.5.0` uses debug-keystore signing for academic GitHub sideloading).
5. **Anki `.apkg` Deck Import & Optional Encrypted Media Backup:** Support importing legacy Anki SQLite/media archives and optional user-owned Google Drive backup for local card illustrations (`S4`).

---

## 11. Conclusion

Active Repetition `v2.5.0` delivers a complete, zero-cost (`$0`), privacy-conscious mobile spaced-repetition platform tailored to university STEM coursework. Preserving the verified `v2.4.0` SM-2 scheduling engine (`0`-byte diff), `v2.5.0` unifies full rubric form controls, bulk Undo recovery, custom-Canvas analytics, data-minimized text/document/photo AI drafting, permissionless SAF CSV portability, on-device Text-to-Speech, private card illustrations, a zero-read Home Widget, verified Google Sign-In, and EN/ID localization across nine Activities. Automated checks (`130/130` unit, `8/8` instrumented UI, `18/18` Worker, `0` Lint errors) and physical-device verification (`34/34` manual cases on `Infinix X6815B`, `v2.5.0` fork Release live) pass cleanly, leaving only `S25`–`S26` captures and optional external SUS collection.

---

## Appendix A: Build, Checksums & Installation

### Toolchain & Build Commands
```bash
./gradlew clean testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lint --no-daemon
(cd workers/card00-proxy && npm test)
```

### Verified Artifact Digests (`v2.5.0`, `versionCode 8`, Branch `release/2.5.0` at `562c18f`)

| Artifact | Size | SHA-256 Digest | Notes |
| :--- | :---: | :--- | :--- |
| `app-release.apk` | `12,228,480` bytes (`11.66 MiB`) | `adb4a9e51c9f4d4c419cd9a3322f1b98a7d92f2cdfedf5e00c4d5061f029367a` | Signed by `CN=Android Debug` (`SHA-256: f558ed922d6e3de1d2d7a620aa7bce2993fb7f1c3a6d35bed189eb3555275357`) |
| `app-debug.apk` | `14,819,897` bytes (`14.13 MiB`) | `3dd1ace6857991958b08362d5789e868a577497f2df84a120ae291b02b07b424` | Debuggable APK for physical device testing |
| `app-debug-androidTest.apk` | `171,086` bytes (`0.16 MiB`) | `73644dc81ede2be32a46107576a3bdf8d0567ab08e73ee14afb52e41d9daeb60` | **`8/8 PASS`** on `Infinix X6815B` (`Android 12`, API `31`, `6.845s`) |

---

## Appendix B: Screenshot Capture Index Summary

Complete exact-state descriptions, privacy steps, and ADB capture commands for `S01`–`S26` are maintained in [`docs/final-report/SCREENSHOTS.md`](SCREENSHOTS.md) (`S01`–`S22` **CAPTURED** on `Infinix_X6815B`; `S23`–`S24` **CAPTURED** in Firebase Console; `S25`–`S26` `TODO(user)`).

---

## Appendix C: Repository Activity (`git shortlog -sne`)

- **Commit Date Range:** `2026-11-26` to `2026-12-10`
- **Branch State:** `main` at `a3f9e2b` (`v2.4.0`); `release/2.5.0` code freeze at `562c18f` (`106` commits; `+1` final Phase 7 audit & documentation sync commit = `107` total)

```text
    54	Muhammad Ghiffari <143304062+muhammadghiffari@users.noreply.github.com>
    51	hicesse <fhutka3180@gmail.com>
     1	Cocoa <fhutka3180@gmail.com>
```
*(Exact `git shortlog -sne` output at code commit `562c18f`; committing the Phase 7 audit & documentation sync package brings `Muhammad Ghiffari` to `55`.)*

---

## Appendix D: Technical References

1. [`README.md`](../../README.md) — Project overview, verified `v2.5.0` capabilities, architecture, and build instructions.
2. [`docs/CHANGELOG.md`](../CHANGELOG.md) — Chronological `v2.4.0` -> `v2.5.0` change log.
3. [`docs/RELEASE_NOTES_v2.5.0.md`](../RELEASE_NOTES_v2.5.0.md) — Release notes, deployment status, and APK checksums.
4. [`docs/CSV_FORMAT.md`](../CSV_FORMAT.md) — RFC-4180 CSV specification and spreadsheet formula-injection sanitization rules.
5. [`docs/firestore.rules`](../firestore.rules) — `v2.5.0` Firestore Security Rules for the `activerepetition` project.
6. [`docs/final-report/RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) — Line-by-line delta guide for Firebase Console rules publishing.
7. [`docs/final-report/PHASE3_HARDENING.md`](PHASE3_HARDENING.md) — Security, privacy, lifecycle, and accessibility audit fixes.
8. [`docs/final-report/MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) & [`docs/final-report/USABILITY_KIT.md`](USABILITY_KIT.md) — Physical device & SUS evaluation instruments.
9. [`docs/final-report/AUDIT.md`](AUDIT.md) — Phase 7 final compliance, code spot-check, and consistency audit.
10. Wozniak, P. A. (1990). *Optimization of learning* (SM-2 algorithm specification); Brooke, J. (1996). *SUS — A quick and dirty usability scale*; OWASP CSV Injection Prevention Cheat Sheet.
