# Project Progress Checkpoint

- **Current Phase:** Phase 6 (Report Package & Upgraded `v2.5.0` Pitch Deck) — **COMPLETE on `release/2.5.0`; ready for Phase 7 (Final Audit — main session, NOT delegated)**
- **Active Planner Guideline:** **Carbon** *(mandatory main-session Planner for Phase 7 final audit & verification against final code)*
- **Repository:** `https://github.com/hicesse/ActiveRepetition`
- **Branch:** `release/2.5.0` (`main` untouched at `a3f9e2b`)
- **Date Updated:** `2026-12-09`

## Artifacts Produced / Updated in Phase 1

- [`docs/final-report/_evidence.md`](_evidence.md) — Verified codebase & pitch deck audit (`A1` Android/UI, `A2` Data/Backend, `A3` Security/AI/Tests, and 12-slide pitch deck mapping)
- [`docs/final-report/RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) — `v2.4.0 -> v2.5.0` Firestore rules delta + complete ready-to-publish `firestore.rules` for self-managed Firebase Console
- [`docs/final-report/features/F1-card-form-attributes.md`](features/F1-card-form-attributes.md)
- [`docs/final-report/features/F2-search-filter-bulk-undo.md`](features/F2-search-filter-bulk-undo.md)
- [`docs/final-report/features/F3-session-summary-statistics.md`](features/F3-session-summary-statistics.md)
- [`docs/final-report/features/F4-ai-notes-to-cards.md`](features/F4-ai-notes-to-cards.md)
- [`docs/final-report/features/F5-csv-import-export.md`](features/F5-csv-import-export.md)
- [`docs/final-report/features/F6-indonesian-localization.md`](features/F6-indonesian-localization.md)
- [`docs/final-report/features/F7-google-signin-policy.md`](features/F7-google-signin-policy.md)
- [`docs/final-report/OPEN_QUESTIONS.md`](OPEN_QUESTIONS.md)

## Ordered Phase 2 Implementation Backlog

1. **DONE (`93f170b`) — `feat/f1-card-attributes` (F1):** `CardDifficulty` pure domain EF initializer (`Easy=2.70`, `Normal=2.50`, `Hard=2.10`), optional `difficulty` & `starred` on `StudyTask`, always-visible Subject `Spinner` + Difficulty `RadioGroup` + Star `MaterialCheckBox` in `bottom_sheet_task.xml`, star/difficulty cues in `LedgerRowAdapter`. Verified: `74/74` Android unit tests (`12` suites), `assembleDebug` OK, `lint` 0 errors (`333` warnings, 0 new).
2. **DONE (`c349617`) — `feat/f2-search-filter-bulk-undo` (F2):** `CardFilterEngine` pure domain search/filter (`All`, `Due`, `Overdue`, `New`, `Starred`), live search + filter chips + long-press multi-select (move to subject / bulk delete) in `SubjectTasksActivity`, chunked `<= 450`-op batch mutations, and exact-ID + SM-2 state Snackbar **Undo**. Verified: `78/78` Android unit tests (`13` suites), `assembleDebug` OK, `lint` 0 errors (`340` warnings).
3. **DONE (`1d1a8f0`) — `feat/f3-summary-and-statistics` (F3):** `StatsCalculator` pure domain engine, enriched end-of-review summary (`RatingDistributionBarView`, streak, next due), and `StatisticsActivity` reachable from `HomeFragment` (`DueForecastBarChartView`, 12-week `ReviewHeatmapView`, reused `StageDistributionBarView`, bounded 12-week `review_log` read + session cache). Verified: `83/83` Android unit tests (`14` suites), `assembleDebug` OK, `lint` 0 errors (`349` warnings).
4. **DONE (`f170e27`) — `feat/f4-ai-notes-cards` (F4):** `NotesGenerationPolicy` pure validator (`30..4,000` chars, `3–15` cards), `EditableDraftCard` + `EditableDraftAdapter`, `NotesToCardsActivity` with explicit pre-send privacy notice (`null` deck snapshot), draft edit/deselect + atomic `createTasksBatch`, manual fallback, dual entry points (`ArchivistChatActivity` & `TaskDialogHelper`), and backward-compatible EN/ID `generate_notes` Worker mode (not deployed). Verified: `89/89` Android unit tests (`15` suites), `assembleDebug` OK, `lint` 0 errors (`356` warnings), `15/15` Worker tests passing.
5. **DONE (`6f7400f`) — `feat/f5-csv-import-export` (F5):** Pure RFC-4180 `CsvCardCodec` with formula-injection escaping (`=`, `+`, `-`, `@` -> leading `'`), `1 MiB` / `1,000`-row limits, SAF `ACTION_CREATE_DOCUMENT` & `ACTION_OPEN_DOCUMENT` implicit Intents (`CsvTransferHelper` in `SettingsFragment` & `SubjectTasksActivity`, zero storage permissions), preview-gated `importCsvCardsBatch`, `<= 450`-op chunked `deleteSubjectCascade` fix, and `docs/CSV_FORMAT.md`. Verified: `94/94` Android unit tests (`16` suites), `assembleDebug` OK, `lint` 0 errors (`364` warnings), `15/15` Worker tests passing.
6. **DONE (`436fd44`) — `feat/f7-signin-policy` (F7):** Verified Google account validator (`Locale.US`) with canonical 29-domain disposable/spam denylist + subdomain blocking across Android (`GmailValidator`, `AccountDeletionGuard`, `GoogleSignInHelper`, `ArchivistApiClient`, `strings.xml`), Cloudflare Worker (`firebaseAuth.js`, not deployed), and Firestore rules regex (`RULES_CHANGES_NEEDED.md`). Verified: `94/94` Android unit tests (`16` suites), `assembleDebug` OK, `lint` 0 errors (`364` warnings), `16/16` Worker tests passing.
7. **DONE (`b7e9b96`) — `feat/f6-indonesian-localization` (F6):** Externalized all hardcoded XML & Java UI copy (`values/strings.xml`, `619` total / `615` translatable `<string>` entries and `2` `<string-array>` entries, `0` remaining `HardcodedText`), full Indonesian translation (`app/src/main/res/values-in/strings.xml`, `615/615` + `2/2` parity), Settings language picker (`System default` / `English` / `Bahasa Indonesia`) via `AppCompatDelegate.setApplicationLocales` + `locales_config.xml` + `AppLocalesMetadataHolderService`, pure `LocalizationParityTest` (`4` tests) & extended `LocaleCalendarTest` (`3` tests proving `Locale.US` Gregorian `YYYY-MM-DD` stability under `id-ID`/`in-ID`), `Context`-aware localized formatters keeping all JVM domain suites green. Verified: **`99/99` Android unit tests (`17` suites)**, `assembleDebug` OK, `lint` **`0` errors** (`136` warnings; `0` `MissingTranslation` / `ExtraTranslation` / `StringFormatMatches` / `HardcodedText`), `16/16` Worker tests passing, `Sm2Algorithm.java` untouched.

## Phase 3 Hardening Status: COMPLETE (`782024b`)

- **Report & Evidence:** [`docs/final-report/PHASE3_HARDENING.md`](PHASE3_HARDENING.md) and [`docs/final-report/_evidence.md`](_evidence.md) (Section 6).
- **Key Hardenings Merged (`782024b`):**
  1. **`allowBackup` Security & Privacy Fix:** Added `res/xml/backup_rules.xml` (`fullBackupContent`) and `res/xml/data_extraction_rules.xml` (`dataExtractionRules` for cloud backup & D2D transfer) excluding `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, and `filesDir` (`card00_chat_*.json`), verified by `LocalizationParityTest`.
  2. **CSV, AI & Firestore Rules Hardening:** Expanded `CsvCardCodec.sanitizeForSpreadsheetExport` (raw `\t`/`\r` + whitespace/control-prefixed `=`, `+`, `-`, `@`, `|`), enforced `RULES_CHANGES_NEEDED.md` field length & SM-2 bounds in `FirestoreRepository`, capped `StudyContextSnapshot` string items to `<= 120` chars, and added explicit pre-send AI disclosure on `ArchivistChatActivity`.
  3. **Lifecycle, Rotation & SAF:** Added `onSaveInstanceState` restoration to `NotesToCardsActivity` and `ReviewActivity` (active queue + Session Summary), `AppLockSessionTracker.suppressNextBackgroundLock()` before SAF file pickers, `AppCompat` `AlertDialog` + lifecycle guard in `CsvTransferHelper`, and null-UID guard in `StatisticsActivity`.
  4. **Accessibility, `1.3x` Font Scale & Landscape:** Upgraded all 5 `< 48dp` interactive controls to `48dp`, localized `DueForecastBarChartView` & `ReviewHeatmapView` weekday axes with `1.3x` width auto-fit, added `res/values-land/dimens.xml` for landscape review cards, and achieved `625/625` EN/ID string parity (`0` `HardcodedText` warnings).
  5. **Instrumented Main-Flow Suite (`NOT RUN`):** Added `MainFlowsInstrumentedTest.java` (`8` tests, `0` new external Maven dependencies); compiled via `assembleDebugAndroidTest` (`app-debug-androidTest.apk`) and explicitly marked **`NOT RUN`** (no emulator/device attached in WSL2).
- **Verified Counts on `release/2.5.0`:** **`100/100` Android JUnit 4 unit tests (`17` suites)**, `assembleDebug` OK, `assembleDebugAndroidTest` OK (`NOT RUN`), `lint` **`0` errors** (`136` warnings), **`16/16` Worker tests** (not deployed), `Sm2Algorithm.java` untouched (`0`-byte diff vs `main`).

## Phase 4 Device Testing Status: ARTIFACTS COMPLETE

- **Artifacts Created:**
  1. [`docs/final-report/MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) — `30` end-to-end manual device test cases (`TC-01`–`TC-30`) + Console/Repo screenshot index (`S01`–`S26`), privacy/demo-account instructions, blank `Actual Result` / `Status` / `Defect Log` fields for human execution.
  2. [`docs/final-report/USABILITY_KIT.md`](USABILITY_KIT.md) — 15-minute `3–5`-participant protocol (`T1`–`T5` + EN/ID HTTP study excerpts + Brooke 1996 SUS questionnaire + blank `P1..P5` tables) and clearly labelled internal team heuristic review fallback.
