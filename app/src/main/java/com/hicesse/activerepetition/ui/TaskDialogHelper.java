package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.LocaleList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.data.CardImageStore;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.DocumentTextExtractor;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * XML-backed BottomSheetDialog for creating and editing study cards.
 */
public final class TaskDialogHelper {

    private static final Object LOCALE_LOCK = new Object();
    private static int sPickerLocaleDepth = 0;
    @Nullable private static LocaleList sSavedLocaleList;
    @Nullable private static Locale sSavedDisplayLocale;
    @Nullable private static Locale sSavedFormatLocale;

    private TaskDialogHelper() {}

    public static void showTaskDialog(
            @NonNull Context context,
            @NonNull FirestoreRepository repo,
            @NonNull List<Subject> subjects,
            @Nullable String fixedSubjectId,
            @Nullable StudyTask editingTask,
            @Nullable String defaultDateStr
    ) {
        if (subjects.isEmpty()) {
            showStyledFeedback(context, context.getString(R.string.sheet_card_need_subject));
            return;
        }

        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_task, null);

        TextView txtTitle = view.findViewById(R.id.txtSheetTaskTitle);
        LinearLayout layoutSubjectPicker = view.findViewById(R.id.layoutSubjectPicker);
        Spinner subjectSpinner = view.findViewById(R.id.spinnerSheetSubject);
        TextInputLayout tilTitle = view.findViewById(R.id.tilSheetTaskTitle);
        TextInputEditText edtTitle = view.findViewById(R.id.edtSheetTaskTitle);
        TextInputEditText edtNotes = view.findViewById(R.id.edtSheetTaskNotes);
        RadioGroup rgDifficulty = view.findViewById(R.id.rgSheetDifficulty);
        MaterialCheckBox cbStarred = view.findViewById(R.id.cbSheetStarred);
        MaterialButton btnPickDate = view.findViewById(R.id.btnSheetPickDate);
        MaterialButton btnToday = view.findViewById(R.id.btnSheetToday);
        MaterialButton btnSave = view.findViewById(R.id.btnSheetSaveTask);
        MaterialButton btnImportDoc = view.findViewById(R.id.btnSheetImportDoc);
        MaterialButton btnAttachImage = view.findViewById(R.id.btnSheetAttachImage);
        View layoutImagePreview = view.findViewById(R.id.layoutSheetImagePreview);
        ImageView imgCardPreview = view.findViewById(R.id.imgSheetCardPreview);
        ImageButton btnRemoveImage = view.findViewById(R.id.btnSheetRemoveImage);
        MaterialButton btnGenerateFromNotes = view.findViewById(R.id.btnSheetGenerateFromNotes);

        final byte[][] pendingImageBytes = new byte[1][];
        final boolean[] removeExistingImage = new boolean[] { false };

        ComponentActivity hostActivity = findComponentActivity(context);
        @SuppressWarnings("unchecked")
        final ActivityResultLauncher<Intent>[] docLauncherRef = new ActivityResultLauncher[1];
        @SuppressWarnings("unchecked")
        final ActivityResultLauncher<Intent>[] imgLauncherRef = new ActivityResultLauncher[1];

