# Changelog

All notable changes to **Active Repetition** are documented in this file.

## [2.5.0] — Release Candidate on `release/2.5.0` (`versionCode 8`)

*Target submission release following post-pitch completion (`v2.4.0` baseline commit `a3f9e2b`, code freeze `562c18f`). Not yet tagged or published to GitHub Releases.*

### Added
- **F1 — Visible Rubric Form & Card Attributes (`93f170b`):**
  - Added `CardDifficulty` (`Easy = 2.70`, `Normal = 2.50`, `Hard = 2.10`) pure initial ease-factor policy while keeping core `Sm2Algorithm` formulas untouched (`0`-byte diff vs `main`).
  - Exposed always-visible Subject `Spinner`, Title & Notes text inputs, Difficulty `RadioGroup`, **Star this card** `MaterialCheckBox`, and Schedule Date picker in `bottom_sheet_task.xml` (`TaskDialogHelper`), plus Star and `EASY`/`HARD` badges in `LedgerRowAdapter`.
  - Backward-compatible optional Firestore task fields: `difficulty` and `starred`.
- **F2 — Search, Filter Chips, Multi-Select Bulk Actions & Undo (`c349617`):**
  - Added pure `CardFilterEngine` filtering (`All`, `Due`, `Overdue`, `New`, `Starred`) + live case-insensitive search across card titles and notes in `SubjectTasksActivity`.
  - Added long-press multi-select mode (`Move` across subjects, bulk `Delete`) using chunked `<= 450`-op Firestore batch commits and a 6-second **Undo** Snackbar restoring deleted cards with exact original IDs and SM-2 scheduling state.
- **F3 — Session Summary & Study Statistics Dashboard (`1d1a8f0`):**
  - Added pure `StatsCalculator` analytics engine and per-session `ReviewLogStatsCache` (bounded date-range `review_log` queries capped at `5000`).
  - Enriched end-of-review Session Summary in `ReviewActivity` with accuracy %, current streak, next upcoming due card, and a custom Canvas 6-column `RatingDistributionBarView`.
  - Added `StatisticsActivity` reachable from Today (`HomeFragment`) with KPI summary cards, global Deck Mastery bar, `DueForecastBarChartView` (7-day due forecast), 12-week `ReviewHeatmapView`, and per-subject mastery breakdowns.
- **F4 — AI Notes-to-Cards via Card #00 (`f170e27`):**
  - Added `NotesGenerationPolicy` (`30..4,000` note characters, `3–15` target cards) and `NotesToCardsActivity` reachable from `ArchivistChatActivity` and `TaskDialogHelper`.
  - Enforces strict privacy minimization (`null` `StudyContextSnapshot` — zero existing cards sent), displays an explicit pre-send privacy notice, lets learners edit/deselect generated drafts before batch-saving, and falls back gracefully to manual card creation when offline/unavailable.
  - Added backward-compatible `"generate_notes"` mode and EN/ID language-matching prompt guidance to `workers/card00-proxy/` *(deployed at `https://active-repetition-card00.activerepetition.workers.dev`, Version `325a7a35-7aec-4440-8551-4c46efc1a462`)*.
