# Feature Design Specification — F5: CSV Import & Export (SAF Implicit Intents)

## 1. User Story

As a **student who prepares flashcards in spreadsheets, backs up decks before exams, or shares course decks with classmates**, I want to **export** a single subject or all subjects to a standard RFC-4180 `.csv` file and **import** `.csv` files via the Android system file picker with a validation preview before saving—protected against spreadsheet formula injection and oversized files.

---

## 2. Baseline Context (`v2.4.0`)

- Pitch Deck Slide 12 explicitly promised **`Deck Import: CSV`** on the Future Roadmap.
- Currently the app has only 1 implicit Intent (`Intent.ACTION_VIEW` for GitHub release updates in `AppUpdateChecker.java:209`). Adding Storage Access Framework (`Intent.ACTION_CREATE_DOCUMENT` and `Intent.ACTION_OPEN_DOCUMENT` with `CATEGORY_OPENABLE`) strengthens **Requirement 1 (Intent & Activity Implementation)** with two real-world OS document-provider implicit Intents requiring **zero storage permissions**!
- `FirestoreRepository` has no multi-card batch import method yet (`DELETE_BATCH_LIMIT = 450` is already established in `FirestoreRepository.java:51` and `AccountDeletionGuard.java:15`).

---

## 3. CSV Specification (`docs/CSV_FORMAT.md` & `domain/CsvCardCodec.java`)

- **Standard:** Strict **RFC-4180** (`UTF-8`, optional UTF-8 BOM `\uFEFF` tolerated on import; `\r\n` record endings on export; `\r\n`, `\n`, and `\r` accepted on import; double-quote escaping `""` for fields containing commas, quotes, or embedded multiline notes).
- **Canonical Columns (Header Row Required on Export; Case-Insensitive Header Matching on Import):**
  1. `subject` *(required; max 60 chars; defaults to chosen target subject if importing into a fixed subject and column is omitted)*
  2. `title` *(required; front prompt, 1..500 chars)*
  3. `notes` *(optional; back answer/explanation, 0..5,000 chars)*
  4. `difficulty` *(optional; `easy` | `normal` | `hard`, defaults to `normal`)*
  5. `starred` *(optional; `true` | `false` | `1` | `0` | `yes` | `no`, defaults to `false`)*
  6. `next_review` *(optional; `YYYY-MM-DD` validated via `DateUtils.isValidDate`, defaults to `tomorrow`)*
  7. `ease_factor` *(optional; `[1.30..10.0]`, defaults to `CardDifficulty.initialEaseFactor(difficulty)`)*
  8. `interval_days` *(optional; integer `>= 1`, defaults to `1`)*
  9. `repetitions` *(optional; integer `>= 0`, defaults to `0`)*
  10. `last_reviewed_date` *(optional; `YYYY-MM-DD` or empty)*
- **Minimal 2-or-3-column friendly import:** Spreadsheets containing just `title,notes` (when importing into a specific subject) or `subject,title,notes` are **fully supported** so students can author simple CSVs in Excel / Google Sheets without typing SM-2 columns!

---

## 4. CSV Formula-Injection Protection & Hard Safety Limits

1. **Formula-Injection Sanitization on Export (`CsvCardCodec.sanitizeForSpreadsheetExport`):**
   - Any exported string cell (`subject`, `title`, `notes`) whose raw value (or value after leading control characters `\t`, `\r`, `\n`) starts with **`=`**, **`+`**, **`-`**, or **`@`** (OWASP CSV Injection vectors that trigger DDE / formula execution in Excel, LibreOffice Calc, and Google Sheets) is prefixed with a leading single quote (`'`) on export (e.g., `=SUM(A1)` -> `'=SUM(A1)`).
   - Numeric/ISO-date columns (`ease_factor`, `interval_days`, `repetitions`, `next_review`) are formatted strictly as validated numbers / `YYYY-MM-DD` strings and never begin with formula characters.
   - Documented clearly in `docs/CSV_FORMAT.md` (and optional reversible strip of `'=`, `'+`, `'-`, `'@` only when documented/safe, or kept clean).
