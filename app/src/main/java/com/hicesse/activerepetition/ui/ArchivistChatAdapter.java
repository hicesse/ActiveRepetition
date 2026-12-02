package com.hicesse.activerepetition.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ChatMessage;
import com.hicesse.activerepetition.ai.DraftCard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * RecyclerView adapter rendering learner messages, Card #00 responses, and embedded 1-tap Draft Cards.
 */
public class ArchivistChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_USER = 1;
    private static final int TYPE_ASSISTANT = 2;

    public interface OnDraftCardSaveListener {
        void onSaveDraftCard(@NonNull ChatMessage message, int messagePosition, int cardIndex, @NonNull DraftCard card);
    }

    private final List<ChatMessage> messages = new ArrayList<>();
    private final Set<String> savingKeys = new HashSet<>();
    private final OnDraftCardSaveListener saveListener;

    public ArchivistChatAdapter(@NonNull OnDraftCardSaveListener saveListener) {
        this.saveListener = saveListener;
    }

    public void setMessages(@NonNull List<ChatMessage> list) {
        messages.clear();
        messages.addAll(list);
        notifyDataSetChanged();
    }

    public void setCardSaving(@NonNull String messageId, int cardIndex, boolean saving) {
        String key = messageId + ":" + cardIndex;
        if (saving) {
            savingKeys.add(key);
        } else {
            savingKeys.remove(key);
        }
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isUser() ? TYPE_USER : TYPE_ASSISTANT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_USER) {
            View v = inflater.inflate(R.layout.item_chat_user, parent, false);
            return new UserViewHolder(v);
        }
        View v = inflater.inflate(R.layout.item_chat_assistant, parent, false);
        return new AssistantViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);
        if (holder instanceof UserViewHolder) {
            ((UserViewHolder) holder).txtMessage.setText(msg.getText());
        } else if (holder instanceof AssistantViewHolder) {
            bindAssistant((AssistantViewHolder) holder, msg, position);
        }
    }

    private void bindAssistant(
            @NonNull AssistantViewHolder holder,
            @NonNull ChatMessage msg,
            int position
    ) {
        holder.txtMessage.setText(msg.getText());

        List<DraftCard> cards = msg.getCards();
        holder.containerDraftCards.removeAllViews();

        if (cards.isEmpty()) {
            holder.containerDraftCards.setVisibility(View.GONE);
            return;
        }

        holder.containerDraftCards.setVisibility(View.VISIBLE);
        LayoutInflater inflater = LayoutInflater.from(holder.itemView.getContext());

        for (int i = 0; i < cards.size(); i++) {
            final int cardIndex = i;
            final DraftCard card = cards.get(i);
            View cardView = inflater.inflate(R.layout.item_draft_card, holder.containerDraftCards, false);

            TextView txtSubjectPill = cardView.findViewById(R.id.txtDraftSubjectPill);
            TextView txtTitle = cardView.findViewById(R.id.txtDraftTitle);
            View divider = cardView.findViewById(R.id.dividerDraftNotes);
            TextView txtNotes = cardView.findViewById(R.id.txtDraftNotes);
            MaterialButton btnSave = cardView.findViewById(R.id.btnSaveDraftCard);

            if (!card.getSuggestedSubject().isEmpty()) {
                txtSubjectPill.setVisibility(View.VISIBLE);
                txtSubjectPill.setText(card.getSuggestedSubject());
            } else {
                txtSubjectPill.setVisibility(View.GONE);
            }

            txtTitle.setText(card.getTitle());

            if (!card.getNotes().isEmpty()) {
                divider.setVisibility(View.VISIBLE);
                txtNotes.setVisibility(View.VISIBLE);
                txtNotes.setText(card.getNotes());
            } else {
                divider.setVisibility(View.GONE);
                txtNotes.setVisibility(View.GONE);
            }

            String savingKey = msg.getId() + ":" + cardIndex;
            boolean isSaving = savingKeys.contains(savingKey);

            if (card.isSaved()) {
                btnSave.setText(R.string.archivist_save_card_saved);
                btnSave.setEnabled(false);
                btnSave.setAlpha(0.7f);
            } else if (isSaving) {
                btnSave.setText(R.string.archivist_save_card_saving);
                btnSave.setEnabled(false);
                btnSave.setAlpha(0.75f);
            } else {
                btnSave.setText(R.string.archivist_save_card_action);
                btnSave.setEnabled(true);
                btnSave.setAlpha(1.0f);
                btnSave.setOnClickListener(v -> {
                    int adapterPos = holder.getBindingAdapterPosition();
                    if (adapterPos == RecyclerView.NO_POSITION) adapterPos = position;
                    saveListener.onSaveDraftCard(msg, adapterPos, cardIndex, card);
                });
            }

            holder.containerDraftCards.addView(cardView);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static final class UserViewHolder extends RecyclerView.ViewHolder {
        final TextView txtMessage;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            txtMessage = itemView.findViewById(R.id.txtChatUserMessage);
        }
    }

    static final class AssistantViewHolder extends RecyclerView.ViewHolder {
        final TextView txtMessage;
        final LinearLayout containerDraftCards;

        AssistantViewHolder(@NonNull View itemView) {
            super(itemView);
            txtMessage = itemView.findViewById(R.id.txtChatAssistantMessage);
            containerDraftCards = itemView.findViewById(R.id.containerDraftCards);
        }
    }
}
