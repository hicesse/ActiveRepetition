# Phase 3 Hardening & Security Review (`v2.4.0` -> `v2.5.0`)

- **Baseline Commit:** `a3f9e2b` (`v2.4.0` on `main`, untouched)
- **Hardening Merge Commit:** `782024b` (`feat/phase3-hardening` `0f616ea` merged into `release/2.5.0`)
- **Active Planner:** Carbon

---

## 1. Security & Privacy Review

### 1.1 `android:allowBackup` Impact on Study Lock & Local Chat Cache
- **Finding:** `AndroidManifest.xml:12` declared `android:allowBackup="true"` without `android:fullBackupContent` or `android:dataExtractionRules`. By default on Android 6–14, Auto Backup and Device-to-Device transfer include all `shared_prefs/*.xml` and `files/*`:
  1. `shared_prefs/ar_study_lock_prefs.xml` (`StudyLockPreferences.java:15-22`), containing `lock_enabled`, `lock_owner_uid`, `lock_passcode_salt`, `lock_passcode_hash` (salted SHA-256), and plaintext `lock_hint` — despite the UI stating *"Stored locally on this device."*
  2. `shared_prefs/ar_card00_chat_prefs.xml` and `files/card00_chat_<uid>.json` (`ChatCacheStore.java:22-23,52-56`) — despite the UI stating *"Card #00 chats stay on this device only and never use cloud storage."*
  3. **Risk:** Cloud backup or `adb backup` / D2D migration could extract the salted passcode hash + hint off-device, violate the local-only chat privacy disclosure, or unexpectedly lock a newly restored device with an old device passcode.
- **Safe Mitigation Applied:** Kept `android:allowBackup="true"` so non-sensitive preferences (`ar_theme_prefs.xml`, `ar_reminder_prefs.xml`, `ar_onboarding_prefs.xml`) remain unaffected, and added explicit exclusion rules for both Android 7–11 (`res/xml/backup_rules.xml`, `android:fullBackupContent`) and Android 12+ (`res/xml/data_extraction_rules.xml`, `android:dataExtractionRules` covering `<cloud-backup>` and `<device-transfer>`) excluding `ar_study_lock_prefs.xml`, `ar_card00_chat_prefs.xml`, and `filesDir` (`domain="file" path="."`). Verified automatically by `LocalizationParityTest.backupRulesExcludeStudyLockAndLocalChatCache()`.

### 1.2 AI Data Flow & Hard Rule 7 Compliance
- **`NotesToCardsActivity` (`NotesToCardsActivity.java:270-275`, `activity_notes_to_cards.xml:213-238`):** Passes `null` `StudyContextSnapshot` (zero existing flashcards leave the device), enforces `30..4,000` char limits (`NotesGenerationPolicy`), displays an explicit pre-send privacy notice (`@string/notes_privacy_title`, `@string/notes_privacy_body`), and requires user review/edit/selection before saving.
- **`ArchivistChatActivity` (`activity_archivist_chat.xml:172-179`, `StudyContextSnapshot.java:201-242`):** Upgraded `@string/archivist_local_cache_note` (EN & ID) to disclose clearly before sending that user messages and a compact subject/due summary are sent to the Card #00 AI proxy (Gemini) and never stored server-side. Hardened `StudyContextSnapshot.toJson()` to clip individual subject names and up-to-5 due card titles to `<= 120` chars (`<= 20` subjects max).
- **Cloudflare Worker (`workers/card00-proxy/src/index.js`, NOT deployed):** Keeps API keys server-side, stores zero user prompts/notes, enforces Firebase Google ID token + 29-domain disposable email denylist, and preserves the `{ reply, cards, meta }` JSON response shape for APK `v2.4.0`.

### 1.3 CSV Formula-Injection & Parser Safety (`CsvCardCodec.java:140-169`)
- **Hardening Applied:** Expanded `CsvCardCodec.sanitizeForSpreadsheetExport` so cells starting with raw `\t` or `\r` (TSV column-shift vectors) OR cells whose first non-whitespace character (after leading spaces, tabs, CR/LF, vertical tab, or form feed) is `=`, `+`, `-`, `@`, or `|` are prefixed with `'`. Covered by expanded unit assertions in `CsvCardCodecTest.java:98-134`.
- **Resource Caps Verified:** `1 MiB` byte cap (`CsvTransferHelper.readBoundedBytes` reads at most `MAX_FILE_BYTES + 1`), `1,000`-row cap, NUL-byte binary rejection, and `<= 450`-op Firestore batch chunks.

