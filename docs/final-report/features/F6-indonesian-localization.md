# Feature Design Specification — F6: Indonesian Localization (`values-in`) & In-App Language Picker

## 1. User Story

As an **Indonesian university student**, I want to switch Active Repetition between **System default**, **English**, and **Bahasa Indonesia** inside Settings—with all screens, onboarding, notifications, dialogs, and accessibility descriptions translated naturally, without text truncation at `1.3x` font scale, while internal SM-2 date storage (`YYYY-MM-DD`) remains strictly `Locale.US` Gregorian.

---

## 2. Baseline Context (`v2.4.0` — Audit A1 Exact Counts)

- **`res/values/strings.xml`:** Currently contains **164** `<string>` entries (covering Login, App Lock, Study Lock sheet, Onboarding script, Chat Cache, and Update Gate). No `res/values-in/` or `res/values-id/` directory exists.
- **Hardcoded User-Facing XML Literals:** Exactly **177** user-facing attributes (`148` `android:text` + `5` `android:hint` + `24` `android:contentDescription`) across **16** layout XML files.
- **Hardcoded User-Facing Java Strings:** **315** English string literals/templates across `ui/**/*.java` (`HumanCopyFormatter`, `HomeDailyProgress`, `HomeFragment`, `ReviewFragment`, `ReviewActivity`, `SubjectsFragment`, `SubjectTasksActivity`, `CalendarActivity`, `SettingsFragment`, `TaskDialogHelper`, `SubjectDialogHelper`, `LedgerRowAdapter`, `SubjectIndexAdapter`, `ArchivistChatActivity`, `DailyProgressArcView`, `SegmentedTickBarView`, `StageDistributionBarView`), `ai/ArchivistBubbleCatalog.java`, `notification/DailyReminderReceiver.java`, `domain/Sm2Algorithm.java` (`qualityLabel`), and `data/FirestoreRepository.java`.
- **AndroidX AppCompat Version (`app/build.gradle:45`):** `androidx.appcompat:appcompat:1.6.1`, which natively supports `AppCompatDelegate.setApplicationLocales(LocaleListCompat)` across API 24–34 (with `AppLocalesMetadataHolderService` auto-persistence on API < 33 and `LocaleManager` integration on API 33+!).
- **Important Date/Picker Finding (`TaskDialogHelper.java:221-471`):** `TaskDialogHelper` currently forces `Locale.US` on `DatePickerDialog` and `TimePickerDialog` headers and hardcodes `"OK"` / `"Cancel"` so non-Gregorian locales never corrupt digits. Under F6:
  - **All storage & scheduling math (`DateUtils`, `YYYY-MM-DD`, `ReminderPreferences` keys, `Sm2Algorithm`, `StreakCalculator`, `StatsCalculator`) MUST remain strictly `Locale.US` Gregorian with ASCII digits `0-9`!**
  - UI display dates (`HumanCopyFormatter`, `CalendarActivity` month/weekday titles, `HomeFragment` greeting/date header, picker dialog `"OK"`/`"Batal"` buttons) format localized month/weekday names for the active app UI locale (`en` or `id`) while always using Gregorian `Calendar` + ASCII digits!

---

## 3. Android Legacy Locale Code Caveat (`values-in` vs `id`)

- Android's resource qualifier system maps Indonesian (`Locale.forLanguageTag("id")` / `"in"`) to **`res/values-in/strings.xml`** (legacy ISO 639-1 code `"in"` emitted by `java.util.Locale.getLanguage()` on Android APIs, supported across API 24–34).
- `LocaleListCompat.forLanguageTags("id")` automatically resolves `res/values-in/strings.xml` on all Android 7.0–14+ devices. We will also declare `resConfigs` / `android:localeConfig` (`@xml/locales_config` listing `en` and `id`) so Android 13+ System Settings -> *App Languages* per-app language picker works natively alongside the in-app Settings picker!

---

## 4. Acceptance Criteria

1. **Complete String Externalization (`res/values/strings.xml` + `<plurals>`):**
   - Externalize all user-facing XML `android:text`, `android:hint`, and `android:contentDescription` literals (across existing layouts and new F1–F5 layouts) into `res/values/strings.xml`.
   - Externalize Java UI copy (`HumanCopyFormatter`, `HomeDailyProgress`, dialogs, Snackbars, onboarding, `DailyReminderReceiver` notification channel/title/body, `ArchivistBubbleCatalog` overdue speech bubbles, `DailyProgressArcView` `"done"` caption, TalkBack descriptions, error states) using resource IDs / `Context.getString(...)` (keeping pure JVM domain classes testable via resource-backed formatters or locale-aware pure helpers!).
