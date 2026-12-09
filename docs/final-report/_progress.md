# Project Progress Checkpoint

- **Current Phase:** Phase 1 (Audit and design) — **COMPLETED (waiting at Gate B)**
- **Next Phase:** Phase 2 (Implementation) — **Recommended Planner: Neon** *(switch to Carbon for security-sensitive F4/F5/F7 reviews if desired)*
- **Repository:** `https://github.com/hicesse/ActiveRepetition`
- **Branch:** `release/2.5.0` (`main` untouched at `a3f9e2b`)
- **Date Updated:** `2026-12-09`

## Artifacts Produced / Updated in Phase 1

- [`docs/final-report/_evidence.md`](_evidence.md) — Verified codebase & pitch deck audit (`A1` Android/UI, `A2` Data/Backend, `A3` Security/AI/Tests, and 12-slide pitch deck mapping)
- [`docs/final-report/RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) — `v2.4.0 -> v2.5.0` Firestore rules delta + complete ready-to-publish `firestore.rules` for self-managed Firebase Console
- [`docs/final-report/features/F1-card-form-attributes.md`](features/F1-card-form-attributes.md)
- [`docs/final-report/features/F2-search-filter-bulk-undo.md`](features/F2-search-filter-bulk-undo.md)
- [`docs/final-report/features/F3-session-summary-statistics.md`](features/F3-session-summary-statistics.md)
- [`docs/final-report/features/F4-ai-notes-to-cards.md`](features/F4-ai-notes-to-cards.md)
- [`docs/final-report/features/F5-csv-import-export.md`](features/F5-csv-import-export.md)
- [`docs/final-report/features/F6-indonesian-localization.md`](features/F6-indonesian-localization.md)
- [`docs/final-report/features/F7-google-signin-policy.md`](features/F7-google-signin-policy.md)
- [`docs/final-report/OPEN_QUESTIONS.md`](OPEN_QUESTIONS.md)

## Ordered Phase 2 Implementation Backlog

1. **`feat/f1-card-attributes` (F1):** `CardDifficulty` pure domain EF initializer (`Easy=2.70`, `Normal=2.50`, `Hard=2.10`), optional `difficulty` & `starred` on `StudyTask`, always-visible Subject `Spinner` + Difficulty `RadioGroup` + Star `MaterialCheckBox` in `bottom_sheet_task.xml`.
2. **`feat/f2-search-filter-bulk-undo` (F2):** `CardFilterEngine` pure domain search/filter (`All`, `Due`, `Overdue`, `New`, `Starred`), live search + filter chips + long-press multi-select (move to subject / bulk delete) in `SubjectTasksActivity`, and exact-ID + SM-2 state Snackbar **Undo**.
3. **`feat/f3-summary-and-statistics` (F3):** `StatsCalculator` pure domain engine, enriched end-of-review summary (`RatingDistributionBarView`, streak, next due), and `StatisticsActivity` reachable from `HomeFragment` (`DueForecastBarChartView`, 12-week `ReviewHeatmapView`, reused `StageDistributionBarView`, bounded 90-day `review_log` read + session cache).
4. **`feat/f4-ai-notes-cards` (F4):** Pasted-notes flashcard generator (`<= 4,000` chars, `3–15` cards, pre-send privacy notice, draft review/inline-edit/deselect + single `WriteBatch` save, graceful manual fallback) + backward-compatible Worker `generate_notes` mode & EN/ID language matching (`npm test` green, not deployed).
5. **`feat/f5-csv-import-export` (F5):** Pure RFC-4180 `CsvCardCodec` with formula-injection escaping (`=`, `+`, `-`, `@` -> leading `'`), `1 MiB` / `1,000`-row limits, SAF `ACTION_CREATE_DOCUMENT` & `ACTION_OPEN_DOCUMENT` implicit Intents, import validation preview, `<= 450`-op chunked batch writes (plus chunking fix on `deleteSubjectCascade`), and `docs/CSV_FORMAT.md`.
6. **`feat/f7-signin-policy` (F7):** Verified Google account validator (`Locale.US`) with 29-domain disposable/spam denylist across Android sign-in, account-deletion re-auth, and Worker `firebaseAuth.js` (paired with `RULES_CHANGES_NEEDED.md`; implemented before F6 so its new error strings are localized in F6).
7. **`feat/f6-indonesian-localization` (F6):** Externalize all hardcoded XML (`177`) & Java (`315`) UI strings + F1–F5/F7 strings to `values/strings.xml`, full Indonesian `values-in/strings.xml` + `LocalizationParityTest`, Settings language picker via `AppCompatDelegate.setApplicationLocales`, `Locale.US` date math preserved, `1.3x` font-scale layout verification.

## Gate B Status: PENDING USER APPROVAL

Waiting on user approval of:
1. Ordered backlog (`F1 -> F2 -> F3 -> F4 -> F5 -> F7 -> F6`) and technical designs.
2. Risk register & GitHub dual-owner (`hicesse` + `muhammadghiffari`) `UpdatePolicy` plan.
3. F7 disposable-domain denylist policy.
4. Readiness of WSL2 JDK 17 + Android SDK API 34 + `app/google-services.json` before starting Phase 2 builds.
