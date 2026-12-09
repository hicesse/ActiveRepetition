package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistApiClient;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ai.EditableDraftCard;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.DocumentTextExtractor;
import com.hicesse.activerepetition.domain.NotesGenerationPolicy;
import com.hicesse.activerepetition.lock.AppLockSessionTracker;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.List;

/**
 * Guided AI notes-to-cards flow (F4): paste notes (<= 4,000 chars), choose subject + card count,
 * read explicit privacy consent notice, review/edit/deselect AI drafts, and batch-save selected cards.
 */
public class NotesToCardsActivity extends AppCompatActivity {

    public static final String EXTRA_SUBJECT_ID = "notes_subject_id";
    public static final String EXTRA_SUBJECT_TITLE = "notes_subject_title";

    private static final String STATE_CARD_COUNT = "state_notes_card_count";
    private static final String STATE_PREFERRED_SUBJECT_ID = "state_notes_subject_id";
    private static final String STATE_AI_REPLY = "state_notes_ai_reply";
    private static final String STATE_DRAFT_TITLES = "state_notes_draft_titles";
    private static final String STATE_DRAFT_NOTES = "state_notes_draft_notes";
    private static final String STATE_DRAFT_SUBJECTS = "state_notes_draft_subjects";
    private static final String STATE_DRAFT_SELECTED = "state_notes_draft_selected";

    @NonNull
    public static Intent createIntent(
            @NonNull Context context,
            @Nullable String activeSubjectId,
            @Nullable String activeSubjectTitle
    ) {
        Intent intent = new Intent(context, NotesToCardsActivity.class);
        if (activeSubjectId != null) {
            intent.putExtra(EXTRA_SUBJECT_ID, activeSubjectId);
        }
        if (activeSubjectTitle != null) {
            intent.putExtra(EXTRA_SUBJECT_TITLE, activeSubjectTitle);
        }
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return intent;
    }

    private FirestoreRepository repo;
    private ArchivistApiClient apiClient;
    private ListenerRegistration subjectsReg;

    private final List<Subject> subjects = new ArrayList<>();
    @Nullable
    private String preferredSubjectId;
    @Nullable
    private String preferredSubjectTitle;

    private NestedScrollView scrollView;
    private Spinner spinnerSubject;
    private TextView txtCardCount;
    private Slider sliderCardCount;
    private RadioGroup rgDifficulty;
    private MaterialButton btnUploadFile;
    private MaterialButton btnAttachPhoto;
    private TextView txtFileStatus;
    private View layoutImagePreview;
    private ImageView imgPreview;
    private TextView txtImageMeta;
    private ImageButton btnRemoveImage;
    private TextInputLayout tilStudyNotes;
    private TextInputEditText edtStudyNotes;
    private MaterialButton btnGenerate;
    private View layoutLoading;
    private View layoutError;
    private TextView txtErrorDetail;
    private MaterialButton btnRetry;
    private MaterialButton btnAddManually;
    private View layoutDraftsSection;
    private TextView txtAiReply;
    private TextView txtDraftCount;
    private MaterialButton btnToggleAll;
    private RecyclerView recyclerDrafts;
    private MaterialButton btnSaveSelected;
    private EditableDraftAdapter adapter;

    private int desiredCardCount = NotesGenerationPolicy.DEFAULT_CARD_COUNT;
    private boolean isGenerating = false;
    private boolean isSaving = false;
    @Nullable private StudyImageHelper.PreparedImage attachedImage;

