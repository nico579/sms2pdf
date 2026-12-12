package com.nico.sms2pdf.ui;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nico.sms2pdf.R;
import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.util.Attachments;
import com.nico.sms2pdf.util.Dates;

import java.util.ArrayList;
import java.util.List;

/** Fil de messages avec séparateurs de jour. */
public final class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_DAY = 0;
    private static final int TYPE_MESSAGE = 1;

    private final List<Row> rows = new ArrayList<>();

    public void submit(List<SmsRecord> ascending) {
        rows.clear();
        long now = System.currentTimeMillis();
        long lastDay = Long.MIN_VALUE;
        for (SmsRecord record : ascending) {
            long day = Dates.startOfDay(record.date);
            if (day != lastDay) {
                rows.add(Row.day(Dates.dayLabel(record.date, now)));
                lastDay = day;
            }
            rows.add(Row.message(record));
        }
        notifyDataSetChanged();
    }

    public int rowCount() {
        return rows.size();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).record == null ? TYPE_DAY : TYPE_MESSAGE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_DAY) {
            return new DayHolder(inflater.inflate(R.layout.item_day, parent, false));
        }
        return new MessageHolder(inflater.inflate(R.layout.item_message, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof DayHolder) {
            ((DayHolder) holder).day.setText(row.dayLabel);
            return;
        }
        MessageHolder messageHolder = (MessageHolder) holder;
        SmsRecord record = row.record;
        boolean outgoing = record.isOutgoing();
        String direction = messageHolder.itemView.getContext()
                .getString(outgoing ? R.string.pdf_sent : R.string.pdf_received);
        messageHolder.caption.setText(direction + " · " + Dates.time(record.date));
        messageHolder.body.setText(
                Attachments.display(record.body, record.attachments, record.photos));
        messageHolder.body.setBackgroundResource(
                outgoing ? R.drawable.bg_msg_out : R.drawable.bg_msg_in);

        int gravity = outgoing ? Gravity.END : Gravity.START;
        LinearLayout.LayoutParams bodyParams = (LinearLayout.LayoutParams) messageHolder.body.getLayoutParams();
        bodyParams.gravity = gravity;
        messageHolder.body.setLayoutParams(bodyParams);
        LinearLayout.LayoutParams captionParams = (LinearLayout.LayoutParams) messageHolder.caption.getLayoutParams();
        captionParams.gravity = gravity;
        messageHolder.caption.setLayoutParams(captionParams);
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    private static final class Row {
        final String dayLabel;
        final SmsRecord record;

        private Row(String dayLabel, SmsRecord record) {
            this.dayLabel = dayLabel;
            this.record = record;
        }

        static Row day(String label) {
            return new Row(label, null);
        }

        static Row message(SmsRecord record) {
            return new Row(null, record);
        }
    }

    static final class DayHolder extends RecyclerView.ViewHolder {
        final TextView day;

        DayHolder(@NonNull View itemView) {
            super(itemView);
            day = itemView.findViewById(R.id.day);
        }
    }

    static final class MessageHolder extends RecyclerView.ViewHolder {
        final TextView caption;
        final TextView body;

        MessageHolder(@NonNull View itemView) {
            super(itemView);
            caption = itemView.findViewById(R.id.caption);
            body = itemView.findViewById(R.id.body);
        }
    }
}
