# Release Notes — Active Repetition `v2.5.0` (`versionCode 8`)

> **Release Status:** Prepared on branch `release/2.5.0` (final submission release completing post-pitch features `F1`–`F7` and Phase 3 hardening from `v2.4.0` baseline `a3f9e2b`).

---

## What's New Since `v2.4.0`

- **Card Attributes & Full Form Controls (`F1`):** Added `Difficulty` (`Easy` 2.70 / `Normal` 2.50 / `Hard` 2.10 initial ease factor, keeping core SM-2 math untouched) and `Star this card` flag on the New/Edit Card sheet alongside Subject `Spinner`, Text Inputs, Schedule Date picker, and Action Buttons, plus list badges.
- **Search, Filter Chips, Multi-Select & Undo (`F2`):** Live keyword search across card titles and notes, 5 status filter chips (`All`, `Due`, `Overdue`, `New`, `Starred`), long-press multi-select (`Move` between subjects / bulk `Delete`), and a 6-second **Undo** Snackbar restoring deleted cards with exact document IDs and SM-2 state.
- **End-of-Review Summary & Statistics Dashboard (`F3`):** Enriched post-review summary (reviewed count, recall accuracy %, streak, next due date, 0–5 rating histogram) plus a new **Study Statistics** screen with KPIs, Deck Mastery, 7-day due forecast chart, 12-week activity heatmap, and per-subject breakdowns backed by bounded (`<= 5000`) cached `review_log` queries.
- **AI Notes to Cards via Card #00 (`F4`):** Paste study notes (30–4,000 chars), choose target subject/difficulty/count (3–15), review an explicit pre-send privacy notice (`null` deck snapshot — zero existing cards leave device), edit/deselect returned drafts, and batch-save selected cards (plus offline manual fallback). Worker source also supports EN/ID language matching.
- **CSV Import & Export via Android SAF (`F5`):** Export single-subject or full decks and preview-import `.csv` files using implicit OS Storage Access Framework Intents (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`, zero storage permissions) with RFC-4180 parsing, `1 MiB` / `1,000`-row limits, and OWASP spreadsheet formula-injection escaping (`=`, `+`, `-`, `@`, `|`, tabs/whitespace).
- **Bahasa Indonesia Localization (`F6`):** Complete `values-in/strings.xml` translation (`625/625` translatable strings + `2/2` string arrays) and **Settings → Language** picker (*System default*, *English*, *Bahasa Indonesia*) via `AppCompatDelegate.setApplicationLocales`, while preserving `Locale.US` Gregorian `YYYY-MM-DD` date scheduling.
- **Verified Google Sign-In Policy (`F7`):** Allows any verified Google OAuth account (including Gmail, Google Workspace, and university accounts) while blocking 29 canonical disposable/spam email domains (and subdomains).
- **Phase 3 Security & Stability Hardening:** Added Android 7–14 backup exclusion rules (`backup_rules.xml`, `data_extraction_rules.xml`) so Study Lock credentials and local Card #00 chat history are excluded from cloud backup/D2D transfer; added rotation state preservation in Review & Notes-to-Cards, SAF + Study Lock compatibility, `>= 48dp` touch targets, and landscape review sizing.

---

## Operator Deployment Notes (Before End-to-End Live Use)

1. **Publish Firestore Rules:** Paste [`docs/firestore.rules`](firestore.rules) into your self-managed Firebase Console (`Firestore Database → Rules → Publish`) before signing in with non-`@gmail.com` Google accounts or using new `difficulty`/`starred`/Undo fields.
2. **Deploy Cloudflare Worker (`workers/card00-proxy/`):** Deploy the updated Worker separately from an authorized Cloudflare account before testing live `F4` Notes-to-Cards or `F7` non-Gmail tokens against Card #00.
3. **Update `app_config/android` in Firestore *(Optional)*:** Raise `latest_version_code` to `8` (`latest_version_name: "2.5.0"`) when publishing this release.

---

## Automated Verification Summary (`release/2.5.0`)

| Check | Command | Outcome | Notes |
| :--- | :--- | :--- | :--- |
| Android JVM Unit Tests | `./gradlew testDebugUnitTest` | **PASS (`100/100` across `17` suites)** | `0` failures, `0` skipped; `Sm2Algorithm.java` untouched (`0`-byte diff vs `v2.4.0`) |
| Android Lint | `./gradlew lint` | **PASS (`0` errors, `136` warnings)** | `0` `MissingTranslation`, `0` `StringFormatMatches`, `0` `HardcodedText`, `0` `FullBackupContent` |
| Android Debug & Release Builds | `./gradlew assembleDebug assembleRelease` | **BUILD SUCCESSFUL** | Signed with local debug keystore (`app/build.gradle`) |
| Instrumented UI Tests | `./gradlew assembleDebugAndroidTest` | **COMPILED / NOT RUN** | `8` tests in `MainFlowsInstrumentedTest.java`; not executed (no emulator/ADB device attached) |
| Cloudflare Worker Tests | `cd workers/card00-proxy && npm test` | **PASS (`16/16`)** | Worker source verified locally; **not deployed** |

---

## Verification (Build Artifacts & Checksums)

> **Build Provenance Notice:** The checksums below were measured directly on APKs compiled in the WSL2 workspace using a compile-only placeholder `app/google-services.json` and the local debug keystore (`CN=Android Debug`). Before uploading `ActiveRepetition-v2.5.0.apk` to GitHub Releases, rebuild `./gradlew assembleRelease` with your real Firebase `app/google-services.json` and update the final APK SHA-256 and signer SHA-256 below.

- **Local Workspace `app-release.apk` (`v2.5.0`, `versionCode 8`):**
  - **Size:** `9,507,279` bytes (`9.07 MiB`)
  - **APK SHA-256:** `2bcc6c034abdad81eb9f156a33739fb35b948cb3c1aa82d713dc7a3bfab71bcb`
  - **Signer Certificate (`CN=Android Debug`) SHA-256:** `f558ed922d6e3de1d2d7a620aa7bce2993fb7f1c3a6d35bed189eb3555275357`
- **Local Workspace `app-debug.apk` (`v2.5.0`, `versionCode 8`):**
  - **Size:** `11,557,972` bytes (`11.02 MiB`)
  - **APK SHA-256:** `8bd24424858f377546ff5ffb2dbc253a315d46e856e2325af84037a73db5dcfc`

Verify locally on Linux/macOS with:
```bash
sha256sum ActiveRepetition-v2.5.0.apk
```
