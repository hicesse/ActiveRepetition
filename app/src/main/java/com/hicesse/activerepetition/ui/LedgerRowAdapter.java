package com.hicesse.activerepetition.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.model.StudyTask;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable flat-ledger RecyclerView adapter for scheduled tasks and completed review logs.
 */
public class LedgerRowAdapter extends RecyclerView.Adapter<LedgerRowAdapter.RowViewHolder> {

    public static final class RowItem {
        public final String subjectName;
        public final String subjectColor;
        public final String statusLabel;
        public final int statusColorRes;
        public final String title;
        @Nullable public final String notes;
        public final String meta;
        @Nullable public final StudyTask editableTask;

        public RowItem(
                String subjectName,
                String subjectColor,
                String statusLabel,
                int statusColorRes,
                String title,
                @Nullable String notes,
                String meta,
                @Nullable StudyTask editableTask
        ) {
            this.subjectName = subjectName;
            this.subjectColor = subjectColor;
            this.statusLabel = statusLabel;
            this.statusColorRes = statusColorRes;
            this.title = title;
            this.notes = notes;
            this.meta = meta;
            this.editableTask = editableTask;
        }
    }

    public interface TaskActionListener {
        void onEditTask(StudyTask task);
        void onDeleteTask(StudyTask task);
    }

    private final List<RowItem> items = new ArrayList<>();
    @Nullable private final TaskActionListener actionListener;

    public LedgerRowAdapter(@Nullable TaskActionListener actionListener) {
        this.actionListener = actionListener;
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

        ColorUtils.styleSubjectBar(holder.viewSubjectBar, item.subjectColor);
        holder.txtSubject.setText(item.subjectName != null ? item.subjectName : "SUBJECT");
        holder.txtStatus.setText(item.statusLabel);
        holder.txtStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), item.statusColorRes));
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

        int padH = holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_screen_h);
        int padSmall = holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_xs);
        int padV = holder.itemView.getResources().getDimensionPixelSize(R.dimen.space_md);

        if (actionListener != null && item.editableTask != null) {
            holder.layoutRowContent.setPadding(padH, padV, padSmall, padV);
            holder.btnMore.setVisibility(View.VISIBLE);
            holder.btnMore.setOnClickListener(v -> {
                PopupMenu menu = new PopupMenu(v.getContext(), v);
                menu.getMenu().add(0, 1, 0, "Edit task");
                menu.getMenu().add(0, 2, 1, "Delete task");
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
            holder.layoutRowContent.setPadding(padH, padV, padH, padV);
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
        final View viewSubjectBar;
        final TextView txtSubject;
        final TextView txtStatus;
        final TextView txtTitle;
        final TextView txtNotes;
        final TextView txtMeta;
        final ImageButton btnMore;

        RowViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutRowContent = itemView.findViewById(R.id.layoutRowContent);
            viewSubjectBar = itemView.findViewById(R.id.viewSubjectBar);
            txtSubject = itemView.findViewById(R.id.txtRowSubject);
            txtStatus = itemView.findViewById(R.id.txtRowStatus);
            txtTitle = itemView.findViewById(R.id.txtRowTitle);
            txtNotes = itemView.findViewById(R.id.txtRowNotes);
            txtMeta = itemView.findViewById(R.id.txtRowMeta);
            btnMore = itemView.findViewById(R.id.btnRowMore);
        }
    }
}
