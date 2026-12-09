# Active Repetition — CSV Import & Export Format (`v2.5.0`)

Active Repetition supports **RFC-4180 CSV** backup and deck sharing via Android's Storage Access Framework (`ACTION_CREATE_DOCUMENT` and `ACTION_OPEN_DOCUMENT`), requiring **zero storage permissions**.

---

## 1. File Encoding & Line Endings

- **Encoding:** UTF-8 (exports omit BOM by default; imports accept both plain UTF-8 and Excel UTF-8 BOM `\uFEFF`).
- **Quoting:** Strict RFC-4180 double quotes (`"`). Fields containing commas `,`, quotes `""`, or newlines `\n` / `\r\n` are automatically quoted on export.
- **Line endings:** Exports use `\r\n` (Windows/Excel/macOS/Linux compatible); imports accept `\r\n`, `\n`, and `\r`.

---

## 2. Columns Specification

Headers are matched **case-insensitively**. On export, all 10 canonical columns are always written in order. On import, only **`title`** (and **`subject`** when importing globally from Settings) is required; all other columns default safely if omitted or blank.

| Column | Accepted Aliases | Required | Format / Bounds | Default When Omitted |
| :--- | :--- | :--- | :--- | :--- |
| `subject` | `deck`, `subject_title` | Required for Settings global import; optional in Subject import | String, max `60` chars | Selected Subject (in Subject screen) |
| `title` | `front`, `question`, `prompt` | **Yes** | Non-empty string, max `500` chars | Row skipped with line error |
| `notes` | `back`, `answer` | Optional | String, max `5,000` chars | Empty / `null` |
| `difficulty` | — | Optional | `easy`, `normal`, `hard` | `normal` |
| `starred` | `star` | Optional | `true`/`false`, `1`/`0`, `yes`/`no` | `false` |
| `next_review` | `nextreview`, `due`, `due_date` | Optional | `YYYY-MM-DD` (Gregorian calendar) | Tomorrow (`Locale.US`) |
| `ease_factor` | `easefactor`, `ef` | Optional | Decimal `[1.30 .. 10.0]` | Derived from `difficulty` (`2.7` / `2.5` / `2.1`) |
| `interval_days` | `intervaldays`, `interval` | Optional | Integer `>= 1` | `1` |
| `repetitions` | `reps` | Optional | Integer `>= 0` | `0` |
| `last_reviewed_date` | `lastrevieweddate` | Optional | `YYYY-MM-DD` or blank | `null` |

---

## 3. Examples

### Minimal 2-Column CSV (Subject Screen Import)

```csv
title,notes
What does SYN stand for in TCP?,Synchronize sequence numbers during the 3-way handshake
Stateless transport protocol?,UDP (User Datagram Protocol)
```

### Minimal 3-Column CSV (Global Settings Import)

```csv
subject,title,notes
Operating Systems,What is thrashing?,Excessive paging when working set exceeds available frames
Computer Networks,"Compare TCP vs UDP","TCP is connection-oriented and reliable; UDP is connectionless with lower overhead"
```

### Canonical 10-Column Export Example

```csv
subject,title,notes,difficulty,starred,next_review,ease_factor,interval_days,repetitions,last_reviewed_date
Algorithms,Binary Search invariant,Loop maintains target inside [lo..hi],normal,true,2026-12-12,2.50,4,2,2026-12-08
```

---

## 4. Security & Safety Safeguards

1. **Spreadsheet Formula-Injection Neutralization (OWASP CSV Injection):**
   When exporting CSV files, any `subject`, `title`, or `notes` value whose first non-whitespace (`\t`, `\r`, `\n`) character is `=`, `+`, `-`, or `@` is prefixed with a leading apostrophe (`'`), e.g. `=SUM(A1)` -> `'=SUM(A1)`. Normal study text (such as `What is O(n log n)?` or `C++ pointers`) is exported verbatim.
2. **File & Resource Limits:**
   - **Maximum file size:** `1 MiB` (`1,048,576` bytes), bounded during stream reading to prevent `OutOfMemoryError`.
   - **Maximum rows:** `1,000` data cards per import.
   - **Binary detection:** Files containing NUL (`0x00`) bytes or unclosed quotes are rejected safely with a clear error message.
3. **Preview Before Write & Chunked Firestore Commits:**
   Every import displays a validation summary (ready count, new/existing subjects, sample prompts, skipped row line numbers, warnings) and writes nothing until explicitly confirmed. Saves are committed in chunked batches of `<= 450` operations (respecting Firestore's `500`-operation `WriteBatch` limit).
