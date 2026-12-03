# Active Repetition

<p align="left">
  <img src="https://img.shields.io/badge/Version-2.4.0-C07F5A?style=for-the-badge" alt="Version 2.4.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Java%2017-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-007EC6?style=for-the-badge" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-34-007EC6?style=for-the-badge" alt="Target SDK 34" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Auth and Firestore" />
</p>

**Active Repetition** is a native Android spaced-repetition study app built with Java 17, XML layouts, Material Components, and Firebase. It schedules flashcard reviews using the **SM-2** algorithm so you review cards right before you would forget them.

---

## Download (`v2.4.0`)

- **GitHub Release:** [Active Repetition v2.4.0](https://github.com/hicesse/ActiveRepetition/releases/tag/v2.4.0)
- **APK:** `ActiveRepetition-v2.4.0.apk` (8.79 MiB / 9,214,170 bytes)
- **Checksums:** See the **Verification** section of the [v2.4.0 release notes](https://github.com/hicesse/ActiveRepetition/releases/tag/v2.4.0) for the APK SHA-256 and signer certificate SHA-256.
- **Note:** Older APK binaries (`v2.1.0`, `v2.2.0`) have been removed from GitHub Releases for security; please install `v2.4.0` or newer.

---

## Features

- **SM-2 Spaced Repetition (`domain/Sm2Algorithm.java`)**
  - 0–5 recall ratings (`Blank`, `Wrong`, `Familiar`, `Hard`, `Good`, `Perfect`) with dynamic Ease Factor (`2.5` initial, `1.3` floor).
  - Adaptive review intervals (`1 day` → `6 days` → `round(interval × EF)`), automatic reset on missed recall (`q < 3`), and per-review history logging.
- **Subjects, Cards, Review & Calendar**
  - Four-tab navigation (**Today**, **Review**, **Subjects**, **Settings**) plus a monthly **Calendar** view.
  - Organize flashcards by subject, track daily completion progress and streaks (`domain/StreakCalculator.java`), and review due cards in a flashcard deck.
- **First-Run Guided Tour & AI Assistant (`Card #00 · Archivist`)**
  - New accounts are welcomed with a short interactive walkthrough featuring a self-contained playable sample card (replay anytime from **Settings → Replay intro guide**).
  - Compact floating **`#00`** trigger (with 15-second idle fade, circular reveal transition, and non-intrusive overdue reminder speech bubbles) opens **Card #00 · Archivist** to explain app features, give spaced-repetition advice, and draft structured flashcards with **1-tap Save to subject**.
  - Chat history stays **100% local per-UID on device** (0 Firestore reads/writes) with configurable auto-delete retention (`Never` default, `7/14/30/90` days) and manual **Clear chat cache** in Settings.
  - Backed by a Firebase-ID-Token-authenticated Cloudflare Worker proxy (`workers/card00-proxy/`) with multi-provider failover, Pre-LLM/Post-LLM guardrails, and remote `ai_enabled` / `ai_proxy_url` config on `app_config/android`.
- **Daily Reminders & 2-Layer Design Token Themes**
  - Optional daily local notification reminder (`AlarmManager` + `BootReceiver`, with Android 13+ notification permission support).
  - Light, Dark, and System theme modes (*The Card Catalog* visual style) powered by a 2-Layer Design Token system (`palette_colors.xml` → semantic `?attr/ar*` theme attributes) ready for additional color themes.
  - Locale-independent Gregorian calendar date handling (`Locale.US`).

- **Optional Study Lock (`lock/` & `ui/AppLockActivity.java`)**
  - Local device passcode protection under **Settings → Privacy → Study lock** (off by default), keeping Google OAuth as primary sign-in.
  - Stores only salted SHA-256 hashes per account UID in `SharedPreferences` (never plaintext), with configurable auto-lock timeout (`Immediately`, `1 min`, `5 min`), optional lock-screen hint toggle, and **"Forgot passcode? Sign out"** recovery.
- **In-App Update Checks (`update/AppUpdateChecker.java`)**
  - Checks Firestore `app_config/android` on launch for both optional update prompts (`latest_version_code`) and mandatory security updates (`min_version_code`).
  - Strictly validates update links against the official `https://github.com/hicesse/ActiveRepetition/...` repository and caches minimum version gates locally so mandatory updates remain enforced offline.

---

## Requirements

- **Android 7.0 (API 24) or newer**
- **Internet connection** required to sign in and sync your cards
- **Google-only sign-in** via Android Credential Manager (**Continue with Google**)
- **Personal `@gmail.com` account only** — non-`@gmail.com` domains (including custom Google Workspace domains and `@googlemail.com`) are rejected

---

## Install (Sideload)

1. Download `ActiveRepetition-v2.4.0.apk` from the [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) page.
2. *(Optional)* Verify the APK checksum against the SHA-256 listed in that release's notes (see [Verification](#verification)).
3. In Android Settings, allow **Install unknown apps** for the browser or file manager you used to download the APK.
4. Open the downloaded `.apk` file to install it.
5. **Google Play Protect:** Because this app is distributed via GitHub Releases rather than the Play Store, Google Play Protect may warn that the app is from an unknown developer. Do **not** disable Play Protect globally; after verifying the download source and checksum, tap **More details → Install anyway**.
6. Sideloaded APKs do not auto-update — starting in `v2.3.0`, the app notifies you when a newer release is available on [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases/latest) (and requires updating when a minimum supported version is raised).

---

## Verification

Each release on [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) publishes both the **APK SHA-256** checksum and the **signer certificate SHA-256** digest in its release notes.

Verify a downloaded APK locally with:

```bash
sha256sum ActiveRepetition-v2.4.0.apk
```

and confirm it matches the APK SHA-256 in the corresponding release notes.

---

## Data & Privacy

- **What is stored:** Your Google account email and display name, subjects, flashcards, and review history are stored in **Firebase Authentication** and **Cloud Firestore** under your own user ID (`uid`). Local device preferences store your theme choice, daily reminder setting, and intro guide completion state.
- **Sign out:** **Settings → Sign out** signs you out, clears Credential Manager state, and cancels local daily reminders.
- **Delete account:** **Settings → Delete account** permanently removes your account. After confirmation and fresh Google re-authentication with the same account, the app deletes your Firestore data (`review_log`, `tasks`, `subjects`, and `users/{uid}`) and removes your Firebase Authentication user.

---

## Build from Source

### Prerequisites

- **JDK 17**
- **Android SDK** with platform **API 34** and build-tools installed (`ANDROID_HOME` set, or `sdk.dir` in `local.properties`)
- Your own **Firebase project** with **Authentication (Google provider)** and **Cloud Firestore** enabled

> **Note for forks / clones:** `app/google-services.json` is **not** included in this repository (it is gitignored). Google sign-in and Firebase sync will not work in a fork until you add your own `app/google-services.json` and register your signing keystore's SHA-1 fingerprint in your Firebase project.

### Gradle Commands

```bash
# Build debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug

# Run unit tests (68 tests across 11 JUnit 4 suites)
./gradlew testDebugUnitTest

# Build release APK (app/build/outputs/apk/release/app-release.apk, signed with local debug keystore)
./gradlew assembleRelease
```

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Java 17, Gradle 8.4, Android Gradle Plugin 8.2.2 |
| Android SDK | `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34` |
| UI | AndroidX AppCompat 1.6.1, Material Components 1.11.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2 |
| Auth & Database | Firebase Auth & Cloud Firestore (Firebase BoM 33.16.0), AndroidX Credentials 1.3.0, Google ID 1.1.1 |
| Testing | JUnit 4.13.2 (53 unit tests across 8 suites) |

---

## Release History

- **`v2.3.5`** — Optional local **Study Lock** passcode under **Settings → Privacy** (salted SHA-256 hash per UID, configurable auto-lock timeout, optional lock-screen hint toggle, `AppLockActivity` unlock gate, and cleanup of unused legacy password methods; 53/53 unit tests).
- **`v2.3.0`** — Remote version gate (`app_config/android`) supporting both mandatory (*force update*) and optional update alerts with offline force-update enforcement and HTTPS GitHub URL validation; retired older APK binaries from GitHub Releases.
- **`v2.2.0`** — First-run guided tour (*Card #00*) with a playable sample card, **Settings → Replay intro guide**, and UI contrast improvements.
- **`v2.1.0`** — Google-only (`@gmail.com`) Credential Manager sign-in, Google re-authentication account deletion with Firestore cleanup, and removal of email/password authentication.
- **`v2.0.1`** — Hardened Gregorian date and reminder scheduling for non-Gregorian device locales.
- **`v2.0`** — Complete *The Card Catalog* UI redesign (Light/Dark themes, custom views, floating navigation dock).
- **`v1.2`** — Initial baseline release with SM-2 reviews, subjects, streaks, calendar, and daily reminders.
