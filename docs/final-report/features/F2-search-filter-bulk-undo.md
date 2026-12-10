# Feature Design Specification — F2: Search, Filter Chips, Multi-Select Bulk Actions & Undo

## 1. User Story

As a **student managing dozens or hundreds of flashcards inside a subject**, I want to **search** cards by front prompt or notes, **filter** by review status (*All*, *Due*, *Overdue*, *New*, *Starred*), **long-press** to multi-select cards for **moving to another subject** or **bulk deleting**, and tap **Undo** on a Snackbar to restore deleted cards with their **exact original IDs and SM-2 scheduling state**—so I can reorganize decks rapidly without losing months of spaced-repetition progress by accident.

---

## 2. Baseline Context (`v2.4.0`)

- `SubjectTasksActivity` (`app/src/main/java/com/hicesse/activerepetition/ui/SubjectTasksActivity.java:39-417`) displays all tasks for one subject via `LedgerRowAdapter` (`LedgerRowAdapter.java:25-210`) with no search input, no filter chips, no multi-select state, and single-card `AlertDialog` deletion (`repo.deleteTask(taskId, cb)` at `FirestoreRepository.java:388-397`).
- `FirestoreRepository.createTask` (`FirestoreRepository.java:319-356`) always mints a brand-new document ID and resets SM-2 fields (`easeFactor = 2.5`, `intervalDays = 1`, `repetitions = 0`, `lastReviewedDate = null`), which would destroy review history if used for Undo.

---

## 3. Pure Domain Filter & Search Logic (`domain/CardFilterEngine.java`)

A pure JVM, locale-safe, unit-tested engine in `com.hicesse.activerepetition.domain.CardFilterEngine`:

### 3.1 Filter Predicates (given `todayStr` in `YYYY-MM-DD`)
- **`ALL`**: Every card in the list.
- **`DUE`**: Cards due **today** and reviewable today (`todayStr.equals(task.getNextReview()) && task.isReviewableOn(todayStr)`).
- **`OVERDUE`**: Cards strictly past due and reviewable today (`task.getNextReview() != null && task.getNextReview().compareTo(todayStr) < 0 && task.isReviewableOn(todayStr)`).
- **`NEW`**: Cards never successfully reviewed yet (`task.getRepetitions() <= 0 && task.getLastReviewedDate() == null`).
- **`STARRED`**: Cards marked priority (`task.isStarred()`).

### 3.2 Search Query Matching
- Normalizes trimmed query with `Locale.US` case-folding (plus standard lowercase fallback for non-ASCII scripts).
- Empty/whitespace query matches all cards passing the active filter chip.
- Non-empty query matches if `task.getTitle()` or `task.getNotes()` contains the query substring (null-safe on `notes == null` and `title == null`).
- Deterministic sort order preserved (`createdAt` descending, matching `FirestoreRepository.listenTasksForSubject` at `FirestoreRepository.java:311`).

---

## 4. Acceptance Criteria

1. **Search Bar & Filter Chips (`activity_subject_tasks.xml` & `SubjectTasksActivity`):**
   - Search `TextInputLayout` / `EditText` with clear (`endIconMode="clear_text"`) button filtering live as the user types, persisted across screen rotation via `savedInstanceState`.
   - Horizontal scrollable `ChipGroup` (single-selection) with 5 chips: **All**, **Due**, **Overdue**, **New**, **Starred** (showing live counts or clear active styling in *The Card Catalog* palette; `>= 48dp` touch height).
   - Distinct **"No matching cards"** empty state (with 1-tap **"Reset filters"** button) when `tasks` is non-empty but the active search/chip matches `0` cards—never confusing a filtered zero-match state with an empty subject!
