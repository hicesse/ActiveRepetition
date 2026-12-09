package com.hicesse.activerepetition;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.test.InstrumentationTestCase;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.hicesse.activerepetition.domain.StatsCalculator;
import com.hicesse.activerepetition.lock.StudyLockPreferences;
import com.hicesse.activerepetition.ui.CsvTransferHelper;
import com.hicesse.activerepetition.ui.DueForecastBarChartView;
import com.hicesse.activerepetition.ui.RatingDistributionBarView;
import com.hicesse.activerepetition.ui.ReviewHeatmapView;

import java.util.Collections;
import java.util.Locale;

/**
 * Instrumented UI & main-flow verification suite for Active Repetition v2.5.0.
 *
 * <p><b>EXECUTION STATUS: NOT RUN</b> — Compiled via {@code ./gradlew assembleDebugAndroidTest},
 * but <b>not executed</b> because no Android emulator or physical ADB device is attached in the
 * headless WSL2 build environment. Built with Android SDK platform {@code android.test.*}
 * instrumentation libraries so zero new external Maven dependencies are introduced (Hard Rule 6).
 *
 * <p>Covers main application UI surfaces & flows:
 * <ol>
 *   <li>Auth / Login screen inflation, Google CTA visibility, and >= 48dp touch target</li>
 *   <li>Study Lock passcode storage, verification, and App Lock form components</li>
 *   <li>F1 New/Edit Card sheet rubric form components (Spinner, TextInput, RadioGroup, CheckBox, Buttons)</li>
 *   <li>F2 Subject Tasks search input, 5 filter chips, and contextual multi-select action bar</li>
 *   <li>F3 Statistics dashboard & custom Canvas views (RatingDistribution, DueForecast, ReviewHeatmap)</li>
 *   <li>F4 AI Notes-to-Cards explicit pre-send privacy notice and input controls</li>
 *   <li>F5 CSV Import/Export implicit SAF Intents (ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT)</li>
 *   <li>F6 Indonesian (values-in) localized resource resolution at 1.3x font scale</li>
 * </ol>
 */
@SuppressWarnings("deprecation")
public class MainFlowsInstrumentedTest extends InstrumentationTestCase {

    private Context themedContext() {
        Context target = getInstrumentation().getTargetContext();
        return new ContextThemeWrapper(target, R.style.Theme_ActiveRepetition);
    }

    public void testLoginScreenInflatesWithAccessibleGoogleCta() {
        Context ctx = themedContext();
        View root = LayoutInflater.from(ctx).inflate(R.layout.activity_login, null);
        assertNotNull(root);

        MaterialButton btnGoogle = root.findViewById(R.id.btnContinueWithGoogle);
        assertNotNull(btnGoogle);
        assertEquals(View.VISIBLE, btnGoogle.getVisibility());
        int minPx = ctx.getResources().getDimensionPixelSize(R.dimen.touch_target_min);
        assertTrue("Google sign-in button minHeight must be >= 48dp",
                btnGoogle.getMinHeight() >= minPx);
    }

    public void testStudyLockRoundTripAndUnlockFormComponents() {
        Context ctx = themedContext();
        String testUid = "instrumented_test_uid";
        try {
            StudyLockPreferences.clear(ctx);
            assertFalse(StudyLockPreferences.isEnabled(ctx, testUid));

            StudyLockPreferences.enableLock(ctx, testUid, "abcd1234", "favorite library", true, 1);
            assertTrue(StudyLockPreferences.isEnabled(ctx, testUid));
            assertTrue(StudyLockPreferences.verifyPasscode(ctx, testUid, "abcd1234"));
            assertFalse(StudyLockPreferences.verifyPasscode(ctx, testUid, "wrongpass"));
            assertEquals("favorite library", StudyLockPreferences.getHint(ctx, testUid));

            View lockRoot = LayoutInflater.from(ctx).inflate(R.layout.activity_app_lock, null);
            TextInputEditText edtPass = lockRoot.findViewById(R.id.edtAppLockPasscode);
            MaterialButton btnUnlock = lockRoot.findViewById(R.id.btnAppLockUnlock);
            assertNotNull(edtPass);
            assertNotNull(btnUnlock);
        } finally {
            StudyLockPreferences.clear(ctx);
        }
    }

    public void testF1CardFormExposesAllRubricControls() {
        Context ctx = themedContext();
        View sheet = LayoutInflater.from(ctx).inflate(R.layout.bottom_sheet_task, null);
        Spinner spinnerSubject = sheet.findViewById(R.id.spinnerSheetSubject);
        TextInputEditText edtTitle = sheet.findViewById(R.id.edtSheetTaskTitle);
        TextInputEditText edtNotes = sheet.findViewById(R.id.edtSheetTaskNotes);
        RadioGroup rgDifficulty = sheet.findViewById(R.id.rgSheetDifficulty);
        RadioButton rbEasy = sheet.findViewById(R.id.rbDifficultyEasy);
        RadioButton rbNormal = sheet.findViewById(R.id.rbDifficultyNormal);
        RadioButton rbHard = sheet.findViewById(R.id.rbDifficultyHard);
        MaterialCheckBox cbStarred = sheet.findViewById(R.id.cbSheetStarred);
        MaterialButton btnSave = sheet.findViewById(R.id.btnSheetSaveTask);

        assertNotNull(spinnerSubject);
        assertNotNull(edtTitle);
        assertNotNull(edtNotes);
        assertNotNull(rgDifficulty);
        assertTrue("Normal difficulty radio must be checked by default", rbNormal.isChecked());
        assertFalse(rbEasy.isChecked());
        assertFalse(rbHard.isChecked());
        assertNotNull(cbStarred);
        assertFalse("Star checkbox must default to unchecked", cbStarred.isChecked());
        assertNotNull(btnSave);
    }

