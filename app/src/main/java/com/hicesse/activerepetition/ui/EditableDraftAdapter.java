package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.EditableDraftCard;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter letting learners review, edit front/back text, and toggle selection
 * on Card #00 generated drafts before committing an atomic batch save.
 */
public class EditableDraftAdapter extends RecyclerView.Adapter<EditableDraftAdapter.DraftViewHolder> {

    public interface OnDraftsChangedListener {
        void onDraftsChanged();
    }

    private final List<EditableDraftCard> items = new ArrayList<>();
    private final OnDraftsChangedListener listener;

    public EditableDraftAdapter(@NonNull OnDraftsChangedListener listener) {
        this.listener = listener;
    }

    public void setDrafts(@NonNull List<EditableDraftCard> drafts) {
        items.clear();
        items.addAll(drafts);
        notifyDataSetChanged();
        listener.onDraftsChanged();
    }

    @NonNull
    public List<EditableDraftCard> getDrafts() {
        return items;
    }

    public void setAllSelected(boolean selected) {
        for (EditableDraftCard item : items) {
            item.setSelected(selected);
        }
        notifyDataSetChanged();
        listener.onDraftsChanged();
    }

    public boolean areAllSelected() {
        if (items.isEmpty()) return false;
        for (EditableDraftCard item : items) {
            if (!item.isSelected()) return false;
        }
        return true;
    }

    @NonNull
    @Override
    public DraftViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_editable_draft_card, parent, false);
        return new DraftViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull DraftViewHolder holder, int position) {
        holder.bind(items.get(position), position);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    final class DraftViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCheckBox cbSelected;
        private final TextView txtIndex;
        private final TextView txtSuggestedSubject;
        private final TextInputEditText edtTitle;
        private final TextInputEditText edtNotes;

        private EditableDraftCard boundCard;
        private boolean isBinding = false;

        DraftViewHolder(@NonNull View itemView) {
            super(itemView);
            cbSelected = itemView.findViewById(R.id.cbDraftSelected);
            txtIndex = itemView.findViewById(R.id.txtDraftIndex);
            txtSuggestedSubject = itemView.findViewById(R.id.txtDraftSuggestedSubject);
            edtTitle = itemView.findViewById(R.id.edtDraftTitle);
            edtNotes = itemView.findViewById(R.id.edtDraftNotes);

            edtTitle.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (!isBinding && boundCard != null) {
                        boundCard.setTitle(s != null ? s.toString() : "");
                        listener.onDraftsChanged();
                    }
                }
            });

            edtNotes.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (!isBinding && boundCard != null) {
                        boundCard.setNotes(s != null ? s.toString() : "");
                    }
                }
            });
        }

        void bind(@NonNull EditableDraftCard card, int position) {
            isBinding = true;
            boundCard = card;

            Context ctx = itemView.getContext();
            txtIndex.setText(ctx.getString(R.string.notes_draft_index_format, position + 1));

            String suggested = card.getSuggestedSubject().trim();
            if (!suggested.isEmpty()) {
                txtSuggestedSubject.setVisibility(View.VISIBLE);
                txtSuggestedSubject.setText(suggested);
            } else {
                txtSuggestedSubject.setVisibility(View.GONE);
            }

            cbSelected.setOnCheckedChangeListener(null);
            cbSelected.setChecked(card.isSelected());
            cbSelected.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (boundCard != null) {
                    boundCard.setSelected(isChecked);
                    listener.onDraftsChanged();
                }
            });

            edtTitle.setText(card.getTitle());
            edtNotes.setText(card.getNotes());
            isBinding = false;
        }
    }
}
