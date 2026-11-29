# Active Repetition

<p align="left">
  <img src="https://img.shields.io/badge/Version-2.2.0-C07F5A?style=for-the-badge" alt="Version 2.2.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Java%2017-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-007EC6?style=for-the-badge" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-34-007EC6?style=for-the-badge" alt="Target SDK 34" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Auth and Firestore" />
</p>

**Active Repetition** is a native Android spaced-repetition study app built with Java 17, XML layouts, Material Components, and Firebase. It schedules flashcard reviews with the **SM-2** algorithm so you review cards right before you would forget them.

---

## What's Inside

- **SM-2 Spaced Repetition (`domain/Sm2Algorithm.java`)**
  - 0–5 recall quality ratings (`Blank`, `Wrong`, `Familiar`, `Hard`, `Good`, `Perfect`) with dynamic Ease Factor (`2.5` initial, `1.3` floor).
  - Adaptive intervals (`1 day` → `6 days` → `round(interval × EF)`), automatic reset on missed recall (`q < 3`), and per-review history logging.
- **Subjects, Cards, Review, and Calendar**
  - Four-tab navigation (**Today**, **Review**, **Subjects**, **Settings**) plus a monthly **Calendar** view.
  - Organize flashcards under subjects, track daily progress and streaks (`domain/StreakCalculator.java`), and review due cards in a flashcard deck.
- **First-Run Guided Tour (`Card #00`)**
  - New accounts get a short interactive walkthrough with a self-contained playable sample card.
  - Replay anytime from **Settings → Replay intro guide**.
- **Daily Reminders & Themes**
  - Optional daily local notification reminder (`AlarmManager` + `BootReceiver`, with Android 13+ notification permission support).
  - Light, Dark, and System theme modes (*The Card Catalog* visual style).
  - Locale-independent Gregorian calendar date handling (`Locale.US`).

---

## Requirements

- **Android 7.0 (API 24) or newer**
- **Internet connection** required to sign in and sync your cards
- **Google-only sign-in** using Android Credential Manager (**Continue with Google**)
- **Personal `@gmail.com` account only** — non-`@gmail.com` domains (including custom Google Workspace domains and `@googlemail.com`) are rejected

---

## Install (Sideload)

1. Open the [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) page and download the latest APK (`ActiveRepetition-v2.2.0.apk` for `v2.2.0`).
2. *(Optional)* Verify the downloaded APK against the SHA-256 checksum published in that release's notes (see [Verification](#verification) below).
3. In Android Settings, enable **Install unknown apps** for the browser or file manager you used to download the APK.
4. Open the downloaded `.apk` file to install it.
5. **Google Play Protect warning:** Because this app is distributed via GitHub Releases rather than the Play Store, Google Play Protect may warn that the app is from an unknown developer. Do **not** disable Play Protect globally; if you downloaded the APK from the official GitHub Releases page and verified its checksum, expand **More details** and choose **Install anyway**.
6. Sideloaded APKs do not auto-update — check [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) for newer versions.

---

## Verification

Each release on the [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) page publishes both the **APK SHA-256** checksum and the **signer certificate SHA-256** digest in its release notes.

Before installing, you can verify a downloaded APK locally with:

```bash
sha256sum ActiveRepetition-v2.2.0.apk
```

and compare the output against the SHA-256 listed in the corresponding GitHub Release notes.

---

## Data & Privacy

- **What is stored:** Your Google account email and display name, subjects, flashcards, and review history are stored in **Firebase Authentication** and **Cloud Firestore** under your own user ID (`uid`). Local device preferences store your selected theme, daily reminder setting, and whether the intro guide has been completed.
- **Sign out:** **Settings → Sign out** signs you out, clears Credential Manager state, and cancels local daily reminders.
- **Delete account:** **Settings → Delete account** permanently removes your account. After confirmation and fresh Google re-authentication with the same account, the app deletes your Firestore data (`review_log`, `tasks`, `subjects`, and `users/{uid}`) and removes your Firebase Authentication user.

---

## Build from Source

### Prerequisites

- **JDK 17**
- **Android SDK** with platform **API 34** and build-tools installed (`ANDROID_HOME` configured, or `sdk.dir` set in `local.properties`)
- Your own **Firebase project** with **Authentication (Google provider)** and **Cloud Firestore** enabled

> **Important:** `app/google-services.json` is **not** included in this repository (it is gitignored). A fresh clone or fork will not build or sign in with Google until you supply your own `app/google-services.json` from your Firebase project and register your signing keystore's SHA-1 fingerprint in Firebase Authentication.

### Gradle Commands

Build a debug APK (`app/build/outputs/apk/debug/app-debug.apk`):

```bash
./gradlew assembleDebug --no-daemon -Dorg.gradle.workers.max=2
```

Run unit tests (38 tests across 6 JUnit 4 suites):

```bash
./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.workers.max=2
```

Build a release APK (`app/build/outputs/apk/release/app-release.apk`, signed with your local Android debug keystore):

```bash
./gradlew assembleRelease --no-daemon -Dorg.gradle.workers.max=2
```

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Java 17, Gradle 8.4, Android Gradle Plugin 8.2.2 |
| Android SDK | `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34` |
| UI | AndroidX AppCompat 1.6.1, Material Components 1.11.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2 |
| Auth & Database | Firebase Auth & Cloud Firestore (Firebase BoM 33.16.0), AndroidX Credentials 1.3.0, Google ID 1.1.1 |
| Testing | JUnit 4.13.2 (38 unit tests across 6 suites) |

---

## Release History

- **`v2.2.0`** — First-run guided tour (*Card #00*) with a playable sample card, **Settings → Replay intro guide**, and UI contrast improvements.
- **`v2.1.0`** — Google-only (`@gmail.com`) Credential Manager sign-in, Google re-authentication account deletion with Firestore cleanup, and removal of email/password authentication.
- **`v2.0.1`** — Hardened Gregorian date and reminder scheduling for non-Gregorian device locales.
- **`v2.0`** — Complete *The Card Catalog* UI redesign (Light/Dark themes, custom views, floating navigation dock).
- **`v1.2`** — Initial baseline release with SM-2 reviews, subjects, streaks, calendar, and daily reminders.
