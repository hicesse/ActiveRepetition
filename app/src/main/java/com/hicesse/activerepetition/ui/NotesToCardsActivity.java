package com.hicesse.activerepetition.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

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
import com.hicesse.activerepetition.domain.NotesGenerationPolicy;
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

        findViewById(R.id.btnNotesBack).setOnClickListener(v -> finish());

        scrollView = findViewById(R.id.scrollNotesToCards);
        spinnerSubject = findViewById(R.id.spinnerNotesSubject);
        txtCardCount = findViewById(R.id.txtNotesCardCount);
        sliderCardCount = findViewById(R.id.sliderNotesCardCount);
        rgDifficulty = findViewById(R.id.rgNotesDifficulty);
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
        recyclerDrafts.setAdapter(adapter);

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

        listenSubjects();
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
        tilStudyNotes.setError(null);

        isGenerating = true;
        btnGenerate.setEnabled(false);
        layoutLoading.setVisibility(View.VISIBLE);
        layoutError.setVisibility(View.GONE);
        layoutDraftsSection.setVisibility(View.GONE);

        String subjectName = targetSubject.getTitle() != null
                ? targetSubject.getTitle()
                : preferredSubjectTitle;

        // Hard Rule 7: pass null StudyContextSnapshot so existing cards never leave the device.
        apiClient.generateCardsFromNotes(
                this,
                validation.getNormalizedNotes(),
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
