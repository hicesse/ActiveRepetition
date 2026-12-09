# Firestore Security Rules & Changes Needed (`v2.5.0`)

## 1. Provenance & Ownership Context

- **Baseline (`v2.4.0`, commit `a3f9e2b`):** `firestore.rules` was not tracked in git. Based on verified codebase evidence (`workers/card00-proxy/src/firebaseAuth.js:146-156`, `workers/card00-proxy/README.md:8`, `app/src/main/java/com/hicesse/activerepetition/data/FirestoreRepository.java:35-37,73-87`, `app/src/main/java/com/hicesse/activerepetition/update/AppUpdateChecker.java:30-39,65-68`, and Pitch Deck Slide 08), the `v2.4.0` deployment enforced:
  1. `request.auth != null` with `sign_in_provider == 'google.com'`, `email_verified == true`, and `@gmail.com`-only email matching.
  2. Strict path ownership `request.auth.uid == uid` on `/users/{uid}` and its subcollections (`subjects`, `tasks`, `review_log` — no document carries a `userId` field).
  3. Append-only immutability (`allow update: if false`) on `/users/{uid}/review_log/{logId}`, while allowing owner `delete` so re-authenticated account deletion (`FirestoreRepository.java:552-576`) can wipe all user subcollections before deleting the Firebase Auth user.
  4. Public read-only access (`allow get: if true; allow write: if false;`) on `/app_config/android` because `LoginActivity.onStart()` (`LoginActivity.java:88`) runs `AppUpdateChecker` prior to sign-in.
- **`v2.5.0` Self-Managed Deployment Decision (Gate A):** Because the original Firebase project owner (Fhutka Hiban Dairoby) is no longer active, `v2.5.0` will be deployed to a self-managed Firebase project owned by Muhammad Ghiffari (`com.hicesse.activerepetition`). Below are:
  1. The exact delta between `v2.4.0` rules requirements and `v2.5.0` (`F1`–`F7`).
  2. The complete, production-ready `firestore.rules` file to paste and publish in the Firebase Console.

---

## 2. Summary of Rules Changes Needed (`v2.4.0` -> `v2.5.0`)