- **ADB Check Result:** `adb.exe devices -l` returned empty (`0` devices attached; WSL `adb` not installed). Interactive `adb exec-out screencap` remains ready whenever the user connects a phone with USB debugging enabled.

## Phase 5 Release Preparation Status: COMPLETE (`v2.5.0`, `versionCode 8`)

- **Version Bump:** [`app/build.gradle`](../../app/build.gradle#L14-L15) updated to `versionCode 8`, `versionName "2.5.0"` (still unsigned for Play Store; release build uses local debug keystore as configured).
- **Documentation & Rules Prepared:**
  - [`docs/firestore.rules`](../firestore.rules) — proposed `v2.5.0` ruleset copied verbatim from [`RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md), clearly marked **PROPOSED — NOT YET DEPLOYED**.
  - [`docs/CHANGELOG.md`](../CHANGELOG.md) & [`docs/RELEASE_NOTES_v2.5.0.md`](../RELEASE_NOTES_v2.5.0.md) & [`README.md`](../../README.md) updated with verified features, test counts, privacy boundaries, and checksums.
- **Verified `v2.5.0` Build & Checksums (`release/2.5.0`):**
  - `./gradlew testDebugUnitTest`: **`100/100` passing across `17` suites** (`0` fail, `0` skipped)
  - `./gradlew lint`: **`0` errors**, `136` warnings
  - `cd workers/card00-proxy && npm test`: **`16/16` passing** (not deployed)
  - `app-release.apk` (`9,507,279` bytes / `9.07 MiB`, compile-only `google-services.json` placeholder): `SHA-256 = 2bcc6c034abdad81eb9f156a33739fb35b948cb3c1aa82d713dc7a3bfab71bcb`; `app-debug.apk` (`11,557,972` bytes / `11.02 MiB`): `SHA-256 = 8bd24424858f377546ff5ffb2dbc253a315d46e856e2325af84037a73db5dcfc` *(recompute after final local build with real `app/google-services.json` before GitHub release upload)*.
  - `app-debug-androidTest.apk`: `170,732` bytes (`8` UI tests compiled, **`NOT RUN`** without attached device/emulator).
  - `Sm2Algorithm.java`: `0`-byte diff vs `main` (`a3f9e2b`).

## Phase 6 Report Package & Upgraded Pitch Deck Status: COMPLETE

- **Artifacts Created:**
  1. [`docs/final-report/SCREENSHOTS.md`](SCREENSHOTS.md) — `S01`–`S26` capture checklist matching [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) 1:1 (`TODO(user)` status, privacy steps, ADB capture commands).
  2. [`docs/final-report/REPORT.md`](REPORT.md) — Complete course Final Project Report (Sections `0–11` + Appendices `A–D`): Executive Summary (`126` words, PASS), Conclusion (`85` words, PASS), `2` valid Mermaid diagrams (`flowchart TD`, `sequenceDiagram`), full `9`-Activity / Explicit & Implicit Intent / Rubric Form / 6-criteria Database compliance matrices, real OpenJDK 17 `Sm2Algorithm` 5-step proof, Section 2 contribution rules, and verified `100/100` unit / `16/16` Worker / `0` Lint counts.
  3. [`docs/final-report/pitch-deck-v2.5.0.html`](pitch-deck-v2.5.0.html) — Offline self-contained `14`-slide interactive presentation (`0` external CDN requests) with 3D tilt stack, 3D clickable SM-2 simulator, animated Canvas charts (`Chart` regressions, Forgetting vs SM-2 curve, Forecast, Heatmap, DB matrix, Test progression), EN/ID preview toggle, Light/Dark theme, Slide Grid (`G`), and `@media print`.

## Next Gate / Action

- **User Gate:** Phase 6 is complete and committed locally on `release/2.5.0` (no push/tag/release performed). Switch Planner model to **Carbon** (`/model`) and reply **`"next"`** to start **Phase 7 (Final Audit in main session, NOT delegated)**.

## Gate B Status: APPROVED (`2026-12-09`)

- WSL2 build toolchain provisioned (`OpenJDK 17.0.21.1+2`, `Android SDK API 34`), `v2.4.0` Gradle baseline verified (`68/68` unit tests, `assembleDebug`, `lint`), and Feature **F1** merged cleanly into `release/2.5.0`.
