# Feature Design Specification — F3: End-of-Review Session Summary & Statistics Screen

## 1. User Story

As a **student tracking long-term learning retention across a 14-week semester**, I want an **enriched end-of-review session summary** (cards reviewed, recall accuracy, 0–5 rating distribution, next due date, and updated streak) plus a dedicated **Statistics screen** reachable from the Today dashboard showing totals, 30-day reviews, retention %, a 7-day due forecast, a 12-week activity heatmap, and per-subject mastery stage distributions—using custom Canvas views and bounded Firestore reads.

---

## 2. Baseline Context (`v2.4.0`)

- **Session Summary (`ReviewActivity.java:663-693`, `activity_review.xml:235-305`):** Currently displays only `"%d card(s) · %d%% recalled"` and a list of reviewed cards—missing the **0–5 rating distribution**, **next due date**, and **current streak**.
- **Statistics Screen:** Does not exist yet (`HomeFragment` shows only Today's `DailyProgressArcView`, streak tag, and 7-day calendar strip; `SubjectsFragment` renders `StageDistributionBarView` per subject).
- **Firestore Read Audit Finding (Audit A2):** `MainActivity.java:299` currently calls `FirestoreRepository.listenAllReviewDates` (`FirestoreRepository.java:505-527`), which attaches an unbounded listener on `review_log`. New statistics queries MUST strictly obey **bounded Firestore reads** (`whereGreaterThanOrEqualTo("reviewedDate", cutoffDateStr)`) with per-session in-memory caching—and zero new third-party charting dependencies (Hard Rule 6: **custom views only**).

---

## 3. Pure Domain Analytics Engine (`domain/StatsCalculator.java`)

A pure JVM, deterministic, zero-Android-dependency calculator in `com.hicesse.activerepetition.domain.StatsCalculator` operating strictly on `Locale.US` `YYYY-MM-DD` strings via `DateUtils`:

1. **Session Summary Metrics (`computeSessionSummary`):**
   - `cardsReviewed`: `int` (`ratings.size()`).
   - `passedCount`: count of ratings with `quality >= 3` (*Hard*, *Good*, *Perfect*).
   - `accuracyPercent`: `cardsReviewed == 0 ? 0 : Math.round((passedCount * 100f) / cardsReviewed)`.
   - `ratingCounts`: `int[6]` exact histogram for ratings `0..5` (`Blank`, `Wrong`, `Familiar`, `Hard`, `Good`, `Perfect`).
   - `earliestNextDueDate` & `earliestNextDueCount`: computed across updated `allTasks` via `StreakCalculator.findNextUpcoming(allTasks, todayStr)` (including cards due tomorrow from `q < 3` or `rep == 0` reviews).
   - `currentStreakDays`: computed via `StreakCalculator.calculateCurrentStreak(reviewDatesIncludingToday, todayStr)`.
2. **Global & Windowed Statistics (`computeOverviewStats`):**
   - **Deck Totals (from `List<StudyTask>` & `List<Subject>`):**
     - Total cards, total subjects, starred cards count, due/overdue today count, and global 4-stage counts (**New**: `reps <= 0`; **Learning**: `reps >= 1 && interval < 6`; **Maturing**: `reps >= 1 && 6 <= interval < 21`; **Mastered**: `reps >= 1 && interval >= 21`, matching `SubjectsFragment.java:262-270`).
   - **30-Day Review Volume & Retention % (from bounded `List<ReviewLog>` covering `[today - 83 days .. today]`):**
     - Filters logs with `reviewedDate` in `[DateUtils.addDays(todayStr, -29) .. todayStr]`.
     - `reviews30d`: count of logs in the 30-day window.
     - `retention30dPercent`: `reviews30d == 0 ? 0 : Math.round((passed30d * 100f) / reviews30d)` where `passed30d` counts logs with `quality >= 3` (returns `hasReviews30d = false` when `0` so UI renders `"—"` instead of a misleading `"0%"`).
   - **7-Day Due Forecast (`int[7]` + date labels `[today .. today + 6 days]`):**
     - `forecast[0]` = cards currently reviewable on `todayStr` (due today + overdue, matching `task.isReviewableOn(todayStr)`), or cleanly split `overdue` + `dueToday`; `forecast[d]` (`d = 1..6`) = cards with `nextReview.equals(DateUtils.addDays(todayStr, d))`.
   - **12-Week Activity Heatmap (`84` days = `12` columns × `7` Mon–Sun rows aligned to the current week's Sunday/Monday via `DateUtils`):**
     - Maps `reviewedDate -> reviewCount` across the 12-week window, quantizing each cell into 5 intensity levels (`0`: 0 reviews, `1`: 1–2, `2`: 3–5, `3`: 6–10, `4`: `11+` reviews) plus `isFutureDay` flag for days after `todayStr` in the final week column.
   - **Per-Subject Stage Distribution:**
     - Computes `(newCount, learningCount, maturingCount, masteredCount, totalCount, masteryPercent)` per `Subject`, sorted by total cards / creation order, directly feeding the existing `StageDistributionBarView` (`StageDistributionBarView.java:24-156`)!

---

## 4. Custom Canvas Views (Zero External Chart Libraries — Hard Rule 6)

All custom views resolve colors strictly through `?attr/ar*` semantic tokens (`ThemeColors.resolve`), render cleanly in Light & Dark modes, scale typography in `sp`, and set descriptive `contentDescription` + `IMPORTANT_FOR_ACCESSIBILITY_YES`:
1. **`RatingDistributionBarView` (Session Summary):** Compact 6-bar horizontal/vertical distribution strip for ratings `0..5` colored with existing semantic tokens `?attr/arRate0` .. `?attr/arRate5` (`attrs.xml:75-80`).
2. **`DueForecastBarChartView` (Statistics Screen):** 7-column rounded vertical bar chart for `[Today .. +6d]` with JetBrains Mono counts above non-zero bars and short weekday labels below.
3. **`ReviewHeatmapView` (Statistics Screen):** 12-column × 7-row rounded-square contribution grid (`0..4` intensity levels interpolated from `?attr/arSurfaceAlt` to `?attr/arPrimary`, with subtle outline on `todayStr` and accessibility summary `"X active study days and Y reviews in the last 12 weeks"`).
4. **Reused Existing Custom View:** `StageDistributionBarView` (`app/src/main/java/com/hicesse/activerepetition/ui/StageDistributionBarView.java`) for both global deck mastery and per-subject breakdown rows.

---

## 5. Bounded Firestore Reads & Session Cache Architecture

- **Query (`FirestoreRepository.getReviewLogsSince(String startDateStr, boolean forceRefresh, Callback<List<ReviewLog>> cb)`):**
  - Executes `reviewLogCol(uid).whereGreaterThanOrEqualTo("reviewedDate", startDateStr).orderBy("reviewedDate", Query.Direction.ASCENDING).limit(5000).get()` where `startDateStr = DateUtils.addDays(todayStr, -90)` (covers the full 12-week / 84-day heatmap + 30-day retention window with margin).
  - Uses Firestore's built-in single-field ascending index on `reviewedDate` (**zero composite index required**).
- **Per-Session In-Memory Cache (`ReviewLogStatsCache`):**
  - Caches `(uid, startDateStr, fetchedAtMs, List<ReviewLog>)` in memory for the current app session.
  - Invalidated automatically on `submitReview(...)` (or appended in-memory!), on `signOut()`, on account deletion, or when the user taps pull/button refresh on `StatisticsActivity`—so opening Statistics repeatedly costs **0 extra Firestore reads**!

---

## 6. Acceptance Criteria

1. **End-of-Review Summary (`ReviewActivity` / `activity_review.xml`):**
   - Shows cards reviewed count, recall accuracy % (`ratings >= 3`), 0–5 `RatingDistributionBarView`, current streak badge (including today's newly completed session!), and next due date prose, followed by the per-card summary ledger.
2. **Statistics Screen (`StatisticsActivity` — 8th Activity, `exported="false"`):**
   - Reachable from **`HomeFragment`** (dedicated *"Statistics"* pill/button alongside *"Open calendar"* / streak header).
   - Renders Loading, Empty (0 cards / 0 reviews), Offline/Error (with retry), and Content states cleanly in Light & Dark themes, portrait & landscape, and `1.3x` font scale.
   - Displays all 6 required sections: Totals, 30-Day Reviews, 30-Day Retention %, 7-Day Due Forecast (`DueForecastBarChartView`), 12-Week Heatmap (`ReviewHeatmapView`), and Per-Subject Stage Distribution (`StageDistributionBarView`).

---

## 7. Data, Schema, Rules & Security/Privacy Impact

- **Firestore Schema & Rules Impact:** **None.** Reads existing `/users/{uid}/review_log/{logId}`, `/users/{uid}/tasks/{taskId}`, and `/users/{uid}/subjects/{subjectId}`.
- **Security & Privacy:** `StatisticsActivity` is `android:exported="false"` in `AndroidManifest.xml` and automatically protected by `AppLockSessionTracker` (Study Lock gate). All analytics run locally on device.

---

## 8. Test Plan

1. **Pure JVM Unit Tests (`StatsCalculatorTest.java`):**
   - **Empty data:** `0` subjects, `0` cards, `0` review logs -> `0` totals, `hasReviews30d == false`, `0` accuracy, 7 zeroes in forecast, 84 zero-count cells in 12-week heatmap, `0` division-by-zero crashes.
   - **Single card & single review:** `q=3` (`100%` accuracy/retention) vs `q=2` (`0%` accuracy/retention), exact `ratingCounts` bucket.
   - **`Locale.US` & non-Gregorian JVM locale safety:** Runs under `id-ID`, `th-TH-u-ca-buddhist`, and `ar-SA` default locales verifying `YYYY-MM-DD` window boundaries stay strictly Gregorian ASCII.
   - **Day boundaries:** Logs at `today - 29d` (included in 30-day window) vs `today - 30d` (excluded from 30-day window, included in 12-week heatmap) vs `today - 90d` (excluded from 84-day heatmap); forecast boundary `today` vs `today + 6d` vs `today + 7d`.

---

## 9. Rollback Plan

- Developed on `feat/f3-summary-and-statistics`.
- Self-contained `StatsCalculator`, custom views, bounded query + session cache, `StatisticsActivity`, and `ReviewActivity` summary enrichment; clean single-merge revert with zero schema mutations.
