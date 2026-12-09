# Manual Device Test Plan — Active Repetition `v2.5.0`

> **TRUTHFULNESS POLICY:** All **Actual Result**, **Status**, and **Defect Log** fields below are intentionally **blank**. Execute each test case on a real Android device (or emulator) and record **real observations only**. Never fabricate PASS marks or screenshots.

---

## 1. Test Environment & Session Metadata (Tester to Fill)

| Field | Value |
| :--- | :--- |
| **Tester Name** | `TODO(user)` |
| **Execution Date** | `TODO(user)` |
| **Device Model / Emulator** | `TODO(user)` |
| **Android Version / API Level** | `TODO(user)` |
| **APK Build Tested** | `app-debug.apk` (`v2.5.0`, commit `TODO(user)`) |
| **Firebase Project / Rules Published?** | `TODO(user)` (Confirm `RULES_CHANGES_NEEDED.md` published) |
| **Cloudflare Worker Deployed?** | `YES` (`https://active-repetition-card00.activerepetition.workers.dev`, Version `325a7a35-7aec-4440-8551-4c46efc1a462`) |
| **Demo Google Account Used** | `TODO(user)` *(Use a dedicated demo account; redact personal email/phone in screenshots)* |

---

## 2. Pre-Test Setup & Privacy Checklist

1. **Privacy Hygiene Before Screenshots:**
   - Sign in with a **demo Google account** (never your personal inbox or phone number).
   - Enable Do Not Disturb / clear personal notifications from the Android status bar before taking screenshots.
   - Verify no personal email address, phone number, or sensitive text is visible in any screenshot saved to `docs/_inputs/screenshots/`.
2. **Never Automate Google Sign-In:** Perform Google Credential Manager sign-in manually on the device.
3. **ADB Screenshot Capture Commands (When Phone Is Connected via USB Debugging):**
   - Check connection (WSL `adb` or Windows Android SDK `/mnt/c/Users/Lenovo/AppData/Local/Android/Sdk/platform-tools/adb.exe`):
     ```bash
     adb devices -l
     mkdir -p docs/_inputs/screenshots
     ```
   - Capture each screen manually after opening the target state:
     ```bash
     adb exec-out screencap -p > docs/_inputs/screenshots/S01.png
     ```
   - Replace `S01` with the **Screenshot ID** listed in the test table below (`S01`–`S22` on phone; `S23`–`S26` from Firebase Console, GitHub, and terminal).
4. **Execution Order Note:** Run **TC-30 (Account Deletion)** **last** using a disposable demo Google account because it permanently deletes all Firestore data and the Firebase Auth user.

---

## 3. Manual Test Cases (`TC-01` – `TC-34`)

