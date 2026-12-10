# Usability Evaluation Kit — Active Repetition `v2.5.0`

> **TRUTHFULNESS & ETHICS POLICY:** All participant metrics, completion times, SUS scores, and qualitative notes in this document are **intentionally blank**. Recruit real participants (recommended: `3–5` university students) and enter only real observed results. **If no external usability sessions can be conducted before submission**, do NOT fabricate participant rows — leave Sections 4–5 empty, complete the clearly labelled **Section 6: Internal Team Heuristic Evaluation**, and the Final Report will state plainly that no external user study was conducted.

---

## 1. Study Overview & Protocol (15-Minute Session)

- **Target Participants:** `3–5` university students or self-learners (outside Group 1) who study courses requiring active recall (exams, CS concepts, or languages).
- **Duration:** ~15 minutes per participant (`2 min` briefing + `10 min` 5 guided tasks + `3 min` SUS questionnaire & debrief).
- **Device & Account Setup (Before Each Session):**
  - Install `v2.5.0` on a test Android device signed into a **clean demo Google account** containing `1` starter subject (`"Intro to Biology"`) with `3` sample cards (at least `2` due today and `1` starred) so the participant can experience both creation and immediate review without entering personal credentials.
  - Set app language to the participant's preferred language (**English** or **Bahasa Indonesia**).
  - Copy the sample study excerpt below to the device clipboard for **Task 5**.
- **Informed Consent Script (Read Aloud Before Starting):**
  > *"Thank you for helping us test Active Repetition, a student flashcard app. We are testing the app's design, not you — there are no right or wrong answers. Please think aloud as you use it. You will use a demo account, no personal data is collected, your responses are recorded anonymously as Participant P#, and you may stop at any time. Do you agree to proceed?"*

---

## 2. Guided Task Script (5 Core Tasks — 10 Minutes)

Give each task one at a time. **Do not guide the participant** unless they are stuck for more than 45 seconds (if you intervene, record **`A`** for Assisted in the results table).

| Task ID | Time Cap | Scenario Prompt Given to Participant | Success Criteria |
| :--- | :--- | :--- | :--- |
| **T1 — First Card (F1)** | 2 min | *"Create a new subject called **Data Structures** (pick any color you like), then add a new flashcard inside it titled **Binary Search complexity**, add notes **O(log n) time on sorted arrays**, mark its difficulty as **Hard**, and **star** the card."* | Subject created; card saved with `Hard` difficulty and star enabled without facilitator intervention. |
| **T2 — Review Session & Summary (SM-2 + F3)** | 2 min | *"Go back to Today and complete a review session for the due cards. Reveal each answer, rate how well you recalled it (0–5), and tell me your accuracy percentage and next scheduled review date from the summary screen."* | Participant reveals cards, submits `0–5` ratings, and accurately reads accuracy % and next due date on Session Summary. |
| **T3 — Search, Filter & Undo (F2)** | 2 min | *"Open your subject's card list, filter to see only **Starred** cards, search for **Binary**, then delete the card using long-press selection—and immediately **undo** the deletion."* | Participant locates card via filter + search, triggers multi-select delete, and restores the card via the Undo Snackbar. |
| **T4 — CSV Backup Export (F5)** | 2 min | *"Export your cards as a `.csv` spreadsheet backup file to your phone's Downloads folder."* | Participant finds Export (via Settings or Subject menu) and completes the Android Files save flow. |
| **T5 — AI Notes-to-Cards (F4)** | 2 min | *"Use Card #00's **Notes to Cards** feature to turn this pasted lecture excerpt into 3 flashcards for your subject. Read the privacy notice, review the drafts, uncheck or edit at least 1 card, and save the rest."* *(If offline/AI unavailable, ask participant to use the manual fallback button.)* | Participant locates Notes to Cards, acknowledges privacy notice, generates drafts, modifies/deselects 1 draft, and saves selected cards (or completes manual fallback cleanly). |

### Sample Study Excerpt for Task 5 (Copy to Clipboard Before Session)
> *"HTTP is a stateless application-layer protocol built over TCP. Status code 200 means OK, 401 means Unauthorized (authentication required), and 403 means Forbidden (authenticated but lacking permission). Idempotent methods such as GET, PUT, and DELETE produce the same server state when repeated."*