### 1.4 Firestore Security Rules Compatibility (`FirestoreRepository.java` vs `RULES_CHANGES_NEEDED.md`)
- **Hardening Applied:** Added `clipRequired` / `clipNullable` and numeric bounds in `FirestoreRepository.java:53-73,121-125,157,213-225,244-252,477-483,604-619,676-690,730-744,839` plus `maxLength="500"` / `"5000"` in `bottom_sheet_task.xml:75,91` so every client create/update/restore/review write strictly satisfies `RULES_CHANGES_NEEDED.md` (`displayName <= 120`, `subject.title <= 120`, `subject.description <= 500`, `task.title <= 500`, `task.notes <= 5000`, `review_log.taskTitle <= 500`, `easeFactor in [1.3, 10.0]`, `intervalDays >= 1`, `repetitions >= 0`).

### 1.5 Secrets & Sensitive Logging Audit
- **Verified PASS:** `Log.*` audit across `app/src/main/java` confirmed only 11 log statements (`AccountDeletion` UID/count summaries and `AppUpdateChecker` skip warning). Zero API keys, tokens, passcodes, emails, or study notes appear in logs or git history (`main..release/2.5.0`). `app/google-services.json`, `.dev.vars`, and `docs/_inputs/` remain untracked.

---

## 2. Lifecycle, Rotation, Offline, SAF & Firestore Bounds

| Area | Finding | Fix / Verification |
| :--- | :--- | :--- |
| **Screen Rotation (`NotesToCardsActivity`)** | Rotating after AI generation cleared drafted cards, AI reply, card count, and subject selection. | Added `onSaveInstanceState` + `restoreDraftsFromState` (`NotesToCardsActivity.java:47-54,119-126,184-243`). |
| **Screen Rotation (`ReviewActivity`)** | Rotating mid-session or on F3 Session Summary reset `inSession`/`isCompleted` back to Hub. | Added `onSaveInstanceState` + `restoreSessionFromState` + queue/reveal/info/history restoration (`ReviewActivity.java:62-77,156-160,350-386,396-489`). |
| **SAF + Study Lock (`Immediately` timeout)** | System SAF file picker backgrounded the app and triggered `AppLockActivity` upon return. | Added `AppLockSessionTracker.suppressNextBackgroundLock()` before SAF export/import launches (`SettingsFragment.java:268,274`, `SubjectTasksActivity.java:375,380`). |
| **SAF Dialog & Stream Safety (`CsvTransferHelper`)** | Used platform `android.app.AlertDialog`, lacked `isFinishing()`/`isDestroyed()` check before `.show()`, and had 4 English fallback I/O strings. | Switched to `androidx.appcompat.app.AlertDialog`, added Activity lifecycle guard, and localized all 4 I/O error messages (`CsvTransferHelper.java:3-12,97-166`). |
| **Unauthenticated Restore (`StatisticsActivity`)** | `onCreate` did not exit early if `getCurrentUid() == null`. | Added null-UID `finish()` guard (`StatisticsActivity.java:81-84`). |
| **Firestore Read/Write Counts** | Audited all queries & batch writers. | `getReviewLogsSince` bounded by 84/90-day date cutoff + `limit(5000)` + `ReviewLogStatsCache` (invalidated on sign-out & account deletion; appended in-place on `submitReview`). All batch writes/deletes chunked to `<= 450` ops. |

---

## 3. Accessibility, Theme, `1.3x` Font Scale & Landscape