| ID | Feature / Flow | Preconditions & Steps | Expected Result | Actual Result *(Tester to Fill)* | Status *(PASS/FAIL/BLOCKED)* | Screenshot ID |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TC-01** | Auth — Verified Google Sign-In | Fresh install (signed out), online. Open app -> inspect Login screen -> tap **Continue with Google** -> choose verified demo Google account. | Login screen renders cleanly with verified-account notice; Google Credential Manager opens; after sign-in, app transitions to Onboarding (new account) or Today dashboard. | | | `S01` |
| **TC-02** | Auth — Disposable Domain Block & Non-Gmail Verified Google Account (F7) | Signed out, online. Attempt sign-in with a blocked disposable email domain (e.g., `@mailinator.com` / `@yopmail.com`) OR verify a non-Gmail verified Workspace/university Google account if available. | Disposable/unverified accounts are rejected with verified-account error copy and signed out cleanly; verified non-disposable Google accounts (including Workspace/university) succeed once `RULES_CHANGES_NEEDED.md` is published. | | | — |
| **TC-03** | Auth — Offline Sign-In Guard | Signed out. Enable **Airplane Mode** -> launch app -> tap **Continue with Google**. | Offline banner appears (`You're offline`); sign-in does not crash or hang indefinitely. Disable Airplane Mode afterward. | | | — |
| **TC-04** | Onboarding — Card #00 & Sample Card | New account (or Settings -> **Replay intro guide**). Walk through Card #00 dialogue choices -> tap sample card to reveal answer -> tap any `0–5` rating -> finish guide. | Dialogue advances smoothly; sample card flips/reveals answer; rating triggers contextual Card #00 feedback; guide dismisses cleanly back to Today dashboard. | | | `S02` |
| **TC-05** | Today Dashboard (`HomeFragment`) | Signed in with at least 1 subject and 2+ due cards. Inspect Today tab: greeting, streak badge, daily progress arc, weekly strip, **Study Statistics** card, and due agenda. | Greeting matches time of day; daily progress arc and due count match actual due cards; tapping **Study Statistics** opens `StatisticsActivity`; tapping **Open calendar** opens `CalendarActivity`. | | | `S03` |
| **TC-06** | Subjects CRUD & Divider Accent Colors (`SubjectsFragment`) | Open **Subjects** tab -> tap **+ New** -> enter name (e.g. `Algorithms`), optional description, pick accent color -> Save -> overflow menu -> Edit name/color -> create a second throwaway subject -> Delete throwaway subject. | Subject divider tab appears with chosen color & 4-stage mastery bar; edit updates title/color immediately; cascade delete removes subject and its cards cleanly. | | | `S04` |
| **TC-07** | New Card Sheet — All Rubric Controls & F1 Attributes | Tap **+ Add card** (or inside a Subject tap **+ New**). Verify all visible controls: Subject `Spinner`, Title & Notes text inputs, Difficulty `RadioGroup` (`Easy`/`Normal`/`Hard`), **Star this card** `MaterialCheckBox`, Schedule Date picker, and Save button. Create 3 cards: one `Easy`, one `Normal`, one `Hard` (starred), scheduled for **Today**. | All rubric form controls are visible and accessible (`>= 48dp` targets); cards save to Firestore; Star icon and `EASY`/`HARD` badges appear on card rows in `SubjectTasksActivity`. | | | `S05` |
| **TC-08** | Edit Card — Initial Ease Factor Rule (F1) | Edit an **unreviewed** (`repetitions == 0`) card and change Difficulty from `Easy` to `Hard` -> Save -> check SM-2 info drawer during review. Then edit an **already-reviewed** card (`repetitions >= 1`) and change Difficulty -> Save. | Unreviewed card's initial `EF` updates (`2.70 -> 2.10`); already-reviewed card keeps its existing SM-2 `EF` intact while updating its `difficulty` label. | | | — |
| **TC-09** | Live Search & 5 Filter Chips (F2) | Open a Subject with >= 5 varied cards (due today, overdue, new, starred). Type a keyword from a card's title or notes in search box; tap each chip (`All`, `Due`, `Overdue`, `New`, `Starred`); search a non-matching term -> tap **Reset filters**. | Live search matches title and notes case-insensitively; chip counts `(N)` match visible rows; non-matching search shows empty-filter state with working **Reset filters** button. | | | `S06` |
| **TC-10** | Long-Press Multi-Select -> Bulk Move + Undo (F2) | Ensure >= 2 subjects exist. In `SubjectTasksActivity`, long-press a card -> select a 2nd card -> tap **Move** -> pick target subject -> observe Snackbar -> tap **Undo** within 6 seconds. | Bulk action bar displays `2 selected`; cards move to target subject; tapping **Undo** restores both cards back to the original subject with unchanged SM-2 state. | | | `S07` |
| **TC-11** | Single & Bulk Delete + Undo (F2) | In `SubjectTasksActivity`, delete 1 card (and/or multi-select 2 cards -> tap **Delete** -> confirm) -> verify cards disappear -> tap **Undo** on Snackbar. | Cards disappear on confirm; tapping **Undo** restores them with their **same document IDs**, `difficulty`, `starred`, and SM-2 fields (`easeFactor`, `intervalDays`, `repetitions`, `lastReviewedDate`). | | | `S07` |
| **TC-12** | Active Recall Review — Front, Reveal & Info Drawer | Start a review session with >= 3 due cards (`Review` tab -> **Begin review**). Inspect front card (prompt only, muted 0–5 dock) -> tap info (`i`) icon -> tap card to reveal notes. | Front hides notes and keeps 0–5 labels quiet until reveal; info drawer toggles `INTERVAL · EF · REPS · DUE`; tapping card smoothly reveals notes and enables 0–5 rating labels. | | | `S08`, `S09` |
| **TC-13** | SM-2 Rating Submission (`0–5`) & Double-Review Lock | During review session, rate 1 card `1` (`Wrong`), 1 card `3` (`Hard`), 1 card `5` (`Perfect`). Return to Today/Review tab after session. | Cards rated `< 3` schedule next review `+1 day` (`reps = 0`); cards rated `>= 3` follow SM-2 intervals (`1d -> 6d -> round(I*EF)`); reviewed cards do not reappear for review again today (Rule 3). | | | `S09` |
| **TC-14** | End-of-Review Session Summary (F3) | Complete all cards in a review session (at least 3 cards with mixed ratings `< 3` and `>= 3`). Inspect the **Session complete** summary screen. | Shows cards reviewed count, accuracy % (share of ratings `>= 3`), current streak badge, next upcoming due date, 6-column `0–5` rating distribution bar chart, and reviewed card list. | | | `S10` |
| **TC-15** | Statistics Dashboard (F3) | From Today tab, tap **Study Statistics**. Inspect KPI cards, Deck Mastery bar, 7-Day Due Forecast chart, 12-Week Activity Heatmap, Per-Subject breakdown, and tap **Refresh**. | All KPIs (`Total Cards`, `Subjects`, `30-Day Reviews`, `30-Day Retention`, `Current Streak`, `Starred Cards`) match real data; charts render crisply without clipping; Refresh reloads cleanly. | | | `S11` |
| **TC-16** | Calendar Schedule & Future Lock | Open **Calendar** from Today tab. Navigate previous/next month -> select today -> select a date with completed reviews -> select a future date with a scheduled card. | Dots highlight scheduled/completed days; today shows due + done cards; future date shows scheduled cards as **locked until due** (Rule 1 — cannot start review early). | | | `S12` |
| **TC-17** | Daily Study Reminder Notification | Open **Settings** -> toggle **Notify when cards are due** ON -> grant notification permission (Android 13+) -> tap **Reminder time** -> pick a time 1–2 minutes ahead -> background app and wait. | Time picker uses Gregorian digits; reminder notification fires on schedule with localized due count; tapping notification opens the app to Review. | | | — |
| **TC-18** | Card #00 AI Chat & Local Cache | Tap `#00` floating pill -> read empty-state privacy notice -> tap a starter prompt or ask a study question -> tap **Save to subject** on a returned draft card -> open overflow menu -> check **Auto-delete chat history** & **Clear chat cache**. | Privacy notice states messages go to Card #00 proxy (Gemini) and chat stays local; reply + draft card render; Save writes card to chosen subject; Clear Cache empties local JSON file without affecting saved cards. | | | `S19` |
| **TC-19** | AI Notes-to-Cards — Full Happy Path (F4) | Open **Notes to Cards** (from Card #00 chat or New Card sheet) -> verify pre-send privacy notice -> select subject, set slider to `5`, pick difficulty -> paste ~300–600 chars of lecture notes -> tap **Draft Cards with Card #00** -> edit 1 draft's front/back, uncheck 1 draft -> tap **Save N selected cards**. | Privacy notice is clearly visible before sending; Worker returns draft cards matching input language (EN or ID); edited text and checkbox selection are honored; selected cards batch-save and appear in target subject. | | | `S16`, `S17`, `S18` |
| **TC-20** | AI Notes-to-Cards — Bounds & Graceful Failure (F4) | In **Notes to Cards**: (a) paste `< 30` chars -> tap Draft; (b) paste `> 4,000` chars (verify counter cap); (c) enable **Airplane Mode** -> paste valid notes -> tap Draft -> tap **Add card manually**. | `< 30` chars shows inline validation error without network call; input caps at `4,000` chars; offline shows `AI unavailable right now` banner with **Retry** and working **Add card manually** sheet. Disable Airplane Mode afterward. | | | `S18` |
| **TC-21** | CSV Export & Formula-Injection Protection (F5) | Add a test card titled `=SUM(A1:A5)` (or `+cmd`). In **Settings -> Export all cards (CSV)** (and in Subject menu -> **Export this subject (CSV)**), save via Android Files picker (`ACTION_CREATE_DOCUMENT`). Open the exported `.csv` file in a text viewer. | System Files picker opens without requesting storage permission; file saves with `active-repetition-*.csv` name; RFC-4180 headers & rows present; `=SUM(A1:A5)` is exported safely prefixed as `'=SUM(A1:A5)`. | | | `S20` |
| **TC-22** | CSV Import Preview & Batch Save (F5) | Prepare a valid `.csv` (e.g. exported file + 1 malformed row with blank title). In **Settings -> Import cards from CSV** (or Subject menu), pick file via `ACTION_OPEN_DOCUMENT` -> inspect preview dialog -> tap **Import N cards**. | Preview dialog displays exact valid card count, subject count (including new subjects to create), sample cards, and skipped row line numbers; confirming imports valid cards into Firestore and shows feedback toast. | | | `S21` |
| **TC-23** | Study Lock Setup, Unlock Gate & SAF Compatibility | In **Settings -> Study lock**, enable a 4+ char passcode with hint enabled and timeout **Immediately**. Background app (Home button) and reopen -> test wrong passcode -> enter correct passcode. Next, while Study Lock is still set to **Immediately**, open **Export all cards (CSV)** and cancel/complete the system file picker. | Returning from Home opens `AppLockActivity` with hint and rejects wrong passcode; unlocking resumes app. Returning from the SAF file picker does **NOT** falsely trigger `AppLockActivity` (`suppressNextBackgroundLock`). | | | `S15` |
| **TC-24** | Indonesian Localization & `Locale.US` Date Invariant (F6) | In **Settings -> Language**, switch from **English** to **Bahasa Indonesia** -> inspect Today, Review, Subjects, Statistics, Calendar, Settings, New Card sheet, and Onboarding -> force-close & relaunch app -> check a newly scheduled card's `nextReview` in Firestore Console. | Entire UI switches immediately to natural Indonesian (`Hari Ini`, `Ulasan`, `Subjek`, `Setelan`, `Pengaturan`, localized chart weekdays); choice persists across cold restart; Firestore `nextReview` remains strict ASCII Gregorian `YYYY-MM-DD`. | | | `S13`, `S14` |
| **TC-25** | Dark & Light Mode Contrast | In **Settings -> Theme**, toggle **Light** -> **Dark** -> **System default**. Inspect Today, Subject Tasks, Active Recall Review, Statistics charts, and bottom sheets in both modes. | Warm parchment (Light) and deep espresso/amber (Dark) themes apply cleanly across all surfaces, custom charts, dialogs, and status bar without unreadable text or white flashes. | | | `S22` |
| **TC-26** | `1.3x` System Font Scale & Small-Width Layout Resilience | In Android System Settings -> Display -> **Font size**, increase to **Large / `1.3x`**. With app set to **Bahasa Indonesia**, inspect Bottom Dock, Settings rows, New Card sheet, Subject Tasks filter/bulk bar, Active Recall `0–5` dock, and Statistics 7-day forecast chart. | No clipped buttons, overlapping dock labels (`Hari Ini` / `Ulasan` / `Subjek` / `Setelan`), truncated `0–5` rating buttons, or colliding `"Hari Ini"` / `"Sen"` forecast labels. Reset font scale afterward. | | | `S14` |
| **TC-27** | Screen Rotation & Landscape Usability | Enable Auto-Rotate. Rotate phone to **Landscape** while: (a) mid-session in `ReviewActivity` (with card revealed); (b) on `ReviewActivity` Session Summary; (c) in `NotesToCardsActivity` after editing generated drafts; (d) in `SubjectTasksActivity` with search text & 2 selected cards. | Active card, reveal state, Session Summary histogram, edited AI drafts, and search/selection state all survive rotation intact; review card fits and scrolls cleanly in landscape (`values-land/dimens.xml`). | | | `S22` |
| **TC-28** | Offline Mode & Reconnect Sync | Load Today, Subjects, and Statistics while online. Turn on **Airplane Mode** -> inspect Today, Subjects, Statistics, and complete a 1-card review offline -> turn off Airplane Mode -> verify sync in Firestore Console. | Offline banners appear cleanly; cached cards remain readable; offline review advances smoothly and syncs `tasks` + `review_log` to Firestore automatically upon reconnect. | | | — |
| **TC-29** | App Version Gate (`app_config/android`) | *(Optional — requires editing `/app_config/android` in Firebase Console)* Temporarily set `latestVersionCode` > current `versionCode` (optional update), relaunch app -> verify **Later** dismisses dialog. Optionally test `minSupportedVersionCode` > current -> verify blocking dialog, then restore Console doc. | Optional update shows **Update now / Later**; force update blocks usage with **Update now / Close app**; tapping **Update now** opens GitHub releases URL. | | | — |
| **TC-30** | Re-Authenticated Account Deletion *(Run Last on Disposable Demo Account)* | Signed in with a **disposable demo account** containing >= 1 subject, card (with attached illustration), and review log. Open **Settings -> Delete account** -> confirm -> re-authenticate with Google -> verify redirect to Login screen -> check Firestore Console and Firebase Auth console. | Deletion succeeds only after fresh matching Google re-auth; all `users/{uid}/review_log`, `tasks`, `subjects`, and `users/{uid}` documents plus the Firebase Auth user are completely removed; local Study Lock, chat cache, private card images, and widget snapshot cleared. | | | — |
| **TC-31** | Secure Document Import — `.pdf` / `.pptx` / `.docx` / `.md` (S1) | In **Notes to Cards** (and in **New/Edit Card** definition field), tap **Import file** -> choose a lecture `.pdf`, `.pptx`, `.docx`, or `.md` file via Android Files picker (`ACTION_OPEN_DOCUMENT`). | File opens without storage permissions; extracted clean text populates the editable input within char caps (`4,000` in Notes-to-Cards / `5,000` in card notes) without freezing or uploading binary files. | | | `S05`, `S16` |
| **TC-32** | AI Multimodal Photo & Scanned-PDF to Cards (S2) | In **Notes to Cards**, tap **Attach photo / scan** -> select a clear photo of handwritten notes or a scanned PDF page -> inspect preview & privacy notice -> tap **Draft Cards with Card #00** -> review/edit drafts -> Save. | Image is downscaled (`<= 1280px`, `<= 900 KB`, EXIF stripped); deployed Worker returns relevant editable flashcards; selected drafts batch-save cleanly. | | | `S16`, `S17` |
| **TC-33** | On-Device Text-to-Speech & Private Card Illustrations (S3 & S4) | In **New/Edit Card**, attach an image diagram -> Save. Start a **Review** session on that card: tap the **Speaker (TTS)** button before reveal -> tap card to reveal notes & diagram -> tap image to zoom -> tap **Speaker (TTS)** again. | Pre-reveal TTS speaks only the prompt; post-reveal displays crisp local diagram (zoomable) and TTS speaks prompt + notes in EN/ID; zero Firebase Storage uploads occur. | | | `S05`, `S09` |
| **TC-34** | Home-Screen Due Cards & Streak Widget (S5) | Long-press Android Home launcher -> **Widgets** -> add **Active Repetition (`Active Repetition Due`)** (`4×2`). Review 1 due card inside the app -> return to Home screen -> then test **Sign out** (and sign back in). | Widget displays accurate due count, overdue summary, next card title, and active streak immediately after app sync (`0` extra Firestore reads); signing out clears widget back to `Sign in to sync cards`. | | | `S03` |

---

## 4. Console & Repository Evidence Screenshots (`S23` – `S26`)

| Screenshot ID | Required Capture | Status *(Tester to Fill)* |
| :--- | :--- | :--- |
| **`S23`** | Firebase Console -> Firestore Database showing `users/{uid}/subjects`, `tasks`, `review_log` and one `tasks` document with `difficulty`, `starred`, `easeFactor`, `intervalDays`, `repetitions`, `nextReview`. | |
| **`S24`** | Firebase Console -> Firestore Rules page showing published `v2.5.0` rules (including F7 29-domain disposable email denylist). | |
| **`S25`** | GitHub repository (`https://github.com/hicesse/ActiveRepetition`) and `v2.5.0` Release page (captured after Phase 5 push/tag/release). | |
| **`S26`** | Terminal screenshot / output of `./gradlew testDebugUnitTest` (`130/130` passing across `23` suites) and Worker `npm test` (`18/18`). | |

---

## 5. Execution Summary & Defect Log (Tester to Fill)

| Metric | Count |
| :--- | :--- |
| Total Test Cases | `34` |
| **PASS** | `TODO(user)` |
| **FAIL** | `TODO(user)` |
| **BLOCKED** | `TODO(user)` |
| **NOT RUN** | `TODO(user)` |

### Defect Log

| Defect ID | Related TC | Severity (High/Med/Low) | Observed Behavior | Resolution / Status |
| :--- | :--- | :--- | :--- | :--- |
| `DEF-01` | | | | |
| `DEF-02` | | | | |