| Feature | Collection / Rule Target | Change Required vs. `v2.4.0` | Backward Compatibility with `v2.4.0` Data & APK |
| :--- | :--- | :--- | :--- |
| **F1** (Card attributes) | `/users/{uid}/tasks/{taskId}` | Add optional fields `'difficulty'` (`null` or `'easy' \| 'normal' \| 'hard'`) and `'starred'` (`null` or `bool`) to allowed keys on `create` and `update`. | **100% compatible:** Both fields are optional (`!('difficulty' in data) \|\| ...`). Existing `v2.4.0` task documents without these fields continue to read, update (`submitReview`), and delete cleanly. |
| **F2** (Search, filter, bulk actions, undo) | `/users/{uid}/tasks/{taskId}` | Ensure `allow create` permits non-null `lastReviewedDate` (`YYYY-MM-DD`) and arbitrary valid SM-2 state (`easeFactor >= 1.3`, `intervalDays >= 1`, `repetitions >= 0`), because **Undo** restores deleted cards with their original document ID and SM-2 history via `.set(task)` (`create`). | **100% compatible:** New unreviewed cards (`lastReviewedDate == null`) remain valid. |
| **F3** (Session summary & Statistics) | `/users/{uid}/review_log/{logId}` | No rule change required (`allow read: if isOwner(uid)` already covers bounded `whereGreaterThanOrEqualTo("reviewedDate", cutoff)` queries on Firestore's built-in single-field index). | **100% compatible.** |
| **F4** (AI notes-to-cards) | `/users/{uid}/tasks/{taskId}`, `/users/{uid}/subjects/{subjectId}` | No schema expansion beyond F1; batch creation of 3–15 draft cards uses standard `WriteBatch` `create` operations. | **100% compatible.** |
| **F5** (CSV import/export) | `/users/{uid}/tasks/{taskId}`, `/users/{uid}/subjects/{subjectId}` | Batch imports (`<= 450` ops per `WriteBatch`) create `subjects` and `tasks` (including optional SM-2 state and F1 `difficulty`/`starred`). Covered by `subjects` and `tasks` `allow create`. | **100% compatible.** |
| **F6** (Indonesian localization) | None | Client-only UI localization (`AppCompatDelegate.setApplicationLocales`); dates remain `Locale.US` `YYYY-MM-DD`. | **100% compatible.** |
| **F7** (Verified Google accounts + spam denylist) | Global helper `isAllowedGoogleAccount()` | Replace `@gmail.com`-only regex with verified Google OAuth check (`sign_in_provider == 'google.com'`, `email_verified == true`, valid email format) **plus** exact/subdomain denylist blocking 29 disposable/throwaway email domains (matching Android client & Cloudflare Worker). | **100% compatible:** Every previously valid `@gmail.com` user continues to pass. *(Note: must be published together with Worker update before testing non-`@gmail.com` accounts.)* |

---

## 3. Proposed Complete `firestore.rules` (Publish in Firebase Console)

```javascript
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    // -------------------------------------------------------------------------
    // Authentication & Anti-Spam Account Policy (v2.5.0 F7)
    // Requires Google OAuth ("google.com") + verified email + non-disposable domain.
    // Note: Google permits creating non-Gmail Google Accounts with external inboxes
    // after email link verification; the denylist blocks throwaway/burner domains
    // (both exact domain and subdomains) in lockstep with Android & Worker checks.
    // -------------------------------------------------------------------------
    function isAllowedEmail(email) {
      return email is string
        && email.size() >= 5
        && email.size() <= 254
        && email.lower().matches('^[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+$')
        && !email.lower().matches(
          '^.+@([a-z0-9-]+\\.)*(10minutemail\\.com|10minutemail\\.net|burnermail\\.io|discard\\.email|dispostable\\.com|fakeinbox\\.com|getairmail\\.com|getnada\\.com|guerrillamail\\.com|guerrillamail\\.net|guerrillamail\\.org|harakirimail\\.com|maildrop\\.cc|mailesia\\.com|mailinator\\.com|mailnesia\\.com|mohmal\\.com|mytemp\\.email|sharklasers\\.com|spam4\\.me|temp-mail\\.io|temp-mail\\.org|tempmail\\.com|tempmailo\\.com|throwawaymail\\.com|trashmail\\.com|yopmail\\.com|yopmail\\.fr|yopmail\\.net)$'
        );
    }

    function isOwner(uid) {
      return request.auth != null
        && request.auth.uid == uid
        && request.auth.token.firebase.sign_in_provider == 'google.com'
        && request.auth.token.email_verified == true
        && isAllowedEmail(request.auth.token.email);
    }

    function isIsoDate(val) {
      return val is string && val.matches('^\\d{4}-\\d{2}-\\d{2}$');
    }

    function isNullableStringMax(val, maxLen) {
      return val == null || (val is string && val.size() <= maxLen);
    }

    // -------------------------------------------------------------------------
    // Global Read-Only App Config & Update Gate (/app_config/android)
    // Must allow unauthenticated `get` because LoginActivity.onStart() checks
    // minimum supported version before sign-in. Writes are Console/Admin-only.
    // -------------------------------------------------------------------------
    match /app_config/android {
      allow get: if true;
      allow list: if false;
      allow write: if false;
    }

    // -------------------------------------------------------------------------
    // Per-User Isolated Data Tree (/users/{uid}/...)
    // -------------------------------------------------------------------------
    match /users/{uid} {
      allow get, delete: if isOwner(uid);
      allow list: if false;

      // Both createUserProfile ({email, displayName, createdAt}) and
      // updateDisplayName ({displayName}) use SetOptions.merge().
      allow create, update: if isOwner(uid)
        && request.resource.data.keys().hasOnly(['email', 'displayName', 'createdAt'])
        && (!('email' in request.resource.data)
            || (request.resource.data.email is string && request.resource.data.email.size() <= 254))
        && (!('displayName' in request.resource.data)
            || isNullableStringMax(request.resource.data.displayName, 120))
        && (!('createdAt' in request.resource.data)
            || request.resource.data.createdAt is int);

      // Subjects (/users/{uid}/subjects/{subjectId})
      match /subjects/{subjectId} {
        allow read, delete: if isOwner(uid);

        allow create: if isOwner(uid)
          && validSubjectData(request.resource.data, subjectId);

        allow update: if isOwner(uid)
          && validSubjectData(request.resource.data, subjectId)
          && request.resource.data.createdAt == resource.data.createdAt;
      }

      // Flashcards / Study Tasks (/users/{uid}/tasks/{taskId})
      // Supports v2.4.0 fields + optional v2.5.0 F1 fields (`difficulty`, `starred`),
      // plus F2 Undo & F5 CSV import (preserving `lastReviewedDate` and SM-2 state).
      match /tasks/{taskId} {
        allow read, delete: if isOwner(uid);

        allow create: if isOwner(uid)
          && validTaskData(request.resource.data, taskId);

        allow update: if isOwner(uid)
          && validTaskData(request.resource.data, taskId)
          && request.resource.data.createdAt == resource.data.createdAt;
      }

      // Append-Only Review History (/users/{uid}/review_log/{logId})
      // Immutable after creation (`update: if false`), but owner `delete` is
      // permitted for re-authenticated Account Deletion cleanup.
      match /review_log/{logId} {
        allow read, delete: if isOwner(uid);
        allow update: if false;

        allow create: if isOwner(uid)
          && validReviewLogData(request.resource.data, logId);
      }
    }

    function validSubjectData(data, subjectId) {
      return data.keys().hasOnly(['id', 'title', 'description', 'color', 'createdAt'])
        && (!('id' in data) || data.id == null || data.id == subjectId)
        && data.title is string && data.title.size() > 0 && data.title.size() <= 120
        && (!('description' in data) || isNullableStringMax(data.description, 500))
        && data.color is string && data.color.matches('^#[0-9A-Fa-f]{6}$')
        && data.createdAt is int;
    }

    function validTaskData(data, taskId) {
      return data.keys().hasOnly([
          'id', 'subjectId', 'title', 'notes', 'nextReview',
          'easeFactor', 'intervalDays', 'repetitions',
          'lastReviewedDate', 'createdAt',
          'difficulty', 'starred'
        ])
        && (!('id' in data) || data.id == null || data.id == taskId)
        && data.subjectId is string && data.subjectId.size() > 0 && data.subjectId.size() <= 128
        && data.title is string && data.title.size() > 0 && data.title.size() <= 500
        && (!('notes' in data) || isNullableStringMax(data.notes, 5000))
        && isIsoDate(data.nextReview)
        && data.easeFactor is number && data.easeFactor >= 1.3 && data.easeFactor <= 10.0
        && data.intervalDays is int && data.intervalDays >= 1
        && data.repetitions is int && data.repetitions >= 0
        && (!('lastReviewedDate' in data) || data.lastReviewedDate == null || isIsoDate(data.lastReviewedDate))
        && data.createdAt is int
        && (!('difficulty' in data) || data.difficulty == null || data.difficulty in ['easy', 'normal', 'hard'])
        && (!('starred' in data) || data.starred == null || data.starred is bool);
    }

    function validReviewLogData(data, logId) {
      return data.keys().hasOnly([
          'id', 'taskId', 'taskTitle', 'subjectId',
          'reviewedDate', 'reviewedAt', 'quality',
          'easeFactor', 'intervalDays', 'nextReview'
        ])
        && (!('id' in data) || data.id == null || data.id == logId)
        && data.taskId is string && data.taskId.size() > 0 && data.taskId.size() <= 128
        && (!('taskTitle' in data) || isNullableStringMax(data.taskTitle, 500))
        && data.subjectId is string && data.subjectId.size() > 0 && data.subjectId.size() <= 128
        && isIsoDate(data.reviewedDate)
        && data.reviewedAt is int
        && data.quality is int && data.quality >= 0 && data.quality <= 5
        && data.easeFactor is number && data.easeFactor >= 1.3 && data.easeFactor <= 10.0
        && data.intervalDays is int && data.intervalDays >= 1
        && isIsoDate(data.nextReview);
    }
  }
}
```

---

## 4. Operator Publish Checklist (Muhammad Ghiffari)

1. In Firebase Console -> **Firestore Database -> Rules**, paste the `firestore.rules` block above and click **Publish**.
2. *(Optional but recommended)* In **Firestore Database -> Data**, create collection `app_config`, document ID `android`, with fields:
   - `min_version_code` (`number`): `7` (allows `v2.4.0` and `v2.5.0`)
   - `latest_version_code` (`number`): `8`
   - `latest_version_name` (`string`): `"2.5.0"`
   - `update_url` (`string`): `"https://github.com/hicesse/ActiveRepetition/releases/latest"` (or fork URL once finalized)
   - `update_message` (`string`): `"Active Repetition v2.5.0 adds statistics, search & bulk actions, CSV import/export, Indonesian language, and notes-to-cards AI generation."`
   - `ai_enabled` (`boolean`): `true`
   - `ai_proxy_url` (`string`): `"https://active-repetition-card00.<your-subdomain>.workers.dev"`
