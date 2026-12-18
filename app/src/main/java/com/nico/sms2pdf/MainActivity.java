package com.nico.sms2pdf;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.nico.sms2pdf.backup.ArchiveReader;
import com.nico.sms2pdf.backup.ArchiveWriter;
import com.nico.sms2pdf.backup.DefaultSmsRole;
import com.nico.sms2pdf.backup.MmsPhotoSource;
import com.nico.sms2pdf.backup.RestorePlan;
import com.nico.sms2pdf.backup.SmsRestorer;
import com.nico.sms2pdf.data.ContactDirectory;
import com.nico.sms2pdf.data.ConversationIndexer;
import com.nico.sms2pdf.data.ConversationSearch;
import com.nico.sms2pdf.data.ConversationSort;
import com.nico.sms2pdf.data.MessageRepository;
import com.nico.sms2pdf.data.SmsConversation;
import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.data.SmsRepository;
import com.nico.sms2pdf.pdf.ExportNaming;
import com.nico.sms2pdf.ui.ConversationAdapter;
import com.nico.sms2pdf.update.Release;
import com.nico.sms2pdf.update.UpdateClient;
import com.nico.sms2pdf.update.UpdateInstaller;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran principal : conversations SMS disponibles sur l'appareil. */
public final class MainActivity extends AppCompatActivity {

    /** Préférences locales : aucun accès Internet, rien ne sort de l'appareil. */
    private static final String PREFERENCES = "sms2pdf";
    private static final String KEY_SORT = "sort_order";
    private static final String KEY_ARCHIVE_PHOTOS = "archive_photos";

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<SmsConversation> conversations = new ArrayList<>();

    private ConversationSort.Order sortOrder = ConversationSort.DEFAULT;

    private RecyclerView list;
    private ConversationAdapter adapter;
    private EditText searchInput;
    private TextView emptyTitle;
    private TextView emptyBody;
    private TextView footer;
    private TextView permissionBody;
    private View emptyState;
    private View permissionState;
    private View loadingView;

    private boolean loading;
    private boolean loadedOnce;
    private boolean archiveBusy;
    private boolean archiveIncludePhotos;

    private boolean updateBusy;
    private volatile boolean updateCancelled;
    private boolean waitingInstallPermission;
    private File pendingUpdateApk;
    private AlertDialog updateDialog;

    private RestorePlan.Plan pendingRestore;

