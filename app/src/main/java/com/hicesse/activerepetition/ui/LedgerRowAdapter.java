package com.hicesse.activerepetition.ui;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.model.StudyTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reusable flat-ledger RecyclerView adapter for scheduled cards and completed review logs.
 * Supports flush alignment inside padded containers and distinct pill cues for completed items.
 */
public class LedgerRowAdapter extends RecyclerView.Adapter<LedgerRowAdapter.RowViewHolder> {

    public static final class RowItem {
        public final String subjectName;
        public final String subjectColor;
        public final String statusLabel;
        public final int statusColorAttr;
        public final String title;
        @Nullable public final String notes;
        public final String meta;
        @Nullable public final StudyTask editableTask;
        public final boolean completedCue;

        public RowItem(
                String subjectName,
                String subjectColor,
                String statusLabel,
                int statusColorAttr,
                String title,
                @Nullable String notes,
                String meta,
                @Nullable StudyTask editableTask
        ) {
            this(subjectName, subjectColor, statusLabel, statusColorAttr, title, notes, meta, editableTask, false);
        }

        public RowItem(
                String subjectName,
                String subjectColor,
                String statusLabel,
                int statusColorAttr,
                String title,
                @Nullable String notes,
                String meta,
                @Nullable StudyTask editableTask,
                boolean completedCue
        ) {
            this.subjectName = subjectName;
            this.subjectColor = subjectColor;
            this.statusLabel = statusLabel;
            this.statusColorAttr = statusColorAttr;
            this.title = title;
            this.notes = notes;
            this.meta = meta;
            this.editableTask = editableTask;
            this.completedCue = completedCue;
        }
    }

    public interface TaskActionListener {
        void onEditTask(StudyTask task);
        void onDeleteTask(StudyTask task);
    }

    public interface SelectionListener {
        void onStartSelection(@NonNull StudyTask task);
        void onToggleSelection(@NonNull StudyTask task);
    }

    private final List<RowItem> items = new ArrayList<>();
    @Nullable private final TaskActionListener actionListener;
    @Nullable private SelectionListener selectionListener;
    private boolean selectionMode = false;
    private final Set<String> selectedTaskIds = new HashSet<>();
    private boolean flushHorizontal = false;