    public void testF2SubjectTasksSearchFilterChipsAndBulkBar() {
        Context ctx = themedContext();
        View root = LayoutInflater.from(ctx).inflate(R.layout.activity_subject_tasks, null);
        TextInputEditText edtSearch = root.findViewById(R.id.edtSubjectSearch);
        ChipGroup chipGroup = root.findViewById(R.id.chipGroupCardFilters);
        View bulkBar = root.findViewById(R.id.layoutBulkActionBar);
        MaterialButton btnBulkMove = root.findViewById(R.id.btnBulkMove);
        MaterialButton btnBulkDelete = root.findViewById(R.id.btnBulkDelete);

        assertNotNull(edtSearch);
        assertNotNull(chipGroup);
        assertEquals("Expected 5 filter chips (All, Due, Overdue, New, Starred)",
                5, chipGroup.getChildCount());
        assertNotNull(bulkBar);
        assertNotNull(btnBulkMove);
        assertNotNull(btnBulkDelete);
    }

    public void testF3StatisticsCustomViewsPopulateAccessibilityDescriptions() {
        Context ctx = themedContext();
        View statsRoot = LayoutInflater.from(ctx).inflate(R.layout.activity_statistics, null);
        DueForecastBarChartView forecastView = statsRoot.findViewById(R.id.viewStatsDueForecast);
        ReviewHeatmapView heatmapView = statsRoot.findViewById(R.id.viewStatsHeatmap);
        assertNotNull(forecastView);
        assertNotNull(heatmapView);

        String[] dates = new String[] {
                "2026-12-09", "2026-12-10", "2026-12-11", "2026-12-12",
                "2026-12-13", "2026-12-14", "2026-12-15"
        };
        int[] counts = new int[] { 3, 1, 0, 2, 0, 4, 1 };
        forecastView.setForecast(dates, counts);
        assertNotNull(forecastView.getContentDescription());
        assertTrue(forecastView.getContentDescription().toString().contains("3"));

        heatmapView.setHeatmapData(Collections.<StatsCalculator.HeatmapDay>emptyList(), 5, 18);
        assertNotNull(heatmapView.getContentDescription());
        assertTrue(heatmapView.getContentDescription().toString().contains("18"));

        RatingDistributionBarView ratingDist = new RatingDistributionBarView(ctx);
        ratingDist.setRatingCounts(new int[] { 0, 1, 0, 2, 5, 3 });
        assertNotNull(ratingDist.getContentDescription());
    }

    public void testF4NotesToCardsDisplaysPreSendPrivacyNotice() {
        Context ctx = themedContext();
        View root = LayoutInflater.from(ctx).inflate(R.layout.activity_notes_to_cards, null);
        View privacyBox = root.findViewById(R.id.layoutNotesPrivacyNotice);
        TextInputEditText edtNotes = root.findViewById(R.id.edtStudyNotes);
        MaterialButton btnGenerate = root.findViewById(R.id.btnGenerateFromNotes);

        assertNotNull(privacyBox);
        assertEquals("Privacy notice must be visible prior to submission",
                View.VISIBLE, privacyBox.getVisibility());
        assertNotNull(edtNotes);
        assertNotNull(btnGenerate);
    }

    public void testF5CsvSafImplicitIntentsRequireNoStoragePermissions() {
        Intent exportIntent = CsvTransferHelper.createExportIntent("Algorithms");
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, exportIntent.getAction());
        assertTrue(exportIntent.hasCategory(Intent.CATEGORY_OPENABLE));
        assertEquals("text/csv", exportIntent.getType());
        String suggestedTitle = exportIntent.getStringExtra(Intent.EXTRA_TITLE);
        assertNotNull(suggestedTitle);
        assertTrue(suggestedTitle.endsWith(".csv"));

        Intent importIntent = CsvTransferHelper.createImportIntent();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, importIntent.getAction());
        assertTrue(importIntent.hasCategory(Intent.CATEGORY_OPENABLE));
    }

    public void testF6IndonesianLocaleAndLargeFontScaleResolveCleanly() {
        Context base = getInstrumentation().getTargetContext();
        Configuration idConfig = new Configuration(base.getResources().getConfiguration());
        idConfig.setLocale(Locale.forLanguageTag("id-ID"));
        idConfig.fontScale = 1.3f;
        Context idCtx = new ContextThemeWrapper(
                base.createConfigurationContext(idConfig),
                R.style.Theme_ActiveRepetition
        );

        assertEquals("Hari Ini", idCtx.getString(R.string.nav_today));
        assertEquals("Ulasan", idCtx.getString(R.string.nav_review));
        assertEquals("Subjek", idCtx.getString(R.string.nav_subjects));
        assertEquals("Setelan", idCtx.getString(R.string.nav_settings));
        assertEquals("Pengaturan", idCtx.getString(R.string.settings_title));

        View mainRoot = LayoutInflater.from(idCtx).inflate(R.layout.activity_main, null);
        TextView lblHome = mainRoot.findViewById(R.id.labelNavHome);
        assertEquals("Hari Ini", lblHome.getText().toString());
    }
}
