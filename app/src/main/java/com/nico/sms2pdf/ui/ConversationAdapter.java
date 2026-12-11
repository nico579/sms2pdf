package com.nico.sms2pdf.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nico.sms2pdf.R;
import com.nico.sms2pdf.data.SmsConversation;
import com.nico.sms2pdf.util.Dates;

import java.util.ArrayList;
import java.util.List;

/** Liste des conversations sur l'écran principal. */
public final class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.Holder> {

    public interface Listener {
        void onConversationClick(SmsConversation conversation);
    }

    private final List<SmsConversation> items = new ArrayList<>();
    private final Listener listener;
    private long now = System.currentTimeMillis();

    public ConversationAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<SmsConversation> conversations) {
        now = System.currentTimeMillis();
        items.clear();
        items.addAll(conversations);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_conversation, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        SmsConversation conversation = items.get(position);
        String label = conversation.displayName();
        holder.name.setText(label);
        holder.avatar.setText(String.valueOf(conversation.initial()));
        holder.avatar.setBackgroundTintList(
                ColorStateList.valueOf(AvatarPalette.colorFor(conversation.key)));
        String snippet = conversation.snippet.isEmpty() ? "—" : conversation.snippet;
        holder.snippet.setText(snippet);
        holder.date.setText(Dates.shortDate(conversation.lastDate, now));
        holder.count.setText(String.valueOf(conversation.messageCount));
        holder.itemView.setContentDescription(label);
        holder.itemView.setOnClickListener(v -> listener.onConversationClick(conversation));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView avatar;
        final TextView name;
        final TextView snippet;
        final TextView date;
        final TextView count;

        Holder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.avatar);
            name = itemView.findViewById(R.id.name);
            snippet = itemView.findViewById(R.id.snippet);
            date = itemView.findViewById(R.id.date);
            count = itemView.findViewById(R.id.count);
        }
    }
}
