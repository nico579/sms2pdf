package com.nico.sms2pdf;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nico.sms2pdf.data.MessageRepository;
import com.nico.sms2pdf.data.SmsConversation;
import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.pdf.ExportRange;
import com.nico.sms2pdf.pdf.ExportStore;
import com.nico.sms2pdf.pdf.MmsPhotoLoader;
import com.nico.sms2pdf.pdf.PdfExporter;
import com.nico.sms2pdf.ui.MessageAdapter;
import com.nico.sms2pdf.util.Dates;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Conversation d'un contact et export PDF. */
public final class ConversationActivity extends AppCompatActivity {

    public static final String EXTRA_NAME = "com.nico.sms2pdf.extra.NAME";
    public static final String EXTRA_ADDRESSES = "com.nico.sms2pdf.extra.ADDRESSES";
    public static final String EXTRA_THREAD_IDS = "com.nico.sms2pdf.extra.THREAD_IDS";

    private static final String PREFS_EXPORT = "export_options";
    private static final String KEY_INCLUDE_PHOTOS = "include_photos";

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<SmsRecord> messages = new ArrayList<>();

    private RecyclerView list;
    private MessageAdapter adapter;
    private TextView stats;
    private TextView loadingError;
    private View loadingView;
    private View emptyState;
    private MaterialButton exportButton;

    private List<String> addresses = new ArrayList<>();
    private long[] threadIds = new long[0];
    private String contactName = "";
    private SmsConversation conversation;
    private boolean exporting;

