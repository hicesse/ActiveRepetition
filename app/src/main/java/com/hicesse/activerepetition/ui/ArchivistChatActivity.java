package com.hicesse.activerepetition.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.ListenerRegistration;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistApiClient;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;
import com.hicesse.activerepetition.ai.ChatCachePreferences;
import com.hicesse.activerepetition.ai.ChatCacheStore;
import com.hicesse.activerepetition.ai.ChatMessage;
import com.hicesse.activerepetition.ai.ChatRetentionPolicy;
import com.hicesse.activerepetition.ai.DraftCard;
import com.hicesse.activerepetition.ai.StudyContextSnapshot;
import com.hicesse.activerepetition.data.FirestoreRepository;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Card #00 · Archivist AI chat screen.
 * History is stored locally per-UID in app-private storage (zero Firestore chat writes);
 * drafted flashcards can be saved to Firestore Subjects with a single tap.
 */
public class ArchivistChatActivity extends AppCompatActivity {

    public static final String EXTRA_REVEAL_CENTER_X = "card00_reveal_cx";
    public static final String EXTRA_REVEAL_CENTER_Y = "card00_reveal_cy";
    private static final long REVEAL_ENTER_MS = 300L;
    private static final long REVEAL_EXIT_MS = 230L;

    private static final String[] NEW_SUBJECT_COLORS = new String[] {
            "#C07F5A", "#4A90E2", "#2F7D6D", "#A0653B", "#7B5EA7", "#B85C4F"
    };

    private FirestoreRepository repo;
    private ArchivistApiClient apiClient;
    private StudyContextSnapshot snapshot;
    @Nullable
    private String currentUid;

    private final List<ChatMessage> messages = new ArrayList<>();
    private final List<Subject> subjects = new ArrayList<>();
    @Nullable
    private ListenerRegistration subjectsReg;

    private View rootView;
    private View scrollEmpty;
    private RecyclerView recyclerMessages;
    private ArchivistChatAdapter adapter;
    private View layoutTyping;
    private View layoutError;
    private TextView txtError;
    private EditText edtPrompt;
    private MaterialButton btnSend;

    private boolean isSending = false;
    private boolean hasRevealOrigin = false;
    private int revealScreenX = -1;
    private int revealScreenY = -1;
    private boolean isClosing = false;

    @NonNull
    public static Intent createIntent(
            @NonNull Context context,
            @NonNull StudyContextSnapshot snapshot
    ) {
        return createIntent(context, snapshot, -1, -1);
    }

    @NonNull
    public static Intent createIntent(
            @NonNull Context context,
            @NonNull StudyContextSnapshot snapshot,
            int revealCenterX,
            int revealCenterY
    ) {
        Intent intent = new Intent(context, ArchivistChatActivity.class);
        snapshot.writeToIntent(intent);
        if (revealCenterX >= 0 && revealCenterY >= 0) {
            intent.putExtra(EXTRA_REVEAL_CENTER_X, revealCenterX);
            intent.putExtra(EXTRA_REVEAL_CENTER_Y, revealCenterY);
        }
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_archivist_chat);
        rootView = findViewById(R.id.rootArchivistChat);
        WindowInsetsHelper.applyTopBottomInsets(rootView);
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        revealScreenX = getIntent().getIntExtra(EXTRA_REVEAL_CENTER_X, -1);
        revealScreenY = getIntent().getIntExtra(EXTRA_REVEAL_CENTER_Y, -1);
        hasRevealOrigin = revealScreenX >= 0 && revealScreenY >= 0;

