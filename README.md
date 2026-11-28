# Active Repetition

<p align="left">
  <img src="https://img.shields.io/badge/Version-2.1.0-C07F5A?style=for-the-badge" alt="Version 2.1.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Java%2017-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-007EC6?style=for-the-badge" alt="Min SDK 24" />
  <img src="https://img.shields.io/badge/Target%20SDK-34-007EC6?style=for-the-badge" alt="Target SDK 34" />
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Auth and Firestore" />
</p>

**Active Repetition** is a native Android spaced-repetition study app built with Java, XML layouts, Material Components, and Firebase. Designed around **The Card Catalog** visual theme (warm parchment Light mode & deep espresso Dark mode), it helps you organize study subjects, file flashcards, review with the SM-2 algorithm, track daily streaks, and stay on schedule with local reminders.

---

## Features

- **SM-2 Spaced Repetition Engine** (`domain/Sm2Algorithm.java`)
  - 0–5 recall quality rating scale with dynamic Ease Factor (`2.5` initial, `1.3` floor).
  - Adaptive intervals (`1 day` → `6 days` → `round(interval × EF)`), automatic reset on failed recall (`q < 3`), and no penalty for overdue reviews.
  - Immutable-style review history logging per completed card.
- **The Card Catalog UI** (`v2.0`)
  - Custom Light, Dark, and System appearance modes with WCAG AA contrast.
  - Custom typography (`Fraunces`, `DM Sans`, `JetBrains Mono` — OFL-licensed in `app/src/main/assets/licenses/OFL_FONTS.txt`).
  - Custom views: `DailyProgressArcView`, `SegmentedTickBarView`, and `StageDistributionBarView`.
  - Floating capsule 4-tab navigation dock (**Today**, **Review**, **Subjects**, **Settings**), full monthly **Calendar** view, and collapsible **Done today** drawer.
- **Google-Only Sign-In & Safe Account Deletion** (`v2.1.0`)
  - Sign in with Google via Android **Credential Manager** (`GetGoogleIdOption`), restricted to personal `@gmail.com` accounts (`^[^@\s]+@gmail\.com$`).
  - Live offline detection on the auth screen and before destructive actions.
  - Sign-out clears Credential Manager state (`ClearCredentialStateRequest`) and cancels local reminders.
  - **Delete account** flow: offline pre-check → confirmation dialog → fresh Google re-authentication (aborts on cancel or account/UID mismatch) → sequential `<= 450` batch `Source.SERVER` deletion of `review_log`, `tasks`, `subjects`, and `users/{uid}` → `FirebaseUser.delete()` only after all Firestore data deletion succeeds.
- **Streaks & Daily Reminders**
  - Consecutive-day streak calculation (`StreakCalculator`).
  - Configurable daily local notification reminder (`AlarmManager` + `BootReceiver`, Android 13+ `POST_NOTIFICATIONS` support).
  - Locale-independent Gregorian date handling (`Locale.US`) hardened against non-Gregorian device calendars (`v2.0.1`).

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & Build | Java 17, Gradle 8.4, Android Gradle Plugin 8.2.2 |
| Android SDK | `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34` |
| UI | AndroidX AppCompat 1.6.1, Material Components 1.11.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2 |
| Auth | Firebase Auth (BoM 33.16.0), AndroidX Credentials 1.3.0, Google ID 1.1.1 |
| Database | Cloud Firestore (BoM 33.16.0) |
| Testing | JUnit 4.13.2 (38 unit tests across 6 test suites) |

---

## Project Structure

```text
app/src/
├── main/
│   ├── AndroidManifest.xml
│   ├── java/com/hicesse/activerepetition/
│   │   ├── ActiveRepetitionApp.java
│   │   ├── data/
│   │   │   └── FirestoreRepository.java         # Per-user Firestore & Auth repository
│   │   ├── domain/
│   │   │   ├── DateUtils.java                   # Locale.US YYYY-MM-DD date utilities
│   │   │   ├── Sm2Algorithm.java                # Pure SM-2 spaced repetition algorithm
│   │   │   └── StreakCalculator.java            # Pure streak & upcoming review helpers
│   │   ├── model/
│   │   │   ├── Subject.java
│   │   │   ├── StudyTask.java
│   │   │   └── ReviewLog.java
│   │   ├── notification/
│   │   │   ├── BootReceiver.java
│   │   │   ├── DailyReminderReceiver.java
│   │   │   ├── ReminderPreferences.java
│   │   │   └── ReminderScheduler.java
│   │   └── ui/
│   │       ├── auth/
│   │       │   ├── AccountDeletionGuard.java    # Same-account & <=450 batch chunk guards
│   │       │   ├── GmailValidator.java          # Strict @gmail.com allowlist validator
│   │       │   └── GoogleSignInHelper.java      # Credential Manager sign-in/reauth/clear
│   │       ├── LoginActivity.java               # Google-only Card Catalog auth screen
│   │       ├── MainActivity.java                # 4-tab host + live Firestore listeners
│   │       ├── HomeFragment.java                # Daily progress hero, week strip, agenda
│   │       ├── ReviewFragment.java              # Review queue & summary
│   │       ├── ReviewActivity.java              # Interactive SM-2 flashcard deck
│   │       ├── SubjectsFragment.java            # Subject index & mastery distribution
│   │       ├── SubjectTasksActivity.java        # Cards within a subject
│   │       ├── CalendarActivity.java            # Monthly schedule calendar
│   │       ├── SettingsFragment.java            # Profile, theme, reminders, sign-out, delete
│   │       └── ...                              # Custom views, adapters, dialog/theme helpers
│   └── res/                                     # Card Catalog layouts, drawables, fonts, themes
└── test/java/com/hicesse/activerepetition/
    ├── AccountDeletionGuardTest.java
    ├── GmailValidatorTest.java
    ├── HomeDailyProgressTest.java
    ├── LocaleCalendarTest.java
    ├── Sm2AlgorithmTest.java
    └── StreakCalculatorTest.java
```

