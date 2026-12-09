# Feature Design Specification — F1: Visible Rubric Form & Card Attributes

## 1. User Story

As a **student creating or editing flashcards**, I want to tag a card's **Difficulty** (*Easy*, *Normal*, *Hard*) via radio buttons to calibrate its initial SM-2 Ease Factor, **Star** high-priority exam cards via a checkbox, and always choose/confirm its **Subject** via a spinner in the card sheet—so that complex cards are scheduled more conservatively from day one, key cards can be starred for quick review, and the primary card form natively unifies every core Android form control.

---

## 2. Baseline Context (`v2.4.0`)

- `bottom_sheet_task.xml` (`app/src/main/res/layout/bottom_sheet_task.xml:1-130`) and `TaskDialogHelper.java` (`app/src/main/java/com/hicesse/activerepetition/ui/TaskDialogHelper.java:63-200`) currently contain:
  - `Spinner` (`@+id/spinnerSheetSubject`) — hidden (`View.GONE`) when `fixedSubjectId != null && editingTask == null` (`TaskDialogHelper.java:106-107`).
  - Two `TextInputLayout` / `TextInputEditText` inputs (`edtSheetTaskTitle`, `edtSheetTaskNotes`).
  - Three `MaterialButton`s (`btnSheetPickDate`, `btnSheetToday`, `btnSheetSaveTask`).
- `StudyLockDialogHelper` / `bottom_sheet_study_lock.xml` holds the Password input (`textPassword` + visibility toggle) and a `MaterialCheckBox`, while `RadioGroup` / `RadioButton` is not yet used in the main card creation workflow.
- `StudyTask.java` (`app/src/main/java/com/hicesse/activerepetition/model/StudyTask.java:9-61`) stores 10 fields and initializes `easeFactor = Sm2Algorithm.INITIAL_EASE_FACTOR` (`2.5`).

---

## 3. Initial Ease Factor Pure Function & Rationale (`domain/CardDifficulty.java`)

Per Hard Rule 1, **`Sm2Algorithm.java` formulas and constants remain 100% untouched**. A new pure JVM domain utility `com.hicesse.activerepetition.domain.CardDifficulty` maps normalized difficulty keys to initial Ease Factors within SM-2 bounds (`>= 1.30`):

| Difficulty Value (Firestore `string`) | UI Label | Initial Ease Factor (`double`) | Pedagogical & Mathematical Rationale (SM-2) |
| :--- | :--- | :---: | :--- |
| `"easy"` | Easy | **`2.70`** | Equivalent to `+2` `Perfect` (`q=5`, `+0.10` EF each) steps above the Wozniak (1990) `2.50` baseline. Retains the mandatory `1d -> 6d` active-recall verification intervals, then widens the 3rd interval slightly (`round(6 * 2.70) = 16d` vs `15d`). |
| `"normal"` *(default)* | Normal | **`2.50`** | Exact `Sm2Algorithm.INITIAL_EASE_FACTOR` (`2.50`), guaranteeing 100% behavioral parity for default cards and legacy `v2.4.0` documents (`1d -> 6d -> 15d` at `q=4`). |
| `"hard"` | Hard | **`2.10`** | Equivalent to ~3 `Hard` (`q=3`, `-0.14` EF each) steps below `2.50`, while staying well above `Sm2Algorithm.MIN_EASE_FACTOR` (`1.30`). Tightens post-6-day growth (`round(6 * 2.10) = 13d -> 27d` vs `15d -> 38d`) for dense formulas/APIs while leaving ample `[1.30..2.10]` headroom before hitting the EF floor. |

- **Normalization rule:** `CardDifficulty.normalize(@Nullable String raw)` trims and lowercases (`Locale.US`); `"easy"` -> `"easy"`, `"hard"` -> `"hard"`, anything else (`null`, `""`, `"normal"`, unknown) -> `"normal"`.
- **Edit-card safeguard:**
  - On **New Card** (`createTask`): sets `easeFactor = CardDifficulty.initialEaseFactor(difficulty)`.
  - On **Edit Card** (`updateTask`): if the card has **never been reviewed** (`repetitions == 0 && lastReviewedDate == null`), updating `difficulty` also updates `easeFactor` to `CardDifficulty.initialEaseFactor(difficulty)`. If the card **has already been reviewed** (`repetitions > 0 || lastReviewedDate != null`), `updateTask` updates `difficulty` and `starred` **without overwriting** the user's earned `easeFactor`!

---

## 4. Acceptance Criteria

