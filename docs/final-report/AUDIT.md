# Phase 7 Final Audit — Active Repetition `v2.5.0`

- **Auditor Session:** Main session (**Carbon** Planner — **NOT delegated**)
- **Audit Date:** `2026-12-10`
- **Target Branch & Code Freeze Commit:** `release/2.5.0` at `562c18f` (`main` untouched at `a3f9e2b`)
- **Audit Loops Executed:** `2` (`Loop 1` detected post-Phase 6 drift after `S1`–`S5`, Tactile UI/UX, SDK `36`, and Worker deploy -> fixed across all docs; `Loop 2` verified **`9 / 9` PASS**)
- **Overall Final Verdict:** **PASS (`9 / 9` Audit Gates PASS)**

---

## Summary of Audit Gates

| Gate # | Audit Criterion | Loop 1 | Loop 2 (Final) | Notes |
| :---: | :--- | :---: | :---: | :--- |
| **1** | Assignment requirements & 6 evaluation criteria mapped to `REPORT.md` | PASS | **PASS** | Full Activities/Intents, Rubric Form, Custom Views/Widget/TTS, 6-criteria DB matrix, Workflow, and Aesthetics mapped |
| **2** | `>= 25` factual claims spot-checked against final `release/2.5.0` code | FAIL *(line drift)* | **PASS (`32/32`)** | Updated shifted `file:line` citations after Tactile UI & `S1`–`S5`; verified 32 distinct claims against disk |
| **3** | Numerical consistency across code, build, report, README, changelog & deck | FAIL *(pre-S1..S5 counts)* | **PASS** | Synchronized `130/130` (`23` suites), `18/18` Worker, `0` Lint errors (`228` warnings), `668` strings, `34` TCs, and fresh APK SHA-256 |
| **4** | Zero secrets, API keys, keystores, or personal data in tracked files/docs | PASS | **PASS** | `git ls-files` scan clean; `app/google-services.json`, `.dev.vars`, `docs/_inputs/` untracked & gitignored |
| **5** | Member names, student IDs, URLs & relative file links exact | PASS | **PASS** | Exact spelling/NIMs for all 3 members; all Markdown file links resolve on disk |
| **6** | Contribution section strictly obeys Mission Section 2 rules | PASS | **PASS** | Pitch Slide 12 table intact; responsibility wording used; post-pitch entry derived strictly from Git; zero `"finalized everything"` |
| **7** | Report matches pitch deck except clearly labelled post-pitch changes | FAIL *(S1..S5 in Future Work)* | **PASS** | Moved implemented `S1`–`S5` & Tactile UI out of Future Work into labelled Section 0 post-pitch table |
| **8** | All automated unit tests, Worker tests, Lint, and APKs pass on `release/2.5.0` | PASS | **PASS** | `./gradlew clean testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lint --no-daemon` + `npm test` exit `0` |
| **9** | Markdown formatting, word limits, Mermaid syntax & `pandoc` check | PASS | **PASS** | Exec Summary `131 <= 150` words; Conclusion `98 <= 120` words; 2 valid Mermaid blocks; `pandoc` absent (`NO_PANDOC`) |

---

## Gate 1: Assignment Requirements & 6 Evaluation Criteria Mapping — `PASS`