2. **Long-Press Multi-Select & Contextual Bulk Action Bar:**
   - Long-pressing any editable card row in `SubjectTasksActivity` enters selection mode (`LedgerRowAdapter` toggles selection on tap, renders checkmark/tinted border, updates TalkBack selected state).
   - Contextual header/bar displays **`N selected`**, **Select All** (of currently visible filtered cards), **Move to subject**, **Delete**, and **Close/Cancel** (Back press also exits selection mode cleanly via `OnBackPressedCallback`).
   - **Move to Subject:** Opens a picker listing other subjects (or prompts to create another subject if only 1 exists), updates `subjectId` on all selected cards in chunked `WriteBatch` commits (`<= 450` ops), exits selection mode, and shows a Snackbar with **Undo** (restoring each card's original `subjectId`).
3. **Single & Bulk Delete with Exact-ID + SM-2 State Undo:**
   - Both single-row delete and multi-select bulk delete capture deep immutable snapshots (`List<StudyTask>`) of the deleted cards **before** committing chunked `WriteBatch` deletes (`<= 450` ops).
   - Displays a themed `Snackbar` (`Snackbar.LENGTH_LONG`, ~6–8s duration) with an **Undo** action button.
   - Tapping **Undo** calls `FirestoreRepository.restoreTasks(List<StudyTask> snapshots, Callback<Void> cb)` which writes `tasksCol(uid).document(snapshot.getId()).set(snapshot)` in chunked `WriteBatch` commits—restoring the **exact original `id`, `subjectId`, `title`, `notes`, `difficulty`, `starred`, `nextReview`, `easeFactor`, `intervalDays`, `repetitions`, `lastReviewedDate`, and `createdAt`** (keeping existing `review_log` `taskId` foreign keys 100% linked!).

---

## 5. Data & Schema Impact

- **Firestore Schema:** None beyond F1 (`difficulty`, `starred` on `StudyTask`).
- **`StudyTask.java`:** Add `copy()` method creating an exact defensive clone of all 12 fields for safe Undo snapshotting.
- **`FirestoreRepository.java`:**
  - `deleteTasksBatch(List<String> taskIds, Callback<Void> cb)` (chunked `<= 450` ops per `WriteBatch`).
  - `restoreTasksBatch(List<StudyTask> snapshots, Callback<Void> cb)` (chunked `<= 450` ops per `WriteBatch`, writing `.document(task.getId()).set(task)`).
  - `moveTasksToSubjectBatch(List<String> taskIds, String targetSubjectId, Callback<Void> cb)` (chunked `<= 450` ops per `WriteBatch`, updating `subjectId`).

---

## 6. Firestore Rules Impact

- Documented in [`docs/final-report/RULES_CHANGES_NEEDED.md`](../RULES_CHANGES_NEEDED.md):
  - `/users/{uid}/tasks/{taskId}` `allow create` explicitly permits non-null `lastReviewedDate` (`YYYY-MM-DD`), `repetitions >= 0`, `intervalDays >= 1`, `easeFactor >= 1.3`, `difficulty`, and `starred`, so `.document(originalId).set(snapshot)` succeeds for already-reviewed cards on Undo!

---

## 7. Security & Privacy Impact

- All filtering and searching run 100% in-memory on the user's already-synced subject cards (**0 extra Firestore reads** and **0 external network calls**).
- Batch mutations validate non-null `uid` and chunk strictly at `<= 450` ops to prevent Firestore batch-size failures.

---

## 8. Test Plan

1. **Pure JVM Unit Tests (`CardFilterEngineTest.java`):**
   - Empty list, single card, null `notes`, null `nextReview`.
   - `ALL`, `DUE` (excludes already-reviewed-today card via `isReviewableOn`), `OVERDUE` (`nextReview < todayStr`), `NEW` (`repetitions == 0 && lastReviewedDate == null` vs reviewed failure reset `repetitions == 0 && lastReviewedDate != null`), and `STARRED`.
   - Combined filter chip + case-insensitive search across `title` and `notes`, whitespace trimming, and `StudyTask.copy()` deep-clone fidelity across all 12 fields.
2. **Manual Verification (Phase 4):**
   - Review a card so `repetitions >= 1`, `easeFactor != 2.5`, and `lastReviewedDate == today`; delete it (and bulk-delete 3 cards); tap **Undo**; verify in UI and Firestore Console that the exact document ID and SM-2 state are restored intact.

---

## 9. Rollback Plan

- Developed on `feat/f2-search-filter-bulk-undo`.
- Purely additive domain class, repository batch methods, and `SubjectTasksActivity` / `LedgerRowAdapter` UI enhancements; reverting the merge commit restores single-list `SubjectTasksActivity` with zero schema rollback needed.
