# Active Repetition

<p align="left">
  <img src="https://img.shields.io/badge/Version-2.1.0-C07F5A?style=for-the-badge" alt="Version 2.1.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Java%2017-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-007EC6?style=for-the-badge" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-34-007EC6?style=for-the-badge" alt="Target SDK 34" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Auth and Firestore" />
</p>

**Active Repetition** is a native Android spaced-repetition study app built with Java 17, XML layouts, Material Components, and Firebase. It schedules flashcard reviews using the **SM-2** algorithm so you review cards right before you forget them.

---

## Download (`v2.1.0`)

- **GitHub Release:** [Active Repetition v2.1.0](https://github.com/hicesse/ActiveRepetition/releases/tag/v2.1.0)
- **APK File:** `ActiveRepetition-v2.1.0.apk` (8.7 MB / 9,063,262 bytes)
- **SHA-256:**
  ```text
  a12cea2dcde83740241c9f1cad01429912856bc365d0b0a95e061544ab2b7e12
  ```

---

## Install Steps

1. Confirm your device runs **Android 7.0 or higher** (`minSdk 24`).
2. Download `ActiveRepetition-v2.1.0.apk` from the [v2.1.0 Release](https://github.com/hicesse/ActiveRepetition/releases/tag/v2.1.0) page (you can optionally verify its SHA-256 checksum above).
3. In Android Settings, allow **Install unknown apps** for the browser or file manager you used to download the APK.
4. Open the downloaded `.apk` file to start installation.
5. **Google Play Protect** may warn that the app is from an unknown developer because it is distributed outside Google Play. If you verified the download source and checksum, choose **More details → Install anyway**.

---

## Sign-In

- **Google only:** Sign in using Android Credential Manager (**Continue with Google**). Email/password login and registration are not supported.
- **Personal `@gmail.com` accounts only:** Only Google accounts ending in `@gmail.com` are accepted. Non-`@gmail.com` domains (including custom Google Workspace domains and `@googlemail.com`) are rejected.

---

## Beta Notes

- **Cloud storage:** Account profile, subjects, study cards, and review logs are stored in **Firebase** (Firebase Authentication and Cloud Firestore) scoped under your user ID.
- **Account deletion:** Use **Settings → Delete account** to permanently delete your account. After confirming and re-authenticating with the same Google account, the app deletes all of your Firestore data (`review_log`, `tasks`, `subjects`, and `users/{uid}`) and removes your Firebase Authentication user.
- **Manual updates:** Sideloaded APKs do **not** auto-update. Check the [GitHub Releases](https://github.com/hicesse/ActiveRepetition/releases) page to download and install newer versions.

---

## Features

- **SM-2 Spaced Repetition (`domain/Sm2Algorithm.java`)**
  - 0–5 recall quality ratings with dynamic Ease Factor (`2.5` initial, `1.3` floor).
  - Adaptive intervals (`1 day` → `6 days` → `round(interval × EF)`), automatic reset on failed recall (`q < 3`), and per-review history logging.
- **Study Organization & Views**
  - Four-tab navigation (**Today**, **Review**, **Subjects**, **Settings**) plus a monthly **Calendar** view.
  - Organize flashcards by subject, track daily completion progress and mastery stage distribution, and review due cards in an interactive flashcard deck.
  - Light, Dark, and System theme modes (*The Card Catalog* design).
- **Streaks & Daily Reminders**
  - Consecutive-day study streak calculation (`domain/StreakCalculator.java`).
  - Optional daily local notification reminder (`AlarmManager` + `BootReceiver`, with Android 13+ notification permission support).
  - Locale-independent Gregorian date handling (`Locale.US`).
- **Google-Only Auth & Safe Account Deletion (`v2.1.0`)**
  - Credential Manager Google sign-in restricted to `@gmail.com`, with live offline detection.
  - Sign-out clears Credential Manager state and cancels local reminders.
  - Account deletion requires network connectivity, confirmation, and fresh Google re-authentication before sequentially deleting Firestore data and removing the auth account.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Java 17, Gradle 8.4, Android Gradle Plugin 8.2.2 |
| Android SDK | `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34` |
| UI | AndroidX AppCompat 1.6.1, Material Components 1.11.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2 |
| Auth & Database | Firebase Auth & Cloud Firestore (Firebase BoM 33.16.0), AndroidX Credentials 1.3.0, Google ID 1.1.1 |
| Testing | JUnit 4.13.2 (38 unit tests across 6 test suites) |

---

## Build from Source

### Prerequisites

1. **JDK 17**
2. **Android SDK** with platform **API 34** and build-tools installed (`ANDROID_HOME` configured, or `sdk.dir` set in `local.properties`).
3. A **Firebase project** with **Authentication (Google provider)** and **Cloud Firestore** enabled, and your Firebase Android config placed at `app/google-services.json` (gitignored).

### Gradle Commands

Run unit tests:

```bash
./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.workers.max=2
```

Build debug APK (`app/build/outputs/apk/debug/app-debug.apk`):

```bash
./gradlew assembleDebug --no-daemon -Dorg.gradle.workers.max=2
```

Build unsigned release APK (`app/build/outputs/apk/release/app-release-unsigned.apk`):

```bash
./gradlew assembleRelease --no-daemon -Dorg.gradle.workers.max=2
```

---

## Release History

- **`v2.1.0`** — Google-only (`@gmail.com`) Credential Manager sign-in, Google re-authentication account deletion with chunked `Source.SERVER` Firestore cleanup, and removal of email/password registration and password UI.
- **`v2.0.1`** — Hardened Gregorian date and reminder scheduling for non-Gregorian device locales.
- **`v2.0`** — Complete *The Card Catalog* UI redesign (Light/Dark themes, custom views, floating dock).
- **`v1.2`** — Initial baseline release with SM-2 reviews, subjects, streaks, calendar, and daily reminders.