- **48dp Minimum Touch Targets:** Upgraded all 5 remaining `< 48dp` interactive controls to `@dimen/touch_target_min` (`48dp`): `btnArchivistDismissError` (`activity_archivist_chat.xml:310-319`), `tabHubTodayWrap` & `tabHubOverdueWrap` (`fragment_review.xml:241-270`), `btnEditDisplayName` (`fragment_settings.xml:94-99`), `btnSaveDraftCard` (`item_draft_card.xml:72-79`), and `txtTapToReveal` (`activity_review.xml:591-596`).
- **Dark/Light Theme Contrast:** Regex scan across all `29` layout XML files confirmed `0` hardcoded `#RRGGBB` or `@android:color/white|black` values; all surfaces and custom Canvas `Paint`s resolve `?attr/ar*` tokens.
- **Localized Custom Chart Axes & `1.3x` Font-Scale Fit:**
  - `DueForecastBarChartView.java:102-104,161-170`: Localized weekday labels via `HumanCopyFormatter.formatShortWeekday` (`Locale.US` / `id-ID-u-ca-gregory`) and auto-scales label text width within `slotW - 4dp` so `"Hari Ini"` never collides with `"Sen"` at `1.3x` font scale.
  - `ReviewHeatmapView.java:30,81-83,138-141`: Localized row markers via `@string/calendar_weekday_mon_short`, `wed_short`, `fri_short` (`M, W, F` in EN; `S, R, J` in ID).
- **Landscape Flashcard Stage:** Added `res/values-land/dimens.xml` (`review_card_min_height = 160dp`, `review_card_body_min_height = 112dp`, `review_deck_bottom_margin = 8dp`) + `app:layout_constrainedHeight="true"` (`activity_review.xml:374,415,421,525`) so active recall cards fit and scroll cleanly on `360dp`-tall landscape screens without changing portrait proportions.
- **Zero Remaining Hardcoded UI Fallbacks:** Localized remaining fallback strings in `SubjectTasksActivity.java`, `ReviewActivity.java`, and `LedgerRowAdapter.java` (`625/625` translatable `<string>` + `2/2` `<string-array>` parity in `values-in/strings.xml`, `0` `HardcodedText` lint warnings).

---

## 4. Instrumented Main-Flow Tests (`NOT RUN`)

- **File:** `app/src/androidTest/java/com/hicesse/activerepetition/MainFlowsInstrumentedTest.java` (`8` instrumented test methods covering Login CTA & `48dp` target, Study Lock round-trip & unlock form, F1 rubric card form controls, F2 search/5 filter chips/bulk bar, F3 Statistics custom views & content descriptions, F4 Notes-to-Cards pre-send privacy notice, F5 CSV SAF implicit Intents, and F6 Indonesian `id-ID` `1.3x` font-scale resource inflation).
- **Dependency Hygiene (Hard Rule 6):** Uses Android SDK platform `android.test.runner` / `android.test.base` + existing `junit:junit:4.13.2` (`0` new external Maven dependencies).
- **Compilation & Execution Status:**
  - **Compilation:** **PASS** (`./gradlew assembleDebugAndroidTest` -> `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`, `170,732` bytes).
  - **Execution:** **NOT RUN** (no Android emulator or physical ADB device attached in the headless WSL2 build environment).

---

## 5. Final Phase 3 Verification Summary (`release/2.5.0` @ `782024b`)

- `./gradlew testDebugUnitTest`: **`100/100` JUnit 4 unit tests passing across `17` suites** (`0` failures, `0` errors, `0` skipped).
- `./gradlew assembleDebug`: **BUILD SUCCESSFUL** (`app-debug.apk`, `11,914,175` bytes).
- `./gradlew assembleDebugAndroidTest`: **BUILD SUCCESSFUL** (`app-debug-androidTest.apk`, `170,732` bytes; **`NOT RUN`**).
- `./gradlew lint`: **`0` errors**, `136` warnings (`0` `MissingTranslation`, `0` `ExtraTranslation`, `0` `StringFormatMatches`, `0` `HardcodedText`, `0` `FullBackupContent`, `0` `DataExtractionRules`).
- `(cd workers/card00-proxy && npm test)`: **`16/16` Node unit/E2E tests passing** (not deployed).
- `git diff main -- app/src/main/java/com/hicesse/activerepetition/domain/Sm2Algorithm.java`: **`0` bytes** (untouched).