---

## Firestore Schema & Security Rules

All user data is strictly scoped under `users/{uid}/`:

```text
users/{uid}                   # email, displayName, createdAt
├── subjects/{subjectId}      # title, description, color, createdAt
├── tasks/{taskId}            # subjectId, title, notes, easeFactor, intervalDays, repetitions, nextReview, ...
└── review_log/{logId}        # taskId, quality, reviewedDate, reviewedAt, ...
```

Recommended Firestore Security Rules (enforcing Google-only verified `@gmail.com` ownership):

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isGmailUser() {
      return request.auth != null
        && request.auth.token.firebase.sign_in_provider == 'google.com'
        && request.auth.token.email_verified == true
        && request.auth.token.email.lower().matches('.*@gmail\\.com');
    }

    function isOwner(uid) {
      return isGmailUser() && request.auth.uid == uid;
    }

    match /users/{uid} {
      allow read, update, delete: if isOwner(uid);
      allow create: if isOwner(uid)
        && request.resource.data.email.lower() == request.auth.token.email.lower();
    }

    match /users/{uid}/{document=**} {
      allow read, write: if isOwner(uid);
    }
  }
}
```

---

## Getting Started

### Prerequisites
1. **JDK 17**
2. **Android SDK** with platform **API 34** and build-tools installed (`ANDROID_HOME` set, or `sdk.dir=...` in `local.properties`).
3. A **Firebase project** with **Authentication (Google provider)** and **Cloud Firestore** enabled.

### Firebase Setup
1. In the Firebase Console, register an Android app with package name `com.hicesse.activerepetition`.
2. Add your debug (and release, when publishing) **SHA-1** fingerprint to the Firebase Android app settings so Credential Manager Google Sign-In can verify the app.
3. Enable **Google** under *Authentication → Sign-in method*.
4. Download `google-services.json` and place it at:
   ```text
   app/google-services.json
   ```
   *(Ignored by `.gitignore`; must contain both the Android OAuth client and the Web OAuth client so the Google Services plugin generates `@string/default_web_client_id`.)*

---

## Build, Test & Install

### Run Unit Tests
```bash
./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.workers.max=2
```

### Build Debug APK
```bash
./gradlew assembleDebug --no-daemon -Dorg.gradle.workers.max=2
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK
```bash
./gradlew assembleRelease --no-daemon -Dorg.gradle.workers.max=2
```
Output: `app/build/outputs/apk/release/app-release-unsigned.apk` *(requires signing with `zipalign` + `apksigner` before installing on a device)*.

### Install on a Connected Android Device (Preserving App Data)
```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Release History

- **`v2.1.0`** — Replaced email/password auth with Google-only (`@gmail.com`) Credential Manager sign-in, added Credential Manager state clearing on sign-out, replaced password-based account deletion with fresh Google re-authentication and chunked `Source.SERVER` Firestore deletion, and removed dead password UI.
- **`v2.0.1`** — Hardened `DateUtils` and `ReminderScheduler` to use `Calendar.getInstance(Locale.US)` for non-Gregorian device locales and bumped app version metadata.
- **`v2.0`** — Complete **The Card Catalog** UI redesign across all screens (Light & Dark themes, custom fonts & views, floating dock, WCAG AA contrast, API 24–34 compatibility).
- **`v1.2`** — Initial baseline release with SM-2 reviews, streaks, subjects, calendar, and daily reminders.

---

## Troubleshooting

- **`SDK location not found`**: create `local.properties` at the repo root with `sdk.dir=/path/to/Android/Sdk` (already ignored by `.gitignore`).
- **Google Sign-In fails on device**: confirm your signing keystore's SHA-1 is registered in Firebase Console and that a fresh `app/google-services.json` (with `client_type: 3` Web OAuth client) was downloaded before building.
- **`Permission denied: ./gradlew`**: run `chmod +x gradlew`.
