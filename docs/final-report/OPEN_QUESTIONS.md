# Open Questions & User Action Tracker

Tracks resolved Gate decisions and remaining `TODO(user)` items across phases.

---

## Resolved at Gate A (`2026-12-09`)

1. **Self-Managed Infrastructure Ownership (Firebase + Cloudflare Worker):**
   - *Resolution:* Because the original owner (Fhutka Hiban Dairoby) is no longer active, Muhammad Ghiffari will provision and own a self-managed **Firebase project** (`com.hicesse.activerepetition`) and **Cloudflare Worker** (`card00-proxy`) for `v2.5.0`. Complete ready-to-publish Firestore rules have been drafted in [`RULES_CHANGES_NEEDED.md`](RULES_CHANGES_NEEDED.md).
2. **F7 Sign-In Policy:**
   - *Resolution:* Allow **any verified Google account** (`sign_in_provider == "google.com"` + `email_verified == true`), **excluding disposable / throwaway / spam email domains** (29-domain canonical denylist synchronized across Android client, Cloudflare Worker, and Firestore Security Rules; specified in [`features/F7-google-signin-policy.md`](features/F7-google-signin-policy.md)).
3. **AI Tools Disclosure in Final Report:**
   - *Resolution:* Optional per course rules, approved to include a concise, transparent **"AI-Assisted Development Disclosure"** subsection in `REPORT.md` to strengthen academic rigor.
4. **Pitch Deck Source of Truth:**
   - *Resolution:* Provided at `docs/_inputs/ActiveRepetition_Presentation.pdf.pdf` (12 slides) and audited into [`_evidence.md`](_evidence.md). User also requested an upgraded post-report `v2.5.0` presentation deck (charts, animations, 3D visuals) after Phase 5/6.
5. **GitHub Repository Strategy (`hicesse` vs `muhammadghiffari`):**
   - *Resolution:* User (`muhammadghiffari`) is a collaborator on `hicesse/ActiveRepetition` and also owns `github.com/muhammadghiffari`. All Phase 1–4 commits remain strictly local on `release/2.5.0` / `feat/*` per Hard Rule 4; `UpdatePolicy` can allowlist both `hicesse/ActiveRepetition` and `muhammadghiffari/ActiveRepetition` so releases work seamlessly whether published directly on `hicesse/ActiveRepetition` or on `muhammadghiffari/ActiveRepetition` + PR.

---

## Active `TODO(user)` Items

### Before Phase 2 Execution (`./gradlew testDebugUnitTest assembleDebug lint`)

1. **`TODO(user)` — WSL2 / Android Build Toolchain + `app/google-services.json`:**
   - Install **OpenJDK 17** and **Android SDK Platform 34 (`platforms;android-34`, `build-tools;34.0.0`)** in WSL2 (or confirm permission for the agent to assist with non-destructive SDK/JDK setup), and place the `app/google-services.json` file from Muhammad Ghiffari's new Firebase project into `app/google-services.json` (gitignored).
2. **`TODO(user)` — New Firebase Project ID & Cloudflare Worker URL (when created):**
   - Share the new Firebase `project_id` (for `workers/card00-proxy/wrangler.toml` `FIREBASE_PROJECT_ID`) and new Cloudflare Worker `*.workers.dev` URL (for `app/build.gradle` `CARD00_PROXY_URL` default; can also be overridden dynamically via `app_config/android.ai_proxy_url`).

### Phase 4 & Phase 6 Inputs

3. **`TODO(user)` — Physical Device Manual Testing (`MANUAL_TEST_PLAN.md`) & Screenshots (`S01..Snn`):**
   - Execute manual test cases on a real Android phone using a demo Google account (hiding personal email/phone) and capture screenshots in Phase 4.
4. **`TODO(user)` — External Usability Run (`USABILITY_KIT.md`):**
   - Either run the 15-minute script + SUS questionnaire with real participants and enter real scores, or confirm stating plainly in `REPORT.md` that no external usability study was conducted (team heuristic review only).
5. **`TODO(user)` — Team Member Confirmation (Section 2 Contribution Rules):**
   - Confirm whether any additional member-specific notes exist beyond the pitch roles table and `git shortlog -sne` facts.
6. **`TODO(user)` — Upgraded `v2.5.0` Pitch Deck Format Preference (Post-Phase 6):**
   - Confirm preferred format: Interactive Web Presentation (`HTML + Three.js 3D + Chart.js`), `PPTX`, or both.