2. **Full Indonesian Translation (`res/values-in/strings.xml`):**
   - Every translatable `<string>` and `<plurals>` entry in `values/strings.xml` has a natural, concise Indonesian translation in `values-in/strings.xml` (using clear academic/study terminology: e.g., *Subjek* / *Mata Kuliah*, *Kartu*, *Ulasan* / *Tinjau*, *Hari Ini*, *Terlambat*, *Pengaturan*, *Kunci Belajar*, while keeping brand names **Active Repetition** and **Card #00 · Archivist** consistent).
   - Zero missing-translation or extra-translation Android Lint errors (`MissingTranslation`, `ExtraTranslation`).
3. **In-App Language Selector in Settings (`SettingsFragment`):**
   - New **Language / Bahasa** row under Appearance/Preferences opening a themed `BottomSheetDialog` (*System default / Ikuti sistem*, *English*, *Bahasa Indonesia*) matching `bottom_sheet_appearance.xml`.
   - Applies selection immediately via `AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())` (System) or `LocaleListCompat.forLanguageTags("en")` / `LocaleListCompat.forLanguageTags("id")`, with `autoStoreLocales = true` configured via `AppLocalesMetadataHolderService` in `AndroidManifest.xml` so the choice persists across process restarts on API 24–32 as well as API 33–34.
4. **Strict `Locale.US` Date Invariant:**
   - `DateUtils.todayStr()`, `parseDate()`, `addDays()`, `tomorrowStr()`, Firestore `nextReview` / `reviewedDate` / `lastReviewedDate` fields, and `LocaleCalendarTest` remain **100% `Locale.US` (`YYYY-MM-DD` ASCII)** even when app language is set to Bahasa Indonesia!
5. **Layout & `1.3x` Font-Scale Resilience:**
   - Longer Indonesian strings (e.g., *"Mulai Ulasan"*, *"Belum ada kartu yang dijadwalkan"*, *"Pengaturan"*, *"Terlambat"*) wrap or ellipsize gracefully with zero clipped buttons, overlapping dock labels, or truncated dialog CTAs at `1.0x` and `1.3x` font scales on `360dp`-wide phones.

---

## 5. Data, Schema, Rules & Security/Privacy Impact

- **Firestore Schema & Rules Impact:** **None.** (`difficulty` enum values stored in Firestore remain canonical `"easy" | "normal" | "hard"`, and dates remain `"YYYY-MM-DD"`; only UI labels localize!)
- **Manifest Addition:** Non-exported `androidx.appcompat.app.AppLocalesMetadataHolderService` (`autoStoreLocales="true"`) and `android:localeConfig="@xml/locales_config"` on `<application>` in `AndroidManifest.xml`.
- **Privacy Impact:** Zero network calls; locale preference stays strictly on device.

---

## 6. Test Plan

1. **Pure JVM & Resource Parity Unit Tests (`LocalizationParityTest.java` & `LocaleCalendarTest.java`):**
   - XML parser unit test in `src/test/` reads `app/src/main/res/values/strings.xml` and `app/src/main/res/values-in/strings.xml` directly from disk and asserts:
     1. Every non-`translatable="false"` `<string>` and `<plurals>` key in `values/strings.xml` exists in `values-in/strings.xml`.
     2. Every `%1$s` / `%d` positional format placeholder count & type in `values-in/strings.xml` matches `values/strings.xml` **1:1** (preventing `IllegalFormatConversionException` / runtime crash in Indonesian!).
   - Extend `LocaleCalendarTest` to verify all `DateUtils`, `Sm2Algorithm`, `StreakCalculator`, and `StatsCalculator` outputs remain identical when `Locale.setDefault(new Locale("id", "ID"))` / `Locale.forLanguageTag("in-ID")` is active.
2. **Android Lint Verification:** `./gradlew lint` passes with `0` `MissingTranslation`, `StringFormatMatches`, or `HardcodedText` regressions.

---

## 7. Rollback Plan

- Developed last among core UI features (`feat/f6-indonesian-localization`, after F1–F5 strings are finalized so all new F1–F5 UI strings are externalized and translated in one cohesive pass without merge churn).
- Reverting the merge commit restores English-only strings cleanly with zero database impact.
