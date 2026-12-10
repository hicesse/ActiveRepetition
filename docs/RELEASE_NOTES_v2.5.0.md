# Release Notes — Active Repetition `v2.5.0` (`versionCode 8`)

> **Release Status:** Prepared on branch `release/2.5.0` (final submission release completing post-pitch features `F1`–`F7`, stretch features `S1`–`S5`, Modern Tactile UI/UX & SDK `36` upgrade, and Phase 3 hardening from `v2.4.0` baseline `a3f9e2b`; code commit `562c18f`).

---

## What's New Since `v2.4.0`

- **Card Attributes & Full Rubric Form Controls (`F1`):** Added `Difficulty` (`Easy` 2.70 / `Normal` 2.50 / `Hard` 2.10 initial ease factor, keeping core SM-2 math untouched) and `Star this card` flag on the New/Edit Card sheet alongside Subject `Spinner`, Text Inputs, Schedule Date picker, and Action Buttons, plus list badges.
- **Search, Filter Chips, Multi-Select & Undo (`F2`):** Live keyword search across card titles and notes, 5 status filter chips (`All`, `Due`, `Overdue`, `New`, `Starred`), long-press multi-select (`Move` between subjects / bulk `Delete`), and a 6-second **Undo** Snackbar restoring deleted cards with exact document IDs and SM-2 state.
- **End-of-Review Summary & Statistics Dashboard (`F3`):** Enriched post-review summary (reviewed count, recall accuracy %, streak, next due date, 0–5 rating histogram) plus a new **Study Statistics** screen with KPIs, Deck Mastery, 7-day due forecast chart, 12-week activity heatmap, and per-subject breakdowns backed by bounded (`<= 5000`) cached `review_log` queries.
- **AI Notes-to-Cards, Secure Document Import & Multimodal Photo-to-Cards (`F4`, `S1`, `S2`):** Paste study notes (`30..4,000` chars), extract `.pdf`/`.pptx`/`.docx`/`.md`/`.txt` locally on-device (`DocumentTextExtractor` with XXE & ZIP-bomb protection), or attach EXIF-stripped study photos / scanned PDF pages (`<= 1280px`, `<= 900 KB`) for Gemini multimodal card drafting (`null` deck snapshot — zero existing cards leave device). Edit/deselect drafts inline before atomic batch save, with offline manual fallback.
- **On-Device Text-to-Speech & Private Card Illustrations (`S3`, `S4`):** One-tap EN/ID Android `TextToSpeech` playback in `ReviewActivity` plus optional EXIF-stripped JPEG card diagrams (`<= 1024px`) saved strictly inside private `filesDir/card_images/` (`$0` — zero Firebase Storage usage).
- **On-Device Home-Screen Widget (`S5`):** Resizable `4×2` **Active Repetition Due** widget (`DueCardsWidgetProvider`) displaying due count, overdue count, next card preview, and active streak purely from local `WidgetSnapshotStore` (**zero extra Firestore reads**).
- **CSV Import & Export via Android SAF (`F5`):** Export single-subject or full decks and preview-import `.csv` files using implicit OS Storage Access Framework Intents (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`, zero storage permissions) with RFC-4180 parsing, `1 MiB` / `1,000`-row limits, and OWASP spreadsheet formula-injection escaping.
- **Bahasa Indonesia Localization (`F6`):** Complete `values-in/strings.xml` translation (`668/668` translatable strings + `2/2` string arrays) and **Settings → Language** picker (*System default*, *English*, *Bahasa Indonesia*) via `AppCompatDelegate.setApplicationLocales`, while preserving `Locale.US` Gregorian `YYYY-MM-DD` date scheduling.
- **Verified Google Sign-In Policy (`F7`):** Explicit Google picker (`GetSignInWithGoogleOption` + fallback) allowing any verified Google OAuth account while blocking 29 canonical disposable/spam email domains (and subdomains).
- **Modern Tactile UI/UX, Toolchain & Security Hardening:** Upgraded to `Gradle 9.1.0`, `AGP 9.0.1`, `compileSdk/targetSdk 36`, `Firebase BoM 35.2.0`; unified Warm Stone Light / Obsidian Dark palette (`126` primitives -> `49` `?attr/ar*` tokens), RGBA PNG logo, 5 WAV micro-interactions, backup exclusion rules (`backup_rules.xml`, `data_extraction_rules.xml`), rotation persistence, and `>= 48dp` targets.

---

## Operator Deployment Status

1. **Cloudflare Worker (`workers/card00-proxy/`):** **DEPLOYED** at `https://active-repetition-card00.activerepetition.workers.dev` (Version ID `325a7a35-7aec-4440-8551-4c46efc1a462`, `FIREBASE_PROJECT_ID = "activerepetition"`).
2. **Firestore Security Rules (`docs/firestore.rules`):** Ensure [`docs/firestore.rules`](firestore.rules) is published verbatim in Firebase Console (`activerepetition` -> `Firestore Database → Rules → Publish`) and capture `[SCREENSHOT S24]`.
3. **Optional `app_config/android` Version Gate:** Raise `latest_version_code` to `8` (`latest_version_name: "2.5.0"`) after publishing the GitHub Release.

---

## Automated Verification Summary (`release/2.5.0`)

| Check | Command | Outcome | Notes |
| :--- | :--- | :--- | :--- |
| Android JVM Unit Tests | `./gradlew testDebugUnitTest` | **PASS (`130/130` across `23` suites)** | `0` failures, `0` skipped; `Sm2Algorithm.java` untouched (`0`-byte diff vs `v2.4.0`) |
| Android Lint | `./gradlew lint` | **PASS (`0` errors, `228` warnings)** | `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `HardcodedText`, `0` `FullBackupContent` |
| Android Debug & Release Builds | `./gradlew assembleDebug assembleRelease` | **BUILD SUCCESSFUL** | Signed with local debug keystore (`app/build.gradle`) |
| Instrumented UI Tests | `./gradlew connectedDebugAndroidTest` | **PASS (`8/8` in `6.845s`)** | `MainFlowsInstrumentedTest.java` on `Infinix X6815B` (Android 12 / API 31) |
| Cloudflare Worker Tests | `cd workers/card00-proxy && npm test` | **PASS (`18/18`)** | Deployed (`325a7a35-7aec-4440-8551-4c46efc1a462`) |

---

## Verification (Build Artifacts & Checksums)

- **Local Workspace `app-release.apk` (`v2.5.0`, `versionCode 8`, commit `562c18f`):**
  - **Size:** `12,228,480` bytes (`11.66 MiB`)
  - **APK SHA-256:** `adb4a9e51c9f4d4c419cd9a3322f1b98a7d92f2cdfedf5e00c4d5061f029367a`
  - **Signer Certificate (`CN=Android Debug`) SHA-256:** `f558ed922d6e3de1d2d7a620aa7bce2993fb7f1c3a6d35bed189eb3555275357`
- **Local Workspace `app-debug.apk` (`v2.5.0`, `versionCode 8`, commit `562c18f`):**
  - **Size:** `14,819,897` bytes (`14.13 MiB`)
  - **APK SHA-256:** `3dd1ace6857991958b08362d5789e868a577497f2df84a120ae291b02b07b424`
- **Local Workspace `app-debug-androidTest.apk` (`v2.5.0`, verified `8/8 PASS` on `Infinix X6815B`):**
  - **Size:** `171,086` bytes (`0.16 MiB`)
  - **APK SHA-256:** `73644dc81ede2be32a46107576a3bdf8d0567ab08e73ee14afb52e41d9daeb60`

Verify locally on Linux/macOS with:
```bash
sha256sum ActiveRepetition-v2.5.0.apk
```
