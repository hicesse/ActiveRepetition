# Feature Design Specification — F7: Verified Google Sign-In Policy (Non-Spam Domains)

## 1. User Story

As a **university student or lecturer using an institutional Google Workspace / campus Google account (e.g., `@student.ac.id`, `@edu`, or `@googlemail.com`)**, I want to sign in to Active Repetition with my verified Google account—while disposable/throwaway burner email domains remain blocked—so that I am not locked out if I study on my university account instead of a personal `@gmail.com` address.

---

## 2. Baseline Context & Gate A Decision

- **Baseline (`v2.4.0`):** Sign-in, account-deletion re-authentication, Cloudflare Worker JWT verification, and Firestore rules restrict access strictly to `^[^@\s]+@gmail\.com$` (`GmailValidator.java:13-29`, `AccountDeletionGuard.java:27-28`, `GoogleSignInHelper.java:211,252`, `workers/card00-proxy/src/firebaseAuth.js:4,154-156`).
- **Gate A User Decision:** Allow **any verified Google account** (`sign_in_provider == "google.com"` and `email_verified == true`), **excluding known disposable / throwaway / spam email domains**.
- **Security Rationale for Denylist:** Google allows registering a non-Gmail Google Account backed by an external email inbox once the address passes email-link verification. Blocking disposable/throwaway domains (e.g., `mailinator.com`, `yopmail.com`, `temp-mail.org`, and their subdomains) prevents automated burner-account abuse against Card #00's free-tier AI quota (`40/day` per UID) while admitting all legitimate `@gmail.com`, `@googlemail.com`, university, and enterprise Google Workspace accounts.

---

## 3. Acceptance Criteria

1. **Accepted Accounts:** Any Google Sign-In credential with valid email syntax (`local@domain.tld`, `<= 254` chars, no whitespace, valid TLD labels) whose lowercase (`Locale.US`) domain is **not** in the disposable-domain denylist (nor a subdomain of a denylisted domain) succeeds across:
   - Client sign-in (`GoogleSignInHelper` + `GmailValidator` / `GoogleEmailValidator`).
   - Client account-deletion re-authentication (`GoogleSignInHelper` + `AccountDeletionGuard.isSameAccountEmail`).
   - Cloudflare Worker ID-token verification (`workers/card00-proxy/src/firebaseAuth.js`: `sign_in_provider === "google.com"` + `email_verified === true` + non-disposable email).
   - Proposed Firestore Security Rules (`docs/final-report/RULES_CHANGES_NEEDED.md`).
2. **Rejected Accounts:**
   - Null, empty, whitespace-containing, or syntactically invalid emails (`user@`, `@domain.com`, `user@localhost`, `user@domain..com`, `> 254` chars).
   - Any exact match or subdomain (`*@sub.<blocked>`) of the canonical 29-domain disposable denylist (`mailinator.com`, `yopmail.com`, `guerrillamail.com`, `10minutemail.com`, `temp-mail.org`, `tempmail.com`, `trashmail.com`, `sharklasers.com`, `maildrop.cc`, `getnada.com`, `dispostable.com`, `fakeinbox.com`, `throwawaymail.com`, `mohmal.com`, `burnermail.io`, etc.).
   - On the Worker & Firestore Rules: any token with `sign_in_provider !== "google.com"` or `email_verified !== true`.
3. **Clear Localized User Messaging (EN + ID):** When a disposable domain or unverified/invalid account is rejected on sign-in or Worker auth (`403 email_not_allowed`), the UI displays an accurate, non-misleading message (no longer claiming `@gmail.com`-only).
4. **Locale Safety:** Email normalization uses `Locale.US` (`toLowerCase(Locale.US)`) so Turkish/Azerbaijani dotless-`I` (`MAILINATOR.COM` -> `maılınator.com` under `tr-TR`) cannot bypass the denylist!

---

## 4. Data & Schema Impact

- **Firestore Schema:** **None.** `users/{uid}.email` remains a `string` (`<= 254` chars). Existing `@gmail.com` user documents require zero migration and behave identically.
- **Backward Compatibility:** Every account accepted in `v2.4.0` (`@gmail.com`) continues to be accepted in `v2.5.0`.

---

## 5. Firestore Rules & Worker Impact

- **Firestore Rules (`docs/final-report/RULES_CHANGES_NEEDED.md`):**
  - `isOwner(uid)` replaces `@gmail.com` regex with `sign_in_provider == 'google.com' && email_verified == true && isAllowedEmail(request.auth.token.email)` using the identical 29-domain regex denylist.
  - **Deployment Dependency:** Rules MUST be published to Firebase Console before non-`@gmail.com` accounts are tested on device; otherwise Firebase Auth sign-in succeeds while Firestore reads/writes fail with `PERMISSION_DENIED`.
- **Cloudflare Worker (`workers/card00-proxy/src/firebaseAuth.js`):**
  - Replace `GMAIL_REGEX` check (`403 gmail_only`) with `isAllowedGoogleEmail(payload.email)` (`403 email_domain_blocked` / `invalid_email`), keeping `sign_in_provider === "google.com"` and `email_verified === true`.
  - JSON response shape (`{ reply, cards, meta }` and `{ error: { code, message } }`) remains 100% backward-compatible with APK `v2.4.0`.
  - Per Hard Rule 3, Worker code and `npm test` are updated locally and **never deployed by the agent**.

---

## 6. Security & Privacy Impact

- **Turkish-Locale Denylist Bypass Prevention:** Explicitly tested with `Locale.forLanguageTag("tr-TR")` on uppercase `USER@MAILINATOR.COM` (containing `I`) to guarantee `Locale.US` lowercasing never leaks a blocked domain.
- **Account Deletion Safety (`AccountDeletionGuard`):** `isSameAccountEmail` continues to require exact case-insensitive match between `currentUser.getEmail()` and `reauthEmail` after validation, preventing cross-account deletion.
- **Zero PII Leakage:** Validation happens purely in-memory on device and in transient Worker isolate verification; rejected emails are never logged or persisted.

---

## 7. Test Plan

1. **Android Unit Tests (`GmailValidatorTest` / `GoogleAccountValidatorTest` & `AccountDeletionGuardTest`):**
   - Accepts `@gmail.com`, `@googlemail.com`, university domains (`student@kampus.ac.id`, `alice@cs.stanford.edu`), corporate Google Workspace domains, plus-addressing, and dotted local parts.
   - Rejects all representative disposable domains (`user@mailinator.com`, `user@sub.mailinator.com`, `user@yopmail.com`, `user@10minutemail.com`, `user@temp-mail.org`, `user@guerrillamail.com`).
   - Rejects lookalike bypass attempts under `tr-TR` locale (`USER@MAILINATOR.COM`), internal spaces, missing TLD, double `@`, `> 254` length, `null`/blank.
   - `AccountDeletionGuardTest` verifies matching Workspace emails pass re-auth guard while mismatched or disposable emails fail.
2. **Cloudflare Worker Unit Tests (`workers/card00-proxy/test/worker.test.js`):**
   - Verified `google.com` tokens for `@gmail.com` and `@student.university.ac.id` return `200`.
   - Verified `google.com` token for `@mailinator.com` or `@sub.yopmail.com` returns `403`.
   - Unverified email (`email_verified: false`) and `password` provider tokens still return `403`.

---

## 8. Rollback Plan

- Feature lives on isolated branch `feat/f7-signin-policy` before merging to `release/2.5.0`.
- If the operator decides to revert to `@gmail.com`-only before release, reverting the single merge commit restores `GmailValidator`, `AccountDeletionGuard`, and `firebaseAuth.js` cleanly with zero Firestore data impact.