2. **Import Resource & Abuse Limits:**
   - **Max file size:** **`1,048,576` bytes (`1 MiB`)** enforced while streaming from `ContentResolver.openInputStream(uri)` (rejects multi-MB binary/zip bombs immediately without `OutOfMemoryError`).
   - **Max data rows per import:** **`1,000` rows** (rejects or caps excess with clear validation warning).
   - **Chunked Firestore Batch Writes:** Commits in chunks of **`<= 450` operations per `WriteBatch`** (strictly below Firestore's hard `500`-operation batch limit), including auto-creating any missing `Subject` documents first (reusing case-insensitive matching existing subjects to prevent duplicate subjects!).

---

## 5. Acceptance Criteria

1. **Entry Points:**
   - **Settings (`SettingsFragment` -> Data & Backup section):** *Export all cards (CSV)* and *Import cards from CSV*.
   - **Subject Cards (`SubjectTasksActivity` overflow/header action):** *Export this subject (CSV)* and *Import CSV into subject*.
2. **Implicit SAF Intents:**
   - **Export:** Launches `Intent(Intent.ACTION_CREATE_DOCUMENT)` with `addCategory(Intent.CATEGORY_OPENABLE)`, `type = "text/csv"`, and `Intent.EXTRA_TITLE = "active-repetition-<slug>-<YYYY-MM-DD>.csv"` via `ActivityResultContracts.StartActivityForResult`.
   - **Import:** Launches `Intent(Intent.ACTION_OPEN_DOCUMENT)` with `addCategory(Intent.CATEGORY_OPENABLE)`, `type = "text/*"` + `EXTRA_MIME_TYPES = {"text/csv", "text/comma-separated-values", "application/csv", "text/plain"}` (ensuring Android file managers on Samsung/Xiaomi/Pixel enable `.csv` selection reliably!).
3. **Import Preview & Validation Sheet/Dialog:**
   - Before writing a single byte to Firestore, displays:
     - Valid cards count, target subject(s) (highlighting any new subjects to be created), sample of first 3–5 parsed cards, and exact count + line numbers/reasons of skipped/invalid rows (e.g., *"Row 14: missing title"*).
   - User must explicitly tap **"Import X cards"** to commit.
4. **Documentation:** Complete user- and grader-friendly `docs/CSV_FORMAT.md` with column table, minimal & full examples, UTF-8/Excel notes, and formula-injection protection explanation.

---

## 6. Data & Schema Impact

- No new Firestore collections or fields beyond `Subject` and `StudyTask` (including F1's optional `difficulty` and `starred`).
- Also upgrades `FirestoreRepository.deleteSubjectCascade` (`FirestoreRepository.java:238-256`) to chunk deletes in `<= 450`-operation batches so deleting an imported subject with `>= 500` cards never hits Firestore's 500-op `WriteBatch` limit!

---

## 7. Firestore Rules Impact

- Covered by `/users/{uid}/subjects/{subjectId}` and `/users/{uid}/tasks/{taskId}` `allow create` in [`docs/final-report/RULES_CHANGES_NEEDED.md`](../RULES_CHANGES_NEEDED.md) (which permits valid imported `lastReviewedDate`, `easeFactor >= 1.3`, `intervalDays >= 1`, `repetitions >= 0`, `difficulty`, and `starred`).

---

## 8. Security & Privacy Impact

- **Zero Storage Permissions:** Uses Android SAF (`ContentResolver.openInputStream` / `openOutputStream`) with temporary one-shot URI grants—no `READ_EXTERNAL_STORAGE` or `WRITE_EXTERNAL_STORAGE` added to `AndroidManifest.xml`, and no persistent `takePersistableUriPermission` retained.
- **CSV Formula Injection Mitigated:** All user-controlled text cells starting with `=`, `+`, `-`, `@` (or preceded by tab/CR/LF) are neutralized on export.
- **Memory & DoS Safety:** Bounded `1 MiB` byte-stream reader and `1,000`-row cap prevent OOM crashes from malformed/binary files; binary NUL-byte detection rejects non-text files cleanly.

---

## 9. Test Plan

1. **Pure JVM Unit Tests (`CsvCardCodecTest.java`):**
   - RFC-4180 round-trip with embedded commas, escaped quotes (`""`), multiline `\n` and `\r\n` inside `notes`, and leading UTF-8 BOM (`\uFEFF`).
   - Minimal 2-column (`title,notes`) and 3-column (`subject,title,notes`) imports vs full 10-column SM-2 exports.
   - Malformed rows: unclosed quotes, empty lines, missing `title`, invalid `next_review` date (falls back safely or flags warning), out-of-range `ease_factor < 1.3` clamped/validated, row limit `> 1000`, byte limit `> 1 MiB`, binary NUL byte rejection.
   - **Formula-injection tests:** cells starting with `=CMD|...`, `+1+1`, `-2+3`, `@SUM(A1)`, `\t=1+1`, `\n@A1` are all escaped with leading `'` on export, while normal text (`What is O(n log n)?`, `C++ pointers`, `e-mail`) is left untouched!
   - Batch chunking helper splits `1,000` operations into `[450, 450, 100]` chunks.

---

## 10. Rollback Plan

- Developed on `feat/f5-csv-import-export`.
- Purely additive UI actions, domain codec, chunked repository batch helper, and `docs/CSV_FORMAT.md`; reverting the merge commit leaves all existing cards and subjects intact.