    private ActivityResultLauncher<String> storagePermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_conversation);

        readExtras();
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(contactName);
        toolbar.setSubtitle(addresses.isEmpty() ? "" : addresses.get(0));
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        list = findViewById(R.id.list);
        adapter = new MessageAdapter();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        list.setLayoutManager(layoutManager);
        list.setAdapter(adapter);

        stats = findViewById(R.id.stats);
        loadingView = findViewById(R.id.loading);
        loadingError = findViewById(R.id.loading_error);
        emptyState = findViewById(R.id.empty_state);
        exportButton = findViewById(R.id.export);
        exportButton.setOnClickListener(v -> onExportRequested());

        storagePermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> showExportOptions());

        loadMessages();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void readExtras() {
        ArrayList<String> extraAddresses = getIntent().getStringArrayListExtra(EXTRA_ADDRESSES);
        if (extraAddresses != null) {
            addresses = new ArrayList<>(extraAddresses);
        }
        long[] extraThreads = getIntent().getLongArrayExtra(EXTRA_THREAD_IDS);
        if (extraThreads != null) {
            threadIds = extraThreads;
        }
        String extraName = getIntent().getStringExtra(EXTRA_NAME);
        contactName = extraName == null || extraName.trim().isEmpty()
                ? (addresses.isEmpty() ? getString(R.string.app_name) : addresses.get(0))
                : extraName;
    }

    private void loadMessages() {
        loadingView.setVisibility(View.VISIBLE);
        loadingError.setVisibility(View.GONE);
        stats.setText("");

        io.execute(() -> {
            try {
                List<SmsRecord> records = loadRecords();
                main.post(() -> bindMessages(records));
            } catch (Exception error) {
                main.post(() -> showLoadError(error));
            }
        });
    }

    /** Fil Android quand il est connu, sinon repli sur les adresses. */
    private List<SmsRecord> loadRecords() {
        MessageRepository repository = new MessageRepository(this);
        if (threadIds.length > 0) {
            List<Long> ids = new ArrayList<>(threadIds.length);
            for (long threadId : threadIds) {
                ids.add(threadId);
            }
            return repository.loadForThreads(ids);
        }
        return repository.loadForAddresses(addresses);
    }

    private void bindMessages(List<SmsRecord> records) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        messages.clear();
        messages.addAll(records);
        loadingView.setVisibility(View.GONE);
        adapter.submit(messages);

        if (messages.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            exportButton.setEnabled(false);
            stats.setText(getResources().getQuantityString(R.plurals.plural_messages, 0, 0));
            return;
        }

        int received = 0;
        int sent = 0;
        for (SmsRecord record : messages) {
            if (record.isOutgoing()) {
                sent++;
            } else {
                received++;
            }
        }
        long first = messages.get(0).date;
        long last = messages.get(messages.size() - 1).date;
        conversation = new SmsConversation(contactName, addresses, contactName, "", last,
                messages.size(), received, sent);
        String counts = getResources().getQuantityString(R.plurals.plural_messages, messages.size(), messages.size())
                + " · " + getResources().getQuantityString(R.plurals.plural_received, received, received)
                + " · " + getResources().getQuantityString(R.plurals.plural_sent, sent, sent);
        stats.setText(counts + "\n" + getString(R.string.conversation_period,
                Dates.compactDate(first), Dates.compactDate(last)));
        exportButton.setEnabled(true);
        list.post(() -> list.scrollToPosition(Math.max(0, adapter.rowCount() - 1)));
    }

    private void showLoadError(Exception error) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        loadingView.setVisibility(View.VISIBLE);
        loadingError.setText(getString(R.string.read_failed, describe(error)));
        loadingError.setVisibility(View.VISIBLE);
        exportButton.setEnabled(false);
    }

    private void onExportRequested() {
        if (messages.isEmpty() || exporting) {
            Toast.makeText(this, R.string.no_messages_to_export, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        } else {
            showExportOptions();
        }
    }

    /** Choix des options d'export, mémorisé d'une fois sur l'autre. */
    private void showExportOptions() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        SharedPreferences preferences = getSharedPreferences(PREFS_EXPORT, MODE_PRIVATE);
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_export, null, false);
        CheckBox includePhotos = content.findViewById(R.id.include_photos);
        includePhotos.setChecked(preferences.getBoolean(KEY_INCLUDE_PHOTOS, false));
        boolean hasPhotos = false;
        for (SmsRecord record : messages) {
            if (!record.photoIds.isEmpty()) {
                hasPhotos = true;
                break;
            }
        }
        includePhotos.setEnabled(hasPhotos);
        content.findViewById(R.id.photos_hint).setVisibility(hasPhotos ? View.VISIBLE : View.GONE);

        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        for (SmsRecord record : messages) {
            first = Math.min(first, record.date);
            last = Math.max(last, record.date);
        }
        long minDay = Dates.startOfDay(first);
        long maxDay = Dates.startOfDay(last);
        // La plage n'est pas mémorisée : par défaut, tous les messages sont exportés.
        long[] chosen = {minDay, maxDay};

        CheckBox limitDates = content.findViewById(R.id.limit_dates);
        MaterialButton dateStart = content.findViewById(R.id.date_start);
        MaterialButton dateEnd = content.findViewById(R.id.date_end);
        View datesHint = content.findViewById(R.id.dates_hint);
        dateStart.setText(getString(R.string.export_date_from, Dates.numericDate(minDay)));
        dateEnd.setText(getString(R.string.export_date_to, Dates.numericDate(maxDay)));

        Runnable updateDates = () -> {
            boolean limited = limitDates.isChecked();
            dateStart.setEnabled(limited);
            dateEnd.setEnabled(limited);
            datesHint.setVisibility(limited ? View.VISIBLE : View.GONE);
        };
        limitDates.setOnCheckedChangeListener((button, checked) -> updateDates.run());
        updateDates.run();

        // Bornes croisées : le début ne peut pas dépasser la fin, ni l'inverse.
        dateStart.setOnClickListener(v -> pickDay(chosen[0], minDay, chosen[1], day -> {
            chosen[0] = day;
            dateStart.setText(getString(R.string.export_date_from, Dates.numericDate(day)));
        }));
        dateEnd.setOnClickListener(v -> pickDay(chosen[1], chosen[0], maxDay, day -> {
            chosen[1] = day;
            dateEnd.setText(getString(R.string.export_date_to, Dates.numericDate(day)));
        }));

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.export_options_title)
                .setView(content)
                .setPositiveButton(R.string.export_confirm, (dialog, which) -> {
                    preferences.edit().putBoolean(KEY_INCLUDE_PHOTOS, includePhotos.isChecked()).apply();
                    doExport(includePhotos.isChecked(), chosen[0], chosen[1]);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private interface DayPicked {
        void onDay(long dayStart);
    }

    /** Ouvre un calendrier borné à [minDay, maxDay] ; le jour choisi est ramené à minuit. */
    private void pickDay(long current, long minDay, long maxDay, DayPicked onPicked) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(current);
        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.clear();
                    picked.set(year, month, day);
                    onPicked.onDay(picked.getTimeInMillis());
                },
                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMinDate(minDay);
        dialog.getDatePicker().setMaxDate(maxDay);
        dialog.show();
    }

    private void doExport(boolean includePhotos, long fromDay, long toDay) {
        if (exporting || conversation == null || messages.isEmpty()) {
            return;
        }
        ExportRange range = ExportRange.ofDays(fromDay, toDay);
        List<SmsRecord> selected = range.select(messages);
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.export_range_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        exporting = true;
        setExportBusy(true);
        SmsConversation snapshotConversation = conversation;
        List<SmsRecord> snapshotMessages = new ArrayList<>(selected);

        io.execute(() -> {
            try {
                PdfExporter.PhotoLoader photos = includePhotos ? new MmsPhotoLoader(this) : null;
                PdfExporter.Result result =
                        new PdfExporter(this).export(snapshotConversation, snapshotMessages, photos);
                ExportStore.Saved saved = ExportStore.publish(this, result.file, result.fileName);
                main.post(() -> onExported(result, saved));
            } catch (Exception error) {
                main.post(() -> onExportFailed(error));
            }
        });
    }

    private void onExported(PdfExporter.Result result, ExportStore.Saved saved) {
        exporting = false;
        setExportBusy(false);
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String pages = getResources().getQuantityString(R.plurals.plural_pages, result.pageCount, result.pageCount);
        String count = getResources().getQuantityString(
                R.plurals.plural_messages, result.stats.total, result.stats.total);
        if (result.photos > 0) {
            count += " · " + getResources().getQuantityString(
                    R.plurals.plural_photos, result.photos, result.photos);
        }
        String location = saved.inDownloads
                ? getString(R.string.saved_in_downloads, saved.fileName)
                : getString(R.string.saved_in_cache);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.export_dialog_title)
                .setMessage(getString(R.string.export_dialog_message, pages + " · " + count, location))
                .setPositiveButton(R.string.open, (dialog, which) -> openPdf(saved))
                .setNeutralButton(R.string.share, (dialog, which) -> sharePdf(saved))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private void onExportFailed(Exception error) {
        exporting = false;
        setExportBusy(false);
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Toast.makeText(this, getString(R.string.export_failed, describe(error)), Toast.LENGTH_LONG).show();
    }

    private void setExportBusy(boolean busy) {
        exportButton.setText(busy ? R.string.exporting : R.string.export_button);
        exportButton.setEnabled(!busy && !messages.isEmpty());
    }

    private void openPdf(ExportStore.Saved saved) {
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(saved.shareUri, "application/pdf")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, R.string.no_pdf_app, Toast.LENGTH_LONG).show();
        }
    }

    private void sharePdf(ExportStore.Saved saved) {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, (Uri) saved.shareUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_title)));
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, R.string.no_pdf_app, Toast.LENGTH_LONG).show();
        }
    }

    private static String describe(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }
}
