# Active Repetition

<p align="left">
  <img src="https://img.shields.io/badge/Version-2.5.0-C07F5A?style=for-the-badge" alt="Version 2.5.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Java%2017-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-007EC6?style=for-the-badge" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-34-007EC6?style=for-the-badge" alt="Target SDK 34" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Auth and Firestore" />
</p>

**Active Repetition** is a native Android spaced-repetition study app built with Java 17, XML layouts, Material Components, and Firebase. It schedules flashcard reviews using the **SM-2** algorithm so you review cards right before you would forget them.

---

## Download (`v2.5.0`)

- **GitHub Releases:** [Active Repetition Releases](https://github.com/hicesse/ActiveRepetition/releases) *(maintainer publishes the signed `ActiveRepetition-v2.5.0.apk` asset on tag/release)*
- **Release Notes & Local Build Checksums:** See [docs/RELEASE_NOTES_v2.5.0.md](docs/RELEASE_NOTES_v2.5.0.md) (`versionCode 8`, `app-release.apk` `9.07 MiB` / `9,507,279` bytes) and [docs/CHANGELOG.md](docs/CHANGELOG.md).
- **Previous Published Release:** [Active Repetition v2.4.0](https://github.com/hicesse/ActiveRepetition/releases/tag/v2.4.0)
- **Checksums:** Always verify the downloaded APK SHA-256 and signer certificate SHA-256 against the corresponding GitHub Release notes before installing.

---

## Features

- **SM-2 Spaced Repetition & Card Attributes (`domain/Sm2Algorithm.java`, `domain/CardDifficulty.java`)**
  - 0–5 recall ratings (`Blank`, `Wrong`, `Familiar`, `Hard`, `Good`, `Perfect`) with dynamic Ease Factor (`2.5` default, `1.3` floor).
  - Card creation/edit sheet exposes **Subject `Spinner`**, Title & Notes inputs, **Difficulty** (`Easy = 2.70`, `Normal = 2.50`, `Hard = 2.10` initial EF before first review), **Star this card**, and Schedule Date picker.
  - Adaptive review intervals (`1 day` → `6 days` → `round(interval × EF)`), automatic reset on missed recall (`q < 3`), and immutable per-review `review_log` entries.
- **Subjects, Search, Filters, Bulk Actions & Undo (`domain/CardFilterEngine.java`, `ui/SubjectTasksActivity.java`)**
  - Four-tab navigation (**Today**, **Review**, **Subjects**, **Settings**) plus monthly **Calendar** view.
  - Live keyword search across card titles and notes paired with 5 status filter chips (**All**, **Due**, **Overdue**, **New**, **Starred**).
  - Long-press multi-select mode to move or bulk-delete cards across subjects using `<= 450`-op chunked batches and a 6-second **Undo** Snackbar restoring exact card IDs and SM-2 state.
- **Session Summary & Study Statistics (`domain/StatsCalculator.java`, `ui/StatisticsActivity.java`)**
  - End-of-review summary showing reviewed count, recall accuracy %, streak, next due date, and a custom Canvas `0–5` rating histogram (`RatingDistributionBarView`).
  - Dedicated **Study Statistics** screen with KPI tiles, Deck Mastery bar, 7-day due forecast chart (`DueForecastBarChartView`), 12-week review activity heatmap (`ReviewHeatmapView`), and per-subject mastery breakdowns powered by bounded, cached `review_log` queries.
- **Card #00 · Archivist AI Assistant & Notes-to-Cards (`ui/NotesToCardsActivity.java`, `workers/card00-proxy/`)**
  - First-run interactive tour with a playable sample card (replay anytime from **Settings → Replay intro guide**).
  - Floating **`#00`** assistant opens **Card #00 · Archivist** (with local-only per-UID chat history and configurable auto-delete retention) plus **Notes to Cards**: paste 30–4,000 chars of notes, view an explicit pre-send privacy notice (zero existing cards sent), edit/deselect generated drafts, and batch-save selected cards—or fall back manually when offline.
- **CSV Import & Export via Android SAF (`domain/CsvCardCodec.java`, `ui/CsvTransferHelper.java`)**
  - Export all cards or a single subject and preview-import `.csv` files using implicit OS Storage Access Framework Intents (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`) with **zero storage permissions**, RFC-4180 compliance ([docs/CSV_FORMAT.md](docs/CSV_FORMAT.md)), `1 MiB` / `1,000`-row caps, and OWASP spreadsheet formula-injection escaping (`=`, `+`, `-`, `@`, `|`, leading tabs/whitespace).
- **English & Bahasa Indonesia Localization (`res/values-in/strings.xml`)**
  - Complete EN/ID UI localization (`625` translatable strings + `2` arrays, 1:1 parity) and **Settings → Language** picker (**System default**, **English**, **Bahasa Indonesia**) via `AppCompatDelegate.setApplicationLocales`, while keeping internal SM-2 dates strictly `Locale.US` Gregorian (`YYYY-MM-DD`).
- **Daily Reminders, 2-Layer Design Token Themes & Study Lock**
  - Optional daily notification reminder (`AlarmManager` + `BootReceiver`, Android 13+ notification permission).
  - Light, Dark, and System themes (*The Card Catalog*) via 2-layer semantic `?attr/ar*` tokens and responsive landscape review card sizing.
  - Optional per-UID **Study Lock** passcode (`Settings → Privacy → Study lock`) using salted SHA-256 hashes, excluded from Android cloud/D2D backups (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`).
  - Remote version gate (`app_config/android`) supporting optional/mandatory update alerts with official GitHub URL allowlist validation.

---

## Requirements

- **Android 7.0 (API 24) or newer**
- **Internet connection** required to sign in and sync your cards across devices
- **Verified Google Sign-In** via Android Credential Manager (**Continue with Google**) — admits verified Gmail, Google Workspace, and university Google accounts while blocking 29 canonical disposable/spam email domains (requires deploying [`docs/firestore.rules`](docs/firestore.rules) and `workers/card00-proxy/`)

---

## Install (Sideload)

1. Download `ActiveRepetition-v2.5.0.apk` (or the latest release) from [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases).
2. *(Recommended)* Verify the APK checksum against the SHA-256 listed in that release's notes (see [Verification](#verification)).
3. In Android Settings, allow **Install unknown apps** for the browser or file manager you used to download the APK.
4. Open the downloaded `.apk` file to install it.
5. **Google Play Protect:** Because this app is distributed via GitHub Releases rather than the Play Store, Google Play Protect may warn about an unknown developer. After verifying the release source and checksum, tap **More details → Install anyway**.

---

## Verification

Each release on [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) publishes both the **APK SHA-256** checksum and the **signer certificate SHA-256** digest (see [docs/RELEASE_NOTES_v2.5.0.md](docs/RELEASE_NOTES_v2.5.0.md) for current `v2.5.0` local build checksums).

Verify a downloaded APK locally with:

```bash
sha256sum ActiveRepetition-v2.5.0.apk
```

and confirm it matches the APK SHA-256 in the corresponding release notes.

---

## Data & Privacy

- **What is stored:** Your Google account email and display name, subjects, flashcards, and immutable review history are stored in **Firebase Authentication** and **Cloud Firestore** under your own user ID (`users/{uid}/`). Non-sensitive preferences (theme, daily reminder, intro guide status) reside in local `SharedPreferences`.
- **On-device privacy boundaries (`allowBackup` exclusions):** `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude Study Lock credentials (`ar_study_lock_prefs.xml`), local chat cache settings (`ar_card00_chat_prefs.xml`), and `Card #00` local chat transcripts (`filesDir`) from Android Auto Backup and device-to-device transfer.
- **AI data minimization:** Clear pre-send notices explain what leaves the device (`NotesToCardsActivity` sends only your pasted excerpt, subject name, and target count with zero existing cards; prompts are never stored server-side).
- **Sign out & Delete account:** **Settings → Sign out** clears Credential Manager state and Study Lock session; **Settings → Delete account** requires fresh Google re-authentication and deletes all Firestore subcollections (`review_log`, `tasks`, `subjects`, `users/{uid}`) before deleting the Firebase Auth user.

---

## Documentation & Final Project Report

- **Changelog:** [docs/CHANGELOG.md](docs/CHANGELOG.md)
- **Release Notes (`v2.5.0`):** [docs/RELEASE_NOTES_v2.5.0.md](docs/RELEASE_NOTES_v2.5.0.md)
- **Proposed Firestore Rules (`v2.5.0`):** [docs/firestore.rules](docs/firestore.rules) *(see also [docs/final-report/RULES_CHANGES_NEEDED.md](docs/final-report/RULES_CHANGES_NEEDED.md))*
- **CSV Import/Export Specification:** [docs/CSV_FORMAT.md](docs/CSV_FORMAT.md)
- **Manual Device Test Plan (`30` cases):** [docs/final-report/MANUAL_TEST_PLAN.md](docs/final-report/MANUAL_TEST_PLAN.md)
- **Usability Evaluation Kit (`15-min` + SUS):** [docs/final-report/USABILITY_KIT.md](docs/final-report/USABILITY_KIT.md)
- **Final Project Report Package:** [docs/final-report/REPORT.md](docs/final-report/REPORT.md) *(in preparation — Phase 6)*

---

## Build from Source

### Prerequisites

- **JDK 17**
- **Android SDK** with platform **API 34** and build-tools installed (`ANDROID_HOME` set, or `sdk.dir` in `local.properties`)
- Your own **Firebase project** with **Authentication (Google provider)** and **Cloud Firestore** (`docs/firestore.rules`) enabled
- *(Optional, for Card #00 AI)* Node.js 18+ and your own Cloudflare Worker deployment under `workers/card00-proxy/`

> **Note for forks / clones:** `app/google-services.json` and `workers/card00-proxy/.dev.vars` are **not** included in this repository (they are gitignored). Google sign-in and Firebase sync require adding your own `app/google-services.json` and registering your signing keystore's SHA-1 fingerprint in your Firebase project.

### Gradle & Worker Commands

```bash
# Run Android JVM unit tests (100 tests across 17 JUnit 4 suites)
./gradlew testDebugUnitTest

# Run Android Lint (0 errors)
./gradlew lint

# Build debug & debug-signed release APKs
./gradlew assembleDebug assembleRelease

# Compile instrumented UI suite (app/src/androidTest; requires emulator/device to execute)
./gradlew assembleDebugAndroidTest

# Run Cloudflare Worker unit & E2E tests (16 Node tests)
cd workers/card00-proxy && npm test
```

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Java 17, Gradle 8.4, Android Gradle Plugin 8.2.2 |
| Android SDK | `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34` |
| UI & Localization | AndroidX AppCompat 1.6.1, Material Components 1.11.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2, EN/ID (`values-in`) |
| Auth & Database | Firebase Auth & Cloud Firestore (Firebase BoM 33.16.0), AndroidX Credentials 1.3.0, Google ID 1.1.1 |
| AI Proxy (Optional) | Cloudflare Workers (`workers/card00-proxy/`), Gemini / OpenAI-compatible upstream failover |
| Verification | `100` Android JUnit 4 unit tests (`17` suites), `8` compiled `androidTest` UI checks (`NOT RUN` headless), `16` Worker Node tests |

---

## Release History

- **`v2.5.0`** *(Release Candidate on `release/2.5.0`, `versionCode 8`)* — Complete post-pitch submission release: Difficulty (`Easy`/`Normal`/`Hard`) & Starred card attributes + visible rubric form (**F1**); live Search, 5 filter chips, long-press multi-select Move/Delete & 6s Undo Snackbar (**F2**); enriched Session Summary & Study Statistics screen with custom charts (**F3**); privacy-minimized AI Notes-to-Cards drafting with review/edit (**F4**); SAF CSV import/export with formula-injection protection (**F5**); full Bahasa Indonesia localization & language picker (**F6**); verified Google sign-in policy with 29-domain disposable email block (**F7**); Phase 3 `allowBackup`/rotation/accessibility hardening (`100/100` unit tests across `17` suites, `0` lint errors, `16/16` Worker tests).
- **`v2.4.0`** (`a3f9e2b`, `versionCode 7`) — **Card #00 · Archivist** floating presence, AI chat screen (`ArchivistChatActivity`), local per-UID chat cache & retention policy, Cloudflare Worker proxy, 2-layer Design Token themes, and per-subject 4-stage mastery bars (`68/68` unit tests across `11` suites).
- **`v2.3.5`** — Optional local **Study Lock** passcode under **Settings → Privacy** (salted SHA-256 hash per UID, configurable auto-lock timeout, optional lock-screen hint toggle, `AppLockActivity` unlock gate, and cleanup of unused legacy password methods; `53/53` unit tests).
- **`v2.3.0`** — Remote version gate (`app_config/android`) supporting both mandatory (*force update*) and optional update alerts with offline force-update enforcement and HTTPS GitHub URL validation; retired older APK binaries from GitHub Releases.
- **`v2.2.0`** — First-run guided tour (*Card #00*) with a playable sample card, **Settings → Replay intro guide**, and UI contrast improvements.
- **`v2.1.0`** — Google-only (`@gmail.com`) Credential Manager sign-in, Google re-authentication account deletion with Firestore cleanup, and removal of email/password authentication.
- **`v2.0.1`** — Hardened Gregorian date and reminder scheduling for non-Gregorian device locales.
- **`v2.0`** — Complete *The Card Catalog* UI redesign (Light/Dark themes, custom views, floating navigation dock).
- **`v1.2`** — Initial baseline release with SM-2 reviews, subjects, streaks, calendar, and daily reminders.