1. **Unified Rubric Form Controls in `bottom_sheet_task.xml`:**
   - **Selection (`Spinner`):** `layoutSubjectPicker` (`spinnerSheetSubject`) is **always `View.VISIBLE`** in both New and Edit modes (pre-selecting `fixedSubjectId` when opened from `SubjectTasksActivity`), allowing subject confirmation or change directly in the sheet.
   - **Text Inputs (`TextInputLayout` / `TextInputEditText`):** Front prompt (`edtSheetTaskTitle`) and optional back notes (`edtSheetTaskNotes`).
   - **Radio Selection (`RadioGroup` + 3 `MaterialRadioButton`s):** `rgSheetDifficulty` (*Easy*, *Normal* [checked by default], *Hard*), each meeting `>= 48dp` touch-target height and *The Card Catalog* semantic theme tokens.
   - **Checkbox (`MaterialCheckBox`):** `cbSheetStarred` (*Star this card* / priority marker, unchecked by default, `>= 48dp` touch target).
   - **Buttons (`MaterialButton`):** Schedule date picker (`btnSheetPickDate`), `Today` quick-set (`btnSheetToday`), and primary save CTA (`btnSheetSaveTask`).
   - *(Study Lock sheet continues to provide the `textPassword` **Password Input**.)*
2. **Visual Indicators on Card Rows (`item_ledger_row.xml` / `LedgerRowAdapter`):**
   - Starred cards render a crisp subtle star badge/icon (`contentDescription` for TalkBack) and non-normal difficulty (`Easy` / `Hard`) can be surfaced cleanly without cluttering row height.
3. **Backward Compatibility:**
   - Legacy `v2.4.0` Firestore documents lacking `difficulty` and `starred` deserialize via `doc.toObject(StudyTask.class)` to `difficulty = "normal"` (via getter fallback) and `starred = false`, with their existing `easeFactor` untouched.

---

## 5. Data & Schema Impact

- **`StudyTask.java` (`users/{uid}/tasks/{taskId}`):**
  - `private String difficulty = "normal";` (`getDifficulty()` returns `CardDifficulty.normalize(difficulty)` so `null` in Firestore never leaks `null` to callers; `setDifficulty(@Nullable String)`).
  - `private Boolean starred = Boolean.FALSE;` (**boxed `Boolean`**, NOT primitive `boolean`, so if a document ever contains explicit `starred: null`, Firestore's POJO deserializer will not throw a runtime `RuntimeException` on primitive setter! `isStarred()` / `getStarred()` safely returns `Boolean.TRUE.equals(starred)`).
- **`FirestoreRepository.java`:**
  - Overload `createTask(subjectId, title, notes, scheduledDate, difficulty, starred, cb)` (keeping the existing 5-arg `createTask(...)` delegating with `"normal", false` so all existing callers stay 100% source-compatible!).
  - Overload `updateTask(taskId, subjectId, title, notes, scheduledDate, difficulty, starred, isUnreviewed, cb)` (keeping existing 6-arg `updateTask(...)` delegating cleanly).

---

## 6. Firestore Rules Impact

- Documented in [`docs/final-report/RULES_CHANGES_NEEDED.md`](../RULES_CHANGES_NEEDED.md):
  - Add `'difficulty'` and `'starred'` to `validTaskData` allowed keys on `/users/{uid}/tasks/{taskId}`:
    - `(!('difficulty' in data) || data.difficulty == null || data.difficulty in ['easy', 'normal', 'hard'])`
    - `(!('starred' in data) || data.starred == null || data.starred is bool)`

---

## 7. Security & Privacy Impact

- `difficulty` is constrained to a 3-value enum allowlist (`easy`, `normal`, `hard`) in both client domain logic and Firestore Rules; `initialEaseFactor` stays strictly within `[2.10, 2.70]` (inside `[1.30, 10.0]`).
- Neither `difficulty` nor `starred` transmits personal data externally (not sent in `StudyContextSnapshot` to the AI Worker).

---

## 8. Test Plan

1. **Unit Tests (`CardDifficultyTest.java` — pure JVM JUnit 4):**
   - `initialEaseFactor("easy") == 2.70`, `"normal" == 2.50`, `"hard" == 2.10`.
   - `normalize(null)`, `normalize("")`, `normalize("  HARD ")`, `normalize("unknown")`, and Turkish locale `normalize("EASY")` under `tr-TR`.
   - All returned ease factors satisfy `>= Sm2Algorithm.MIN_EASE_FACTOR` (`1.30`) and work seamlessly when passed into `Sm2Algorithm.calculate(...)` across ratings `0..5`.
   - `StudyTask` default field values (`new StudyTask()` -> `getDifficulty() == "normal"`, `isStarred() == false`; `setStarred(null)` -> `isStarred() == false`; `setDifficulty(null)` -> `getDifficulty() == "normal"`).
   - Unreviewed vs. already-reviewed EF update decision helper (`shouldRecalculateInitialEf(StudyTask)`).
2. **Existing Suite Regression:** `Sm2AlgorithmTest` (8 tests) and all 68 baseline unit tests remain 100% green.

---

## 9. Rollback Plan

- Developed on `feat/f1-card-attributes` and merged into `release/2.5.0` only after `testDebugUnitTest`, `assembleDebug`, and `lint` pass.
- Because `difficulty` and `starred` are optional fields ignored by `v2.4.0` POJO deserialization (Firestore Android SDK ignores unknown fields by default when no `@ThrowOnExtraProperties` annotation is present), rolling back the code commit does not corrupt any Firestore documents created during testing.