    private ActivityResultLauncher<String[]> permissionLauncher;
    private ActivityResultLauncher<String> archiveExportLauncher;
    private ActivityResultLauncher<String[]> archiveImportLauncher;
    private ActivityResultLauncher<Intent> roleLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.main_title);
        toolbar.setSubtitle(R.string.main_subtitle);
        toolbar.inflateMenu(R.menu.menu_main);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_sort) {
                showSortDialog();
                return true;
            }
            if (item.getItemId() == R.id.action_export_archive) {
                startArchiveExport();
                return true;
            }
            if (item.getItemId() == R.id.action_import_archive) {
                startArchiveImport();
                return true;
            }
            if (item.getItemId() == R.id.action_check_updates) {
                checkForUpdates(false);
                return true;
            }
            return false;
        });
        sortOrder = ConversationSort.fromKey(preferences().getString(KEY_SORT, null));

        list = findViewById(R.id.list);
        adapter = new ConversationAdapter(this::openConversation);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        searchInput = findViewById(R.id.search_input);
        emptyTitle = findViewById(R.id.empty_title);
        emptyBody = findViewById(R.id.empty_body);
        footer = findViewById(R.id.footer);
        permissionBody = findViewById(R.id.permission_body);
        emptyState = findViewById(R.id.empty_state);
        permissionState = findViewById(R.id.permission_state);
        loadingView = findViewById(R.id.loading);

        MaterialButton grant = findViewById(R.id.permission_grant);
        MaterialButton settings = findViewById(R.id.permission_settings);
        grant.setOnClickListener(v -> requestPermissions());
        settings.setOnClickListener(v -> openAppSettings());

        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    if (hasSmsPermission()) {
                        loadConversations();
                    } else {
                        showPermissionState(getString(R.string.permission_body));
                    }
                });

        archiveExportLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/zip"),
                uri -> {
                    if (uri != null) {
                        writeArchive(uri);
                    }
                });
        archiveImportLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        readArchive(uri);
                    }
                });
        roleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> onRoleResult());

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateVisibleConversations();
            }
        });

        footer.setText("v" + BuildConfig.VERSION_NAME);
        if (hasSmsPermission()) {
            loadConversations();
        } else {
            showPermissionState(getString(R.string.permission_body));
        }
        // Vérification silencieuse au lancement, comme hike2gpx ; jamais en
        // build de développement pour ne pas ouvrir le réseau pendant les tests.
        if (!BuildConfig.DEBUG && savedInstanceState == null) {
            checkForUpdates(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!hasSmsPermission()) {
            if (loadedOnce) {
                conversations.clear();
                adapter.submit(new ArrayList<>());
                loadedOnce = false;
            }
            showPermissionState(getString(R.string.permission_body));
        } else if (!loadedOnce && !loading) {
            loadConversations();
        }
        if (waitingInstallPermission) {
            waitingInstallPermission = false;
            if (getPackageManager().canRequestPackageInstalls()) {
                installUpdate();
            } else {
                Toast.makeText(this, R.string.update_permission_refused, Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        updateCancelled = true;
        dismissUpdateDialog();
        io.shutdown();
    }

    private boolean hasSmsPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermissions() {
        permissionLauncher.launch(new String[]{
                Manifest.permission.READ_SMS,
                Manifest.permission.READ_CONTACTS
        });
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void loadConversations() {
        if (loading) {
            return;
        }
        loading = true;
        loadingView.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        permissionState.setVisibility(View.GONE);
        searchInput.setEnabled(false);
        footer.setText("v" + BuildConfig.VERSION_NAME);

        io.execute(() -> {
            try {
                List<SmsRecord> records = new MessageRepository(MainActivity.this).loadAll();
                List<SmsConversation> indexed = ConversationIndexer.build(records);
                ContactDirectory directory = ContactDirectory.load(MainActivity.this);
                List<SmsConversation> named = new ArrayList<>(indexed.size());
                for (SmsConversation conversation : indexed) {
                    String name = directory.nameForAddress(conversation.primaryAddress());
                    if (name == null) {
                        for (String address : conversation.addresses) {
                            name = directory.nameForAddress(address);
                            if (name != null) {
                                break;
                            }
                        }
                    }
                    if (name == null) {
                        named.add(conversation);
                    } else {
                        named.add(new SmsConversation(conversation.key, conversation.addresses,
                                conversation.threadIds, name, conversation.snippet,
                                conversation.lastDate, conversation.messageCount,
                                conversation.receivedCount, conversation.sentCount));
                    }
                }
                main.post(() -> showConversations(named));
            } catch (Exception error) {
                main.post(() -> showLoadError(error));
            }
        });
    }

    private void showConversations(List<SmsConversation> loaded) {
        loading = false;
        if (isFinishing() || isDestroyed()) {
            return;
        }
        conversations.clear();
        conversations.addAll(loaded);
        ConversationSort.sort(conversations, sortOrder);
        loadedOnce = true;
        loadingView.setVisibility(View.GONE);
        searchInput.setEnabled(true);
        updateVisibleConversations();
        updateFooter();
    }

    private void showLoadError(Exception error) {
        loading = false;
        if (isFinishing() || isDestroyed()) {
            return;
        }
        loadingView.setVisibility(View.GONE);
        String message = describe(error);
        if (hasSmsPermission()) {
            Toast.makeText(this, getString(R.string.read_failed, message), Toast.LENGTH_LONG).show();
        }
        showPermissionState(getString(R.string.read_failed, message));
    }

    private void updateVisibleConversations() {
        if (!hasSmsPermission()) {
            return;
        }
        String query = searchInput.getText().toString();
        List<SmsConversation> visible = new ArrayList<>();
        for (SmsConversation conversation : conversations) {
            if (ConversationSearch.matches(conversation, query)) {
                visible.add(conversation);
            }
        }
        adapter.submit(visible);
        if (loading || !loadedOnce) {
            return;
        }
        if (conversations.isEmpty()) {
            emptyTitle.setText(R.string.empty_conversations_title);
            emptyBody.setText(R.string.empty_conversations_body);
            emptyState.setVisibility(View.VISIBLE);
        } else if (visible.isEmpty()) {
            emptyTitle.setText(R.string.empty_search_title);
            emptyBody.setText(getString(R.string.empty_search_body, query.trim()));
            emptyState.setVisibility(View.VISIBLE);
        } else {
            emptyState.setVisibility(View.GONE);
        }
    }

    private void updateFooter() {
        if (!loadedOnce) {
            footer.setText("v" + BuildConfig.VERSION_NAME);
            return;
        }
        int messages = 0;
        for (SmsConversation conversation : conversations) {
            messages += conversation.messageCount;
        }
        String conversationCount = getResources().getQuantityString(
                R.plurals.plural_conversations, conversations.size(), conversations.size());
        String messageCount = getResources().getQuantityString(
                R.plurals.plural_messages, messages, messages);
        footer.setText(getString(R.string.footer_counts, conversationCount, messageCount)
                + " · v" + BuildConfig.VERSION_NAME);
    }

    private void showPermissionState(String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        loadingView.setVisibility(View.GONE);
        emptyState.setVisibility(View.GONE);
        permissionState.setVisibility(View.VISIBLE);
        permissionBody.setText(message);
        searchInput.setEnabled(false);
    }

    private void openConversation(SmsConversation conversation) {
        Intent intent = new Intent(this, ConversationActivity.class);
        intent.putStringArrayListExtra(ConversationActivity.EXTRA_ADDRESSES,
                new ArrayList<>(conversation.addresses));
        intent.putExtra(ConversationActivity.EXTRA_NAME, conversation.displayName());
        long[] threads = new long[conversation.threadIds.size()];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = conversation.threadIds.get(i);
        }
        intent.putExtra(ConversationActivity.EXTRA_THREAD_IDS, threads);
        startActivity(intent);
    }

    private SharedPreferences preferences() {
        return getSharedPreferences(PREFERENCES, MODE_PRIVATE);
    }

    // --- Archive des messages et restauration ---------------------------------

    private void startArchiveExport() {
        if (!hasSmsPermission()) {
            Toast.makeText(this, R.string.archive_need_permission, Toast.LENGTH_LONG).show();
            return;
        }
        if (archiveBusy) {
            return;
        }
        showArchiveOptions();
    }

    /** Choix des options d'archive, mémorisé d'une fois sur l'autre. */
    private void showArchiveOptions() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_archive_options, null, false);
        CheckBox includePhotos = content.findViewById(R.id.include_photos);
        includePhotos.setChecked(preferences().getBoolean(KEY_ARCHIVE_PHOTOS, false));
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.archive_options_title)
                .setView(content)
                .setPositiveButton(R.string.export_confirm, (dialog, which) -> {
                    archiveIncludePhotos = includePhotos.isChecked();
                    preferences().edit()
                            .putBoolean(KEY_ARCHIVE_PHOTOS, archiveIncludePhotos)
                            .apply();
                    archiveExportLauncher.launch(
                            ExportNaming.archiveFileName(System.currentTimeMillis()));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void writeArchive(Uri target) {
        boolean includePhotos = archiveIncludePhotos;
        archiveBusy = true;
        Toast.makeText(this, R.string.archive_export_running, Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            try {
                List<SmsRecord> records = new MessageRepository(this).loadAll();
                int smsCount = 0;
                int mmsCount = 0;
                for (SmsRecord record : records) {
                    if (record.isDraft()) {
                        continue;
                    }
                    if (record.isMms()) {
                        mmsCount++;
                    } else {
                        smsCount++;
                    }
                }
                final int sms = smsCount;
                final int mms = mmsCount;
                ArchiveWriter.PhotoSource photos = includePhotos ? new MmsPhotoSource(this) : null;
                int photoCount;
                try (OutputStream output = getContentResolver().openOutputStream(target, "wt")) {
                    if (output == null) {
                        throw new IOException("Destination inaccessible");
                    }
                    photoCount = ArchiveWriter.write(output, records, includePhotos, photos);
                }
                final int photoTotal = photoCount;
                main.post(() -> {
                    archiveBusy = false;
                    showArchiveExported(sms, mms, photoTotal);
                });
            } catch (Exception error) {
                main.post(() -> {
                    archiveBusy = false;
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.archive_export_failed, describe(error)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showArchiveExported(int sms, int mms, int photos) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String smsCount = getResources().getQuantityString(R.plurals.plural_sms, sms, sms);
        String mmsCount = getResources().getQuantityString(R.plurals.plural_mms, mms, mms);
        String message;
        if (photos > 0) {
            String photoCount = getResources().getQuantityString(
                    R.plurals.plural_photos, photos, photos);
            message = getString(R.string.archive_export_message_photos, smsCount, mmsCount, photoCount);
        } else {
            message = getString(R.string.archive_export_message, smsCount, mmsCount);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.archive_export_title)
                .setMessage(message)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private void startArchiveImport() {
        if (!hasSmsPermission()) {
            Toast.makeText(this, R.string.archive_need_permission, Toast.LENGTH_LONG).show();
            return;
        }
        if (archiveBusy) {
            return;
        }
        archiveImportLauncher.launch(new String[]{
                "application/zip",
                "application/x-zip-compressed",
                "text/*",
                "application/octet-stream"
        });
    }

    private void readArchive(Uri source) {
        archiveBusy = true;
        Toast.makeText(this, R.string.archive_import_running, Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            try {
                List<SmsRecord> archive;
                try (InputStream input = getContentResolver().openInputStream(source)) {
                    if (input == null) {
                        throw new IOException("Fichier illisible");
                    }
                    archive = ArchiveReader.read(input);
                }
                List<SmsRecord> existing = new MessageRepository(this).loadAll();
                RestorePlan.Plan plan = RestorePlan.build(archive, existing);
                main.post(() -> {
                    archiveBusy = false;
                    showArchiveSummary(plan);
                });
            } catch (Exception error) {
                main.post(() -> {
                    archiveBusy = false;
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.archive_import_error, describe(error)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showArchiveSummary(RestorePlan.Plan plan) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String smsCount = getResources().getQuantityString(
                R.plurals.plural_sms, plan.smsTotal, plan.smsTotal);
        String present = getResources().getQuantityString(
                R.plurals.plural_sms_present, plan.duplicates, plan.duplicates);
        String mms = getResources().getQuantityString(
                R.plurals.plural_mms_ignored, plan.mmsSkipped, plan.mmsSkipped);
        String toRestore = getResources().getQuantityString(
                R.plurals.plural_sms_to_restore, plan.inserts.size(), plan.inserts.size());
        if (plan.inserts.isEmpty()) {
            String message = getString(R.string.archive_import_message_empty,
                    smsCount, present, mms);
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.archive_import_title)
                    .setMessage(message + "\n\n" + getString(R.string.archive_import_none))
                    .setPositiveButton(R.string.close, null)
                    .show();
            return;
        }
        String message = getString(R.string.archive_import_message,
                smsCount, present, mms, toRestore);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.archive_import_title)
                .setMessage(message)
                .setPositiveButton(R.string.archive_import_restore,
                        (dialog, which) -> confirmRestore(plan))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmRestore(RestorePlan.Plan plan) {
        if (DefaultSmsRole.isDefault(this)) {
            doRestore(plan);
            return;
        }
        String previous = DefaultSmsRole.previousAppLabel(this);
        if (previous == null) {
            previous = getString(R.string.role_previous_fallback);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.role_dialog_title)
                .setMessage(getString(R.string.role_dialog_message, previous))
                .setPositiveButton(R.string.role_continue,
                        (dialog, which) -> requestSmsRole(plan))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void requestSmsRole(RestorePlan.Plan plan) {
        pendingRestore = plan;
        try {
            roleLauncher.launch(DefaultSmsRole.requestIntent(this));
        } catch (RuntimeException error) {
            pendingRestore = null;
            Toast.makeText(this, R.string.role_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void onRoleResult() {
        RestorePlan.Plan plan = pendingRestore;
        pendingRestore = null;
        if (plan == null) {
            return;
        }
        if (DefaultSmsRole.isDefault(this)) {
            doRestore(plan);
        } else {
            Toast.makeText(this, R.string.role_refused, Toast.LENGTH_LONG).show();
        }
    }

    private void doRestore(RestorePlan.Plan plan) {
        Toast.makeText(this, R.string.restore_running, Toast.LENGTH_LONG).show();
        List<SmsRecord> inserts = new ArrayList<>(plan.inserts);
        io.execute(() -> {
            try {
                SmsRestorer.Result result = new SmsRestorer(this).restore(inserts);
                main.post(() -> {
                    showRestoreResult(plan, result);
                    loadConversations();
                });
            } catch (Exception error) {
                main.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.restore_failed, describe(error)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showRestoreResult(RestorePlan.Plan plan, SmsRestorer.Result result) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String inserted = getResources().getQuantityString(
                R.plurals.plural_sms_inserted, result.inserted, result.inserted);
        String present = getResources().getQuantityString(
                R.plurals.plural_sms_present, plan.duplicates, plan.duplicates);
        String mms = getResources().getQuantityString(
                R.plurals.plural_mms_ignored, plan.mmsSkipped, plan.mmsSkipped);
        String message = getString(R.string.restore_done_message, inserted, present, mms);
        if (result.failed > 0) {
            message += "\n" + getResources().getQuantityString(
                    R.plurals.plural_sms_failed, result.failed, result.failed) + ".";
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.restore_done_title)
                .setMessage(message)
                .setNegativeButton(R.string.close, null);
        if (DefaultSmsRole.isDefault(this)) {
            builder.setPositiveButton(R.string.restore_return_role,
                    (dialog, which) -> DefaultSmsRole.openSettings(this));
        }
        builder.show();
    }

    /** Menu de tri : trois critères, choix mémorisé pour les prochains lancements. */
    private void showSortDialog() {
        ConversationSort.Order[] orders = {
                ConversationSort.Order.MESSAGES,
                ConversationSort.Order.RECENT,
                ConversationSort.Order.NAME
        };
        String[] labels = {
                getString(R.string.sort_messages),
                getString(R.string.sort_recent),
                getString(R.string.sort_name)
        };
        int checked = 0;
        for (int i = 0; i < orders.length; i++) {
            if (orders[i] == sortOrder) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sort_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    applySortOrder(orders[which]);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void applySortOrder(ConversationSort.Order order) {
        if (order == null || order == sortOrder) {
            return;
        }
        sortOrder = order;
        preferences().edit().putString(KEY_SORT, order.name()).apply();
        ConversationSort.sort(conversations, sortOrder);
        updateVisibleConversations();
    }

    // --- Mise à jour depuis les releases GitHub --------------------------------

    /**
     * Interroge la dernière release GitHub. Silencieuse au lancement : une
     * absence de réseau ou une réponse inattendue ne dérange pas l'utilisateur.
     */
    private void checkForUpdates(boolean silent) {
        if (updateBusy) {
            return;
        }
        updateBusy = true;
        if (!silent) {
            Toast.makeText(this, R.string.update_checking, Toast.LENGTH_SHORT).show();
        }
        io.execute(() -> {
            try {
                Release release = new UpdateClient().latest(BuildConfig.VERSION_NAME);
                main.post(() -> {
                    updateBusy = false;
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (release == null) {
                        if (!silent) {
                            Toast.makeText(MainActivity.this,
                                    getString(R.string.update_up_to_date, BuildConfig.VERSION_NAME),
                                    Toast.LENGTH_LONG).show();
                        }
                    } else {
                        proposeUpdate(release);
                    }
                });
            } catch (Exception error) {
                main.post(() -> {
                    updateBusy = false;
                    if (!silent && !isFinishing() && !isDestroyed()) {
                        Toast.makeText(MainActivity.this,
                                getString(R.string.update_check_failed, describe(error)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void proposeUpdate(Release release) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.update_available_title)
                .setMessage(getString(R.string.update_available_message,
                        release.version(), BuildConfig.VERSION_NAME,
                        Formatter.formatShortFileSize(this, release.size())))
                .setPositiveButton(R.string.update_install,
                        (dialog, which) -> downloadUpdate(release))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    /** Télécharge l'APK, le contrôle, puis ouvre l'installateur d'Android. */
    private void downloadUpdate(Release release) {
        updateCancelled = false;
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        bar.setPadding(padding, padding, padding, padding);
        updateDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.update_downloading)
                .setMessage(getString(R.string.update_downloading_message, release.version()))
                .setView(bar)
                .setNegativeButton(R.string.cancel, (dialog, which) -> updateCancelled = true)
                .setOnCancelListener(dialog -> updateCancelled = true)
                .create();
        updateDialog.show();
        updateBusy = true;
        io.execute(() -> {
            try {
                File apk = new UpdateClient().download(release,
                        UpdateInstaller.directory(this),
                        (received, total) -> main.post(() -> {
                            if (total > 0 && updateDialog != null && updateDialog.isShowing()) {
                                bar.setProgress((int) (received * 1000 / total));
                            }
                        }),
                        () -> !updateCancelled);
                UpdateInstaller.verify(this, apk, release);
                main.post(() -> {
                    updateBusy = false;
                    dismissUpdateDialog();
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    pendingUpdateApk = apk;
                    installUpdate();
                });
            } catch (Exception error) {
                main.post(() -> {
                    updateBusy = false;
                    dismissUpdateDialog();
                    if (updateCancelled || isFinishing() || isDestroyed()) {
                        return;
                    }
                    Toast.makeText(MainActivity.this,
                            getString(R.string.update_failed, describe(error)),
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void dismissUpdateDialog() {
        if (updateDialog != null) {
            try {
                updateDialog.dismiss();
            } catch (RuntimeException ignored) {
                // L'écran a déjà été détruit.
            }
            updateDialog = null;
        }
    }

    /**
     * L'installateur d'Android. La première fois, Android demande d'autoriser
     * SMS → PDF à installer des applications : on ouvre ce réglage, et l'on
     * reprend au retour (onResume).
     */
    private void installUpdate() {
        File apk = pendingUpdateApk;
        if (apk == null) {
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            waitingInstallPermission = true;
            Toast.makeText(this, R.string.update_permission, Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (RuntimeException error) {
                waitingInstallPermission = false;
                Toast.makeText(this, R.string.update_permission_unavailable,
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        pendingUpdateApk = null;
        try {
            startActivity(UpdateInstaller.intent(this, apk));
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.update_installer_missing, Toast.LENGTH_LONG).show();
        }
    }

    private static String describe(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }
}
