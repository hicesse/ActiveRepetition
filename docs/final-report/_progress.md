# Project Progress Checkpoint

- **Current Phase:** **Phase 7 (Final Audit & Submission Synchronization) — COMPLETE (`9 / 9` PASS)**
- **Active Planner:** **Carbon** *(executed directly in main session, not delegated)*
- **Repository:** `https://github.com/hicesse/ActiveRepetition`
- **Branch:** `release/2.5.0` (code commit `562c18f`, `main` untouched at `a3f9e2b`)
- **Date Updated:** `2026-12-10`

## Completed Phases & Milestones (`v2.4.0` -> `v2.5.0`)

1. **Phase 0 & Phase 1 (Preflight, Audit & Feature Specs):** Baseline `v2.4.0` (`68/68` unit tests) verified; full codebase & pitch deck audit recorded in [`_evidence.md`](_evidence.md); `F1`–`F7` specs and [`RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) drafted.
2. **Phase 2 Core Features (`F1`–`F7`):**
   - `F1` (`93f170b`): Rubric card form (`Spinner`, `RadioGroup` Difficulty `Easy 2.70` / `Normal 2.50` / `Hard 2.10`, `MaterialCheckBox` Star) & badges (`Sm2Algorithm.java` untouched).
   - `F2` (`c349617`): Live search, 5 filter chips, long-press multi-select Move/Delete (`<= 450`-op chunks), and 6s exact-ID **Undo** Snackbar.
   - `F3` (`1d1a8f0`): Enriched Session Summary (`RatingDistributionBarView`) + `StatisticsActivity` (`DueForecastBarChartView`, 12-week `ReviewHeatmapView`, bounded cached `review_log` query).
   - `F4` (`f170e27`): `NotesToCardsActivity` (`30..4,000` chars, `null` deck snapshot, pre-send notice, inline draft editing, manual fallback) + bilingual EN/ID Worker `generate_notes` mode.
   - `F5` (`6f7400f`): SAF RFC-4180 CSV export/import (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`, `0` storage permissions, OWASP formula-injection escaping, [`../CSV_FORMAT.md`](../CSV_FORMAT.md)).
   - `F7` (`436fd44`, `8034dda`): Explicit Google Sign-In picker (`GetSignInWithGoogleOption` + fallback) & verified Google OAuth with 29-domain disposable email denylist across Android, Worker, and rules.
   - `F6` (`b7e9b96`): Full Bahasa Indonesia localization (`values-in/strings.xml`, `668/668` translatable `<string>` + `2/2` `<string-array>` parity, `0` `HardcodedText`) + Settings Language picker + `Locale.US` Gregorian `YYYY-MM-DD` guard.
3. **Phase 3 Hardening, Modern Tactile UI/UX & Toolchain Upgrade (`782024b`..`8034dda`):**
   - Upgraded to `Gradle 9.1.0`, `AGP 9.0.1`, `compileSdk 36`, `targetSdk 36`, `google-services 4.6.0`, `Firebase BoM 35.2.0` on JDK 17.
   - Rebuilt consistent Modern Tactile UI (`126` palette primitives -> `49` semantic `?attr/ar*` tokens: Warm Stone Light & Obsidian Dark), RGBA PNG logos, edge-to-edge Login, `clipChildren="true"`, and 5 WAV micro-interactions (`TactileFeedback`, `TactileSoundPolicy`).
   - Added `backup_rules.xml` & `data_extraction_rules.xml`, `>= 48dp` targets, rotation state preservation, SAF Study Lock exemption, and `MainFlowsInstrumentedTest` (`8` UI checks).
   - Configured self-managed Firebase project (`activerepetition`) and deployed Cloudflare Worker `https://active-repetition-card00.activerepetition.workers.dev` (Version `325a7a35-7aec-4440-8551-4c46efc1a462`).
