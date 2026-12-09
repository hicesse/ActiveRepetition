# Open Questions & User Action Tracker

Tracks resolved Gate decisions and remaining `TODO(user)` items across phases.

---

## Resolved at Gate A (`2026-12-09`)

1. **Self-Managed Infrastructure Ownership (Firebase + Cloudflare Worker):**
   - *Resolution:* Because the original owner (Fhutka Hiban Dairoby) is no longer active, Muhammad Ghiffari provisioned and owns the self-managed **Firebase project** (`activerepetition`, `com.hicesse.activerepetition`) and **Cloudflare Worker** (`active-repetition-card00`) for `v2.5.0`. Complete Firestore rules are maintained in [`RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md) and [`../firestore.rules`](../firestore.rules).
2. **F7 Sign-In Policy:**
   - *Resolution:* Allow **any verified Google account** (`sign_in_provider == "google.com"` + `email_verified == true`), **excluding disposable / throwaway / spam email domains** (29-domain canonical denylist synchronized across Android client, Cloudflare Worker, and Firestore Security Rules).
3. **AI Tools Disclosure in Final Report:**
   - *Resolution:* Approved to include a concise, transparent **"AI-Assisted Development Disclosure"** subsection (`Section 9.3`) in [`REPORT.md`](REPORT.md).
4. **Pitch Deck Source of Truth & Format:**
   - *Resolution:* Baseline pitch audited from `docs/_inputs/ActiveRepetition_Presentation.pdf.pdf` (12 slides). User requested an interactive web pitch deck (`pitch-deck-v2.5.0.html`, created) plus a clean, professional `.pptx` deck (one key point per slide, clear charts & diagrams) once all code and audit phases are complete.
5. **GitHub Repository Strategy (`hicesse` vs `muhammadghiffari`):**
   - *Resolution:* All commits remain local on `release/2.5.0` until explicit user approval to push/tag/PR; `UpdatePolicy` validates official GitHub Releases HTTPS URLs.

---

## Resolved During Phase 2–7 Execution (`2026-12-09` – `2026-12-10`)

6. **Modernized Android Toolchain & Live Firebase/Worker Wiring:**
   - *Resolution:* Upgraded project to `Gradle 9.1.0`, `AGP 9.0.1`, `compileSdk 36`, `targetSdk 36`, `google-services 4.6.0`, `Firebase BoM 35.2.0` on JDK 17. Connected local `app/google-services.json` (`project_id: activerepetition`, gitignored) and deployed `workers/card00-proxy` to `https://active-repetition-card00.activerepetition.workers.dev` (Version ID `325a7a35-7aec-4440-8551-4c46efc1a462`, `18/18` Worker tests passing).
7. **Stretch Features `S1`–`S5` under Strict `$0` Free-Tier Architecture:**
   - *Resolution:* Completed `S1` (`.pdf`/`.pptx`/`.docx`/`.md`/`.txt` import), `S2` (multimodal photo/scanned-PDF card drafting), `S3` (on-device TTS), `S4` (private on-device card illustrations, zero Firebase Storage), and `S5` (zero-read due-cards Home Widget), verified with `130/130` Android unit tests (`23` suites) and `0` Lint errors.

---

## Active `TODO(user)` Items Before Final Course Submission

1. **`TODO(user)` — Verify Published Firestore Rules in Firebase Console (`S24`):**
   - Confirm [`docs/firestore.rules`](../firestore.rules) (matching [`RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md)) is published in Firebase Console (`activerepetition` -> `Firestore Database -> Rules`) and capture screenshot `S24`.
2. **`TODO(user)` — Remaining Console/Repo Screenshots (`S23`–`S26`) & Manual Test Log (`MANUAL_TEST_PLAN.md`):**
   - Device screenshots `S01`–`S22` (`22/26`) are **CAPTURED** on `Infinix_X6815B` (`docs/_inputs/screenshots/S01.png`–`S22.png`). Still needed: record `TC-01`–`TC-34` results in [`MANUAL_TEST_PLAN.md`](MANUAL_TEST_PLAN.md) and capture `S23`–`S26` (`Firebase Console`, `GitHub Release`, `Terminal`) per [`SCREENSHOTS.md`](SCREENSHOTS.md).
3. **`TODO(user)` — External Usability Run (`USABILITY_KIT.md`):**
   - Either run the 15-minute task script + Brooke (1996) SUS questionnaire with `3–5` participants and enter real scores, or keep the plain statement in [`REPORT.md`](REPORT.md) that no external participant study was conducted (Internal Team Heuristic Review only).
4. **`TODO(user)` — Team Member Confirmation (Section 2 Contribution Rules):**
   - Confirm whether any additional member-specific notes exist beyond the pitch roles table and `git shortlog -sne` facts (`REPORT.md` Section `9.2`).
5. **Remote Branch Pushed (`release/2.5.0`) / Pending Tag (`v2.5.0`, `S25`):**
   - `release/2.5.0` pushed to `origin`; creating git tag `v2.5.0` and uploading `ActiveRepetition-v2.5.0.apk` (`SHA-256: adb4a9e51c9f4d4c419cd9a3322f1b98a7d92f2cdfedf5e00c4d5061f029367a`) to GitHub Releases remain `TODO(user)` (`S25`).
