package com.textnoi.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

// Màn hình Từ vựng riêng: danh sách từ + nghĩa, đồng bộ bảng vocabulary
// trong D1 textnoi — tách hẳn với danh sách chữ nổi ở màn hình chính.
// Mở từ Danh mục với extra "lesson" = 1–25 thì đây là từ vựng của bài đó;
// không có extra (lesson = 0) thì là từ vựng chung.
public class VocabularyActivity extends Activity {

    private EditText inputSearch;
    private EditText inputWord;
    private EditText inputReading;
    private EditText inputMeaning;
    private Button btnAdd;
    private Button btnPull;
    private Button btnPush;
    private LinearLayout vocabList;
    private TextView labelCount;
    private TextView titleView;
    private int lesson;
    private TextView emptyView;
    private ImageButton btnMenu;
    private LinearLayout menuPanel;
    private boolean menuOpen;

    private List<VocabApi.Item> items = new ArrayList<>();
    private String filter = "";
    private boolean syncBusy;

    // Từ đang hiện nổi bị tắt từ ngoài (bấm ‹ › trên overlay): danh sách
    // vẽ lại để nút của từ đó về lại "Hiện nổi".
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (prefs, key) -> {
                if (Prefs.KEY_FLOAT_OVERRIDE.equals(key)) {
                    runOnUiThread(this::renderVocabList);
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vocabulary);

        Prefs.get(this).registerOnSharedPreferenceChangeListener(prefsListener);

        lesson = getIntent().getIntExtra("lesson", 0);
        titleView = findViewById(R.id.label_vocab_title);
        if (lesson > 0) {
            titleView.setText(getString(R.string.lesson_title, lesson));
        }

        inputSearch = findViewById(R.id.input_vocab_search);
        inputWord = findViewById(R.id.input_vocab_word);
        inputReading = findViewById(R.id.input_vocab_reading);
        inputMeaning = findViewById(R.id.input_vocab_meaning);
        btnAdd = findViewById(R.id.btn_vocab_add);
        btnPull = findViewById(R.id.btn_vocab_pull);
        btnPush = findViewById(R.id.btn_vocab_push);
        vocabList = findViewById(R.id.vocab_list);
        labelCount = findViewById(R.id.label_vocab_count);
        emptyView = findViewById(R.id.vocab_empty);
        btnMenu = findViewById(R.id.btn_menu);
        menuPanel = findViewById(R.id.menu_panel);
        // Mở từ menu ở màn hình chính: menu vẫn còn mở sẵn ở màn hình này.
        if (getIntent().getBooleanExtra("menu_open", false)) {
            menuOpen = true;
            menuPanel.setVisibility(View.VISIBLE);
            btnMenu.setImageResource(R.drawable.ic_close);
        }

        items = Prefs.getVocab(this, lesson);
        renderVocabList();

        findViewById(R.id.btn_vocab_back).setOnClickListener(v -> finish());
        // Menu chung giống màn hình chính: chọn mục nào menu vẫn còn mở.
        btnMenu.setOnClickListener(v -> toggleMenu());
        findViewById(R.id.menu_home).setOnClickListener(v -> goToMain("home"));
        findViewById(R.id.menu_add).setOnClickListener(v -> goToMain("add"));
        findViewById(R.id.menu_vocab).setOnClickListener(v -> {
            // Đang ở màn hình Từ vựng: menu vẫn còn.
        });
        findViewById(R.id.menu_danhmuc).setOnClickListener(v -> goToCategory());
        findViewById(R.id.menu_pull).setOnClickListener(v -> goToMain("pull"));
        findViewById(R.id.menu_push).setOnClickListener(v -> goToMain("push"));
        findViewById(R.id.menu_marquee).setOnClickListener(v -> goToMain("marquee"));
        findViewById(R.id.menu_reset).setOnClickListener(v -> goToMain("reset"));
        findViewById(R.id.menu_help).setOnClickListener(v -> goToMain("help"));
        findViewById(R.id.menu_about).setOnClickListener(v -> goToMain("about"));
        findViewById(R.id.menu_update).setOnClickListener(v -> goToMain("update"));
        btnAdd.setOnClickListener(v -> addWord());
        btnPull.setOnClickListener(v -> pullFromServer());
        btnPush.setOnClickListener(v -> pushToServer());
        inputSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter = s.toString().trim().toLowerCase();
                renderVocabList();
            }
        });

        // Lần đầu mở chưa có từ nào trong máy: tải luôn từ máy chủ.
        if (items.isEmpty()) {
            pullFromServer();
        }
    }

    @Override
    protected void onDestroy() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onDestroy();
    }

    private void toggleMenu() {
        menuOpen = !menuOpen;
        menuPanel.setVisibility(menuOpen ? View.VISIBLE : View.GONE);
        btnMenu.setImageResource(menuOpen ? R.drawable.ic_close : R.drawable.ic_menu);
    }

    private void closeMenu() {
        if (!menuOpen) {
            return;
        }
        menuOpen = false;
        menuPanel.setVisibility(View.GONE);
        btnMenu.setImageResource(R.drawable.ic_menu);
    }

    private void goToCategory() {
        Intent intent = new Intent(this, CategoryActivity.class);
        intent.putExtra("menu_open", true);
        startActivity(intent);
    }

    // Menu là phần chung: chọn mục của màn hình chính thì quay về màn hình
    // chính và thực hiện mục đó, menu vẫn còn mở ở bên đó.
    private void goToMain(String action) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("menu_action", action);
        startActivity(intent);
    }

    @Override
    public void onBackPressed() {
        if (menuOpen) {
            closeMenu();
            return;
        }
        super.onBackPressed();
    }

    private void addWord() {
        String word = inputWord.getText().toString().trim();
        String reading = inputReading.getText().toString().trim();
        String meaning = inputMeaning.getText().toString().trim();
        if (word.isEmpty()) {
            Toast.makeText(this, R.string.vocab_need_word, Toast.LENGTH_SHORT).show();
            return;
        }
        items.add(new VocabApi.Item(word, reading, meaning));
        Prefs.setVocab(this, lesson, items);
        inputWord.setText("");
        inputReading.setText("");
        inputMeaning.setText("");
        inputWord.requestFocus();
        renderVocabList();
    }

    private void deleteWord(int index) {
        VocabApi.Item removed = items.get(index);
        if (floatTextOf(removed).equals(Prefs.getFloatOverride(this))) {
            Prefs.clearFloatOverride(this);
        } else if (Prefs.getFloatVocabLesson(this) == lesson
                && Prefs.getFloatVocabIndex(this) > index) {
            // Xoá từ đứng trước từ đang nổi: dời chỉ số từ đang nổi xuống 1.
            Prefs.setFloatVocab(this, lesson, Prefs.getFloatVocabIndex(this) - 1);
        }
        items.remove(index);
        Prefs.setVocab(this, lesson, items);
        renderVocabList();
    }

    // Chuỗi overlay hiển thị cho từ này — dùng để so sánh với override
    // đang lưu, biết từ nào đang hiện nổi.
    private static String floatTextOf(VocabApi.Item item) {
        String shown = item.reading.isEmpty()
                ? item.word
                : item.word + " (" + item.reading + ")";
        return item.meaning.isEmpty()
                ? shown
                : shown + " \u2014 " + item.meaning;
    }

    // Hiện nổi từ này: overlay sẽ hiển thị "từ — nghĩa" thay cho nội dung
    // đang chọn; bấm ‹ › trên overlay sẽ quay lại danh sách chữ nổi.
    private void floatWord(int index) {
        VocabApi.Item item = items.get(index);
        Prefs.setFloatOverride(this, floatTextOf(item));
        Prefs.setFloatVocab(this, lesson, index);
        if (!OverlayService.isRunning()) {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, R.string.toast_need_permission, Toast.LENGTH_SHORT).show();
                startActivity(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            Intent intent = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        }
        renderVocabList();
        Toast.makeText(this, getString(R.string.vocab_float_started, item.word),
                Toast.LENGTH_SHORT).show();
    }

    // Tắt nổi: tắt hẳn chữ nổi, không hiện lại danh sách chữ nổi.
    private void unfloatWord() {
        Prefs.clearFloatOverride(this);
        if (OverlayService.isRunning()) {
            stopService(new Intent(this, OverlayService.class));
        }
        renderVocabList();
        Toast.makeText(this, R.string.vocab_float_stopped, Toast.LENGTH_SHORT).show();
    }

    private void pullFromServer() {
        String apiUrl = Prefs.get(this).getString(Prefs.KEY_API_URL, "").trim();
        if (apiUrl.isEmpty()) {
            Toast.makeText(this, R.string.sync_need_url, Toast.LENGTH_SHORT).show();
            return;
        }
        String endpoint;
        try {
            endpoint = VocabApi.vocabEndpoint(apiUrl, lesson);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.sync_error, messageOf(e)),
                    Toast.LENGTH_LONG).show();
            return;
        }
        setSyncBusy(true);
        new Thread(() -> {
            try {
                List<VocabApi.Item> remote = VocabApi.fetch(endpoint);
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (remote.isEmpty()) {
                        Toast.makeText(this, R.string.sync_empty_remote, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    items = remote;
                    Prefs.setVocab(this, lesson, items);
                    renderVocabList();
                    Toast.makeText(this, getString(R.string.vocab_pulled, items.size()),
                            Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, getString(R.string.sync_error, messageOf(e)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void pushToServer() {
        String apiUrl = Prefs.get(this).getString(Prefs.KEY_API_URL, "").trim();
        if (apiUrl.isEmpty()) {
            Toast.makeText(this, R.string.sync_need_url, Toast.LENGTH_SHORT).show();
            return;
        }
        String endpoint;
        try {
            endpoint = VocabApi.vocabEndpoint(apiUrl, lesson);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.sync_error, messageOf(e)),
                    Toast.LENGTH_LONG).show();
            return;
        }
        List<VocabApi.Item> snapshot = new ArrayList<>(items);
        setSyncBusy(true);
        new Thread(() -> {
            try {
                int saved = VocabApi.push(endpoint, snapshot);
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, getString(R.string.vocab_pushed, saved),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, getString(R.string.sync_error, messageOf(e)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private String messageOf(Exception e) {
        String message = e.getMessage();
        return message == null || message.isEmpty()
                ? getString(R.string.sync_error_network)
                : message;
    }

    private void setSyncBusy(boolean busy) {
        syncBusy = busy;
        btnPull.setEnabled(!busy);
        btnPush.setEnabled(!busy);
        btnPull.setAlpha(busy ? 0.5f : 1f);
        btnPush.setAlpha(busy ? 0.5f : 1f);
    }

    private void renderVocabList() {
        vocabList.removeAllViews();
        int shown = 0;
        for (int i = 0; i < items.size(); i++) {
            VocabApi.Item item = items.get(i);
            if (!filter.isEmpty()
                    && !item.word.toLowerCase().contains(filter)
                    && !item.reading.toLowerCase().contains(filter)
                    && !item.meaning.toLowerCase().contains(filter)) {
                continue;
            }
            vocabList.addView(createVocabRow(i, item));
            shown++;
        }
        labelCount.setText(getString(R.string.vocab_count, items.size()));
        emptyView.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private View createVocabRow(int index, VocabApi.Item item) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(6);
        row.setLayoutParams(rowParams);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackgroundResource(R.drawable.bg_field);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView wordView = new TextView(this);
        LinearLayout.LayoutParams wordParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        wordView.setLayoutParams(wordParams);
        wordView.setText(item.word);
        wordView.setTextSize(16);
        wordView.setTypeface(null, Typeface.BOLD);
        wordView.setTextColor(getColor(R.color.text_primary));
        topRow.addView(wordView);

        Button floatButton = new Button(this);
        LinearLayout.LayoutParams floatParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(32));
        floatParams.setMarginStart(dp(6));
        floatButton.setLayoutParams(floatParams);
        floatButton.setBackgroundResource(R.drawable.bg_btn_ghost);
        floatButton.setMinHeight(dp(32));
        floatButton.setPadding(dp(10), 0, dp(10), 0);
        floatButton.setStateListAnimator(null);
        // Từ đang hiện nổi thì nút thành "Tắt nổi" để tắt.
        String currentOverride = Prefs.getFloatOverride(this);
        boolean isFloating = currentOverride != null
                && currentOverride.equals(floatTextOf(item));
        floatButton.setText(isFloating ? R.string.vocab_unfloat : R.string.vocab_float);
        floatButton.setAllCaps(false);
        floatButton.setTextColor(getColor(R.color.primary));
        floatButton.setTextSize(13);
        if (isFloating) {
            floatButton.setOnClickListener(v -> unfloatWord());
        } else {
            floatButton.setOnClickListener(v -> floatWord(index));
        }
        topRow.addView(floatButton);

        ImageButton delete = new ImageButton(this);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(dp(32), dp(32));
        deleteParams.setMarginStart(dp(4));
        delete.setLayoutParams(deleteParams);
        delete.setBackgroundColor(Color.TRANSPARENT);
        delete.setImageResource(R.drawable.ic_close);
        delete.setColorFilter(getColor(R.color.text_secondary));
        delete.setPadding(dp(8), dp(8), dp(8), dp(8));
        delete.setContentDescription(getString(R.string.cd_delete_content));
        delete.setOnClickListener(v -> deleteWord(index));
        topRow.addView(delete);

        row.addView(topRow);

        if (!item.reading.isEmpty()) {
            TextView readingView = new TextView(this);
            readingView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            readingView.setText(item.reading);
            readingView.setTextSize(13);
            readingView.setTextColor(getColor(R.color.text_secondary));
            row.addView(readingView);
        }

        if (!item.meaning.isEmpty()) {
            TextView meaningView = new TextView(this);
            meaningView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            meaningView.setText(item.meaning);
            meaningView.setTextSize(14);
            meaningView.setTextColor(getColor(R.color.text_secondary));
            row.addView(meaningView);
        }
        return row;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
