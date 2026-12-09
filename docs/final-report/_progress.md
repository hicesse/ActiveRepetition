# Project Progress Checkpoint

- **Current Phase:** Phase 0 (Preflight and baseline) — **COMPLETED (waiting at Gate A)**
- **Next Phase:** Phase 1 (Audit and design) — **Recommended Planner: Carbon**
- **Repository:** `https://github.com/hicesse/ActiveRepetition`
- **Branch:** `release/2.5.0` (created from `main` at `a3f9e2b`; `main` remains untouched)
- **Date Updated:** `2026-12-09`

## Artifacts Produced in Phase 0

- [`docs/final-report/_baseline.md`](_baseline.md)
- [`docs/final-report/OPEN_QUESTIONS.md`](OPEN_QUESTIONS.md)
- [`docs/final-report/_progress.md`](_progress.md)

## Status Summary

- **Git preflight:** Clean working tree before Phase 0 docs; `release/2.5.0` created from `main` (`a3f9e2b`).
- **Cloudflare Worker baseline (`workers/card00-proxy`):** `npm test` passed (`12/12` tests).
- **Android Gradle baseline:** Blocked in current WSL environment (`./gradlew testDebugUnitTest` and `./gradlew assembleDebug` failed with exit code `1` due to missing JDK 17 / `JAVA_HOME`, missing Android SDK API 34 / `ANDROID_HOME` / `local.properties`, and missing `app/google-services.json`).
- **ADB:** Windows `adb.exe` is operational and reports `0` connected devices.
- **Phase readiness:** Phase 1 (read-only code audit and feature design) does not require Gradle and can begin once Gate A inputs (actual Firestore rules, Worker ownership, F7 decision, AI disclosure rule, and pitch deck in `docs/_inputs/`) are provided. Android build blockers must be resolved before Phase 2 implementation.

## Gate A Status: PENDING USER INPUT

Waiting on user responses for:
1. Actual Firestore security rules pasted from Firebase Console.
2. Cloudflare Worker deployment ownership (`workers/card00-proxy`).
3. F7 decision (`@gmail.com` only vs. any verified Google account).
4. Course policy on disclosing AI tools in the final report.
5. Pitch deck placed in `docs/_inputs/`.
6. Plan for resolving JDK 17, Android SDK API 34, and `app/google-services.json` before Phase 2.
