package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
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

    private View scrollEmpty;
    private RecyclerView recyclerMessages;
    private ArchivistChatAdapter adapter;
    private View layoutTyping;
    private View layoutError;
    private TextView txtError;
    private EditText edtPrompt;
    private MaterialButton btnSend;

    private boolean isSending = false;

    @NonNull
    public static Intent createIntent(
            @NonNull Context context,
            @NonNull StudyContextSnapshot snapshot
    ) {
        Intent intent = new Intent(context, ArchivistChatActivity.class);
        snapshot.writeToIntent(intent);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_archivist_chat);
        WindowInsetsHelper.applyTopBottomInsets(findViewById(R.id.rootArchivistChat));
        WindowInsetsHelper.setStatusBarColorAttr(this, R.attr.arBg);

        repo = new FirestoreRepository();
        apiClient = new ArchivistApiClient();
        currentUid = repo.getCurrentUid();
        snapshot = StudyContextSnapshot.fromIntent(getIntent());

        if (currentUid == null) {
            finish();
            return;
        }

        findViewById(R.id.btnArchivistBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnArchivistMenu).setOnClickListener(this::showOverflowMenu);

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

    private void showOverflowMenu(@NonNull View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, R.string.archivist_menu_auto_delete);
        popup.getMenu().add(0, 2, 1, R.string.archivist_menu_clear_cache);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                ChatCacheSheetHelper.showRetentionSheet(this, currentUid, retentionDays -> {
                    loadLocalHistory();
                    TaskDialogHelper.showStyledFeedback(
                            this,
                            getString(
                                    R.string.chat_cache_retention_updated_feedback,
                                    ChatRetentionPolicy.formatShortLabel(retentionDays)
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