    private final ActivityResultLauncher<Intent> uploadDocLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null || isFinishing() || isDestroyed()) {
                    return;
                }
                setUploadButtonsEnabled(false);
                if (txtFileStatus != null) {
                    txtFileStatus.setVisibility(View.VISIBLE);
                    txtFileStatus.setText(R.string.doc_reading_status);
                }
                DocumentImportHelper.extractDocumentDetailedAsync(
                        this,
                        uri,
                        NotesGenerationPolicy.MAX_NOTES_CHARS,
                        new DocumentImportHelper.DetailedCallback() {
                            @Override
                            public void onSuccess(
                                    @NonNull String fileName,
                                    @NonNull DocumentTextExtractor.ExtractionResult res
                            ) {
                                if (isFinishing() || isDestroyed()) return;
                                setUploadButtonsEnabled(true);
                                edtStudyNotes.setText(res.getText());
                                tilStudyNotes.setError(null);
                                if (txtFileStatus != null) {
                                    txtFileStatus.setVisibility(View.VISIBLE);
                                    txtFileStatus.setText(getString(
                                            R.string.doc_loaded_badge,
                                            fileName,
                                            res.getText().length()));
                                }
                                TactileFeedback.playSuccess(btnUploadFile);
                                if (res.isTruncated()) {
                                    TaskDialogHelper.showStyledFeedback(
                                            NotesToCardsActivity.this,
                                            getString(
                                                    R.string.doc_loaded_truncated,
                                                    fileName,
                                                    res.getText().length()));
                                }
                            }

                            @Override
                            public void onError(
                                    @NonNull String fileName,
                                    @NonNull DocumentTextExtractor.FileKind fileKind,
                                    @NonNull DocumentTextExtractor.ErrorCode errorCode,
                                    @NonNull String localizedMessage
                            ) {
                                if (isFinishing() || isDestroyed()) return;
                                // Seamless multimodal fallback for scanned PDFs with no embedded text
                                if (fileKind == DocumentTextExtractor.FileKind.PDF
                                        && errorCode == DocumentTextExtractor.ErrorCode.NO_EXTRACTABLE_TEXT) {
                                    if (txtFileStatus != null) {
                                        txtFileStatus.setVisibility(View.VISIBLE);
                                        txtFileStatus.setText(R.string.notes_photo_processing);
                                    }
                                    StudyImageHelper.renderScannedPdfFirstPageAsync(
                                            NotesToCardsActivity.this,
                                            uri,
                                            fileName,
                                            new StudyImageHelper.Callback() {
                                                @Override
                                                public void onSuccess(@NonNull StudyImageHelper.PreparedImage image) {
                                                    if (isFinishing() || isDestroyed()) return;
                                                    setUploadButtonsEnabled(true);
                                                    attachPreparedImage(
                                                            image,
                                                            getString(R.string.notes_scanned_pdf_attached));
                                                }

                                                @Override
                                                public void onError(@NonNull String imgErr) {
                                                    if (isFinishing() || isDestroyed()) return;
                                                    setUploadButtonsEnabled(true);
                                                    if (txtFileStatus != null) {
                                                        txtFileStatus.setVisibility(View.GONE);
                                                    }
                                                    TaskDialogHelper.showStyledFeedback(
                                                            NotesToCardsActivity.this, localizedMessage);
                                                }
                                            });
                                    return;
                                }

                                setUploadButtonsEnabled(true);
                                if (txtFileStatus != null) {
                                    txtFileStatus.setVisibility(View.GONE);
                                }
                                TaskDialogHelper.showStyledFeedback(
                                        NotesToCardsActivity.this, localizedMessage);
                            }
                        });
            });

    private final ActivityResultLauncher<Intent> pickPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null || isFinishing() || isDestroyed()) {
                    return;
                }
                setUploadButtonsEnabled(false);
                if (txtFileStatus != null) {
                    txtFileStatus.setVisibility(View.VISIBLE);
                    txtFileStatus.setText(R.string.notes_photo_processing);
                }
                StudyImageHelper.prepareImageFromUriAsync(
                        this,
                        uri,
                        new StudyImageHelper.Callback() {
                            @Override
                            public void onSuccess(@NonNull StudyImageHelper.PreparedImage image) {
                                if (isFinishing() || isDestroyed()) return;
                                setUploadButtonsEnabled(true);
                                attachPreparedImage(image, null);
                            }

                            @Override
                            public void onError(@NonNull String localizedMessage) {
                                if (isFinishing() || isDestroyed()) return;
                                setUploadButtonsEnabled(true);
                                if (txtFileStatus != null) {
                                    txtFileStatus.setVisibility(View.GONE);
                                }
                                TaskDialogHelper.showStyledFeedback(
                                        NotesToCardsActivity.this, localizedMessage);
                            }
                        });
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes_to_cards);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootNotesToCards));
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        repo = new FirestoreRepository();
        apiClient = new ArchivistApiClient();

        if (repo.getCurrentUid() == null) {
            finish();
            return;
        }

        preferredSubjectId = getIntent().getStringExtra(EXTRA_SUBJECT_ID);
        preferredSubjectTitle = getIntent().getStringExtra(EXTRA_SUBJECT_TITLE);
        if (savedInstanceState != null) {
            desiredCardCount = NotesGenerationPolicy.clampCardCount(
                    savedInstanceState.getInt(STATE_CARD_COUNT, NotesGenerationPolicy.DEFAULT_CARD_COUNT));
            String savedSubId = savedInstanceState.getString(STATE_PREFERRED_SUBJECT_ID);
            if (savedSubId != null && !savedSubId.isEmpty()) {
                preferredSubjectId = savedSubId;
            }
        }

        findViewById(R.id.btnNotesBack).setOnClickListener(v -> finish());

        scrollView = findViewById(R.id.scrollNotesToCards);
        spinnerSubject = findViewById(R.id.spinnerNotesSubject);
        txtCardCount = findViewById(R.id.txtNotesCardCount);
        sliderCardCount = findViewById(R.id.sliderNotesCardCount);
        rgDifficulty = findViewById(R.id.rgNotesDifficulty);
        btnUploadFile = findViewById(R.id.btnNotesUploadFile);
        btnAttachPhoto = findViewById(R.id.btnNotesAttachPhoto);
        txtFileStatus = findViewById(R.id.txtNotesFileStatus);
        layoutImagePreview = findViewById(R.id.layoutNotesImagePreview);
        imgPreview = findViewById(R.id.imgNotesPreview);
        txtImageMeta = findViewById(R.id.txtNotesImageMeta);
        btnRemoveImage = findViewById(R.id.btnNotesRemoveImage);
        tilStudyNotes = findViewById(R.id.tilStudyNotes);
        edtStudyNotes = findViewById(R.id.edtStudyNotes);
        btnGenerate = findViewById(R.id.btnGenerateFromNotes);
        layoutLoading = findViewById(R.id.layoutNotesLoading);
        layoutError = findViewById(R.id.layoutNotesError);
        txtErrorDetail = findViewById(R.id.txtNotesErrorDetail);
        btnRetry = findViewById(R.id.btnNotesRetry);
        btnAddManually = findViewById(R.id.btnNotesAddManually);
        layoutDraftsSection = findViewById(R.id.layoutNotesDraftsSection);
        txtAiReply = findViewById(R.id.txtNotesAiReply);
        txtDraftCount = findViewById(R.id.txtNotesDraftCount);
        btnToggleAll = findViewById(R.id.btnNotesToggleAll);
        recyclerDrafts = findViewById(R.id.recyclerEditableDrafts);
        btnSaveSelected = findViewById(R.id.btnSaveSelectedCards);

        txtCardCount.setText(getString(R.string.notes_card_count_format, desiredCardCount));
        sliderCardCount.setValue(desiredCardCount);
        sliderCardCount.addOnChangeListener((slider, value, fromUser) -> {
            desiredCardCount = NotesGenerationPolicy.clampCardCount(Math.round(value));
            txtCardCount.setText(getString(R.string.notes_card_count_format, desiredCardCount));
        });

        adapter = new EditableDraftAdapter(this::updateDraftSummaryUi);
        recyclerDrafts.setLayoutManager(new LinearLayoutManager(this));
        TactileFeedback.attachPressSpring(
                btnGenerate, btnSaveSelected, btnRetry, btnAddManually, btnUploadFile, btnAttachPhoto);
        recyclerDrafts.setAdapter(adapter);

        if (btnUploadFile != null) {
            btnUploadFile.setOnClickListener(v -> {
                if (isGenerating || isSaving) return;
                TactileFeedback.playTap(v);
                AppLockSessionTracker.suppressNextBackgroundLock();
                uploadDocLauncher.launch(DocumentImportHelper.createOpenDocumentIntent());
            });
        }
        if (btnAttachPhoto != null) {
            btnAttachPhoto.setOnClickListener(v -> {
                if (isGenerating || isSaving) return;
                TactileFeedback.playTap(v);
                AppLockSessionTracker.suppressNextBackgroundLock();
                pickPhotoLauncher.launch(StudyImageHelper.createPickImageIntent());
            });
        }
        if (btnRemoveImage != null) {
            btnRemoveImage.setOnClickListener(v -> {
                TactileFeedback.playTap(v);
                clearAttachedImage();
            });
        }

        btnGenerate.setOnClickListener(v -> submitNotesGeneration());
        btnRetry.setOnClickListener(v -> submitNotesGeneration());
        btnAddManually.setOnClickListener(v -> openManualCardFallback());
        btnToggleAll.setOnClickListener(v -> {
            boolean selectAll = !adapter.areAllSelected();
            adapter.setAllSelected(selectAll);
        });
        btnSaveSelected.setOnClickListener(v -> saveSelectedDrafts());

        if (!ArchivistConfigPreferences.isAiEnabled(this)) {
            btnGenerate.setEnabled(false);
            showUnavailableError(getString(R.string.notes_ai_paused_error));
        }

        if (savedInstanceState != null) {
            restoreDraftsFromState(savedInstanceState);
        }

        listenSubjects();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CARD_COUNT, desiredCardCount);
        Subject selectedSubject = getSelectedSubject();
        if (selectedSubject != null && selectedSubject.getId() != null) {
            outState.putString(STATE_PREFERRED_SUBJECT_ID, selectedSubject.getId());
        } else if (preferredSubjectId != null) {
            outState.putString(STATE_PREFERRED_SUBJECT_ID, preferredSubjectId);
        }
        List<EditableDraftCard> drafts = adapter != null ? adapter.getDrafts() : null;
        if (drafts != null && !drafts.isEmpty()
                && layoutDraftsSection.getVisibility() == View.VISIBLE) {
            outState.putString(STATE_AI_REPLY,
                    txtAiReply.getText() != null ? txtAiReply.getText().toString() : "");
            ArrayList<String> titles = new ArrayList<>(drafts.size());
            ArrayList<String> notes = new ArrayList<>(drafts.size());
            ArrayList<String> suggested = new ArrayList<>(drafts.size());
            boolean[] selectedFlags = new boolean[drafts.size()];
            for (int i = 0; i < drafts.size(); i++) {
                EditableDraftCard d = drafts.get(i);
                titles.add(d.getTitle());
                notes.add(d.getNotes());
                suggested.add(d.getSuggestedSubject());
                selectedFlags[i] = d.isSelected();
            }
            outState.putStringArrayList(STATE_DRAFT_TITLES, titles);
            outState.putStringArrayList(STATE_DRAFT_NOTES, notes);
            outState.putStringArrayList(STATE_DRAFT_SUBJECTS, suggested);
            outState.putBooleanArray(STATE_DRAFT_SELECTED, selectedFlags);
        }
    }

    private void restoreDraftsFromState(@NonNull Bundle state) {
        ArrayList<String> titles = state.getStringArrayList(STATE_DRAFT_TITLES);
        ArrayList<String> notes = state.getStringArrayList(STATE_DRAFT_NOTES);
        ArrayList<String> suggested = state.getStringArrayList(STATE_DRAFT_SUBJECTS);
        boolean[] selectedFlags = state.getBooleanArray(STATE_DRAFT_SELECTED);
        if (titles == null || titles.isEmpty()) {
            return;
        }
        List<EditableDraftCard> restored = new ArrayList<>(titles.size());
        for (int i = 0; i < titles.size(); i++) {
            String t = titles.get(i) != null ? titles.get(i) : "";
            String n = (notes != null && i < notes.size() && notes.get(i) != null) ? notes.get(i) : "";
            String s = (suggested != null && i < suggested.size() && suggested.get(i) != null) ? suggested.get(i) : "";
            boolean sel = selectedFlags == null || i >= selectedFlags.length || selectedFlags[i];
            EditableDraftCard card = new EditableDraftCard(t, n, s, sel);
            restored.add(card);
        }
        layoutError.setVisibility(View.GONE);
        layoutDraftsSection.setVisibility(View.VISIBLE);
        txtAiReply.setText(state.getString(STATE_AI_REPLY, ""));
        adapter.setDrafts(restored);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (subjectsReg != null) {
            subjectsReg.remove();
            subjectsReg = null;
        }
        if (apiClient != null) {
            apiClient.shutdown();
        }
        clearAttachedImage();
    }

    private void setUploadButtonsEnabled(boolean enabled) {
        if (btnUploadFile != null) btnUploadFile.setEnabled(enabled);
        if (btnAttachPhoto != null) btnAttachPhoto.setEnabled(enabled);
    }

    private void attachPreparedImage(
            @NonNull StudyImageHelper.PreparedImage prepared,
            @Nullable String optionalFeedbackMsg
    ) {
        clearAttachedImage();
        attachedImage = prepared;
        tilStudyNotes.setError(null);
        if (txtFileStatus != null) {
            txtFileStatus.setVisibility(View.GONE);
        }
        if (layoutImagePreview != null) {
            layoutImagePreview.setVisibility(View.VISIBLE);
        }
        if (imgPreview != null) {
            imgPreview.setImageBitmap(prepared.getPreviewBitmap());
        }
        if (txtImageMeta != null) {
            int kb = Math.max(1, (prepared.getByteLength() + 512) / 1024);
            txtImageMeta.setText(getString(
                    R.string.notes_photo_attached_meta,
                    prepared.getDisplayName(),
                    kb));
        }
        TactileFeedback.playSuccess(layoutImagePreview != null ? layoutImagePreview : btnAttachPhoto);
        if (optionalFeedbackMsg != null && !optionalFeedbackMsg.isEmpty()) {
            TaskDialogHelper.showStyledFeedback(this, optionalFeedbackMsg);
        }
    }

    private void clearAttachedImage() {
        if (imgPreview != null) {
            imgPreview.setImageDrawable(null);
        }
        if (attachedImage != null) {
            android.graphics.Bitmap bmp = attachedImage.getPreviewBitmap();
            if (!bmp.isRecycled()) {
                bmp.recycle();
            }
            attachedImage = null;
        }
        if (layoutImagePreview != null) {
            layoutImagePreview.setVisibility(View.GONE);
        }
    }

    private void listenSubjects() {
        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                if (isFinishing() || isDestroyed()) return;
                subjects.clear();
                if (items != null) {
                    subjects.addAll(items);
                }
                bindSubjectSpinner();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                if (subjects.isEmpty()) {
                    showUnavailableError(errorMessage);
                }
            }
        });
    }

    private void bindSubjectSpinner() {
        int preselectIdx = 0;
        for (int i = 0; i < subjects.size(); i++) {
            Subject s = subjects.get(i);
            if (preferredSubjectId != null && preferredSubjectId.equals(s.getId())) {
                preselectIdx = i;
                break;
            }
        }
        ArrayAdapter<Subject> spinnerAdapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_subject, subjects);
        spinnerAdapter.setDropDownViewResource(R.layout.item_spinner_subject);
        spinnerSubject.setAdapter(spinnerAdapter);
        if (!subjects.isEmpty()) {
            spinnerSubject.setSelection(preselectIdx);
        }
    }

    @Nullable
    private Subject getSelectedSubject() {
        if (subjects.isEmpty()) {
            return null;
        }
        int pos = spinnerSubject.getSelectedItemPosition();
        if (pos >= 0 && pos < subjects.size()) {
            return subjects.get(pos);
        }
        return subjects.get(0);
    }

    private void submitNotesGeneration() {
        if (isGenerating || isSaving) return;
        if (!ArchivistConfigPreferences.isAiEnabled(this)) {
            showUnavailableError(getString(R.string.notes_ai_paused_error));
            return;
        }

        Subject targetSubject = getSelectedSubject();
        if (targetSubject == null) {
            TaskDialogHelper.showStyledFeedback(this, getString(R.string.notes_need_subject_first));
            return;
        }

        String rawNotes = edtStudyNotes.getText() != null ? edtStudyNotes.getText().toString() : "";
        String normalizedNotes;
        if (attachedImage != null) {
            normalizedNotes = rawNotes.trim();
            if (normalizedNotes.length() > NotesGenerationPolicy.MAX_NOTES_CHARS) {
                tilStudyNotes.setError(getString(R.string.notes_too_long_error));
                return;
            }
        } else {
            NotesGenerationPolicy.NotesValidationResult validation =
                    NotesGenerationPolicy.validateNotes(rawNotes);
            if (validation.getStatus() == NotesGenerationPolicy.ValidationStatus.TOO_SHORT) {
                tilStudyNotes.setError(getString(R.string.notes_too_short_error));
                return;
            }
            if (validation.getStatus() == NotesGenerationPolicy.ValidationStatus.TOO_LONG) {
                tilStudyNotes.setError(getString(R.string.notes_too_long_error));
                return;
            }
            normalizedNotes = validation.getNormalizedNotes();
        }
        tilStudyNotes.setError(null);

        isGenerating = true;
        btnGenerate.setEnabled(false);
        layoutLoading.setVisibility(View.VISIBLE);
        layoutError.setVisibility(View.GONE);
        layoutDraftsSection.setVisibility(View.GONE);

        String subjectName = targetSubject.getTitle() != null
                ? targetSubject.getTitle()
                : preferredSubjectTitle;

        String imgBase64 = attachedImage != null ? attachedImage.getBase64() : null;
        String imgMime = attachedImage != null ? attachedImage.getMimeType() : null;

        // Hard Rule 7: pass null StudyContextSnapshot so existing cards never leave the device.
        apiClient.generateCardsFromNotesOrImage(
                this,
                normalizedNotes,
                imgBase64,
                imgMime,
                desiredCardCount,
                subjectName,
                null,
                new ArchivistApiClient.Callback() {
                    @Override
                    public void onSuccess(@NonNull ArchivistApiClient.ChatResponse response) {
                        if (isFinishing() || isDestroyed()) return;
                        isGenerating = false;
                        btnGenerate.setEnabled(true);
                        layoutLoading.setVisibility(View.GONE);

                        List<EditableDraftCard> drafts =
                                EditableDraftCard.fromDraftCards(response.getCards());
                        if (drafts.isEmpty()) {
                            String msg = response.getReply().trim().isEmpty()
                                    ? getString(R.string.notes_no_valid_cards_returned)
                                    : response.getReply();
                            showUnavailableError(msg);
                            return;
                        }

                        layoutError.setVisibility(View.GONE);
                        layoutDraftsSection.setVisibility(View.VISIBLE);
                        txtAiReply.setText(response.getReply());
                        adapter.setDrafts(drafts);
                        scrollView.post(() -> scrollView.smoothScrollTo(0, layoutDraftsSection.getTop()));
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (isFinishing() || isDestroyed()) return;
                        isGenerating = false;
                        btnGenerate.setEnabled(true);
                        layoutLoading.setVisibility(View.GONE);
                        showUnavailableError(message);
                    }
                }
        );
    }

    private void showUnavailableError(@Nullable String detail) {
        layoutError.setVisibility(View.VISIBLE);
        layoutDraftsSection.setVisibility(View.GONE);
        String msg = (detail != null && !detail.trim().isEmpty())
                ? detail.trim()
                : getString(R.string.notes_ai_unavailable_body);
        txtErrorDetail.setText(msg);
    }

    private void openManualCardFallback() {
        Subject selected = getSelectedSubject();
        String chosenSubjectId = selected != null ? selected.getId() : preferredSubjectId;
        TaskDialogHelper.showTaskDialog(
                this,
                repo,
                subjects,
                chosenSubjectId,
                null,
                DateUtils.tomorrowStr(DateUtils.todayStr())
        );
    }

    private void updateDraftSummaryUi() {
        List<EditableDraftCard> all = adapter.getDrafts();
        List<EditableDraftCard> validSelected = NotesGenerationPolicy.filterSelectedValid(all);
        int selectedValidCount = validSelected.size();

        txtDraftCount.setText(getString(
                R.string.notes_drafts_header_format,
                selectedValidCount,
                all.size()
        ));
        btnToggleAll.setText(adapter.areAllSelected()
                ? R.string.notes_deselect_all
                : R.string.notes_select_all);

        btnSaveSelected.setEnabled(selectedValidCount > 0 && !isSaving);
        if (selectedValidCount == 0) {
            btnSaveSelected.setText(R.string.notes_save_none_cta);
        } else if (selectedValidCount == 1) {
            btnSaveSelected.setText(R.string.notes_save_one_card);
        } else {
            btnSaveSelected.setText(getString(
                    R.string.notes_save_selected_format, selectedValidCount));
        }
    }

    private void saveSelectedDrafts() {
        if (isSaving || isGenerating) return;
        Subject targetSubject = getSelectedSubject();
        if (targetSubject == null || targetSubject.getId() == null) {
            TaskDialogHelper.showStyledFeedback(this, getString(R.string.notes_need_subject_first));
            return;
        }

        List<EditableDraftCard> selected =
                NotesGenerationPolicy.filterSelectedValid(adapter.getDrafts());
        if (selected.isEmpty()) {
            TaskDialogHelper.showStyledFeedback(this, getString(R.string.notes_draft_title_required_notice));
            return;
        }

        String difficulty = readSelectedDifficulty();
        String defaultDue = DateUtils.tomorrowStr(DateUtils.todayStr());
        List<FirestoreRepository.NewCardDraft> batch = new ArrayList<>(selected.size());
        for (EditableDraftCard draft : selected) {
            batch.add(new FirestoreRepository.NewCardDraft(
                    draft.getTitle().trim(),
                    draft.getNotes().trim(),
                    defaultDue,
                    difficulty,
                    false
            ));
        }

        isSaving = true;
        btnSaveSelected.setEnabled(false);

        String subjectTitle = targetSubject.getTitle() != null ? targetSubject.getTitle() : "";
        repo.createTasksBatch(targetSubject.getId(), batch, new FirestoreRepository.Callback<Integer>() {
            @Override
            public void onSuccess(Integer savedCount) {
                if (isFinishing() || isDestroyed()) return;
                isSaving = false;
                TactileFeedback.playSuccess(btnSaveSelected);
                int count = savedCount != null ? savedCount : batch.size();
                TaskDialogHelper.showStyledFeedback(
                        NotesToCardsActivity.this,
                        getString(R.string.notes_saved_batch_feedback, count, subjectTitle)
                );
                finish();
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                isSaving = false;
                updateDraftSummaryUi();
                TaskDialogHelper.showStyledFeedback(NotesToCardsActivity.this, errorMessage);
            }
        });
    }

    @NonNull
    private String readSelectedDifficulty() {
        int id = rgDifficulty.getCheckedRadioButtonId();
        if (id == R.id.rbNotesDifficultyEasy) {
            return CardDifficulty.EASY;
        }
        if (id == R.id.rbNotesDifficultyHard) {
            return CardDifficulty.HARD;
        }
        return CardDifficulty.NORMAL;
    }
}