    public LedgerRowAdapter(@Nullable TaskActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void setSelectionListener(@Nullable SelectionListener selectionListener) {
        this.selectionListener = selectionListener;
    }

    public void setSelectionState(boolean active, @Nullable Set<String> selectedIds) {
        this.selectionMode = active;
        this.selectedTaskIds.clear();
        if (selectedIds != null) {
            this.selectedTaskIds.addAll(selectedIds);
        }
        notifyDataSetChanged();
    }

    public void setFlushHorizontal(boolean flushHorizontal) {
        this.flushHorizontal = flushHorizontal;
    }

    public void submitList(List<RowItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RowViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ledger_row, parent, false);
        return new RowViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RowViewHolder holder, int position) {
        RowItem item = items.get(position);
        float d = holder.itemView.getResources().getDisplayMetrics().density;

        ColorUtils.styleSubjectBar(holder.viewSubjectBar, item.subjectColor);
        holder.txtSubject.setText(item.subjectName != null
                ? item.subjectName
                : holder.itemView.getContext().getString(R.string.sheet_card_subject_label));
        if (item.editableTask != null) {
            holder.imgStar.setVisibility(item.editableTask.isStarred() ? View.VISIBLE : View.GONE);
            String diff = item.editableTask.getDifficulty();
            if (CardDifficulty.EASY.equals(diff)) {
                holder.txtDifficulty.setText(R.string.card_difficulty_easy_badge);
                holder.txtDifficulty.setVisibility(View.VISIBLE);
            } else if (CardDifficulty.HARD.equals(diff)) {
                holder.txtDifficulty.setText(R.string.card_difficulty_hard_badge);
                holder.txtDifficulty.setVisibility(View.VISIBLE);
            } else {
                holder.txtDifficulty.setVisibility(View.GONE);
            }
        } else {
            holder.imgStar.setVisibility(View.GONE);
            holder.txtDifficulty.setVisibility(View.GONE);
        }
        holder.txtStatus.setText(item.statusLabel);
        holder.txtStatus.setTextColor(ThemeColors.resolve(holder.itemView.getContext(), item.statusColorAttr));

        if (item.completedCue) {
            holder.txtStatus.setBackgroundResource(R.drawable.bg_pill_chip);
            holder.txtStatus.setPadding((int) (10 * d), (int) (3 * d), (int) (10 * d), (int) (3 * d));
            holder.txtTitle.setAlpha(0.82f);
        } else {
            holder.txtStatus.setBackground(null);
            holder.txtStatus.setPadding(0, 0, 0, 0);
            holder.txtTitle.setAlpha(1.0f);
        }

        holder.txtTitle.setText(item.title);

        if (item.notes != null && !item.notes.trim().isEmpty()) {
            holder.txtNotes.setVisibility(View.VISIBLE);
            holder.txtNotes.setText(item.notes);
        } else {
            holder.txtNotes.setVisibility(View.GONE);
        }

        if (item.meta != null && !item.meta.trim().isEmpty()) {
            holder.txtMeta.setVisibility(View.VISIBLE);
            holder.txtMeta.setText(item.meta);
        } else {
            holder.txtMeta.setVisibility(View.GONE);
        }

        int sideMargin = flushHorizontal
                ? 0
                : holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_screen_h);
        int padLg = holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_lg);
        int padSmall = holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_xs);

        ViewGroup.MarginLayoutParams rowLp = (ViewGroup.MarginLayoutParams) holder.layoutRowContent.getLayoutParams();
        rowLp.setMarginStart(sideMargin);
        rowLp.setMarginEnd(sideMargin);
        holder.layoutRowContent.setLayoutParams(rowLp);
        holder.viewRowDivider.setVisibility(View.GONE);
        holder.layoutRowContent.setClipToOutline(true);

        if (selectionListener != null && item.editableTask != null) {
            String taskId = item.editableTask.getId();
            boolean isSelected = selectionMode && taskId != null && selectedTaskIds.contains(taskId);
            holder.cbSelect.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
            holder.cbSelect.setChecked(isSelected);
            if (isSelected) {
                android.graphics.drawable.GradientDrawable selBg = new android.graphics.drawable.GradientDrawable();
                selBg.setColor(ThemeColors.resolve(holder.itemView.getContext(), R.attr.arPrimaryTint));
                selBg.setCornerRadius(holder.itemView.getResources().getDimension(R.dimen.radius_card));
                selBg.setStroke((int) (1.5f * d), ThemeColors.resolve(holder.itemView.getContext(), R.attr.arPrimary));
                holder.layoutRowContent.setBackground(selBg);
            } else {
                holder.layoutRowContent.setBackgroundResource(R.drawable.bg_index_card);
            }
            ViewCompat.setStateDescription(holder.itemView, isSelected
                    ? holder.itemView.getContext().getString(R.string.card_selected_cd)
                    : null);
            holder.itemView.setOnLongClickListener(v -> {
                selectionListener.onStartSelection(item.editableTask);
                return true;
            });
            holder.itemView.setOnClickListener(selectionMode
                    ? v -> selectionListener.onToggleSelection(item.editableTask)
                    : null);
            holder.itemView.setClickable(selectionMode);
            holder.itemView.setLongClickable(true);
        } else {
            holder.cbSelect.setVisibility(View.GONE);
            holder.cbSelect.setChecked(false);
            holder.layoutRowContent.setBackgroundResource(R.drawable.bg_index_card);
            ViewCompat.setStateDescription(holder.itemView, null);
            holder.itemView.setOnLongClickListener(null);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setLongClickable(false);
        }

        if (actionListener != null && item.editableTask != null && !selectionMode) {
            holder.layoutRowContent.setPadding(padLg, padLg, padSmall, padLg);
            holder.btnMore.setVisibility(View.VISIBLE);
            holder.btnMore.setOnClickListener(v -> {
                PopupMenu menu = new PopupMenu(v.getContext(), v);
                menu.getMenu().add(0, 1, 0, R.string.menu_edit_card);
                menu.getMenu().add(0, 2, 1, R.string.menu_delete_card);
                menu.setOnMenuItemClickListener(menuItem -> {
                    if (menuItem.getItemId() == 1) {
                        actionListener.onEditTask(item.editableTask);
                        return true;
                    } else if (menuItem.getItemId() == 2) {
                        actionListener.onDeleteTask(item.editableTask);
                        return true;
                    }
                    return false;
                });
                menu.show();
            });
        } else {
            holder.layoutRowContent.setPadding(padLg, padLg, padLg, padLg);
            holder.btnMore.setVisibility(View.GONE);
            holder.btnMore.setOnClickListener(null);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class RowViewHolder extends RecyclerView.ViewHolder {
        final View layoutRowContent;
        final MaterialCheckBox cbSelect;
        final View viewSubjectBar;
        final TextView txtSubject;
        final ImageView imgStar;
        final TextView txtDifficulty;
        final TextView txtStatus;
        final TextView txtTitle;
        final TextView txtNotes;
        final TextView txtMeta;
        final ImageButton btnMore;
        final View viewRowDivider;

        RowViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutRowContent = itemView.findViewById(R.id.layoutRowContent);
            cbSelect = itemView.findViewById(R.id.cbRowSelect);
            viewSubjectBar = itemView.findViewById(R.id.viewSubjectBar);
            txtSubject = itemView.findViewById(R.id.txtRowSubject);
            imgStar = itemView.findViewById(R.id.imgRowStar);
            txtDifficulty = itemView.findViewById(R.id.txtRowDifficulty);
            txtStatus = itemView.findViewById(R.id.txtRowStatus);
            txtTitle = itemView.findViewById(R.id.txtRowTitle);
            txtNotes = itemView.findViewById(R.id.txtRowNotes);
            txtMeta = itemView.findViewById(R.id.txtRowMeta);
            btnMore = itemView.findViewById(R.id.btnRowMore);
            viewRowDivider = itemView.findViewById(R.id.viewRowDivider);
        }
    }
}