        if (savedInstanceState == null && hasRevealOrigin && !areAnimationsDisabled()) {
            scheduleEnterCircularReveal();
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishWithReveal();
            }
        });

        repo = new FirestoreRepository();
        apiClient = new ArchivistApiClient();
        currentUid = repo.getCurrentUid();
        snapshot = StudyContextSnapshot.fromIntent(getIntent());

        if (currentUid == null) {
            finish();
            return;
        }

        findViewById(R.id.btnArchivistBack).setOnClickListener(v -> finishWithReveal());
        findViewById(R.id.btnArchivistMenu).setOnClickListener(this::showOverflowMenu);
        View layoutNotesEntry = findViewById(R.id.layoutArchivistNotesEntry);
        View btnFromNotes = findViewById(R.id.btnArchivistFromNotes);
        if (ArchivistConfigPreferences.isAiEnabled(this)) {
            if (layoutNotesEntry != null) layoutNotesEntry.setVisibility(View.VISIBLE);
            if (btnFromNotes != null) {
                btnFromNotes.setOnClickListener(v -> openNotesToCards());
            }
        } else {
            if (layoutNotesEntry != null) layoutNotesEntry.setVisibility(View.GONE);
        }

        TextView txtSubtitle = findViewById(R.id.txtArchivistSubtitle);
        if (!TextUtils.isEmpty(snapshot.getActiveSubjectTitle())) {
            txtSubtitle.setText(getString(
                    R.string.archivist_screen_subtitle_subject,
                    snapshot.getActiveSubjectTitle()));
        } else {
            txtSubtitle.setText(R.string.archivist_screen_subtitle_default);
        }

        scrollEmpty = findViewById(R.id.scrollArchivistEmpty);
        recyclerMessages = findViewById(R.id.recyclerArchivistMessages);
        layoutTyping = findViewById(R.id.layoutArchivistTyping);
        layoutError = findViewById(R.id.layoutArchivistError);
        txtError = findViewById(R.id.txtArchivistError);
        edtPrompt = findViewById(R.id.edtArchivistPrompt);
        btnSend = findViewById(R.id.btnArchivistSend);

        findViewById(R.id.btnArchivistDismissError).setOnClickListener(v -> hideError());

        setupStarterChips();

        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        recyclerMessages.setLayoutManager(lm);
        adapter = new ArchivistChatAdapter(this::handleSaveDraftCard);
        recyclerMessages.setAdapter(adapter);

        btnSend.setOnClickListener(v -> sendCurrentPrompt());
        TactileFeedback.attachPressSpring(btnSend, btnFromNotes);
        edtPrompt.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentPrompt();
                return true;
            }
            return false;
        });

        loadLocalHistory();
        listenSubjects();

        if (!ArchivistConfigPreferences.isAiEnabled(this)) {
            showError(getString(R.string.archivist_paused_notice));
            btnSend.setEnabled(false);
            edtPrompt.setEnabled(false);
        }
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

    private void scheduleEnterCircularReveal() {
        rootView.setVisibility(View.INVISIBLE);
        rootView.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                rootView.getViewTreeObserver().removeOnPreDrawListener(this);
                if (!rootView.isAttachedToWindow()) {
                    rootView.setVisibility(View.VISIBLE);
                    return true;
                }
                int[] loc = new int[2];
                rootView.getLocationOnScreen(loc);
                int cx = clamp(revealScreenX - loc[0], 0, rootView.getWidth());
                int cy = clamp(revealScreenY - loc[1], 0, rootView.getHeight());
                float startRadius = 24f * getResources().getDisplayMetrics().density;
                float endRadius = computeMaxRadius(cx, cy, rootView.getWidth(), rootView.getHeight());

                rootView.setVisibility(View.VISIBLE);
                Animator reveal = ViewAnimationUtils.createCircularReveal(
                        rootView, cx, cy, startRadius, endRadius);
                reveal.setDuration(REVEAL_ENTER_MS);
                reveal.setInterpolator(new FastOutSlowInInterpolator());
                reveal.start();
                return true;
            }
        });
    }

    private void finishWithReveal() {
        if (isClosing) return;
        isClosing = true;

        if (!hasRevealOrigin || areAnimationsDisabled() || rootView == null || !rootView.isAttachedToWindow()) {
            finish();
            if (hasRevealOrigin) {
                overridePendingTransition(0, 0);
            }
            return;
        }

        int[] loc = new int[2];
        rootView.getLocationOnScreen(loc);
        int cx = clamp(revealScreenX - loc[0], 0, rootView.getWidth());
        int cy = clamp(revealScreenY - loc[1], 0, rootView.getHeight());
        float startRadius = computeMaxRadius(cx, cy, rootView.getWidth(), rootView.getHeight());
        float endRadius = 20f * getResources().getDisplayMetrics().density;

        Animator collapse = ViewAnimationUtils.createCircularReveal(
                rootView, cx, cy, startRadius, endRadius);
        collapse.setDuration(REVEAL_EXIT_MS);
        collapse.setInterpolator(new FastOutSlowInInterpolator());
        collapse.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                rootView.setVisibility(View.INVISIBLE);
                finish();
                overridePendingTransition(0, 0);
            }
        });
        collapse.start();
    }

    private static float computeMaxRadius(int cx, int cy, int width, int height) {
        int dx = Math.max(cx, width - cx);
        int dy = Math.max(cy, height - cy);
        return (float) Math.hypot(dx, dy);
    }

    private static int clamp(int value, int min, int max) {
        if (max < min) return min;
        return Math.max(min, Math.min(value, max));
    }

    private boolean areAnimationsDisabled() {
        try {
            float scale = Settings.Global.getFloat(
                    getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
            );
            return scale == 0f;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void setupStarterChips() {
        TextView chip1 = findViewById(R.id.chipArchivistStarter1);
        TextView chip2 = findViewById(R.id.chipArchivistStarter2);
        TextView chip3 = findViewById(R.id.chipArchivistStarter3);

        String p1 = !TextUtils.isEmpty(snapshot.getActiveSubjectTitle())
                ? getString(R.string.archivist_starter_draft_subject, snapshot.getActiveSubjectTitle())
                : getString(R.string.archivist_starter_draft_generic);
        String p2 = getString(R.string.archivist_starter_plan);
        String p3 = getString(R.string.archivist_starter_guide);

        chip1.setText(p1);
        chip2.setText(p2);
        chip3.setText(p3);

        chip1.setClipToOutline(true);
        chip2.setClipToOutline(true);
        chip3.setClipToOutline(true);

        View.OnClickListener clickStarter = v -> {
            if (isSending || !ArchivistConfigPreferences.isAiEnabled(this)) return;
            CharSequence text = ((TextView) v).getText();
            if (text != null && text.length() > 0) {
                sendPrompt(text.toString());
            }
        };
        chip1.setOnClickListener(clickStarter);
        chip2.setOnClickListener(clickStarter);
        chip3.setOnClickListener(clickStarter);
    }

    private void listenSubjects() {
        subjectsReg = repo.listenSubjects(new FirestoreRepository.ListListener<Subject>() {
            @Override
            public void onUpdate(List<Subject> items) {
                subjects.clear();
                if (items != null) {
                    subjects.addAll(items);
                }
            }

            @Override
            public void onError(String errorMessage) {
                // Keep any previously loaded subjects
            }
        });
    }

    private void loadLocalHistory() {
        int retentionDays = ChatCachePreferences.getRetentionDays(this, currentUid);
        List<ChatMessage> cached = ChatCacheStore.loadAndPrune(this, currentUid, retentionDays);
        messages.clear();
        messages.addAll(cached);
        adapter.setMessages(messages);
        updateEmptyState();
        scrollToBottom();
    }

    private void updateEmptyState() {
        boolean empty = messages.isEmpty();
        scrollEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerMessages.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void scrollToBottom() {
        if (!messages.isEmpty()) {
            recyclerMessages.post(() -> recyclerMessages.scrollToPosition(messages.size() - 1));
        }
    }

    private void sendCurrentPrompt() {
        String text = edtPrompt.getText() != null ? edtPrompt.getText().toString().trim() : "";
        if (text.isEmpty() || isSending) return;
        TactileFeedback.playTap(btnSend);
        edtPrompt.setText("");
        sendPrompt(text);
    }

    private void sendPrompt(@NonNull String promptText) {
        if (!ArchivistConfigPreferences.isAiEnabled(this)) {
            showError(getString(R.string.archivist_paused_notice));
            return;
        }
        hideError();

        // Snapshot prior history BEFORE appending the new user turn
        List<ChatMessage> priorHistory = new ArrayList<>(messages);

        ChatMessage userMsg = new ChatMessage(
                UUID.randomUUID().toString(),
                ChatMessage.ROLE_USER,
                promptText,
                System.currentTimeMillis(),
                Collections.emptyList()
        );
        messages.add(userMsg);
        ChatCacheStore.save(this, currentUid, messages);
        adapter.setMessages(messages);
        updateEmptyState();
        scrollToBottom();

        setSendingState(true);

        StudyContextSnapshot liveSnapshot = buildFreshSnapshot();
        apiClient.sendMessage(this, promptText, priorHistory, liveSnapshot, new ArchivistApiClient.Callback() {
            @Override
            public void onSuccess(@NonNull ArchivistApiClient.ChatResponse response) {
                if (isFinishing() || isDestroyed()) return;
                setSendingState(false);

                ChatMessage aiMsg = new ChatMessage(
                        UUID.randomUUID().toString(),
                        ChatMessage.ROLE_ASSISTANT,
                        response.getReply(),
                        System.currentTimeMillis(),
                        response.getCards()
                );
                messages.add(aiMsg);
                ChatCacheStore.save(ArchivistChatActivity.this, currentUid, messages);
                adapter.setMessages(messages);
                updateEmptyState();
                scrollToBottom();
            }

            @Override
            public void onError(@NonNull String message) {
                if (isFinishing() || isDestroyed()) return;
                setSendingState(false);
                showError(message);
            }
        });
    }

    @NonNull
    private StudyContextSnapshot buildFreshSnapshot() {
        if (subjects.isEmpty()) {
            return snapshot;
        }
        List<String> subjectNames = new ArrayList<>(subjects.size());
        for (Subject s : subjects) {
            if (s != null && s.getTitle() != null && !s.getTitle().trim().isEmpty()) {
                subjectNames.add(s.getTitle().trim());
            }
        }
        return new StudyContextSnapshot(
                snapshot.getScreen(),
                snapshot.getActiveSubjectId(),
                snapshot.getActiveSubjectTitle(),
                subjectNames,
                snapshot.getDueTodayCount(),
                snapshot.getOverdueCount(),
                snapshot.getTotalCards(),
                snapshot.getStreakDays(),
                snapshot.getSampleDueTitles()
        );
    }

    private void setSendingState(boolean sending) {
        isSending = sending;
        layoutTyping.setVisibility(sending ? View.VISIBLE : View.GONE);
        btnSend.setEnabled(!sending && ArchivistConfigPreferences.isAiEnabled(this));
        btnSend.setAlpha(sending ? 0.55f : 1.0f);
    }

    private void showError(@NonNull String message) {
        txtError.setText(message);
        layoutError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        layoutError.setVisibility(View.GONE);
    }

    private void handleSaveDraftCard(
            @NonNull ChatMessage message,
            int messagePosition,
            int cardIndex,
            @NonNull DraftCard card
    ) {
        if (card.isSaved()) return;

        Subject matched = resolveDirectSubjectMatch(card);
        if (matched != null) {
            saveDraftToSubject(message, messagePosition, cardIndex, card, matched);
            return;
        }

        showSubjectPickerForDraft(message, messagePosition, cardIndex, card);
    }

    @Nullable
    private Subject resolveDirectSubjectMatch(@NonNull DraftCard card) {
        String suggested = card.getSuggestedSubject().trim();

        // 1. Exact case-insensitive match with any existing Subject
        if (!suggested.isEmpty()) {
            for (Subject s : subjects) {
                if (s != null && s.getTitle() != null
                        && s.getTitle().trim().equalsIgnoreCase(suggested)) {
                    return s;
                }
            }
        }

        // 2. If opened from a specific Subject and no other subject explicitly matched, use it
        if (!TextUtils.isEmpty(snapshot.getActiveSubjectId())) {
            for (Subject s : subjects) {
                if (s != null && snapshot.getActiveSubjectId().equals(s.getId())) {
                    return s;
                }
            }
            if (!TextUtils.isEmpty(snapshot.getActiveSubjectTitle())) {
                return new Subject(
                        snapshot.getActiveSubjectId(),
                        snapshot.getActiveSubjectTitle(),
                        null,
                        "#C07F5A",
                        0L
                );
            }
        }

        return null;
    }

    private void showSubjectPickerForDraft(
            @NonNull ChatMessage message,
            int messagePosition,
            int cardIndex,
            @NonNull DraftCard card
    ) {
        String newSubjectName = !card.getSuggestedSubject().trim().isEmpty()
                ? card.getSuggestedSubject().trim()
                : getString(R.string.archivist_default_new_subject);

        List<String> labels = new ArrayList<>(subjects.size() + 1);
        for (Subject s : subjects) {
            labels.add(s.getTitle() != null ? s.getTitle() : "Untitled");
        }
        labels.add(getString(R.string.archivist_create_subject_option, newSubjectName));

        new AlertDialog.Builder(this)
                .setTitle(R.string.archivist_pick_subject_title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    if (which < subjects.size()) {
                        saveDraftToSubject(message, messagePosition, cardIndex, card, subjects.get(which));
                    } else {
                        createSubjectAndSaveDraft(message, messagePosition, cardIndex, card, newSubjectName);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void createSubjectAndSaveDraft(
            @NonNull ChatMessage message,
            int messagePosition,
            int cardIndex,
            @NonNull DraftCard card,
            @NonNull String subjectName
    ) {
        adapter.setCardSaving(message.getId(), cardIndex, true);
        adapter.notifyItemChanged(messagePosition);

        String color = NEW_SUBJECT_COLORS[Math.abs(subjectName.hashCode()) % NEW_SUBJECT_COLORS.length];
        repo.createSubject(subjectName, null, color, new FirestoreRepository.Callback<Subject>() {
            @Override
            public void onSuccess(Subject createdSubject) {
                if (isFinishing() || isDestroyed()) return;
                saveDraftToSubject(message, messagePosition, cardIndex, card, createdSubject);
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                adapter.setCardSaving(message.getId(), cardIndex, false);
                adapter.notifyItemChanged(messagePosition);
                TaskDialogHelper.showStyledFeedback(ArchivistChatActivity.this, errorMessage);
            }
        });
    }

    private void saveDraftToSubject(
            @NonNull ChatMessage message,
            int messagePosition,
            int cardIndex,
            @NonNull DraftCard card,
            @NonNull Subject targetSubject
    ) {
        adapter.setCardSaving(message.getId(), cardIndex, true);
        adapter.notifyItemChanged(messagePosition);

        repo.createTask(
                targetSubject.getId(),
                card.getTitle(),
                card.getNotes(),
                DateUtils.todayStr(),
                new FirestoreRepository.Callback<com.hicesse.activerepetition.model.StudyTask>() {
                    @Override
                    public void onSuccess(com.hicesse.activerepetition.model.StudyTask data) {
                        if (isFinishing() || isDestroyed()) return;
                        adapter.setCardSaving(message.getId(), cardIndex, false);
                        message.markCardSaved(cardIndex);
                        ChatCacheStore.save(ArchivistChatActivity.this, currentUid, messages);
                        adapter.notifyItemChanged(messagePosition);
                        TaskDialogHelper.showStyledFeedback(
                                ArchivistChatActivity.this,
                                getString(
                                        R.string.archivist_saved_to_subject_feedback,
                                        targetSubject.getTitle() != null ? targetSubject.getTitle() : "Subject"
                                )
                        );
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isFinishing() || isDestroyed()) return;
                        adapter.setCardSaving(message.getId(), cardIndex, false);
                        adapter.notifyItemChanged(messagePosition);
                        TaskDialogHelper.showStyledFeedback(ArchivistChatActivity.this, errorMessage);
                    }
                }
        );
    }

    private void openNotesToCards() {
        startActivity(NotesToCardsActivity.createIntent(
                this,
                snapshot.getActiveSubjectId(),
                snapshot.getActiveSubjectTitle()
        ));
    }

    private void showOverflowMenu(@NonNull View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        if (ArchivistConfigPreferences.isAiEnabled(this)) {
            popup.getMenu().add(0, 3, 0, R.string.archivist_menu_generate_notes);
        }
        popup.getMenu().add(0, 1, 1, R.string.archivist_menu_auto_delete);
        popup.getMenu().add(0, 2, 2, R.string.archivist_menu_clear_cache);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 3) {
                openNotesToCards();
                return true;
            }
            if (item.getItemId() == 1) {
                ChatCacheSheetHelper.showRetentionSheet(this, currentUid, retentionDays -> {
                    loadLocalHistory();
                    TaskDialogHelper.showStyledFeedback(
                            this,
                            getString(
                                    R.string.chat_cache_retention_updated_feedback,
                                    ChatCacheSheetHelper.formatShortLabel(this, retentionDays)
                            )
                    );
                });
                return true;
            }
            if (item.getItemId() == 2) {
                confirmClearCache();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void confirmClearCache() {
        int retentionDays = ChatCachePreferences.getRetentionDays(this, currentUid);
        ChatCacheStore.CacheStats stats = ChatCacheStore.getStats(this, currentUid, retentionDays);
        if (stats.getMessageCount() == 0 && stats.getSizeBytes() == 0) {
            TaskDialogHelper.showStyledFeedback(this, getString(R.string.chat_cache_already_empty_feedback));
            return;
        }
        String formattedSize = ChatRetentionPolicy.formatByteSize(stats.getSizeBytes());
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_cache_clear_dialog_title)
                .setMessage(getString(
                        R.string.chat_cache_clear_dialog_message,
                        stats.getMessageCount(),
                        formattedSize))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.chat_cache_clear_confirm, (dialog, which) -> {
                    ChatCacheStore.clear(this, currentUid);
                    messages.clear();
                    adapter.setMessages(messages);
                    updateEmptyState();
                    TaskDialogHelper.showStyledFeedback(this, getString(R.string.chat_cache_cleared_feedback));
                })
                .show();
    }
}