*(Indonesian alternative if participant prefers Bahasa Indonesia):*
> *"HTTP adalah protokol lapisan aplikasi bersifat stateless yang berjalan di atas TCP. Kode status 200 berarti OK, 401 berarti Unauthorized (perlu autentikasi), dan 403 berarti Forbidden (sudah masuk tetapi tidak memiliki izin). Metode idempoten seperti GET, PUT, dan DELETE menghasilkan status server yang sama jika diulang."*

---

## 3. Post-Test Questionnaire — System Usability Scale (SUS)

Ask each participant to rate each statement from **`1` (Strongly Disagree / Sangat Tidak Setuju)** to **`5` (Strongly Agree / Sangat Setuju)**:

1. I think that I would like to use Active Repetition frequently.
2. I found Active Repetition unnecessarily complex.
3. I thought Active Repetition was easy to use.
4. I think that I would need the support of a technical person to be able to use Active Repetition.
5. I found the various functions in Active Repetition were well integrated.
6. I thought there was too much inconsistency in Active Repetition.
7. I would imagine that most people would learn to use Active Repetition very quickly.
8. I found Active Repetition very cumbersome to use.
9. I felt very confident using Active Repetition.
10. I needed to learn a lot of things before I could get going with Active Repetition.

**SUS Scoring Formula (Standard Brooke 1996, range `0–100`):**
- Odd items (`Q1, Q3, Q5, Q7, Q9`): contribution = `score - 1`
- Even items (`Q2, Q4, Q6, Q8, Q10`): contribution = `5 - score`
- Total SUS Score = `((sum of odd contributions) + (sum of even contributions)) * 2.5`

### Short Debrief Questions (Open-Ended)
- **D1:** Which task felt the easiest or most natural?
- **D2:** Which screen or label felt confusing or took extra effort?
- **D3:** Did the English / Bahasa Indonesia wording and privacy notices make sense?

---

## 4. Participant Task Results Table *(Enter Real Observations Only)*

| Participant | Lang (EN/ID) | T1 Status / Time (s) | T2 Status / Time (s) | T3 Status / Time (s) | T4 Status / Time (s) | T5 Status / Time (s) | Errors / Assistance Notes |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `P1` | | | | | | | |
| `P2` | | | | | | | |
| `P3` | | | | | | | |
| `P4` | | | | | | | |
| `P5` | | | | | | | |
| **Summary** | — | `TODO(user)` | `TODO(user)` | `TODO(user)` | `TODO(user)` | `TODO(user)` | `TODO(user)` |

*(Status codes: `S` = Success unassisted, `A` = Success with assistance, `F` = Failed / Abandoned.)*

---

## 5. SUS Questionnaire Results Table *(Enter Real Scores Only)*

| Participant | Q1 | Q2 | Q3 | Q4 | Q5 | Q6 | Q7 | Q8 | Q9 | Q10 | Computed SUS (`0–100`) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `P1` | | | | | | | | | | | |
| `P2` | | | | | | | | | | | |
| `P3` | | | | | | | | | | | |
| `P4` | | | | | | | | | | | |
| `P5` | | | | | | | | | | | |
| **Mean / Median** | — | — | — | — | — | — | — | — | — | — | `TODO(user)` |

### Qualitative Debrief Notes *(Real Participant Quotes Only)*
- `P1`: `TODO(user)`
- `P2`: `TODO(user)`
- `P3`: `TODO(user)`

---

## 6. Fallback: Internal Team Heuristic Review *(NOT External User Data)*

> Use this section **if and only if** external participant sessions cannot be run before final submission. Clearly label findings in `REPORT.md` as an **Internal Team Heuristic Review (Nielsen's 10 Usability Heuristics, NOT external user study data)**.

- **Evaluators:** `TODO(user)`
- **Date & Build Evaluated:** `TODO(user)`

| # | Nielsen Heuristic | Observation on `v2.5.0` (Strength or Issue) | Severity (0–4) | Action / Status |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Visibility of system status | | | |
| 2 | Match between system and the real world | | | |
| 3 | User control and freedom | | | |
| 4 | Consistency and standards | | | |
| 5 | Error prevention | | | |
| 6 | Recognition rather than recall | | | |
| 7 | Flexibility and efficiency of use | | | |
| 8 | Aesthetic and minimalist design | | | |
| 9 | Help users recognize, diagnose, and recover from errors | | | |
| 10 | Help and documentation | | | |
