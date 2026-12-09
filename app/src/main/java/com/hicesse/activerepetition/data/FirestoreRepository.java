package com.hicesse.activerepetition.data;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.CsvCardCodec;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Per-user Firebase Auth + Firestore repository.
 * Every collection is strictly scoped under users/{uid}/.
 */
public class FirestoreRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String errorMessage);
    }

    public interface ListListener<T> {
        void onUpdate(List<T> items);
        void onError(String errorMessage);
    }

    public static final int MAX_DISPLAY_NAME_CHARS = 120;
    public static final int MAX_SUBJECT_TITLE_CHARS = 120;
    public static final int MAX_SUBJECT_DESC_CHARS = 500;
    public static final int MAX_TASK_TITLE_CHARS = 500;
    public static final int MAX_TASK_NOTES_CHARS = 5000;
    public static final double MAX_EASE_FACTOR = 10.0;

    @NonNull
    private static String clipRequired(@NonNull String raw, int maxChars) {
        String trimmed = raw.trim();
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }

    @Nullable
    private static String clipNullable(@Nullable String raw, int maxChars) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public FirestoreRepository() {
        this.auth = FirebaseAuth.getInstance();
        this.db = FirebaseFirestore.getInstance();
    }

    @Nullable
    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    @Nullable
    public String getCurrentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    public void signOut() {
        ReviewLogStatsCache.invalidate();
        auth.signOut();
    }

    private DocumentReference userDoc(String uid) {
        return db.collection("users").document(uid);
    }

    private CollectionReference subjectsCol(String uid) {
        return userDoc(uid).collection("subjects");
    }

    private CollectionReference tasksCol(String uid) {
        return userDoc(uid).collection("tasks");
    }

    private CollectionReference reviewLogCol(String uid) {
        return userDoc(uid).collection("review_log");
    }

    // -------------------------------------------------------------------------
    // User Profile & Account
    // -------------------------------------------------------------------------

    public void createUserProfile(
            @NonNull String uid,
            @NonNull String email,
            @Nullable String displayName,
            @NonNull Callback<Void> cb
    ) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("email", clipRequired(email, 254));
        profile.put("displayName", clipNullable(displayName, MAX_DISPLAY_NAME_CHARS));
        profile.put("createdAt", System.currentTimeMillis());

        userDoc(uid).set(profile, SetOptions.merge())
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    public void getUserDisplayName(@NonNull Callback<String> cb) {
        FirebaseUser user = getCurrentUser();
        if (user == null) {
            cb.onError("Not signed in");
            return;
        }
        userDoc(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("displayName");
                    if (name == null || name.trim().isEmpty()) {
                        name = user.getDisplayName();
                    }
                    cb.onSuccess(name != null ? name : "");
                })
                .addOnFailureListener(e -> {
                    String fallback = user.getDisplayName();
                    cb.onSuccess(fallback != null ? fallback : "");
                });
    }

    public void updateDisplayName(@NonNull String newName, @NonNull Callback<Void> cb) {
        FirebaseUser user = getCurrentUser();
        if (user == null) {
            cb.onError("Not signed in");
            return;
        }
        String trimmed = clipRequired(newName, MAX_DISPLAY_NAME_CHARS);
        UserProfileChangeRequest req = new UserProfileChangeRequest.Builder()
                .setDisplayName(trimmed)
                .build();
        user.updateProfile(req)
                .addOnSuccessListener(v -> {
                    Map<String, Object> update = new HashMap<>();
                    update.put("displayName", trimmed);
                    userDoc(user.getUid()).set(update, SetOptions.merge())
                            .addOnSuccessListener(v2 -> cb.onSuccess(null))
                            .addOnFailureListener(e -> cb.onError(readableError(e)));
                })
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    // -------------------------------------------------------------------------
    // Subjects
    // -------------------------------------------------------------------------

    @Nullable
    public ListenerRegistration listenSubjects(@NonNull ListListener<Subject> listener) {
        String uid = getCurrentUid();
        if (uid == null) {
            listener.onError("Not signed in");
            return null;
        }
        return subjectsCol(uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        listener.onError(readableError(err));
                        return;
                    }
                    List<Subject> list = new ArrayList<>();
                    if (snap != null) {
                        for (QueryDocumentSnapshot doc : snap) {
                            Subject s = doc.toObject(Subject.class);
                            s.setId(doc.getId());
                            list.add(s);
                        }
                    }
                    listener.onUpdate(list);
                });
    }

    public void createSubject(
            @NonNull String title,
            @Nullable String description,
            @Nullable String color,
            @NonNull Callback<Subject> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        String trimmedTitle = clipRequired(title, MAX_SUBJECT_TITLE_CHARS);
        if (trimmedTitle.isEmpty()) {
            cb.onError("Subject title is required.");
            return;
        }
        String validColor = (color != null && color.matches("^#[0-9A-Fa-f]{6}$")) ? color : "#4A90E2";
        DocumentReference ref = subjectsCol(uid).document();
        Subject subject = new Subject(
                ref.getId(),
                trimmedTitle,
                clipNullable(description, MAX_SUBJECT_DESC_CHARS),
                validColor,
                System.currentTimeMillis()
        );
        ref.set(subject)
                .addOnSuccessListener(v -> cb.onSuccess(subject))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    public void updateSubject(
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String description,
            @Nullable String color,
            @NonNull Callback<Void> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        String trimmedTitle = clipRequired(title, MAX_SUBJECT_TITLE_CHARS);
        if (trimmedTitle.isEmpty()) {
            cb.onError("Subject title is required.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("title", trimmedTitle);
        updates.put("description", clipNullable(description, MAX_SUBJECT_DESC_CHARS));
        if (color != null && color.matches("^#[0-9A-Fa-f]{6}$")) {
            updates.put("color", color);
        }
        subjectsCol(uid).document(subjectId).update(updates)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    public void deleteSubjectCascade(@NonNull String subjectId, @NonNull Callback<Void> cb) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        tasksCol(uid).whereEqualTo("subjectId", subjectId).get()
                .addOnSuccessListener(snap -> {
                    List<DocumentReference> refs = new ArrayList<>(snap.size() + 1);
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        refs.add(doc.getReference());
                    }
                    refs.add(subjectsCol(uid).document(subjectId));
                    deleteReferencesSequentially(refs, 0, cb);
                })
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    // -------------------------------------------------------------------------
    // Tasks
    // -------------------------------------------------------------------------

    @Nullable
    public ListenerRegistration listenAllTasks(@NonNull ListListener<StudyTask> listener) {
        String uid = getCurrentUid();
        if (uid == null) {
            listener.onError("Not signed in");
            return null;
        }
        return tasksCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        listener.onError(readableError(err));
                        return;
                    }
                    List<StudyTask> list = new ArrayList<>();
                    if (snap != null) {
                        for (QueryDocumentSnapshot doc : snap) {
                            StudyTask t = doc.toObject(StudyTask.class);
                            t.setId(doc.getId());
                            list.add(t);
                        }
                    }
                    listener.onUpdate(list);
                });
    }

    @Nullable
    public ListenerRegistration listenTasksForSubject(
            @NonNull String subjectId,
            @NonNull ListListener<StudyTask> listener
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            listener.onError("Not signed in");
            return null;
        }
        // Single-field whereEqualTo avoids requiring a Firestore composite index
        return tasksCol(uid)
                .whereEqualTo("subjectId", subjectId)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        listener.onError(readableError(err));
                        return;
                    }
                    List<StudyTask> list = new ArrayList<>();
                    if (snap != null) {
                        for (QueryDocumentSnapshot doc : snap) {
                            StudyTask t = doc.toObject(StudyTask.class);
                            t.setId(doc.getId());
                            list.add(t);
                        }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    listener.onUpdate(list);
                });
    }

    public void createTask(
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String notes,
            @Nullable String scheduledDate,
            @NonNull Callback<StudyTask> cb
    ) {
        createTask(subjectId, title, notes, scheduledDate, CardDifficulty.NORMAL, false, cb);
    }

    public void createTask(
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String notes,
            @Nullable String scheduledDate,
            @Nullable String difficulty,
            boolean starred,
            @NonNull Callback<StudyTask> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        String trimmedTitle = title.trim();
        if (trimmedTitle.isEmpty()) {
            cb.onError("Task title is required.");
            return;
        }
        String nextReview = DateUtils.isValidDate(scheduledDate)
                ? scheduledDate
                : DateUtils.tomorrowStr(DateUtils.todayStr());
        String normDifficulty = CardDifficulty.normalize(difficulty);

        DocumentReference ref = tasksCol(uid).document();
        StudyTask task = buildNewTask(
                ref.getId(),
                subjectId,
                trimmedTitle,
                notes,
                nextReview,
                normDifficulty,
                starred,
                System.currentTimeMillis()
        );

        ref.set(task)
                .addOnSuccessListener(v -> cb.onSuccess(task))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    /**
     * Specification for a batch-created flashcard (used by F4 AI notes generation and F5 CSV import).
     */
    public static final class NewCardDraft {
        public final String title;
        @Nullable
        public final String notes;
        @Nullable
        public final String scheduledDate;
        @Nullable
        public final String difficulty;
        public final boolean starred;

        public NewCardDraft(
                @NonNull String title,
                @Nullable String notes,
                @Nullable String scheduledDate,
                @Nullable String difficulty,
                boolean starred
        ) {
            this.title = title;
            this.notes = notes;
            this.scheduledDate = scheduledDate;
            this.difficulty = difficulty;
            this.starred = starred;
        }
    }

    private static final String[] IMPORT_SUBJECT_COLORS = new String[]{
            "#3B6B82", "#52796F", "#C4622D", "#6C5B7B", "#8D6E4E", "#4A6D5E"
    };

    public static final class CsvImportSummary {
        public final int importedCards;
        public final int createdSubjects;

        public CsvImportSummary(int importedCards, int createdSubjects) {
            this.importedCards = importedCards;
            this.createdSubjects = createdSubjects;
        }
    }

    public void importCsvCardsBatch(
            @NonNull List<CsvCardCodec.ParsedCard> cards,
            @NonNull List<Subject> existingSubjects,
            @Nullable String fixedSubjectId,
            @NonNull Callback<CsvImportSummary> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        if (cards.isEmpty()) {
            cb.onSuccess(new CsvImportSummary(0, 0));
            return;
        }

        Map<String, String> subjectIdsByLowerTitle = new HashMap<>();
        for (Subject s : existingSubjects) {
            if (s != null && s.getId() != null && s.getTitle() != null) {
                subjectIdsByLowerTitle.put(
                        s.getTitle().trim().toLowerCase(Locale.US),
                        s.getId()
                );
            }
        }

        long baseNow = System.currentTimeMillis();
        int createdSubjectsCount = 0;
        int colorIdx = existingSubjects.size();
        List<BatchOp> subjectOps = new ArrayList<>();
        List<BatchOp> taskOps = new ArrayList<>();

        for (int i = 0; i < cards.size(); i++) {
            CsvCardCodec.ParsedCard card = cards.get(i);
            if (card == null || card.title.trim().isEmpty()) {
                continue;
            }
            String resolvedSubjectId = fixedSubjectId;
            if (resolvedSubjectId == null || resolvedSubjectId.trim().isEmpty()) {
                String lowerTitle = card.subjectTitle.trim().toLowerCase(Locale.US);
                resolvedSubjectId = subjectIdsByLowerTitle.get(lowerTitle);
                if (resolvedSubjectId == null) {
                    DocumentReference subjRef = subjectsCol(uid).document();
                    resolvedSubjectId = subjRef.getId();
                    String color = IMPORT_SUBJECT_COLORS[
                            Math.abs(colorIdx++) % IMPORT_SUBJECT_COLORS.length];
                    Subject newSubject = new Subject(
                            resolvedSubjectId,
                            clipRequired(card.subjectTitle, MAX_SUBJECT_TITLE_CHARS),
                            null,
                            color,
                            baseNow + createdSubjectsCount
                    );
                    createdSubjectsCount++;
                    subjectIdsByLowerTitle.put(lowerTitle, resolvedSubjectId);
                    subjectOps.add(batch -> batch.set(subjRef, newSubject));
                }
            }

            DocumentReference taskRef = tasksCol(uid).document();
            StudyTask task = buildNewTask(
                    taskRef.getId(),
                    resolvedSubjectId,
                    card.title.trim(),
                    card.notes,
                    card.nextReview,
                    card.difficulty,
                    card.starred,
                    baseNow + i
            );
            task.setEaseFactor(card.easeFactor);
            task.setIntervalDays(card.intervalDays);
            task.setRepetitions(card.repetitions);
            task.setLastReviewedDate(card.lastReviewedDate);
            taskOps.add(batch -> batch.set(taskRef, task));
        }

        List<BatchOp> allOps = new ArrayList<>(subjectOps.size() + taskOps.size());
        allOps.addAll(subjectOps);
        allOps.addAll(taskOps);

        final int finalCards = taskOps.size();
        final int finalCreatedSubjects = createdSubjectsCount;
        if (allOps.isEmpty()) {
            cb.onSuccess(new CsvImportSummary(0, 0));
            return;
        }

        commitBatchOpsSequentially(allOps, 0, new Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                cb.onSuccess(new CsvImportSummary(finalCards, finalCreatedSubjects));
            }

            @Override
            public void onError(String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    public void createTasksBatch(
            @NonNull String subjectId,
            @NonNull List<NewCardDraft> drafts,
            @NonNull Callback<Integer> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        if (drafts.isEmpty()) {
            cb.onSuccess(0);
            return;
        }

        String defaultNextReview = DateUtils.tomorrowStr(DateUtils.todayStr());
        long baseCreatedAt = System.currentTimeMillis();
        List<BatchOp> ops = new ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            NewCardDraft draft = drafts.get(i);
            if (draft == null || draft.title == null || draft.title.trim().isEmpty()) {
                continue;
            }
            String nextReview = DateUtils.isValidDate(draft.scheduledDate)
                    ? draft.scheduledDate
                    : defaultNextReview;
            String normDifficulty = CardDifficulty.normalize(draft.difficulty);
            DocumentReference ref = tasksCol(uid).document();
            StudyTask task = buildNewTask(
                    ref.getId(),
                    subjectId,
                    draft.title.trim(),
                    draft.notes,
                    nextReview,
                    normDifficulty,
                    draft.starred,
                    baseCreatedAt + i
            );
            ops.add(batch -> batch.set(ref, task));
        }

        if (ops.isEmpty()) {
            cb.onSuccess(0);
            return;
        }

        final int createdCount = ops.size();
        commitBatchOpsSequentially(ops, 0, new Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                cb.onSuccess(createdCount);
            }

            @Override
            public void onError(String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    @NonNull
    private static StudyTask buildNewTask(
            @NonNull String taskId,
            @NonNull String subjectId,
            @NonNull String trimmedTitle,
            @Nullable String notes,
            @NonNull String nextReview,
            @NonNull String normDifficulty,
            boolean starred,
            long createdAt
    ) {
        StudyTask task = new StudyTask();
        task.setId(taskId);
        task.setSubjectId(subjectId);
        task.setTitle(clipRequired(trimmedTitle, MAX_TASK_TITLE_CHARS));
        task.setNotes(clipNullable(notes, MAX_TASK_NOTES_CHARS));
        task.setNextReview(nextReview);
        task.setDifficulty(normDifficulty);
        task.setStarred(starred);
        task.setEaseFactor(CardDifficulty.initialEaseFactor(normDifficulty));
        task.setIntervalDays(Sm2Algorithm.INITIAL_INTERVAL_DAYS);
        task.setRepetitions(Sm2Algorithm.INITIAL_REPETITIONS);
        task.setLastReviewedDate(null);
        task.setCreatedAt(createdAt);
        return task;
    }

    public void updateTask(
            @NonNull String taskId,
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String notes,
            @Nullable String scheduledDate,
            @NonNull Callback<Void> cb
    ) {
        updateTaskInternal(taskId, subjectId, title, notes, scheduledDate, null, null, false, cb);
    }

    public void updateTask(
            @NonNull String taskId,
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String notes,
            @Nullable String scheduledDate,
            @Nullable String difficulty,
            boolean starred,
            boolean recalculateInitialEf,
            @NonNull Callback<Void> cb
    ) {
        updateTaskInternal(
                taskId,
                subjectId,
                title,
                notes,
                scheduledDate,
                CardDifficulty.normalize(difficulty),
                Boolean.valueOf(starred),
                recalculateInitialEf,
                cb
        );
    }

    private void updateTaskInternal(
            @NonNull String taskId,
            @NonNull String subjectId,
            @NonNull String title,
            @Nullable String notes,
            @Nullable String scheduledDate,
            @Nullable String normalizedDifficulty,
            @Nullable Boolean starred,
            boolean recalculateInitialEf,
            @NonNull Callback<Void> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        String trimmedTitle = clipRequired(title, MAX_TASK_TITLE_CHARS);
        if (trimmedTitle.isEmpty()) {
            cb.onError("Task title is required.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("subjectId", subjectId);
        updates.put("title", trimmedTitle);
        updates.put("notes", clipNullable(notes, MAX_TASK_NOTES_CHARS));
        if (DateUtils.isValidDate(scheduledDate)) {
            updates.put("nextReview", scheduledDate);
        }
        if (normalizedDifficulty != null) {
            updates.put("difficulty", normalizedDifficulty);
            if (recalculateInitialEf) {
                updates.put("easeFactor", CardDifficulty.initialEaseFactor(normalizedDifficulty));
            }
        }
        if (starred != null) {
            updates.put("starred", starred);
        }
        tasksCol(uid).document(taskId).update(updates)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    public void deleteTask(@NonNull String taskId, @NonNull Callback<Void> cb) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        tasksCol(uid).document(taskId).delete()
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    public void deleteTasksBatch(@NonNull List<String> taskIds, @NonNull Callback<Void> cb) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        List<DocumentReference> refs = new ArrayList<>();
        for (String id : taskIds) {
            if (id != null && !id.trim().isEmpty()) {
                refs.add(tasksCol(uid).document(id));
            }
        }
        deleteReferencesSequentially(refs, 0, cb);
    }

    public void restoreTasksBatch(@NonNull List<StudyTask> snapshots, @NonNull Callback<Void> cb) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        List<BatchOp> ops = new ArrayList<>();
        for (StudyTask snap : snapshots) {
            if (snap != null && snap.getId() != null && !snap.getId().trim().isEmpty()) {
                StudyTask copy = snap.copy();
                if (copy.getTitle() != null) {
                    copy.setTitle(clipRequired(copy.getTitle(), MAX_TASK_TITLE_CHARS));
                }
                copy.setNotes(clipNullable(copy.getNotes(), MAX_TASK_NOTES_CHARS));
                double ef = Math.max(Sm2Algorithm.MIN_EASE_FACTOR,
                        Math.min(MAX_EASE_FACTOR, copy.getEaseFactor()));
                copy.setEaseFactor(ef);
                copy.setIntervalDays(Math.max(1, copy.getIntervalDays()));
                copy.setRepetitions(Math.max(0, copy.getRepetitions()));
                ops.add(batch -> batch.set(tasksCol(uid).document(copy.getId()), copy));
            }
        }
        commitBatchOpsSequentially(ops, 0, cb);
    }

    public void moveTasksToSubjectBatch(
            @NonNull List<String> taskIds,
            @NonNull String targetSubjectId,
            @NonNull Callback<Void> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        List<BatchOp> ops = new ArrayList<>();
        for (String id : taskIds) {
            if (id != null && !id.trim().isEmpty()) {
                ops.add(batch -> batch.update(tasksCol(uid).document(id), "subjectId", targetSubjectId));
            }
        }
        commitBatchOpsSequentially(ops, 0, cb);
    }

    public void restoreTaskSubjectsBatch(@NonNull List<StudyTask> snapshots, @NonNull Callback<Void> cb) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        List<BatchOp> ops = new ArrayList<>();
        for (StudyTask snap : snapshots) {
            if (snap != null && snap.getId() != null && !snap.getId().trim().isEmpty()
                    && snap.getSubjectId() != null && !snap.getSubjectId().trim().isEmpty()) {
                ops.add(batch -> batch.update(
                        tasksCol(uid).document(snap.getId()), "subjectId", snap.getSubjectId()));
            }
        }
        commitBatchOpsSequentially(ops, 0, cb);
    }

    // -------------------------------------------------------------------------
    // Reviews (SM-2 + Atomic WriteBatch enforcing Rules 1, 2, 3)
    // -------------------------------------------------------------------------

    public void submitReview(
            @NonNull StudyTask task,
            int quality,
            @NonNull Callback<Sm2Algorithm.Result> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        if (quality < 0 || quality > 5) {
            cb.onError("Quality must be between 0 and 5.");
            return;
        }

        String today = DateUtils.todayStr();

        // Rule 1: No future reviews
        if (task.getNextReview() == null || task.getNextReview().compareTo(today) > 0) {
            cb.onError("Cannot review tasks scheduled for the future (due " + task.getNextReview() + ").");
            return;
        }

        // Rule 3: One review per scheduled cycle (local calendar date check)
        if (task.getLastReviewedDate() != null
                && task.getLastReviewedDate().compareTo(task.getNextReview()) >= 0) {
            cb.onError("Task has already been reviewed for this schedule cycle.");
            return;
        }

        Sm2Algorithm.Result sm2 = Sm2Algorithm.calculate(
                quality,
                task.getEaseFactor(),
                task.getRepetitions(),
                task.getIntervalDays(),
                today
        );

        DocumentReference taskRef = tasksCol(uid).document(task.getId());
        DocumentReference logRef = reviewLogCol(uid).document();

        Map<String, Object> taskUpdates = new HashMap<>();
        taskUpdates.put("nextReview", sm2.nextReview);
        taskUpdates.put("easeFactor", sm2.easeFactor);
        taskUpdates.put("intervalDays", sm2.intervalDays);
        taskUpdates.put("repetitions", sm2.repetitions);
        taskUpdates.put("lastReviewedDate", today);

        ReviewLog logEntry = new ReviewLog();
        logEntry.setId(logRef.getId());
        logEntry.setTaskId(task.getId());
        logEntry.setTaskTitle(clipNullable(task.getTitle(), MAX_TASK_TITLE_CHARS));
        logEntry.setSubjectId(task.getSubjectId());
        logEntry.setReviewedDate(today);
        logEntry.setReviewedAt(System.currentTimeMillis());
        logEntry.setQuality(quality);
        logEntry.setEaseFactor(sm2.easeFactor);
        logEntry.setIntervalDays(sm2.intervalDays);
        logEntry.setNextReview(sm2.nextReview);

        // Atomic batch: update task schedule + append immutable review_log.
        // Firestore applies the batch to its local SQLite cache synchronously and syncs in the background,
        // so advancing immediately keeps 0-5 rating responsive even offline or on slow connections.
        WriteBatch batch = db.batch();
        batch.update(taskRef, taskUpdates);
        batch.set(logRef, logEntry);

        batch.commit().addOnFailureListener(e -> cb.onError(readableError(e)));
        ReviewLogStatsCache.appendIfCached(uid, logEntry);
        cb.onSuccess(sm2);
    }

    private static final int STATS_REVIEW_LOG_LIMIT = 5000;

    /**
     * Fetches review logs on or after {@code startDateStr} (bounded by date range + limit)
     * and caches the result in memory for the current user session.
     */
    public void getReviewLogsSince(
            @NonNull String startDateStr,
            boolean forceRefresh,
            @NonNull Callback<List<ReviewLog>> cb
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            cb.onError("Not signed in");
            return;
        }
        if (!forceRefresh) {
            List<ReviewLog> hit = ReviewLogStatsCache.get(uid, startDateStr);
            if (hit != null) {
                cb.onSuccess(hit);
                return;
            }
        }
        reviewLogCol(uid)
                .whereGreaterThanOrEqualTo("reviewedDate", startDateStr)
                .orderBy("reviewedDate", Query.Direction.ASCENDING)
                .limit(STATS_REVIEW_LOG_LIMIT)
                .get()
                .addOnSuccessListener(snap -> {
                    List<ReviewLog> logs = new ArrayList<>();
                    if (snap != null) {
                        for (QueryDocumentSnapshot doc : snap) {
                            ReviewLog log = doc.toObject(ReviewLog.class);
                            log.setId(doc.getId());
                            logs.add(log);
                        }
                    }
                    ReviewLogStatsCache.put(uid, startDateStr, logs);
                    cb.onSuccess(logs);
                })
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    @Nullable
    public ListenerRegistration listenReviewLogsForDate(
            @NonNull String dateStr,
            @NonNull ListListener<ReviewLog> listener
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            listener.onError("Not signed in");
            return null;
        }
        return reviewLogCol(uid)
                .whereEqualTo("reviewedDate", dateStr)
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        listener.onError(readableError(err));
                        return;
                    }
                    List<ReviewLog> logs = new ArrayList<>();
                    if (snap != null) {
                        for (QueryDocumentSnapshot doc : snap) {
                            ReviewLog log = doc.toObject(ReviewLog.class);
                            log.setId(doc.getId());
                            logs.add(log);
                        }
                    }
                    Collections.sort(logs, (a, b) -> Long.compare(b.getReviewedAt(), a.getReviewedAt()));
                    listener.onUpdate(logs);
                });
    }

    @Nullable
    public ListenerRegistration listenAllReviewDates(@NonNull ListListener<String> listener) {
        String uid = getCurrentUid();
        if (uid == null) {
            listener.onError("Not signed in");
            return null;
        }
        return reviewLogCol(uid).addSnapshotListener((snap, err) -> {
            if (err != null) {
                listener.onError(readableError(err));
                return;
            }
            List<String> dates = new ArrayList<>();
            if (snap != null) {
                for (QueryDocumentSnapshot doc : snap) {
                    String d = doc.getString("reviewedDate");
                    if (d != null && !d.isEmpty()) {
                        dates.add(d);
                    }
                }
            }
            listener.onUpdate(dates);
        });
    }

    public static String readableError(@Nullable Exception e) {
        if (e == null || e.getMessage() == null || e.getMessage().trim().isEmpty()) {
            return "An unexpected error occurred.";
        }
        return e.getMessage();
    }

    private static final int DELETE_BATCH_LIMIT = 450;
    private static final String TAG_ACCOUNT_DELETION = "AccountDeletion";

    /**
     * Deletes all server-side Firestore data for the currently signed-in user:
     * users/{uid}/review_log, users/{uid}/tasks, users/{uid}/subjects, and users/{uid} last.
     * Uses Source.SERVER reads and sequential WriteBatch chunks of <= 450 operations,
     * stopping at the first failure so users/{uid} is never deleted if a subcollection fails.
     */
    public void deleteUserDataForUid(@NonNull String uid, @NonNull Callback<Void> cb) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || !uid.equals(currentUser.getUid())) {
            cb.onError("Account mismatch. Deletion aborted.");
            return;
        }
        ReviewLogStatsCache.invalidate();

        reviewLogCol(uid).get(Source.SERVER)
                .addOnSuccessListener(reviewLogSnap -> tasksCol(uid).get(Source.SERVER)
                        .addOnSuccessListener(tasksSnap -> subjectsCol(uid).get(Source.SERVER)
                                .addOnSuccessListener(subjectsSnap -> {
                                    int reviewLogCount = reviewLogSnap.size();
                                    int taskCount = tasksSnap.size();
                                    int subjectCount = subjectsSnap.size();

                                    List<DocumentReference> subcollectionRefs = new ArrayList<>(
                                            reviewLogCount + taskCount + subjectCount);
                                    for (DocumentSnapshot d : reviewLogSnap.getDocuments()) {
                                        subcollectionRefs.add(d.getReference());
                                    }
                                    for (DocumentSnapshot d : tasksSnap.getDocuments()) {
                                        subcollectionRefs.add(d.getReference());
                                    }
                                    for (DocumentSnapshot d : subjectsSnap.getDocuments()) {
                                        subcollectionRefs.add(d.getReference());
                                    }

                                    deleteReferencesSequentially(subcollectionRefs, 0, new Callback<Void>() {
                                        @Override
                                        public void onSuccess(Void data) {
                                            userDoc(uid).delete()
                                                    .addOnSuccessListener(v -> {
                                                        Log.i(TAG_ACCOUNT_DELETION,
                                                                "Deleted Firestore data for uid=" + uid
                                                                        + ": review_log=" + reviewLogCount
                                                                        + ", tasks=" + taskCount
                                                                        + ", subjects=" + subjectCount
                                                                        + ", users/{uid}=1");
                                                        cb.onSuccess(null);
                                                    })
                                                    .addOnFailureListener(e -> cb.onError(readableError(e)));
                                        }

                                        @Override
                                        public void onError(String errorMessage) {
                                            cb.onError(errorMessage);
                                        }
                                    });
                                })
                                .addOnFailureListener(e -> cb.onError(readableError(e))))
                        .addOnFailureListener(e -> cb.onError(readableError(e))))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    private interface BatchOp {
        void apply(@NonNull WriteBatch batch);
    }

    private void commitBatchOpsSequentially(
            @NonNull List<BatchOp> ops,
            int startIndex,
            @NonNull Callback<Void> cb
    ) {
        if (startIndex >= ops.size()) {
            cb.onSuccess(null);
            return;
        }
        int endIndex = Math.min(startIndex + DELETE_BATCH_LIMIT, ops.size());
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            ops.get(i).apply(batch);
        }
        batch.commit()
                .addOnSuccessListener(v -> commitBatchOpsSequentially(ops, endIndex, cb))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }

    private void deleteReferencesSequentially(
            @NonNull List<DocumentReference> refs,
            int startIndex,
            @NonNull Callback<Void> cb
    ) {
        if (startIndex >= refs.size()) {
            cb.onSuccess(null);
            return;
        }
        int endIndex = Math.min(startIndex + DELETE_BATCH_LIMIT, refs.size());
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            batch.delete(refs.get(i));
        }
        batch.commit()
                .addOnSuccessListener(v -> deleteReferencesSequentially(refs, endIndex, cb))
                .addOnFailureListener(e -> cb.onError(readableError(e)));
    }
}