        if (hostActivity != null && btnImportDoc != null) {
            docLauncherRef[0] = hostActivity.getActivityResultRegistry().register(
                    "sheet_doc_" + UUID.randomUUID(),
                    new ActivityResultContracts.StartActivityForResult(),
                    res -> {
                        if (res.getResultCode() != Activity.RESULT_OK || res.getData() == null) {
                            return;
                        }
                        Uri uri = res.getData().getData();
                        if (uri == null || !sheet.isShowing()) return;
                        btnImportDoc.setEnabled(false);
                        btnImportDoc.setText(R.string.doc_reading_status);
                        DocumentImportHelper.extractDocumentAsync(
                                hostActivity,
                                uri,
                                DocumentTextExtractor.DEFAULT_MAX_CHARS,
                                new DocumentImportHelper.Callback() {
                                    @Override
                                    public void onSuccess(
                                            @NonNull String fileName,
                                            @NonNull DocumentTextExtractor.ExtractionResult extraction
                                    ) {
                                        if (!sheet.isShowing()) return;
                                        btnImportDoc.setEnabled(true);
                                        btnImportDoc.setText(R.string.doc_upload_card_notes_cta);
                                        String existing = edtNotes.getText() != null
                                                ? edtNotes.getText().toString().trim()
                                                : "";
                                        String combined = existing.isEmpty()
                                                ? extraction.getText()
                                                : existing + "\n\n" + extraction.getText();
                                        if (combined.length() > DocumentTextExtractor.DEFAULT_MAX_CHARS) {
                                            combined = combined.substring(
                                                    0, DocumentTextExtractor.DEFAULT_MAX_CHARS).trim();
                                        }
                                        edtNotes.setText(combined);
                                        TactileFeedback.playSuccess(edtNotes);
                                        String toastMsg = extraction.isTruncated()
                                                ? hostActivity.getString(
                                                        R.string.doc_loaded_truncated,
                                                        fileName,
                                                        combined.length())
                                                : hostActivity.getString(
                                                        R.string.doc_loaded_badge,
                                                        fileName,
                                                        extraction.getText().length());
                                        showStyledFeedback(hostActivity, toastMsg);
                                    }

                                    @Override
                                    public void onError(@NonNull String localizedMessage) {
                                        if (!sheet.isShowing()) return;
                                        btnImportDoc.setEnabled(true);
                                        btnImportDoc.setText(R.string.doc_upload_card_notes_cta);
                                        showStyledFeedback(hostActivity, localizedMessage);
                                    }
                                });
                    });
            TactileFeedback.attachPressSpring(btnImportDoc);
            btnImportDoc.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                AppLockSessionTracker.suppressNextBackgroundLock();
                docLauncherRef[0].launch(DocumentImportHelper.createOpenDocumentIntent());
            });
        } else if (btnImportDoc != null) {
            btnImportDoc.setVisibility(View.GONE);
        }

        if (editingTask != null
                && editingTask.getId() != null
                && CardImageStore.hasImage(context, repo.getCurrentUid(), editingTask.getId())) {
            if (btnAttachImage != null) {
                btnAttachImage.setText(R.string.card_image_change_cta);
            }
            CardImageStore.loadBitmapAsync(
                    context, repo.getCurrentUid(), editingTask.getId(), 512, bmp -> {
                        if (bmp == null) return;
                        if (!sheet.isShowing() || removeExistingImage[0] || pendingImageBytes[0] != null) {
                            if (!bmp.isRecycled()) bmp.recycle();
                            return;
                        }
                        if (imgCardPreview != null && layoutImagePreview != null) {
                            imgCardPreview.setImageBitmap(bmp);
                            layoutImagePreview.setVisibility(View.VISIBLE);
                        }
                    });
        }

        if (hostActivity != null && btnAttachImage != null) {
            imgLauncherRef[0] = hostActivity.getActivityResultRegistry().register(
                    "sheet_img_" + UUID.randomUUID(),
                    new ActivityResultContracts.StartActivityForResult(),
                    res -> {
                        if (res.getResultCode() != Activity.RESULT_OK || res.getData() == null) {
                            return;
                        }
                        Uri uri = res.getData().getData();
                        if (uri == null || !sheet.isShowing()) return;
                        btnAttachImage.setEnabled(false);
                        btnAttachImage.setText(R.string.card_image_preparing);
                        CardImageStore.prepareFromUriAsync(hostActivity, uri, prepared -> {
                            if (!sheet.isShowing()) {
                                if (prepared != null && !prepared.getPreviewBitmap().isRecycled()) {
                                    prepared.getPreviewBitmap().recycle();
                                }
                                return;
                            }
                            btnAttachImage.setEnabled(true);
                            if (prepared == null) {
                                boolean stillHas = layoutImagePreview != null
                                        && layoutImagePreview.getVisibility() == View.VISIBLE;
                                btnAttachImage.setText(stillHas
                                        ? R.string.card_image_change_cta
                                        : R.string.card_image_attach_cta);
                                showStyledFeedback(
                                        hostActivity,
                                        hostActivity.getString(R.string.card_image_err_failed));
                                return;
                            }
                            pendingImageBytes[0] = prepared.getJpegBytes();
                            removeExistingImage[0] = false;
                            if (imgCardPreview != null) {
                                imgCardPreview.setImageBitmap(prepared.getPreviewBitmap());
                            }
                            if (layoutImagePreview != null) {
                                layoutImagePreview.setVisibility(View.VISIBLE);
                            }
                            btnAttachImage.setText(R.string.card_image_change_cta);
                            TactileFeedback.playSuccess(
                                    layoutImagePreview != null ? layoutImagePreview : btnAttachImage);
                            showStyledFeedback(
                                    hostActivity,
                                    hostActivity.getString(R.string.card_image_ready_feedback));
                        });
                    });
            TactileFeedback.attachPressSpring(btnAttachImage);
            btnAttachImage.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                AppLockSessionTracker.suppressNextBackgroundLock();
                imgLauncherRef[0].launch(StudyImageHelper.createPickImageIntent());
            });
        } else if (btnAttachImage != null) {
            btnAttachImage.setVisibility(View.GONE);
        }

        if (btnRemoveImage != null) {
            btnRemoveImage.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                pendingImageBytes[0] = null;
                removeExistingImage[0] = true;
                if (imgCardPreview != null) {
                    imgCardPreview.setImageDrawable(null);
                }
                if (layoutImagePreview != null) {
                    layoutImagePreview.setVisibility(View.GONE);
                }
                if (btnAttachImage != null) {
                    btnAttachImage.setText(R.string.card_image_attach_cta);
                }
            });
        }

        sheet.setOnDismissListener(d -> {
            if (docLauncherRef[0] != null) {
                docLauncherRef[0].unregister();
                docLauncherRef[0] = null;
            }
            if (imgLauncherRef[0] != null) {
                imgLauncherRef[0].unregister();
                imgLauncherRef[0] = null;
            }
            if (imgCardPreview != null) {
                imgCardPreview.setImageDrawable(null);
            }
        });

        txtTitle.setText(context.getString(
                editingTask == null ? R.string.sheet_new_card_title : R.string.sheet_edit_card_title));
        btnSave.setText(context.getString(
                editingTask == null ? R.string.sheet_card_add_cta : R.string.sheet_card_save_cta));

        if (editingTask == null && ArchivistConfigPreferences.isAiEnabled(context)) {
            btnGenerateFromNotes.setVisibility(View.VISIBLE);
            btnGenerateFromNotes.setOnClickListener(v -> {
                Subject selected = (Subject) subjectSpinner.getSelectedItem();
                String chosenSubjectId = selected != null
                        ? selected.getId()
                        : (fixedSubjectId != null ? fixedSubjectId : subjects.get(0).getId());
                String chosenSubjectTitle = selected != null
                        ? selected.getTitle()
                        : subjects.get(0).getTitle();
                sheet.dismiss();
                context.startActivity(NotesToCardsActivity.createIntent(
                        context, chosenSubjectId, chosenSubjectTitle));
            });
        } else {
            btnGenerateFromNotes.setVisibility(View.GONE);
        }

        ArrayAdapter<Subject> adapter = new ArrayAdapter<>(
                context, R.layout.item_spinner_subject, subjects);
        adapter.setDropDownViewResource(R.layout.item_spinner_subject);
        subjectSpinner.setAdapter(adapter);

        String preselectSubId = editingTask != null ? editingTask.getSubjectId() : fixedSubjectId;
        if (preselectSubId != null) {
            for (int i = 0; i < subjects.size(); i++) {
                if (preselectSubId.equals(subjects.get(i).getId())) {
                    subjectSpinner.setSelection(i);
                    break;
                }
            }
        }
        // Always show Subject Spinner alongside text inputs, radio buttons, checkbox, and buttons
        layoutSubjectPicker.setVisibility(View.VISIBLE);

        if (editingTask != null) {
            if (editingTask.getTitle() != null) edtTitle.setText(editingTask.getTitle());
            if (editingTask.getNotes() != null) edtNotes.setText(editingTask.getNotes());
            String diff = editingTask.getDifficulty();
            if (CardDifficulty.EASY.equals(diff)) {
                rgDifficulty.check(R.id.rbDifficultyEasy);
            } else if (CardDifficulty.HARD.equals(diff)) {
                rgDifficulty.check(R.id.rbDifficultyHard);
            } else {
                rgDifficulty.check(R.id.rbDifficultyNormal);
            }
            cbStarred.setChecked(editingTask.isStarred());
        } else {
            rgDifficulty.check(R.id.rbDifficultyNormal);
            cbStarred.setChecked(false);
        }

        final String[] selectedDate = new String[] {
                editingTask != null && DateUtils.isValidDate(editingTask.getNextReview())
                        ? editingTask.getNextReview()
                        : (DateUtils.isValidDate(defaultDateStr)
                                ? defaultDateStr
                                : DateUtils.tomorrowStr(DateUtils.todayStr()))
        };

        btnPickDate.setText(HumanCopyFormatter.formatDisplayDate(context, selectedDate[0]));
        btnPickDate.setOnClickListener(v -> {
            int[] ymd = DateUtils.parseYmd(selectedDate[0]);
            Context pickerCtx = createEnglishPickerContext(context);
            DatePickerDialog picker = new DatePickerDialog(
                    pickerCtx,
                    R.style.ThemeOverlay_AR_PickerDialog,
                    (p, year, month, dayOfMonth) -> {
                        selectedDate[0] = DateUtils.formatFromYmd(year, month, dayOfMonth);
                        btnPickDate.setText(HumanCopyFormatter.formatDisplayDate(context, selectedDate[0]));
                    },
                    ymd[0],
                    ymd[1],
                    ymd[2]
            );
            stylePickerDialog(context, picker);
            picker.show();
        });

        btnToday.setOnClickListener(v -> {
            selectedDate[0] = DateUtils.todayStr();
            btnPickDate.setText(HumanCopyFormatter.formatDisplayDate(context, selectedDate[0]));
        });

        btnSave.setOnClickListener(v -> {
            String title = edtTitle.getText() != null ? edtTitle.getText().toString().trim() : "";
            String notes = edtNotes.getText() != null ? edtNotes.getText().toString().trim() : "";
            if (title.isEmpty()) {
                tilTitle.setError(context.getString(R.string.sheet_card_title_required));
                return;
            }
            tilTitle.setError(null);

            Subject selected = (Subject) subjectSpinner.getSelectedItem();
            String chosenSubjectId = selected != null
                    ? selected.getId()
                    : (fixedSubjectId != null ? fixedSubjectId : subjects.get(0).getId());
            String difficulty = readSelectedDifficulty(rgDifficulty);
            boolean starred = cbStarred.isChecked();

            btnSave.setEnabled(false);
            if (editingTask == null) {
                repo.createTask(chosenSubjectId, title, notes, selectedDate[0], difficulty, starred,
                        new FirestoreRepository.Callback<StudyTask>() {
                            @Override
                            public void onSuccess(StudyTask data) {
                                if (pendingImageBytes[0] != null
                                        && data != null
                                        && data.getId() != null) {
                                    CardImageStore.saveBytes(
                                            context,
                                            repo.getCurrentUid(),
                                            data.getId(),
                                            pendingImageBytes[0]);
                                }
                                sheet.dismiss();
                                showStyledFeedback(context, context.getString(R.string.sheet_card_added_feedback));
                            }

                            @Override
                            public void onError(String errorMessage) {
                                btnSave.setEnabled(true);
                                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
            } else {
                boolean recalcEf = CardDifficulty.shouldRecalculateInitialEaseFactor(editingTask);
                repo.updateTask(
                        editingTask.getId(),
                        chosenSubjectId,
                        title,
                        notes,
                        selectedDate[0],
                        difficulty,
                        starred,
                        recalcEf,
                        new FirestoreRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (pendingImageBytes[0] != null) {
                                    CardImageStore.saveBytes(
                                            context,
                                            repo.getCurrentUid(),
                                            editingTask.getId(),
                                            pendingImageBytes[0]);
                                } else if (removeExistingImage[0]) {
                                    CardImageStore.deleteImage(
                                            context,
                                            repo.getCurrentUid(),
                                            editingTask.getId());
                                }
                                sheet.dismiss();
                                showStyledFeedback(context, context.getString(R.string.sheet_card_updated_feedback));
                            }

                            @Override
                            public void onError(String errorMessage) {
                                btnSave.setEnabled(true);
                                Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
            }
        });

        sheet.setContentView(view);
        expandBottomSheet(sheet);
        sheet.show();
    }

    @Nullable
    private static ComponentActivity findComponentActivity(@Nullable Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof ComponentActivity) {
                return (ComponentActivity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }

    @NonNull
    private static String readSelectedDifficulty(@NonNull RadioGroup rgDifficulty) {
        int checkedId = rgDifficulty.getCheckedRadioButtonId();
        if (checkedId == R.id.rbDifficultyEasy) {
            return CardDifficulty.EASY;
        }
        if (checkedId == R.id.rbDifficultyHard) {
            return CardDifficulty.HARD;
        }
        return CardDifficulty.NORMAL;
    }

    /** Ensures bottom sheets expand fully on compact 16:9 screens and at 1.35x font scale. */
    public static void expandBottomSheet(@NonNull BottomSheetDialog sheet) {
        sheet.getBehavior().setSkipCollapsed(true);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    /**
     * Wraps an Activity context with an English LTR Configuration override while preserving its
     * window token so platform Date/TimePickerDialogs always match the app's English copy.
     *
     * <p>Also scopes JVM/Android default locales ({@link LocaleList}, {@link Locale.Category#DISPLAY},
     * and {@link Locale.Category#FORMAT}) to {@link Locale#US} for the lifetime of the picker so
     * platform delegates ({@code DatePickerCalendarDelegate}, {@code YearPickerView},
     * {@code TimePickerClockDelegate}, {@code RadialTimePickerView}) format digits, month titles,
     * weekday initials, and clock dials in English with ASCII digits. The original device locales
     * are restored automatically when the picker dialog is dismissed via
     * {@link #stylePickerDialog(Context, AlertDialog)}.
     */
    @NonNull
    public static Context createEnglishPickerContext(@NonNull Context context) {
        Locale pickerLocale = HumanCopyFormatter.activeDisplayLocale(context);
        acquirePickerLocale(pickerLocale);
        ContextThemeWrapper wrapped = new ContextThemeWrapper(context, R.style.Theme_ActiveRepetition);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocales(new LocaleList(pickerLocale));
        config.setLocale(pickerLocale);
        config.setLayoutDirection(Locale.US);
        wrapped.applyOverrideConfiguration(config);
        return wrapped;
    }

    /**
     * Reinforces Card Catalog button contrast (ar_primary_text), header text contrast
     * (ar_on_primary on ar_primary), DM Sans typography, LTR layout direction, and Gregorian
     * header formatting on platform Date/TimePickerDialogs across Android 7–16 and OEM skins.
     */
    public static void stylePickerDialog(@NonNull Context context, @NonNull AlertDialog dialog) {
        final Locale pickerLocale = HumanCopyFormatter.activeDisplayLocale(context);
        final boolean[] watchersAttached = new boolean[] { false };
        dialog.setOnDismissListener(d -> releaseEnglishPickerLocale());
        dialog.setOnShowListener(d -> {
            applyPickerDefaultLocale(pickerLocale);
            enforceLtrDirection(dialog);

            int btnColor = ThemeColors.resolve(context, R.attr.arPrimaryText);
            int onPrimary = ThemeColors.resolve(context, R.attr.arOnPrimary);
            Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);
            Button pos = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            Button neg = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
            if (pos != null) {
                pos.setText(context.getString(android.R.string.ok));
                pos.setAllCaps(false);
                pos.setTextColor(btnColor);
                if (dmMedium != null) pos.setTypeface(dmMedium);
            }
            if (neg != null) {
                neg.setText(context.getString(android.R.string.cancel));
                neg.setAllCaps(false);
                neg.setTextColor(btnColor);
                if (dmMedium != null) neg.setTypeface(dmMedium);
            }

            // Guarantee >= 4.5:1 ar_on_primary ink on the ar_primary header across OEM skins
            String[] headerIds = new String[] {
                    "date_picker_header_year", "date_picker_header_date",
                    "hours", "separator", "minutes", "am_label", "pm_label"
            };
            Resources sysRes = context.getResources();
            for (String idName : headerIds) {
                int resId = sysRes.getIdentifier(idName, "id", "android");
                if (resId != 0) {
                    View v = dialog.findViewById(resId);
                    if (v instanceof TextView) {
                        ((TextView) v).setTextColor(onPrimary);
                    }
                }
            }

            boolean attachWatchers = !watchersAttached[0];
            watchersAttached[0] = true;

            if (dialog instanceof DatePickerDialog) {
                enforceGregorianDatePickerHeader(
                        (DatePickerDialog) dialog, pickerLocale, sysRes, attachWatchers);
            } else if (dialog instanceof TimePickerDialog) {
                enforceEnglishTimePickerHeader(dialog, sysRes, attachWatchers);
            }
        });
    }

    private static void acquirePickerLocale(@NonNull Locale locale) {
        synchronized (LOCALE_LOCK) {
            if (sPickerLocaleDepth == 0) {
                sSavedLocaleList = LocaleList.getDefault();
                sSavedDisplayLocale = Locale.getDefault(Locale.Category.DISPLAY);
                sSavedFormatLocale = Locale.getDefault(Locale.Category.FORMAT);
            }
            sPickerLocaleDepth++;
            applyPickerDefaultLocale(locale);
        }
    }

    private static void applyPickerDefaultLocale(@NonNull Locale locale) {
        synchronized (LOCALE_LOCK) {
            LocaleList.setDefault(new LocaleList(locale));
            Locale.setDefault(locale);
            Locale.setDefault(Locale.Category.DISPLAY, locale);
            Locale.setDefault(Locale.Category.FORMAT, locale);
        }
    }

    private static void releaseEnglishPickerLocale() {
        synchronized (LOCALE_LOCK) {
            if (sPickerLocaleDepth <= 0) return;
            sPickerLocaleDepth--;
            if (sPickerLocaleDepth == 0) {
                if (sSavedLocaleList != null) {
                    LocaleList.setDefault(sSavedLocaleList);
                }
                if (sSavedDisplayLocale != null) {
                    Locale.setDefault(Locale.Category.DISPLAY, sSavedDisplayLocale);
                }
                if (sSavedFormatLocale != null) {
                    Locale.setDefault(Locale.Category.FORMAT, sSavedFormatLocale);
                }
                sSavedLocaleList = null;
                sSavedDisplayLocale = null;
                sSavedFormatLocale = null;
            }
        }
    }

    private static void enforceLtrDirection(@NonNull AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window != null && window.getDecorView() != null) {
            window.getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        }
    }

    /**
     * Platform/OEM DatePickerCalendarDelegate (notably HyperOS Android 14–16) can still format
     * date_picker_header_date via system ICU ULocale (e.g. "Jum, 27 Nov" in Indonesian or Arabic
     * digits/month names) even when the dialog Context overrides Locale.US. Reformatting the header
     * TextViews synchronously on show and via TextWatcher keeps the header 100% English with zero
     * flicker on every date or year selection.
     */
    private static void enforceGregorianDatePickerHeader(
            @NonNull DatePickerDialog dateDialog,
            @NonNull Locale pickerLocale,
            @NonNull Resources sysRes,
            boolean attachWatchers
    ) {
        final DatePicker dp = dateDialog.getDatePicker();
        if (dp == null) return;
        dp.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        int yearId = sysRes.getIdentifier("date_picker_header_year", "id", "android");
        if (yearId != 0) {
            enforceNormalizedText(
                    dateDialog.findViewById(yearId),
                    cur -> formatPickerHeaderYear(dp.getYear()),
                    attachWatchers
            );
        }

        int dateId = sysRes.getIdentifier("date_picker_header_date", "id", "android");
        if (dateId != 0) {
            enforceNormalizedText(
                    dateDialog.findViewById(dateId),
                    cur -> formatPickerHeaderDate(
                            dp.getYear(), dp.getMonth(), dp.getDayOfMonth(), pickerLocale),
                    attachWatchers
            );
        }
    }

    /**
     * Ensures TimePickerDialog header fields use ASCII digits, ":" separator (never Indonesian "."),
     * English "AM"/"PM" labels (when shown), and LTR layout direction under Arabic/Indonesian locales.
     */
    private static void enforceEnglishTimePickerHeader(
            @NonNull AlertDialog dialog,
            @NonNull Resources sysRes,
            boolean attachWatchers
    ) {
        int pickerId = sysRes.getIdentifier("timePicker", "id", "android");
        if (pickerId != 0) {
            View tp = dialog.findViewById(pickerId);
            if (tp != null) {
                tp.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            }
        }

        String[] digitFieldIds = new String[] { "hours", "minutes" };
        for (String idName : digitFieldIds) {
            int resId = sysRes.getIdentifier(idName, "id", "android");
            if (resId != 0) {
                enforceNormalizedText(dialog.findViewById(resId), TaskDialogHelper::toAsciiDigits, attachWatchers);
            }
        }

        String[] sepIds = new String[] { "separator", "input_separator" };
        for (String idName : sepIds) {
            int resId = sysRes.getIdentifier(idName, "id", "android");
            if (resId != 0) {
                enforceNormalizedText(dialog.findViewById(resId), cur -> ":", attachWatchers);
            }
        }

        int amId = sysRes.getIdentifier("am_label", "id", "android");
        if (amId != 0) {
            enforceNormalizedText(dialog.findViewById(amId), cur -> "AM", attachWatchers);
        }

        int pmId = sysRes.getIdentifier("pm_label", "id", "android");
        if (pmId != 0) {
            enforceNormalizedText(dialog.findViewById(pmId), cur -> "PM", attachWatchers);
        }
    }

    private interface TextNormalizer {
        @NonNull String normalize(@NonNull String current);
    }

    private static void enforceNormalizedText(
            @Nullable View view,
            @NonNull TextNormalizer normalizer,
            boolean attachWatcher
    ) {
        if (!(view instanceof TextView)) return;
        final TextView tv = (TextView) view;
        final boolean[] updating = new boolean[] { false };
        CharSequence initial = tv.getText();
        String initialStr = initial != null ? initial.toString() : "";
        String expected = normalizer.normalize(initialStr);
        if (!expected.equals(initialStr)) {
            updating[0] = true;
            tv.setText(expected);
            updating[0] = false;
        }
        if (!attachWatcher) return;
        tv.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (updating[0] || s == null) return;
                String cur = s.toString();
                String normalized = normalizer.normalize(cur);
                if (!normalized.equals(cur)) {
                    updating[0] = true;
                    tv.setText(normalized);
                    updating[0] = false;
                }
            }
        });
    }

    @NonNull
    public static String formatPickerHeaderYear(int year) {
        return String.format(Locale.US, "%d", year);
    }

    @NonNull
    public static String formatPickerHeaderDate(int year, int monthZeroBased, int dayOfMonth) {
        return formatPickerHeaderDate(year, monthZeroBased, dayOfMonth, Locale.US);
    }

    @NonNull
    public static String formatPickerHeaderDate(
            int year,
            int monthZeroBased,
            int dayOfMonth,
            @NonNull Locale displayLocale
    ) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(year, monthZeroBased, dayOfMonth, 12, 0, 0);
        return new SimpleDateFormat("EEE, MMM d", displayLocale).format(cal.getTime());
    }

    @NonNull
    public static String toAsciiDigits(@Nullable CharSequence input) {
        if (input == null || input.length() == 0) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch >= '0' && ch <= '9') {
                sb.append(ch);
            } else if (Character.isDigit(ch)) {
                int digit = Character.digit(ch, 10);
                sb.append(digit >= 0 && digit <= 9 ? (char) ('0' + digit) : ch);
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static void showStyledFeedback(@NonNull Context context, @NonNull String message) {
        showStyledFeedbackWithAction(context, message, null, null);
    }

    public static void showStyledFeedbackWithAction(
            @NonNull Context context,
            @NonNull String message,
            @Nullable String actionLabel,
            @Nullable Runnable onAction
    ) {
        Activity activity = findActivity(context);
        if (activity == null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            return;
        }
        View root = activity.findViewById(android.R.id.content);
        if (root == null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            return;
        }
        int duration = (actionLabel != null && onAction != null) ? 6000 : Snackbar.LENGTH_SHORT;
        Snackbar bar = Snackbar.make(root, message, duration);
        bar.setBackgroundTint(ThemeColors.resolve(activity, R.attr.arTextPrimary));
        bar.setTextColor(ThemeColors.resolve(activity, R.attr.arOnInk));
        if (actionLabel != null && onAction != null) {
            bar.setActionTextColor(ThemeColors.resolve(activity, R.attr.arPrimary));
            bar.setAction(actionLabel, v -> onAction.run());
        }
        TextView snackText = bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        if (snackText != null) {
            try {
                Typeface dmMedium = ResourcesCompat.getFont(activity, R.font.dm_sans_medium);
                if (dmMedium != null) snackText.setTypeface(dmMedium);
            } catch (Exception ignored) {}
        }
        View dock = activity.findViewById(R.id.floatingNavDock);
        if (dock != null && dock.getVisibility() == View.VISIBLE) {
            bar.setAnchorView(dock);
        }
        bar.show();
    }

    @Nullable
    private static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) return (Activity) current;
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }
}
