package com.hicesse.activerepetition.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Swiss Editorial Numbered Subject Index adapter.
 */
public class SubjectIndexAdapter extends RecyclerView.Adapter<SubjectIndexAdapter.IndexViewHolder> {

    public interface SubjectIndexListener {
        void onSubjectClick(Subject subject);
        void onEditSubject(Subject subject);
        void onDeleteSubject(Subject subject);
    }

    private final List<Subject> subjects = new ArrayList<>();
    private final Map<String, Integer> countMap = new HashMap<>();
    private final SubjectIndexListener listener;

    public SubjectIndexAdapter(@NonNull SubjectIndexListener listener) {
        this.listener = listener;
    }

    public void submitData(List<Subject> newSubjects, Map<String, Integer> newCounts) {
        subjects.clear();
        if (newSubjects != null) subjects.addAll(newSubjects);
        countMap.clear();
        if (newCounts != null) countMap.putAll(newCounts);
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
        int count = countMap.containsKey(subject.getId()) ? countMap.get(subject.getId()) : 0;

        ColorUtils.styleSubjectBar(holder.viewColorBar, subject.getColor());
        holder.txtNumber.setText(String.format(Locale.US, "%02d", position + 1));
        holder.txtTitle.setText(subject.getTitle());

        if (subject.getDescription() != null && !subject.getDescription().trim().isEmpty()) {
            holder.txtDesc.setVisibility(View.VISIBLE);
            holder.txtDesc.setText(subject.getDescription());
        } else {
            holder.txtDesc.setVisibility(View.GONE);
        }

        holder.txtCount.setText(count + (count == 1 ? " task" : " tasks"));

        holder.itemView.setOnClickListener(v -> listener.onSubjectClick(subject));
        holder.btnMore.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(v.getContext(), v);
            menu.getMenu().add(0, 1, 0, "Edit subject");
            menu.getMenu().add(0, 2, 1, "Delete subject");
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
        final View viewColorBar;
        final TextView txtNumber;
        final TextView txtTitle;
        final TextView txtDesc;
        final TextView txtCount;
        final ImageButton btnMore;

        IndexViewHolder(@NonNull View itemView) {
            super(itemView);
            viewColorBar = itemView.findViewById(R.id.viewIndexColorBar);
            txtNumber = itemView.findViewById(R.id.txtIndexNumber);
            txtTitle = itemView.findViewById(R.id.txtIndexTitle);
            txtDesc = itemView.findViewById(R.id.txtIndexDesc);
            txtCount = itemView.findViewById(R.id.txtIndexCount);
            btnMore = itemView.findViewById(R.id.btnIndexMore);
        }
    }
}