| Course Requirement / Evaluation Criterion | Coverage in `REPORT.md` | Verified Evidence | Verdict |
| :--- | :--- | :--- | :---: |
| **1. Intent and Activity** (all Activities, explicit & implicit Intents, extras, receivers) | `Section 4.1` (`L95-L109`), `Section 5.1–5.2` | `9` Activities, `3` BroadcastReceivers (`DailyReminderReceiver`, `BootReceiver`, `DueCardsWidgetProvider`), `1` Service, explicit Intents + implicit SAF (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`), `ACTION_VIEW`, and `<queries>` `TTS_SERVICE` | **PASS** |
| **2. Form & Input Components** (Text, Password, Selection, Radio/Checkbox, Buttons) | `Section 4.2` (`L111-L119`), `Section 6.2`, `Section 6.4` | Main card sheet (`bottom_sheet_task.xml`) unifies Text inputs, Subject `Spinner`, Difficulty `RadioGroup`, Star `MaterialCheckBox`, Date picker, file/image import, and `MaterialButton`s; Study Lock provides `textPassword` + eye toggles | **PASS** |
| **3. Other UI & System Components** (Custom Views, RecyclerViews, Notifications, TTS, AppWidget) | `Section 4.1–4.2`, `Section 6.2–6.3`, `Section 7` | `6` zero-dependency Canvas views (`DailyProgressArcView`, `SegmentedTickBarView`, `StageDistributionBarView`, `RatingDistributionBarView`, `DueForecastBarChartView`, `ReviewHeatmapView`), `DueCardsWidgetProvider`, `TextToSpeech`, `AlarmManager` | **PASS** |
| **4. Database Choice with Reasoning** (multi-criteria comparison + honest trade-offs) | `Section 4.3` (`L122-L140`), `Section 5.3`, `Section 5.6` | Compares **Cloud Firestore** vs **SQLite/Room** vs **Managed Postgres/REST** across 6 criteria (sync, offline cache, auth, `$0` ops cost, query fit, security rules) and states 4 verified limitations honestly | **PASS** |
| **5. Workflow & Active-Recall Ergonomics** (end-to-end user journey & state handling) | `Section 2–3`, `Section 4.4`, `Section 5.2`, `Section 6.1–6.5` | Onboarding -> Subject/Card creation (manual, CSV, `.pdf/.pptx/.docx`, AI text/photo) -> Active-recall lock before reveal -> SM-2 scheduling -> Summary, Statistics, Calendar & Widget | **PASS** |
| **6. Aesthetics, Design System & Accessibility** (tokens, themes, responsiveness, a11y) | `Section 4.4` (`L142-L145`), `Section 7` (`L326-L337`) | 2-layer Modern Tactile token architecture (`126` primitives -> `49` `?attr/ar*`), Warm Stone Light & Obsidian Dark, OFL fonts, 5 WAV SFX, `0` missing `contentDescription`, `>= 48dp` targets, `1.3x` EN/ID localization | **PASS** |

---

## Gate 2: Spot-Check of 32 Factual Claims Against Final Code (`562c18f`) — `PASS`

| # | Report Claim | Verified Source (`file:line`) | Direct Code Observation | Verdict |
| :---: | :--- | :--- | :--- | :---: |
| 1 | `versionCode 8` and `versionName "2.5.0"` on `compileSdk 36` / `targetSdk 36` / `minSdk 24` | `app/build.gradle:8,12-15` | `compileSdk 36`, `minSdk 24`, `targetSdk 36`, `versionCode 8`, `versionName "2.5.0"` | **PASS** |
| 2 | Modernized Gradle `9.1.0`, AGP `9.0.1`, Google Services `4.6.0`, Firebase BoM `35.2.0` | `gradle-wrapper.properties:3`, `build.gradle:2-3`, `app/build.gradle:54` | Exact versions match `gradle-9.1.0-bin.zip`, `9.0.1`, `4.6.0`, `firebase-bom:35.2.0` | **PASS** |
| 3 | `Sm2Algorithm.java` is `0`-byte modified relative to `main` (`a3f9e2b`) | `domain/Sm2Algorithm.java` (`git diff main`) | `git diff main -- .../Sm2Algorithm.java` outputs `0` bytes | **PASS** |
| 4 | `9` `<activity>` declarations with only `LoginActivity` `exported="true"` | `AndroidManifest.xml:28-73` | 9 `<activity>` tags; lines `29-30` `LoginActivity` `exported="true"`, other 8 `exported="false"` | **PASS** |
| 5 | `3` `<receiver>` declarations (`DailyReminderReceiver`, `BootReceiver`, `DueCardsWidgetProvider`) all `exported="false"` | `AndroidManifest.xml:75-85,96-106` | All 3 receivers explicitly set `android:exported="false"` | **PASS** |
| 6 | Android 11+ TTS package visibility declared via `<queries>` `TTS_SERVICE` | `AndroidManifest.xml:10-14` | `<action android:name="android.intent.action.TTS_SERVICE" />` inside `<queries>` | **PASS** |
| 7 | Backup exclusions cover Study Lock, Card #00 prefs, Widget prefs, and `filesDir` | `res/xml/backup_rules.xml:3-6`, `res/xml/data_extraction_rules.xml:3-13` | Excludes `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, `ar_widget_snapshot_prefs.xml`, and `domain="file" path="."` | **PASS** |
| 8 | Explicit Google Sign-In picker uses `GetSignInWithGoogleOption` with `GetGoogleIdOption` fallback | `ui/auth/GoogleSignInHelper.java:50-135` | Primary `GetSignInWithGoogleOption` request falls back cleanly to `GetGoogleIdOption` | **PASS** |
| 9 | `GmailValidator` blocks 29 disposable domains + subdomains using `Locale.US` | `domain/GmailValidator.java`, `test/.../GmailValidatorTest.java` | 29-domain canonical denylist + subdomain suffix check verified by `10/10` unit tests | **PASS** |
| 10 | `CardDifficulty` maps `Easy = 2.70`, `Normal = 2.50`, `Hard = 2.10` initial EF only before first review | `domain/CardDifficulty.java`, `test/.../CardDifficultyTest.java` | Constants `2.70`, `2.50`, `2.10` applied when `repetitions == 0`; `6/6` tests pass | **PASS** |
| 11 | Card sheet exposes Subject `Spinner`, Title/Notes inputs, Difficulty `RadioGroup`, and Star `MaterialCheckBox` | `res/layout/bottom_sheet_task.xml:56,72,87,172,221` | `spinnerSheetSubject`, `edtSheetTaskTitle`, `edtSheetTaskNotes`, `rgSheetDifficulty`, `cbSheetStarred` verified | **PASS** |
| 12 | Study Lock setup & unlock gate use masked `textPassword` inputs and constant-time `MessageDigest.isEqual` | `bottom_sheet_study_lock.xml:70`, `activity_app_lock.xml:182`, `StudyLockPolicy.java:107` | `edtStudyLockPasscode`, `edtAppLockPasscode`, and `MessageDigest.isEqual(actualHash, expected)` verified | **PASS** |
| 13 | SAF launches call `AppLockSessionTracker.suppressNextBackgroundLock()` to avoid false Study Lock triggers | `lock/AppLockSessionTracker.java:65`, `ui/SettingsFragment.java:275` | `suppressNextBackgroundLock()` invoked immediately prior to SAF picker launches | **PASS** |
| 14 | `CardFilterEngine` supports 5 filter modes (`ALL`, `DUE`, `OVERDUE`, `NEW`, `STARRED`) + case-insensitive search | `domain/CardFilterEngine.java`, `ui/SubjectTasksActivity.java:91-96` | 5 `Chip` controls wired to `CardFilterEngine`; `4/4` unit tests pass | **PASS** |
| 15 | Firestore bulk mutations chunk `WriteBatch` commits at `<= 450` operations (`< 500` Firestore ceiling) | `data/FirestoreRepository.java:968-974` | `MAX_SAFE_BATCH_OPS = 450` chunks cascade deletes, moves, and CSV imports | **PASS** |
| 16 | Statistics `review_log` reads are bounded by date cutoff + `.limit(5000)` and cached in `ReviewLogStatsCache` | `data/FirestoreRepository.java:94,859-900,983` | `whereGreaterThanOrEqualTo("reviewedDate", ...)` + `.limit(5000)` + session cache cleared on auth change | **PASS** |
| 17 | `NotesToCardsActivity` passes `null` `StudyContextSnapshot` and enforces `30..4,000` chars & `3–15` cards | `ui/NotesToCardsActivity.java:49-753`, `domain/NotesGenerationPolicy.java` | Zero existing cards sent in `generate_notes` mode; `6/6` policy tests pass | **PASS** |
| 18 | CSV export/import uses implicit `ACTION_CREATE_DOCUMENT` and `ACTION_OPEN_DOCUMENT` with `0` storage permissions | `ui/CsvTransferHelper.java:54,66`, `AndroidManifest.xml:5-9` | Both SAF Intents verified; Manifest contains zero `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE` permissions | **PASS** |
| 19 | `CsvCardCodec.sanitizeForSpreadsheetExport` neutralizes `=`, `+`, `-`, `@`, `|`, and leading control chars | `domain/CsvCardCodec.java:140-181` | Prepends `'` on formula triggers; verified by `CsvCardCodecTest` (`5/5`) | **PASS** |
| 20 | `values/strings.xml` (`668` translatable + `2` arrays) matches `values-in/strings.xml` `1:1` | `res/values/strings.xml`, `res/values-in/strings.xml` | XML parser & `LocalizationParityTest` (`5/5`) confirm `668/668` + `2/2` parity and matching format specifiers | **PASS** |
| 21 | Internal SM-2 scheduling dates stay `Locale.US` Gregorian `YYYY-MM-DD` even under `id-ID` / `in-ID` | `domain/DateUtils.java:19-60`, `test/.../LocaleCalendarTest.java` | `SimpleDateFormat("yyyy-MM-dd", Locale.US)` & `Calendar.getInstance(Locale.US)`; `3/3` tests pass | **PASS** |
| 22 | **S1** `DocumentTextExtractor` parses `.pdf`, `.pptx`, `.docx`, `.md`, `.txt` locally with XXE & ZIP-bomb guards | `domain/DocumentTextExtractor.java`, `ui/DocumentImportHelper.java:62` | Pure Java/Android extractor with disabled external entities & entry caps; `11/11` unit tests pass | **PASS** |
| 23 | **S2** `StudyImageHelper` + `ImageAttachmentPolicy` strip EXIF metadata and cap JPEGs at `<= 1280px` / `<= 900 KB` | `domain/ImageAttachmentPolicy.java`, `ui/StudyImageHelper.java:88` | Bitmap decode + fresh JPEG re-encode drops source EXIF tags; `3/3` Android + `2` Worker multimodal tests pass | **PASS** |
| 24 | **S2** Cloudflare Worker embeds `inlineData` for Gemini multimodal requests and points to `activerepetition` | `workers/card00-proxy/src/gemini.js`, `wrangler.toml` | `FIREBASE_PROJECT_ID = "activerepetition"`, deployed Version `325a7a35-7aec-4440-8551-4c46efc1a462`, `18/18` tests | **PASS** |
| 25 | **S3** `ReviewActivity` speaks prompt-only pre-reveal and prompt+notes post-reveal via `CardSpeechFormatter` | `domain/CardSpeechFormatter.java`, `ui/ReviewActivity.java:127,264` | Pre-reveal hides notes from TTS; `onStop()`/`onDestroy()` stops/shuts down TTS cleanly; `3/3` tests pass | **PASS** |
| 26 | **S4** `CardImageStore` stores card diagrams strictly in private `filesDir/card_images/` with safe filenames | `domain/CardImagePathPolicy.java`, `data/CardImageStore.java:67-96` | `[A-Za-z0-9_-]` allowlist rejects `../`; zero Firebase Storage dependency; `3/3` tests pass | **PASS** |
| 27 | **S5** `WidgetDueSummary` computes due/overdue counts, `<= 80`-char earliest card preview, streak, and staleness | `domain/WidgetDueSummary.java:15-121`, `test/.../WidgetDueSummaryTest.java` | Pure domain calculator with zero Firestore calls; `5/5` unit tests pass | **PASS** |
| 28 | **S5** `DueCardsWidgetProvider` syncs from `MainActivity` and clears on sign-out, account delete, and lock reset | `MainActivity.java:547`, `SettingsFragment.java:290,822`, `AppLockActivity.java:136` | All 4 lifecycle hooks verified directly in source code | **PASS** |
| 29 | **S5** Widget XML uses only `RemoteViews`-safe views and explicit hex colors (zero `?attr/` theme attributes) | `res/layout/widget_due_cards.xml:1-134`, `res/drawable/bg_widget_*.xml` | Uses only `LinearLayout`, `ImageView`, `TextView` and `#141416`/`#FFFFFF`/`#FF6432`/`#F5B971` hex literals | **PASS** |
| 30 | Design token system comprises `126` palette colors and `49` semantic `?attr/ar*` attributes | `res/values/palette_colors.xml`, `res/values/attrs.xml` | XML element counts: `126` `<color>` primitives, `49` `<attr>` semantic tokens | **PASS** |
| 31 | `100%` of layout `ImageButton`s (`17/17`) and `ImageView`s (`54/54`) have accessibility attributes; `0` `dp` text sizes | `app/src/main/res/layout/*.xml` | Automated XML layout scan returned `missing_cd = 0` and `dp_textSize = 0` | **PASS** |
| 32 | Account deletion requires fresh Google re-auth and wipes Firestore docs + local Lock, Chat, Images, and Widget | `ui/SettingsFragment.java:780-835`, `domain/AccountDeletionGuard.java` | `AccountDeletionGuard` (`6/6` tests) + batch Firestore delete + local stores cleared before `user.delete()` | **PASS** |

---

## Gate 3: Cross-Document Numerical Consistency — `PASS`

| Metric | Ground Truth (`release/2.5.0`) | `REPORT.md` | `README.md` | `CHANGELOG.md` | `RELEASE_NOTES` | `MANUAL_TEST` / `SCREENSHOTS` | `pitch-deck.html` |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Submitted Version** | `2.5.0` (`versionCode 8`) | `2.5.0` (`8`) | `2.5.0` (`8`) | `2.5.0` (`8`) | `2.5.0` (`8`) | `2.5.0` | `2.5.0` (`8`) |
| **Pitch Baseline** | `v2.4.0` (`a3f9e2b`) | `v2.4.0` (`a3f9e2b`) | `v2.4.0` (`a3f9e2b`) | `v2.4.0` (`a3f9e2b`) | `v2.4.0` (`a3f9e2b`) | — | `v2.4.0` (`a3f9e2b`) |
| **Code Freeze Commit** | `562c18f` | `562c18f` | — | `562c18f` | `562c18f` | — | — |
| **Android Unit Tests** | `130 / 130` (`23` suites) | `130 / 130` (`23`) | `130` (`23`) | `130 / 130` (`23`) | `130 / 130` (`23`) | `130 / 130` (`23`) | `130 / 130` (`23`) |
| **Worker Node Tests** | `18 / 18` | `18 / 18` | `18` | `18 / 18` | `18 / 18` | `18 / 18` | `18 / 18` |
| **Instrumented UI Tests** | `8` (`NOT RUN`) | `8` (`NOT RUN`) | `8` (`NOT RUN`) | `8` (`NOT RUN`) | `8` (`NOT RUN`) | — | `8` (`NOT RUN`) |
| **Android Lint** | `0` errors (`228` warnings) | `0` (`228`) | `0` errors | `0` (`228`) | `0` (`228`) | `0` errors | `0` (`228`) |
| **EN/ID Translatable Strings** | `668 / 668` (+ `2/2` arrays) | `668 / 668` | `668` | `668` | `668 / 668` | — | `668 / 668` |
| **Android Activities** | `9` (`+ 3` Receivers, `1` Service) | `9` (`+ 3`, `1`) | — | — | — | — | `9` |
| **Manual Test Cases** | `34` (`TC-01`–`TC-34`) | `34` | `34` | `34` | — | `34` | `34` |
| **Screenshot Targets** | `26` (`S01`–`S26`) | `26` | `S01`–`S26` | `S01`–`S26` | `S24` | `26` (`S01`–`S26`) | `S01`–`S26` |
| **`app-release.apk` SHA-256** | `adb4a9e5...029367a` (`12,228,480` B) | Exact match | `12,228,480` B | — | Exact match | — | — |
| **`app-debug.apk` SHA-256** | `3dd1ace6...07b424` (`14,819,897` B) | Exact match | — | — | Exact match | — | — |

---

## Gate 4: Secrets & Personal Data Hygiene — `PASS`

- **Tracked Files Check (`git ls-files`):**
  - `app/google-services.json`: **UNTRACKED & GITIGNORED** (never printed or committed).
  - `workers/card00-proxy/.dev.vars`: **UNTRACKED & GITIGNORED** (only safe placeholder `.dev.vars.example` is tracked).
  - `docs/_inputs/` & `docs/active_repetition_tactile_spaced_repetition_web_app.html`: **UNTRACKED** (never staged).
  - Keystores (`*.jks`, `*.keystore`): **0 tracked**.
- **Pattern Scan Across All Tracked Text Sources:** Regex scan for `AIza...` Google API keys, `-----BEGIN PRIVATE KEY-----`, `sk-...` OpenAI keys, and `ya29...` OAuth tokens returned **zero secrets** (only an npm SHA-512 base64 integrity hash substring inside `workers/card00-proxy/package-lock.json`).
- **Report & Docs Privacy Check:** Only course-required Group 1 names/student IDs and public GitHub commit identities from `git shortlog -sne` appear; all device screenshots and test logs enforce demo-account usage.

---

## Gate 5: Names, Student IDs & Links Exactness — `PASS`

- **Group 1 Roster Verified Identical Across `REPORT.md` & `pitch-deck-v2.5.0.html`:**
  - `Fhutka Hiban Dairoby` (`@hicesse`) — `001202500055`
  - `Muhammad Ghiffari` (`@muhammadghiffari`) — `001202500212`
  - `Radithia Ary Winata` (`@Catalna`) — `001202500044` *(confirmed spelling & GitHub handle)*
- **External & Relative Links:** Repository URL `https://github.com/hicesse/ActiveRepetition`, Releases URL `https://github.com/hicesse/ActiveRepetition/releases`, deployed Worker URL `https://active-repetition-card00.activerepetition.workers.dev`, and all relative Markdown paths (`../firestore.rules`, `../CHANGELOG.md`, `../RELEASE_NOTES_v2.5.0.md`, `../CSV_FORMAT.md`, `MANUAL_TEST_PLAN.md`, `SCREENSHOTS.md`, `USABILITY_KIT.md`, `AUDIT.md`) resolve cleanly.

---

## Gate 6: Contribution Section Compliance (Mission Section 2 Rules) — `PASS`

1. **Rule 2.1:** `REPORT.md` Section `9.1` presents the exact Pitch Slide 12 **"Roles and responsibilities"** table using responsibility wording (*"Led"*, *"Responsible for"*), without claiming unverified code authorship.
2. **Rule 2.2:** `REPORT.md` Section `9.2` includes a professionally worded post-presentation entry for **Muhammad Ghiffari (`001202500212`)** listing **only** work verified in Git history on `release/2.5.0` (`F1`–`F7`, `S1`–`S5`, Tactile UI/UX & SDK `36` modernization, backend/Worker wiring, Phase 3 hardening, QA, release engineering, docs, and final report). Confirmed **`0` occurrences** of `"finalized everything"`.
3. **Rule 2.3:** `REPORT.md` Appendix C includes **"Repository Activity (`git shortlog -sne`)"** with exact commit counts and date range (`2026-11-26` to `2026-12-10`), facts only, no commentary.
4. **Rule 2.4:** Includes explicit `TODO(user): member to confirm` placeholder for any non-Git member confirmations.

---

## Gate 7: Pitch Deck Alignment & Truthfulness — `PASS`

- `REPORT.md` Section 2 matches `docs/_inputs/ActiveRepetition_Presentation.pdf.pdf` Slides 02–03 (university STEM student persona, pain points, SM-2 active-recall motivation) and explicitly carries the **`Simulated Client (Scenario-Based)`** label with zero fabricated statistics.
- Every post-pitch addition (`F1`–`F7`, Tactile UI/UX & SDK `36`, `S1`–`S5`, self-managed `activerepetition` Worker deployment) is explicitly separated and labelled in `REPORT.md` Section 0 (*"What Changed After the Pitch (`v2.4.0` `a3f9e2b` -> `v2.5.0`)"*).
- Automated test results (`130/130` Android unit, `18/18` Worker, `0` Lint errors) are real command outputs; unexecuted instrumented tests are labelled **`NOT RUN`**; physical device results (`MANUAL_TEST_PLAN.md`), screenshots (`S01`–`S26`), and external SUS scores (`USABILITY_KIT.md`) are left honestly blank as **`TODO(user)`**.

---

## Gate 8: Build & Automated Test Verification on `release/2.5.0` — `PASS`

- `./gradlew clean testDebugUnitTest assembleDebug assembleDebugAndroidTest lint --no-daemon`: **`BUILD SUCCESSFUL`** (`81` tasks executed, exit `0`)
  - JUnit 4 Unit Tests: **`130 / 130` PASS** across **`23` suites** (`0` failures, `0` errors, `0` skipped)
  - Android Lint: **`0` errors**, `228` warnings (`0` `HardcodedText`, `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `FullBackupContent`)
- `./gradlew assembleRelease --no-daemon`: **`BUILD SUCCESSFUL`** (exit `0`, `app-release.apk` generated and SHA-256 verified)
- `cd workers/card00-proxy && npm test`: **`18 / 18` PASS** (exit `0`)
- `git diff main -- app/src/main/java/com/hicesse/activerepetition/domain/Sm2Algorithm.java`: **`0` bytes** (untouched)

---

## Gate 9: Markdown, Word Counts, Mermaid & `pandoc` Check — `PASS`

- **Executive Summary (`REPORT.md` Section 1):** **`131` words** (requirement `<= 150` words) — **PASS**.
- **Conclusion (`REPORT.md` Section 11):** **`98` words** (requirement `<= 120` words) — **PASS**.
- **Mermaid Diagrams (`REPORT.md` Sections `5.1` & `5.2`):** `2` blocks using supported types (`flowchart TD` and `sequenceDiagram`), all node labels with parentheses/slashes properly double-quoted, `0` HTML tags inside labels, balanced code fences (`10` ` ``` ` markers).
- **`REPORT.docx` Export (`if pandoc exists`):** Checked `which pandoc` -> `NO_PANDOC` in WSL2 environment; skipped cleanly per Phase 7 specification (*"Export `REPORT.docx` if `pandoc` exists"*).
