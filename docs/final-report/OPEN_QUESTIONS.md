# Open Questions

Items awaiting user clarification or input before proceeding cleanly across phases.

## Gate A (Blocking / Required Inputs)

1. **`TODO(user)` — Actual Firestore security rules:**
   Paste verbatim the real Firestore security rules currently deployed in the Firebase Console so Phase 1 can verify every existing and proposed field/collection against them.

2. **`TODO(user)` — Cloudflare Worker owner (`workers/card00-proxy`):**
   Clarify who owns the deployed Cloudflare account for `active-repetition-card00.fhutka3180.workers.dev` and whether you will be able to deploy updated Worker code later (for F4 / F7).

3. **`TODO(user)` — F7 Sign-in policy decision:**
   Decide whether to keep the `@gmail.com`-only restriction from v2.4.0 or allow any verified Google account (including Google Workspace / campus domains).

4. **`TODO(user)` — AI tools disclosure requirement:**
   Confirm whether the Mobile Application Development course (semester 20261) requires disclosing AI coding/writing tools used in the Final Project Report.

5. **`TODO(user)` — Pitch deck in `docs/_inputs/`:**
   Place the pitch deck files into `docs/_inputs/` (directory currently missing) as the source of truth for the client, problem statement, persona, and post-pitch comparison.

6. **`TODO(user)` — Android build environment before Phase 2:**
   Confirm how JDK 17, Android SDK API 34, and `app/google-services.json` (gitignored) will be set up in WSL (or another build workflow) so `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`, and `lint` can execute in Phase 2.
