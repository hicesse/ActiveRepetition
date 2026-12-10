# Screenshot Capture Checklist — Active Repetition (`v2.5.0`)

> **Capture & Privacy Policy:** **All `26/26` screenshots (`S01`–`S26`) are `CAPTURED`** in gitignored `docs/_inputs/screenshots/` (`S01`–`S22` on physical `Infinix_X6815B` via ADB Wireless Debugging; `S23`–`S24` in Firebase Console for `activerepetition`; `S25` on GitHub Release `v2.5.0`; `S26` terminal verification output) and embedded in [ActiveRepetition_Final_Report_v2.5.0.pdf](ActiveRepetition_Final_Report_v2.5.0.pdf). Use a demo Google account with **Do Not Disturb** enabled and zero personal email/phone visible.

---

## 1. Master Screenshot Index (`S01` – `S26`)

Each ID below corresponds 1:1 with [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) and the `[SCREENSHOT Sxx: ...]` placeholders in [`REPORT.md`](REPORT.md).

| ID | Required Screen & Exact State | Target Report Section | Capture Source | Status |
| :--- | :--- | :--- | :--- | :--- |
| **`S01`** | **Login Screen (`LoginActivity`)**: Signed-out state showing app branding, **Continue with Google** button, and verified non-disposable Google account notice (`TC-01`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S02`** | **Onboarding Guide (`OnboardingOverlayController`)**: Interactive Card #00 welcome overlay with the sample card revealed and `0–5` rating bar visible (`TC-04`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S03`** | **Today Dashboard (`HomeFragment`)** *(+ optional Home Widget)*: Signed in with seeded data showing time-of-day greeting, streak pill, `DailyProgressArcView`, 7-day strip, **Study Statistics** card, and due agenda (`TC-05`, `TC-34`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S04`** | **Subjects Tab (`SubjectsFragment`)**: List of color-coded subjects with 4-stage `StageDistributionBarView` mastery bars and **+ New** action (`TC-06`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S05`** | **New/Edit Card Bottom Sheet (`bottom_sheet_task.xml`)**: Sheet expanded showing all rubric form components together: Subject `Spinner`, Title & Notes text inputs (plus `.pdf/.pptx/.docx` import & private card image controls), Difficulty `RadioGroup` (`Easy`/`Normal`/`Hard`), **Star this card** `MaterialCheckBox`, Due Date picker, AI Notes shortcut, and Save `MaterialButton` (`TC-07`, `TC-31`, `TC-33`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S06`** | **Card List Search & Filter Chips (`SubjectTasksActivity`)**: Live search bar with active query, 5 filter chips (`All`, `Due`, `Overdue`, `New`, `Starred`) showing `(N)` counts, and rows displaying star/`EASY`/`HARD` indicators (`TC-09`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S07`** | **Multi-Select Bulk Bar & Undo Snackbar (`SubjectTasksActivity`)**: Long-press selection active (or right after Move/Delete) showing the bulk bar (`Move`, `Delete`, `Select all`) and the 6-second **Undo** Snackbar (`TC-10`, `TC-11`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S08`** | **Active Recall — Front Prompt (`ReviewActivity`)**: Unrevealed flashcard showing subject color strip, card prompt title (`Fraunces`), muted/locked `0–5` dock hint, and `SegmentedTickBarView` progress (`TC-12`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S09`** | **Active Recall — Revealed Notes, TTS, Illustration & Ratings (`ReviewActivity`)**: Revealed card notes (plus TTS speaker button and optional attached card illustration) alongside active `0–5` SM-2 buttons and optional SM-2 info drawer (`INTERVAL · EF · REPS · DUE`) (`TC-12`, `TC-13`, `TC-33`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S10`** | **End-of-Review Session Summary (`ReviewActivity`)**: Completed session showing reviewed count, accuracy % (`q >= 3`), streak badge, next due date, `RatingDistributionBarView` (`0–5`), and reviewed item log (`TC-14`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S11`** | **Study Statistics Dashboard (`StatisticsActivity`)**: Loaded KPI cards (`Total Cards`, `30-Day Retention`, `Streak`, `Starred`), Deck Mastery bar, `DueForecastBarChartView` (7-day), `ReviewHeatmapView` (12-week grid), and per-subject breakdown (`TC-15`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S12`** | **Calendar Schedule (`CalendarActivity`)**: 7-column Gregorian monthly grid showing scheduled/completed dots with a selected date card list (`TC-16`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S13`** | **Settings & Language Picker (`SettingsFragment`)**: Settings screen with `Language` row open to `bottom_sheet_language.xml` (`System default`, `English`, `Bahasa Indonesia`), plus Theme, Reminder, Study Lock, and CSV Backup rows (`TC-24`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S14`** | **Bahasa Indonesia Localization & `1.3x` Font Scale (`values-in`)**: App switched to **Bahasa Indonesia** (`Hari Ini`, `Ulasan`, `Subjek`, `Setelan` dock + localized charts/sheet) tested with `1.3x` system font size showing clean wrapping and zero clipping (`TC-24`, `TC-26`). | Sec 6, Sec 7 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S15`** | **Study Lock Setup / Unlock Gate (`bottom_sheet_study_lock.xml` / `AppLockActivity`)**: Password input with `password_toggle` eye icon, hint checkbox/display, and timeout selector (`TC-23`). | Sec 4, Sec 5, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S16`** | **AI Notes-to-Cards — Input, Document/Photo Import & Privacy Notice (`NotesToCardsActivity`)**: Subject picker, card-count slider (`3–15`), difficulty radios, `.pdf/.pptx/.docx/.md` & photo import actions, character counter (`N / 4,000`), and the explicit pre-send privacy notice visible before sending (`TC-19`, `TC-31`, `TC-32`). | Sec 5, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S17`** | **AI Notes-to-Cards — Draft Review & Editing (`NotesToCardsActivity`)**: Generated draft cards list showing inline-editable title/notes fields and per-card checkboxes with **Save N selected cards** button (`TC-19`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S18`** | **AI Notes-to-Cards — Saved Result or Graceful Offline Fallback (`NotesToCardsActivity`)**: Either newly saved batch cards inside the target subject OR the offline error banner with **Retry** and **Add card manually** fallback (`TC-19`, `TC-20`). | Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S19`** | **Card #00 AI Chat (`ArchivistChatActivity`)**: Privacy note banner, compact chat prompt, Card #00 response with draft card chip (**Save to subject**), and cache menu option (`TC-18`). | Sec 5, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S20`** | **CSV Export via Android Files (`ACTION_CREATE_DOCUMENT`)**: System Files save picker showing suggested filename `active-repetition-*.csv` launched cleanly without storage permissions (`TC-21`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S21`** | **CSV Import Preview Dialog (`CsvTransferHelper`)**: Confirmation modal displaying detected valid card count, new/existing subjects, sample preview rows, and skipped malformed row indices (`TC-22`). | Sec 4, Sec 6 | Android Device (`adb`) | **CAPTURED** (`1080×2460`) |
| **`S22`** | **Dark Mode & Landscape Resilience (`ReviewActivity` / `HomeFragment`)**: Obsidian Dark theme (`values-night/colors.xml`) and landscape orientation (`values-land/dimens.xml`) (`TC-25`, `TC-27`). | Sec 7 | Android Device (`adb`) | **CAPTURED** (`2460×1080`) |
| **`S23`** | **Firebase Console — Firestore Collections & Document**: Firestore Database console showing `users/{uid}/subjects`, `tasks`, and `review_log`, with an expanded `tasks` document containing `difficulty`, `starred`, `easeFactor`, `intervalDays`, `repetitions`, `nextReview` *(redact personal UID/email if needed)*. | Sec 5, Sec 6 | Firebase Console | **CAPTURED** (`158,394` B) |
| **`S24`** | **Firebase Console — Published Rules**: Firestore Rules tab displaying the published `v2.5.0` ruleset (matching `docs/firestore.rules`, including F1/F2/F5 field bounds & F7 29-domain disposable email denylist). | Sec 5 | Firebase Console | **CAPTURED** (`180,392` B) |
| **`S25`** | **GitHub Repository & `v2.5.0` Release**: `https://github.com/hicesse/ActiveRepetition` PR (`release/2.5.0`) and published `v2.5.0` Release (`https://github.com/muhammadghiffari/ActiveRepetition/releases/tag/v2.5.0`) with attached `ActiveRepetition-v2.5.0.apk` & SHA-256 notes. | Sec 0, Sec 6 | GitHub Web UI | `CAPTURED` (`S25.png`, `77,281` B) |
| **`S26`** | **Automated Verification Terminal Output**: Terminal run showing `./gradlew testDebugUnitTest` (`130/130` passing across `23` suites), `./gradlew lint` (`0` errors), and `npm test` in `workers/card00-proxy` (`18/18` passing). | Sec 8 | Terminal Capture | `CAPTURED` (`S26.png`, `253,084` B) |

---

## 2. Quick Capture Reference (`adb`)

When an Android phone is connected via USB Debugging (`adb devices -l` shows `device`):

```bash
mkdir -p docs/_inputs/screenshots
adb exec-out screencap -p > docs/_inputs/screenshots/S01.png
```

On Windows PowerShell / Git Bash with Android SDK Platform-Tools:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" exec-out screencap -p > docs\_inputs\screenshots\S01.png
```

Replace `S01` sequentially through `S22`, store `S23`–`S26` alongside them in `docs/_inputs/screenshots/`, and mark each row **`CAPTURED`** once inspected for readability and privacy redaction.