4. **Zero-Cost (`$0`) Stretch Features (`S1`–`S5`):**
   - `S1` (`cb26f64`): On-device `.pdf`, `.pptx`, `.docx`, `.md`, `.txt` import (`DocumentTextExtractor`, XXE & ZIP-bomb guards, `0` external deps).
   - `S2` (`f17153e`): Multimodal photo & scanned-PDF to cards (`ImageAttachmentPolicy`, `StudyImageHelper`, EXIF-stripped JPEG `<= 1280px` / `<= 900 KB`, Gemini `inlineData`).
   - `S3` (`e1fd009`): On-device `TextToSpeech` card playback in `ReviewActivity` (`CardSpeechFormatter`, EN/ID locale-aware).
   - `S4` (`e0e313b`): Private on-device EXIF-stripped card illustrations (`CardImagePathPolicy`, `CardImageStore` under `filesDir/card_images/`, zero Firebase Storage).
   - `S5` (`562c18f`): Resizable `4×2` on-device Home-Screen Widget (`DueCardsWidgetProvider`, `WidgetSnapshotStore`, `WidgetDueSummary`, zero extra Firestore reads).
5. **Phase 4–7 Testing, Release, Report & Final Audit Package:**
   - [`REPORT.md`](REPORT.md), [`AUDIT.md`](AUDIT.md) (`9/9` PASS, `32` code spot-checks), [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) (`34` cases), [`SCREENSHOTS.md`](SCREENSHOTS.md) (`S01`–`S26`), [`USABILITY_KIT.md`](USABILITY_KIT.md), [`pitch-deck-v2.5.0.html`](pitch-deck-v2.5.0.html), [`../CHANGELOG.md`](../CHANGELOG.md), [`../RELEASE_NOTES_v2.5.0.md`](../RELEASE_NOTES_v2.5.0.md), [`../firestore.rules`](../firestore.rules), and [`../../README.md`](../../README.md).

## Final Verified Metrics (`release/2.5.0`)

- **Android Unit Tests:** **`130 / 130` PASS** across **`23` JUnit 4 suites** (`0` fail, `0` skipped)
- **Cloudflare Worker Tests:** **`18 / 18` PASS** (deployed Version `325a7a35-7aec-4440-8551-4c46efc1a462`)
- **Android Lint:** **`0` errors**, `228` warnings (`0` `HardcodedText`, `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `FullBackupContent`)
- **Instrumented Tests:** **`8 / 8` PASS** in `6.845s` on physical **`Infinix X6815B` (Android 12 / API 31)** (`MainFlowsInstrumentedTest`, `0` fail, `0` skipped)
- **APKs (`versionCode 8`, `versionName "2.5.0"`):**
  - `app-release.apk`: `12,217,650` bytes (`11.65 MiB`), `SHA-256 = 1eab30d40be594389e0a0f13b443de494a68faaa3cf5861fb4ceabf7649c6b92`
  - `app-debug.apk`: `14,819,897` bytes (`14.13 MiB`), `SHA-256 = 3dd1ace6857991958b08362d5789e868a577497f2df84a120ae291b02b07b424`
- **`Sm2Algorithm.java` Diff vs `main` (`a3f9e2b`):** `0` bytes

## Completed Final Deliverables & Remaining User Actions

- **Final Project Report PDF (`v2.5.0`) — COMPLETE:** [`ActiveRepetition_Final_Report_v2.5.0.pdf`](ActiveRepetition_Final_Report_v2.5.0.pdf) (`18` pages A4, `5,500,765` bytes, `26/26` real screenshots embedded, visual QA passed).
- **Pitch Deck `.pptx` (`v2.5.0`) — COMPLETE:** [`ActiveRepetition_PitchDeck_v2.5.0.pptx`](ActiveRepetition_PitchDeck_v2.5.0.pptx) (`14` widescreen slides, one key point per slide, 8 supersampled 300-DPI charts/diagrams, Modern Tactile palette, speaker notes, OOXML/bounds/content checks passing).
- **Screenshots (`26/26`) & Device QA (`34/34`) — COMPLETE:** All **`26/26` (`S01`–`S26`) are `CAPTURED`** (see [`SCREENSHOTS.md`](SCREENSHOTS.md)), and [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) is **DONE (`34/34 PASS` on `Infinix_X6815B`)**.
- **Optional / Pending Confirmation:**
  1. Optionally run [`USABILITY_KIT.md`](USABILITY_KIT.md) (`3–5` participants) or keep the labelled Internal Team Heuristic Review fallback.
  2. Confirm member notes (`TODO(user): member to confirm` in `REPORT.md` Section `9.2`).
  3. Fork `muhammadghiffari/ActiveRepetition` (`v2.5.0` Release with `.apk`, `.pdf`, `.pptx` + metadata) is live, and PR `#2` (`https://github.com/hicesse/ActiveRepetition/pull/2`) awaits `@hicesse` merge into `main`.