- **F5 — CSV Import/Export via Android SAF (`6f7400f`):**
  - Added pure RFC-4180 `CsvCardCodec` supporting UTF-8 BOM, `\r\n`, multiline quoted fields, 2/3-column minimal & 10-column full headers (`docs/CSV_FORMAT.md`), `1 MiB` / `1,000`-row / binary-NUL safety limits, and `<= 450`-op `deleteSubjectCascade` & `importCsvCardsBatch` batching.
  - Integrated implicit Storage Access Framework Intents (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`) via `CsvTransferHelper` in Settings (`DATA & BACKUP`) and Subject options menu with **zero storage permissions** and an import preview dialog.
- **F6 — Indonesian Localization (`values-in`) & Language Picker (`b7e9b96`):**
  - Externalized UI copy across XML layouts and Java helpers into `res/values/strings.xml` (`672` `<string>` entries / `668` translatable + `2` `<string-array>` entries) with full `1:1` Indonesian translations in `res/values-in/strings.xml`.
  - Added **Settings → Language** bottom sheet (*System default*, *English*, *Bahasa Indonesia*) via `AppCompatDelegate.setApplicationLocales`, `@xml/locales_config`, and `AppLocalesMetadataHolderService`, while preserving `Locale.US` Gregorian `YYYY-MM-DD` date math (`LocaleCalendarTest`).
- **S1 — Secure Document Import (`cb26f64`):**
  - Added on-device `.pdf`, `.pptx`, `.docx`, `.md`, and `.txt` extraction via SAF `ACTION_OPEN_DOCUMENT` (`DocumentImportHelper`, `DocumentTextExtractor`) in `NotesToCardsActivity` and `TaskDialogHelper` with XXE disabling, ZIP-bomb entry/ratio limits, and character caps (`0` external Maven dependencies, `$0` cloud cost).
- **S2 — Multimodal Photo & Scanned-PDF to Cards (`f17153e`):**
  - Added `ImageAttachmentPolicy` and `StudyImageHelper` to downscale photos or scanned PDF pages into EXIF-stripped JPEGs (`<= 1280px`, `<= 900 KB`) for Gemini multimodal `inlineData` card drafting via `workers/card00-proxy`.
- **S3 — On-Device Text-to-Speech (`e1fd009`):**
  - Added `CardSpeechFormatter` and Android `TextToSpeech` playback in `ReviewActivity` (`<queries>` `TTS_SERVICE`), reading only the prompt before reveal and prompt + notes after reveal in English or Indonesian (`$0`).
- **S4 — Private On-Device Card Illustrations (`e0e313b`):**
  - Added `CardImagePathPolicy` and `CardImageStore` storing EXIF-stripped JPEG diagrams (`<= 1024px`) strictly in private `filesDir/card_images/` (zero Firebase Storage / Blaze billing), with tap-to-zoom preview in `ReviewActivity` and cascade deletion on card, subject, and account deletion.
- **S5 — On-Device Home-Screen Widget (`562c18f`):**
  - Added resizable `4×2` `DueCardsWidgetProvider`, `WidgetSnapshotStore` (`ar_widget_snapshot_prefs`), and pure `WidgetDueSummary` showing cards due today, overdue count, next card preview, and active streak with **zero extra Firestore reads**.
- **Device Testing, Release & Final Audit Package:**
  - Added `docs/final-report/REPORT.md`, `docs/final-report/AUDIT.md`, `docs/final-report/MANUAL_TEST_PLAN.md` (`34` manual device cases `TC-01`–`TC-34`), `docs/final-report/SCREENSHOTS.md` (`S01`–`S26`), `docs/final-report/USABILITY_KIT.md`, `docs/final-report/pitch-deck-v2.5.0.html`, and `docs/firestore.rules`.

### Changed
- **F7 — Verified Google Account Policy & Explicit Google Picker (`436fd44`, `8034dda`):**
  - Replaced `@gmail.com`-only restriction in `GmailValidator`, `AccountDeletionGuard`, `GoogleSignInHelper`, Cloudflare Worker `firebaseAuth.js`, and `docs/firestore.rules` with verified Google OAuth (`sign_in_provider == "google.com"`, `email_verified == true`), explicit `GetSignInWithGoogleOption` picker + automatic fallback, and a synchronized 29-domain disposable/spam email denylist.
- **Toolchain, Self-Managed Backend & Modern Tactile UI/UX (`12f692e`, `c449bfa`, `0bd4f1f`, `e16536c`):**
  - Upgraded build stack to `Gradle 9.1.0`, `AGP 9.0.1`, `compileSdk 36`, `targetSdk 36`, `google-services 4.6.0`, `Firebase BoM 35.2.0`, `AppCompat 1.7.0`, `Material 1.12.0`, and `Credentials 1.5.0`.
  - Unified all screens under the Modern Tactile design system (`126` palette primitives -> `49` semantic `?attr/ar*` tokens: Warm Stone Light & Obsidian Dark), edge-to-edge full-screen Login, transparent RGBA PNG brand marks, `clipChildren="true"` frame safety, and 5 procedural WAV micro-interaction SFX (`TactileFeedback`, `TactileSoundPolicy`).
  - Configured self-managed Firebase project (`activerepetition`) and Cloudflare Worker endpoint (`https://active-repetition-card00.activerepetition.workers.dev`).

### Security & Hardening (Phase 3 & S1–S5 — `782024b`..`562c18f`)
- Added `res/xml/backup_rules.xml` (`fullBackupContent`) and `res/xml/data_extraction_rules.xml` (`dataExtractionRules` for cloud backup & D2D transfer) excluding `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, `ar_widget_snapshot_prefs.xml`, and `filesDir` (`card00_chat_*.json` and `card_images/`).
- Hardened `CsvCardCodec.sanitizeForSpreadsheetExport` against spreadsheet DDE/formula injection, `DocumentTextExtractor` against XXE & ZIP bombs, and `CardImagePathPolicy` against path traversal.
- Preserved screen-rotation state (`onSaveInstanceState`) in `ReviewActivity` and `NotesToCardsActivity`, prevented immediate Study Lock from interrupting SAF file pickers (`AppLockSessionTracker.suppressNextBackgroundLock()`), upgraded interactive targets to `>= 48dp`, added landscape review dimensions (`res/values-land/dimens.xml`), and localized custom Statistics chart axes with `1.3x` font-scale width fitting.

### Testing
- **Android Unit Tests (`./gradlew testDebugUnitTest`):** `130/130` passing across `23` JUnit 4 suites (`0` failures, `0` skipped), up from `68/68` (`11` suites) at `v2.4.0`.
- **Android Instrumented Tests (`./gradlew connectedDebugAndroidTest`):** `8/8` PASS (`0` failures, `0` skipped, `6.845s`) in `MainFlowsInstrumentedTest.java` on physical `Infinix X6815B` (Android 12 / API 31), with runtime `<uses-library android:name="android.test.runner" />` declared in `app/src/androidTest/AndroidManifest.xml`.
- **Android Lint (`./gradlew lint`):** `0` errors (`228` warnings; `0` `MissingTranslation`, `0` `ExtraTranslation`, `0` `StringFormatMatches`, `0` `HardcodedText`, `0` `FullBackupContent`).
- **Cloudflare Worker (`npm test`):** `18/18` Node tests passing (up from `12/12` at `v2.4.0`).

---

## [2.4.0] — `a3f9e2b` (`versionCode 7`)
- Added **Card #00 · Archivist** floating presence, AI chat screen (`ArchivistChatActivity`), local per-UID chat cache & auto-delete retention (`ChatCacheStore`, `ChatRetentionPolicy`), remote config (`ai_enabled`, `ai_proxy_url`), and Firebase-authenticated Cloudflare Worker proxy (`workers/card00-proxy/`).
- Upgraded UI to a 2-layer Design Token theme system (`palette_colors.xml` -> semantic `?attr/ar*` theme attributes) and added per-subject 4-stage mastery distribution bars.

## [2.3.5]
- Added optional local **Study Lock** passcode (`StudyLockPreferences`, `StudyLockPolicy`, `AppLockActivity`) with per-UID salted SHA-256 hashing, timeout modes, and recovery sign-out.

## [2.3.0]
- Added remote update gate (`AppUpdateChecker`, `UpdatePolicy`) checking Firestore `app_config/android` for mandatory & optional updates with GitHub HTTPS URL allowlist validation.

## [2.2.0]
- Added interactive first-run Card #00 walkthrough (`OnboardingOverlayController`, `OnboardingScript`) with a playable sample card and Settings replay option.

## [2.1.0]
- Migrated authentication to Google-only Credential Manager (`GoogleSignInHelper`, `GmailValidator`) with re-authenticated Firestore cascade account deletion.

## [2.0.1] & [2.0]
- Complete *The Card Catalog* UI redesign (Light/Dark modes, custom Canvas views, floating bottom dock) and hardened `Locale.US` Gregorian date/reminder scheduling (`DateUtils`, `ReminderScheduler`).

## [1.2]
- Initial baseline release with SM-2 spaced repetition (`Sm2Algorithm`), Subjects, flashcards, Calendar, streaks, and daily reminders.
