package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.RecyclerView;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Card Catalog Divider-Tab Subjects adapter.
 * Displays colored divider tab edge, per-subject "N due" badge, card count, and a 4-stage
 * distribution bar (New / Learning / Maturing / Mastered).
 *
 * Stage definitions (computed in-memory in SubjectsFragment from already-loaded cards; zero extra reads):
 *  - New:      repetitions == 0
 *  - Learning: repetitions >= 1 and intervalDays < 6
 *  - Maturing: intervalDays >= 6 and intervalDays < 21
 *  - Mastered: intervalDays >= 21
 * Percentage text is hidden when mastered share == 0%.
 */
public class SubjectIndexAdapter extends RecyclerView.Adapter<SubjectIndexAdapter.IndexViewHolder> {

    public static final class SubjectStats {
        public final int totalCards;
        public final int dueCards;
        public final int newCards;
        public final int learningCards;
        public final int maturingCards;
        public final int masteredCards;

        public SubjectStats(
                int totalCards,
                int dueCards,
                int newCards,
                int learningCards,
                int maturingCards,
                int masteredCards
        ) {
            this.totalCards = totalCards;
            this.dueCards = dueCards;
            this.newCards = newCards;
            this.learningCards = learningCards;
            this.maturingCards = maturingCards;
            this.masteredCards = masteredCards;
        }

        public int masteryPercent() {
            if (totalCards <= 0) return 0;
            return Math.round((masteredCards * 100f) / totalCards);
        }
    }

    public interface SubjectIndexListener {
        void onSubjectClick(Subject subject);
        void onEditSubject(Subject subject);
        void onDeleteSubject(Subject subject);
    }

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, SubjectStats> statsMap = new HashMap<>();
    private final SubjectIndexListener listener;

    public SubjectIndexAdapter(@NonNull SubjectIndexListener listener) {
        this.listener = listener;
    }

    public void submitData(List<Subject> newSubjects, Map<String, SubjectStats> newStats) {
        subjects.clear();
        if (newSubjects != null) subjects.addAll(newSubjects);
        statsMap.clear();
        if (newStats != null) statsMap.putAll(newStats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public IndexViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_subject_index, parent, false);
        return new IndexViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull IndexViewHolder holder, int position) {
        Subject subject = subjects.get(position);
        SubjectStats stats = statsMap.get(subject.getId());
        if (stats == null) {
            stats = new SubjectStats(0, 0, 0, 0, 0, 0);
        }

        Context ctx = holder.itemView.getContext();
        boolean featured = (position == 0 && ColorUtils.isNightMode(ctx));
        holder.cardSubjectTab.setClipToOutline(true);
        holder.cardSubjectTab.setBackgroundResource(
                featured ? R.drawable.bg_featured_cream_card : R.drawable.bg_taupe_card);
        ColorUtils.styleRoundedPillFill(holder.viewColorBar, subject.getColor(), 13f);

        int titleColor = featured ? android.graphics.Color.parseColor("#141416")
                : ThemeColors.resolve(ctx, R.attr.arTextPrimary);
        int subColor = featured ? android.graphics.Color.parseColor("#5C564D")
                : ThemeColors.resolve(ctx, R.attr.arTextSecondary);
        int mutedColor = featured ? android.graphics.Color.parseColor("#76726C")
                : ThemeColors.resolve(ctx, R.attr.arTextMuted);

        holder.txtTitle.setTextColor(titleColor);
        holder.txtDesc.setTextColor(subColor);
        holder.txtCount.setTextColor(subColor);
        holder.txtMastery.setTextColor(mutedColor);
        androidx.core.widget.ImageViewCompat.setImageTintList(
                holder.btnMore, android.content.res.ColorStateList.valueOf(subColor));

        holder.txtTitle.setText(subject.getTitle());

        if (subject.getDescription() != null && !subject.getDescription().trim().isEmpty()) {
            holder.txtDesc.setVisibility(View.VISIBLE);
            holder.txtDesc.setText(subject.getDescription());
        } else {
            holder.txtDesc.setVisibility(View.GONE);
        }

        if (stats.dueCards > 0) {
            holder.txtDueBadge.setVisibility(View.VISIBLE);
            holder.txtDueBadge.setText(ctx.getString(R.string.subject_due_badge_format, stats.dueCards));
        } else {
            holder.txtDueBadge.setVisibility(View.GONE);
        }

        if (stats.totalCards == 0) {
            holder.txtCount.setText(R.string.subject_cards_count_zero);
        } else if (stats.totalCards == 1) {
            holder.txtCount.setText(R.string.subject_cards_count_one);
        } else {
            holder.txtCount.setText(ctx.getString(R.string.stats_subject_cards_count, stats.totalCards));
        }

        // Hide mastery percentage text when 0%
        int pct = stats.masteryPercent();
        if (pct > 0) {
            holder.txtMastery.setVisibility(View.VISIBLE);
            holder.txtMastery.setText(ctx.getString(R.string.subject_mastery_pct_format, pct));
        } else {
            holder.txtMastery.setVisibility(View.GONE);
        }

        holder.viewStageDistribution.setDistribution(
                stats.newCards, stats.learningCards, stats.maturingCards, stats.masteredCards);

        holder.cardSubjectTab.setOnClickListener(v -> listener.onSubjectClick(subject));
        holder.btnMore.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(v.getContext(), v);
            menu.getMenu().add(0, 1, 0, R.string.menu_edit_subject);
            menu.getMenu().add(0, 2, 1, R.string.menu_delete_subject);
            menu.setOnMenuItemClickListener(menuItem -> {
                if (menuItem.getItemId() == 1) {
                    listener.onEditSubject(subject);
                    return true;
                } else if (menuItem.getItemId() == 2) {
                    listener.onDeleteSubject(subject);
                    return true;
                }
                return false;
            });
            menu.show();
        });
    }

    @Override
    public int getItemCount() {
        return subjects.size();
    }

    static final class IndexViewHolder extends RecyclerView.ViewHolder {
        final View cardSubjectTab;
        final View viewColorBar;
        final TextView txtTitle;
        final TextView txtDueBadge;
        final TextView txtDesc;
        final TextView txtCount;
        final TextView txtMastery;
        final StageDistributionBarView viewStageDistribution;
        final ImageButton btnMore;

        IndexViewHolder(@NonNull View itemView) {
            super(itemView);
            cardSubjectTab = itemView.findViewById(R.id.cardSubjectTab);
            viewColorBar = itemView.findViewById(R.id.viewIndexColorBar);
            txtTitle = itemView.findViewById(R.id.txtIndexTitle);
            txtDueBadge = itemView.findViewById(R.id.txtSubjectDueBadge);
            txtDesc = itemView.findViewById(R.id.txtIndexDesc);
            txtCount = itemView.findViewById(R.id.txtIndexCount);
            txtMastery = itemView.findViewById(R.id.txtSubjectMastery);
            viewStageDistribution = itemView.findViewById(R.id.viewStageDistribution);
            btnMore = itemView.findViewById(R.id.btnIndexMore);
        }
    }
}
