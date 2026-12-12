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
import android.view.View;
import android.widget.EditText;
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
import com.nico.sms2pdf.data.ContactDirectory;
import com.nico.sms2pdf.data.ConversationIndexer;
import com.nico.sms2pdf.data.ConversationSearch;
import com.nico.sms2pdf.data.ConversationSort;
import com.nico.sms2pdf.data.MessageRepository;
import com.nico.sms2pdf.data.SmsConversation;
import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.data.SmsRepository;
import com.nico.sms2pdf.ui.ConversationAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran principal : conversations SMS disponibles sur l'appareil. */
public final class MainActivity extends AppCompatActivity {

    /** Préférences locales : aucun accès Internet, rien ne sort de l'appareil. */
    private static final String PREFERENCES = "sms2pdf";
    private static final String KEY_SORT = "sort_order";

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

    private ActivityResultLauncher<String[]> permissionLauncher;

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
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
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

    private static String describe(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }
}
