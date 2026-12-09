# Phase 0 Baseline Report

## 1. Baseline Metadata

- **Repository:** `https://github.com/hicesse/ActiveRepetition`
- **Baseline Version:** `2.4.0` (`versionCode 7`, per `app/build.gradle`)
- **Base Commit (`main`):** `a3f9e2b`
- **Working Branch:** `release/2.5.0` (branched from `main` at `a3f9e2b`)
- **Date Recorded:** `2026-12-09`
- **Environment:** WSL2 Linux (`Linux MUHAMMADGHIFFARI 6.6.87.2-microsoft-standard-WSL2`), workspace `/mnt/c/ActiveRepetition`

---

## 2. Git Preflight

- **`git status --short` (before Phase 0 docs):** clean (empty)
- **`git branch --show-current`:** `release/2.5.0`
- **`git rev-parse --short HEAD`:** `a3f9e2b`
- **Commit date range:** `2026-11-26` to `2026-12-03`
- **`git shortlog -sne`:**

```text
    51	hicesse <fhutka3180@gmail.com>
     1	Cocoa <fhutka3180@gmail.com>
```

---

## 3. Environment & Tooling Inventory

| Tool / File | Status | Observed Details |
| :--- | :--- | :--- |
| `agy` CLI | Available | `1.5.27` |
| `node` / `npm` | Available | `v22.23.5` / `12.2.0` |
| `app/google-services.json` | **MISSING** | Checked via `test -f` only (gitignored; required by `com.google.gms.google-services` in `app/build.gradle`) |
| `local.properties` | **MISSING** | Checked via `test -f` |
| `docs/_inputs/` | **MISSING** | Checked via `test -d` |
| JDK 17 (WSL Linux) | **MISSING** | `java` command not found; `JAVA_HOME` unset. Windows paths inspected contain Android Studio JBR `25.0.4` (`/mnt/c/Program Files/Android/Android Studio/jbr`), `jdk-25`, and `jre1.8.0_51` — none is JDK 17 (required by `app/build.gradle` `JavaVersion.VERSION_17` and Gradle 8.4 / AGP 8.2.2) |
| Android SDK (WSL Linux) | **MISSING** | `ANDROID_HOME` and `ANDROID_SDK_ROOT` unset. Windows SDK (`/mnt/c/Users/Lenovo/AppData/Local/Android/Sdk`) contains `platforms/android-37.0` and `build-tools/36.0.0` (missing API 34 required by `compileSdk 34` in `app/build.gradle`) |
| ADB | Windows `adb.exe` only | Linux `adb` missing; `/mnt/c/Users/Lenovo/AppData/Local/Android/Sdk/platform-tools/adb.exe devices` runs and reports `0` devices attached (`List of devices attached` empty) |
| `pandoc` | **MISSING** | Not installed (relevant for optional Phase 7 `.docx` export) |

---

## 4. Android Baseline Results (Real Command Output)

### `./gradlew testDebugUnitTest`

- **Result:** **FAIL / CANNOT RUN** (exit code `1`)
- **Test counts per suite:** **NOT EXECUTED** (`0` executed due to missing JDK/SDK build environment)
- **Output:**

```text
ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation.
```

### `./gradlew assembleDebug`

- **Result:** **FAIL / CANNOT RUN** (exit code `1`)
- **Warnings count:** **N/A** (build could not start)
- **Output:**

```text
ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation.
```

### Static Test Inventory & Baseline Documentation Note (Not Test Execution)

- **Unit test files present (`app/src/test/java/com/hicesse/activerepetition/`):** 11 JUnit 4 files:
  1. `AccountDeletionGuardTest.java`
  2. `ArchivistBubbleCatalogTest.java`
  3. `ArchivistConfigAndApiTest.java`
  4. `ChatCachePolicyTest.java`
  5. `GmailValidatorTest.java`
  6. `HomeDailyProgressTest.java`
  7. `LocaleCalendarTest.java`
  8. `Sm2AlgorithmTest.java`
  9. `StreakCalculatorTest.java`
  10. `StudyLockPolicyTest.java`
  11. `UpdatePolicyTest.java`
- **Instrumented test files present (`app/src/androidTest/`):** 0 files.
- **Documentation inconsistency observed on `main` (`README.md`):** Line 110 states `68 tests across 11 JUnit 4 suites`, whereas line 127 states `53 unit tests across 8 suites`. This will be reconciled against real `./gradlew testDebugUnitTest` output once the Android build environment is available.

---

## 5. Cloudflare Worker Baseline Results (Real Command Output)

- **Command:** `(cd workers/card00-proxy && npm test)` (runs `node --test test/*.test.js`)
- **Result:** **PASS** (exit code `0`)
- **Summary:** `12` tests, `12` passed, `0` failed, `0` skipped, `duration_ms 978.937527`

```text
npm notice run active-repetition-card00-proxy@1.0.0 test
npm notice run node --test test/*.test.js
✔ Firebase ID Token verifier accepts valid Google @gmail.com token and rejects invalid ones (212.068984ms)
✔ parseChatRequest and buildGeminiRequestBody enforce strict token budgets (1.452638ms)
✔ normalizeArchivistOutput caps cards to 6 and handles code-fenced JSON (0.454876ms)
✔ Rate limiter enforces per-minute and per-day limits and resets next UTC day (0.785701ms)
✔ Worker end-to-end: /health, auth check, kill switch, Gemini header key, and 429 fallback (200.823059ms)
✔ sanitizeApiKey strips accidental quotes and whitespace (0.413676ms)
✔ rankDiscoveredModels filters non-text models and prefers flash-lite then flash (1.674176ms)
✔ Worker auto-discovers live model when GEMINI_MODEL is auto (66.832993ms)
✔ Worker supports OpenAI-compatible primary and retries without response_format on HTTP 400 (91.370381ms)
Card00 primary provider failed, trying fallback provider {
  primaryProvider: 'gemini',
  fallbackProvider: 'openai-compatible',
  reason: 'upstream_rate_limited'
}
✔ Worker auto-fails over from Gemini primary (429) to OpenAI-compatible fallback (42.96742ms)
✔ Pre-LLM guardrail blocks jailbreaks and coding requests while allowing CS flashcards (1.052004ms)
✔ Worker Pre-LLM gate blocks jailbreak with 0 upstream AI calls, filters poisoned history, and guards output (49.896427ms)
ℹ tests 12
ℹ suites 0
ℹ pass 12
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ todo 0
ℹ duration_ms 978.937527
```

---

## 6. Build Environment Blockers (Required Before Phase 2)

1. **Install Linux OpenJDK 17 in WSL** and configure `JAVA_HOME` (required by Gradle 8.4 / AGP 8.2.2 and `JavaVersion.VERSION_17`).
2. **Install Android SDK in WSL** (including `platforms;android-34` and compatible `build-tools` for `compileSdk 34`) and set `ANDROID_HOME` (or `sdk.dir` in `local.properties`).
3. **Provide `app/google-services.json`** from Firebase Console in `app/google-services.json` (gitignored, never committed).
