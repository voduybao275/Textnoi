package com.textnoi.app;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 42;

    private static final int VOCAB_PREVIEW_MAX = 5;

    private static final int[] TEXT_COLORS = {
            0xFFFFFFFF, 0xFF16121F, 0xFFFFD400, 0xFFFF5DA2, 0xFF45E6FF, 0xFF8BFF7A
    };
    private static final int[] BG_COLORS = {
            0xFF000000, 0xFF6C4CF1, 0xFFFFFFFF, 0xFFE53935, 0xFF00897B, 0xFF16121F
    };

    private SharedPreferences prefs;
    private EditText inputText;
    private CheckBox checkMarquee;
    private SeekBar seekSize;
    private SeekBar seekOpacity;
    private SeekBar seekSpeed;
    private TextView labelSize;
    private TextView labelOpacity;
    private TextView labelSpeed;
    private TextView preview;
    private TextView permissionHint;
    private Button btnToggle;
    private ImageButton btnMenu;
    private LinearLayout menuPanel;
    private TextView menuMarquee;
    private boolean menuOpen;
    private Button btnAddText;
    private Button btnPull;
    private Button btnPush;
    private EditText inputApiUrl;
    private LinearLayout textList;
    private LinearLayout vocabPreviewList;
    private TextView vocabPreviewEmpty;
    private TextView labelVocabSectionCount;
    private LinearLayout rowTextColors;
    private LinearLayout rowBgColors;

    private List<String> texts = new ArrayList<>();
    private int currentIndex;
    private boolean syncingInput;

    private View[] textSwatches;
    private View[] bgSwatches;

    private int textColor;
    private int bgColor;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateToggle();
        }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (sharedPreferences, key) -> {
                if (Prefs.KEY_INDEX.equals(key)) {
                    applyCurrentIndex(Prefs.getIndex(this));
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        setContentView(R.layout.activity_main);
        findViewById(R.id.root).requestFocus();

        inputText = findViewById(R.id.input_text);
        checkMarquee = findViewById(R.id.check_marquee);
        seekSize = findViewById(R.id.seek_size);
        seekOpacity = findViewById(R.id.seek_opacity);
        seekSpeed = findViewById(R.id.seek_speed);
        labelSize = findViewById(R.id.label_size);
        labelOpacity = findViewById(R.id.label_opacity);
        labelSpeed = findViewById(R.id.label_speed);
        preview = findViewById(R.id.preview);
        permissionHint = findViewById(R.id.permission_hint);
        btnToggle = findViewById(R.id.btn_toggle);
        btnAddText = findViewById(R.id.btn_add_text);
        btnPull = findViewById(R.id.btn_pull);
        btnPush = findViewById(R.id.btn_push);
        inputApiUrl = findViewById(R.id.input_api_url);
        textList = findViewById(R.id.text_list);
        vocabPreviewList = findViewById(R.id.vocab_preview_list);
        vocabPreviewEmpty = findViewById(R.id.vocab_preview_empty);
        labelVocabSectionCount = findViewById(R.id.label_vocab_section_count);
        rowTextColors = findViewById(R.id.row_text_colors);
        rowBgColors = findViewById(R.id.row_bg_colors);
        btnMenu = findViewById(R.id.btn_menu);
        menuPanel = findViewById(R.id.menu_panel);
        menuMarquee = findViewById(R.id.menu_marquee);

        textColor = prefs.getInt(Prefs.KEY_TEXT_COLOR, Prefs.defaultTextColor());
        bgColor = prefs.getInt(Prefs.KEY_BG_COLOR, Prefs.defaultBgColor());

        texts = Prefs.getTexts(this);
        currentIndex = Prefs.getIndex(this);
        renderTextList();
        renderVocabPreview();
        syncInputFromPrefs();
        String apiUrl = prefs.getString(Prefs.KEY_API_URL, "");
        // URL InfinityFree cũ bị chặn với app; thay bằng URL Workers mặc định.
        if (apiUrl.isEmpty() || apiUrl.contains("toilait.great-site.net")) {
            apiUrl = getString(R.string.default_api_url);
            prefs.edit().putString(Prefs.KEY_API_URL, apiUrl).apply();
        }
        inputApiUrl.setText(apiUrl);
        checkMarquee.setChecked(prefs.getBoolean(Prefs.KEY_MARQUEE, false));

        int size = prefs.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE);
        seekSize.setMax(Prefs.MAX_SIZE - Prefs.MIN_SIZE);
        seekSize.setProgress(size - Prefs.MIN_SIZE);

        seekOpacity.setProgress(prefs.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY));

        int speed = prefs.getInt(Prefs.KEY_SPEED, Prefs.DEFAULT_SPEED);
        seekSpeed.setMax(Prefs.MAX_SPEED - Prefs.MIN_SPEED);
        seekSpeed.setProgress(speed - Prefs.MIN_SPEED);

        buildSwatches();
        bindListeners();
        refreshLabels();
        updatePreview();
        updateToggle();
        refreshPermissionHint();
        handleMenuAction(getIntent().getStringExtra("menu_action"));
        UpdateChecker.checkOnLaunch(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleMenuAction(intent.getStringExtra("menu_action"));
    }

    // Mục menu được chọn từ màn hình Từ vựng: thực hiện ngay trên màn hình chính.
    private void handleMenuAction(String action) {
        if (action == null) {
            return;
        }
        switch (action) {
            case "home":
                // Đã ở màn hình chính: không làm gì thêm.
                break;
            case "add":
                addContent();
                break;
            case "pull":
                pullFromServer();
                break;
            case "push":
                pushToServer();
                break;
            case "marquee":
                checkMarquee.setChecked(!checkMarquee.isChecked());
                break;
            case "reset":
                resetDefaults();
                break;
            case "help":
                showHelp();
                break;
            case "about":
                showAbout();
                break;
            case "update":
                UpdateChecker.checkManually(this);
                break;
            default:
                break;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        prefs.registerOnSharedPreferenceChangeListener(prefListener);
        IntentFilter filter = new IntentFilter(OverlayService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshContent();
        updateToggle();
        refreshPermissionHint();
        UpdateChecker.resumePending(this);
    }

    @Override
    protected void onStop() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
        unregisterReceiver(stateReceiver);
        super.onStop();
    }

    private void bindListeners() {
        inputText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (syncingInput || texts.isEmpty()) {
                    return;
                }
                texts.set(currentIndex, s.toString());
                Prefs.setTexts(MainActivity.this, texts);
                updateRowLabel(currentIndex);
                updatePreview();
            }
        });

        checkMarquee.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean(Prefs.KEY_MARQUEE, isChecked).apply());

        seekSize.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                prefs.edit().putInt(Prefs.KEY_SIZE, progress + Prefs.MIN_SIZE).apply();
                refreshLabels();
                updatePreview();
            }
        });

        seekOpacity.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                prefs.edit().putInt(Prefs.KEY_OPACITY, progress).apply();
                refreshLabels();
                updatePreview();
            }
        });

        seekSpeed.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                prefs.edit().putInt(Prefs.KEY_SPEED, progress + Prefs.MIN_SPEED).apply();
                refreshLabels();
            }
        });

        btnMenu.setOnClickListener(v -> toggleMenu());
        // Menu là phần chung: chọn mục nào menu vẫn còn mở, chỉ đóng khi bấm
        // lại nút ☰ hoặc bấm Back.
        findViewById(R.id.menu_home).setOnClickListener(v -> {
            // Đang ở màn hình chính: menu vẫn còn.
        });
        findViewById(R.id.menu_add).setOnClickListener(v -> addContent());
        findViewById(R.id.menu_vocab).setOnClickListener(v -> {
            Intent intent = new Intent(this, VocabularyActivity.class);
            intent.putExtra("menu_open", true);
            startActivity(intent);
        });
        findViewById(R.id.menu_danhmuc).setOnClickListener(v -> {
            Intent intent = new Intent(this, CategoryActivity.class);
            intent.putExtra("menu_open", true);
            startActivity(intent);
        });
        findViewById(R.id.menu_pull).setOnClickListener(v -> pullFromServer());
        findViewById(R.id.menu_push).setOnClickListener(v -> pushToServer());
        findViewById(R.id.menu_marquee).setOnClickListener(v ->
                checkMarquee.setChecked(!checkMarquee.isChecked()));
        findViewById(R.id.menu_reset).setOnClickListener(v -> resetDefaults());
        findViewById(R.id.menu_help).setOnClickListener(v -> showHelp());
        findViewById(R.id.menu_about).setOnClickListener(v -> showAbout());
        findViewById(R.id.menu_update).setOnClickListener(v ->
                UpdateChecker.checkManually(this));
        btnToggle.setOnClickListener(v -> onToggleClicked());
        findViewById(R.id.btn_vocab_open_all).setOnClickListener(v ->
                startActivity(new Intent(this, VocabularyActivity.class)));
        btnAddText.setOnClickListener(v -> addContent());
        btnPull.setOnClickListener(v -> pullFromServer());
        btnPush.setOnClickListener(v -> pushToServer());
        inputApiUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString(Prefs.KEY_API_URL, s.toString().trim()).apply();
            }
        });
        permissionHint.setOnClickListener(v -> openOverlaySettings());
    }

    private void pullFromServer() {
        String url = prefs.getString(Prefs.KEY_API_URL, "").trim();
        if (url.isEmpty()) {
            Toast.makeText(this, R.string.sync_need_url, Toast.LENGTH_SHORT).show();
            return;
        }
        setSyncBusy(true);
        new Thread(() -> {
            try {
                List<String> remote = SyncApi.fetch(url);
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (remote.isEmpty()) {
                        Toast.makeText(this, R.string.sync_empty_remote, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    texts = remote;
                    currentIndex = 0;
                    Prefs.setTexts(this, texts);
                    Prefs.setIndex(this, 0);
                    renderTextList();
                    syncInputFromPrefs();
                    updatePreview();
                    Toast.makeText(this, getString(R.string.sync_pulled, texts.size()),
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
        String url = prefs.getString(Prefs.KEY_API_URL, "").trim();
        if (url.isEmpty()) {
            Toast.makeText(this, R.string.sync_need_url, Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> snapshot = new ArrayList<>(texts);
        setSyncBusy(true);
        new Thread(() -> {
            try {
                int saved = SyncApi.push(url, snapshot);
                runOnUiThread(() -> {
                    setSyncBusy(false);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, getString(R.string.sync_pushed, saved),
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
        btnPull.setEnabled(!busy);
        btnPush.setEnabled(!busy);
        btnPull.setAlpha(busy ? 0.5f : 1f);
        btnPush.setAlpha(busy ? 0.5f : 1f);
    }

    private void refreshContent() {
        texts = Prefs.getTexts(this);
        currentIndex = Prefs.getIndex(this);
        renderTextList();
        syncInputFromPrefs();
        updatePreview();
        renderVocabPreview();
    }

    private void applyCurrentIndex(int index) {
        if (index == currentIndex) {
            return;
        }
        currentIndex = index;
        renderTextList();
        syncInputFromPrefs();
        updatePreview();
    }

    private void syncInputFromPrefs() {
        syncingInput = true;
        inputText.setText(texts.get(currentIndex));
        syncingInput = false;
    }

    private void renderTextList() {
        textList.removeAllViews();
        for (int i = 0; i < texts.size(); i++) {
            textList.addView(createTextRow(i));
        }
    }

    private View createTextRow(int index) {
        boolean selected = index == currentIndex;

        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(6);
        row.setLayoutParams(rowParams);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(4), dp(6));
        row.setBackgroundResource(selected ? R.drawable.bg_item_selected : R.drawable.bg_field);

        TextView label = new TextView(this);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        label.setLayoutParams(labelParams);
        String text = texts.get(index).replace('\n', ' ').trim();
        label.setText(text.isEmpty() ? getString(R.string.empty_content) : text);
        label.setTextSize(14);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(selected ? getColor(R.color.primary) : getColor(R.color.text_primary));
        label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        row.addView(label);

        ImageButton up = new ImageButton(this);
        LinearLayout.LayoutParams upParams = new LinearLayout.LayoutParams(dp(32), dp(32));
        upParams.setMarginStart(dp(2));
        up.setLayoutParams(upParams);
        up.setBackgroundColor(Color.TRANSPARENT);
        up.setImageResource(R.drawable.ic_up);
        up.setColorFilter(getColor(R.color.text_secondary));
        up.setPadding(dp(8), dp(8), dp(8), dp(8));
        up.setContentDescription(getString(R.string.cd_move_up));
        up.setEnabled(index > 0);
        up.setAlpha(index > 0 ? 1f : 0.25f);
        up.setOnClickListener(v -> moveContent(index, -1));
        row.addView(up);

        ImageButton down = new ImageButton(this);
        LinearLayout.LayoutParams downParams = new LinearLayout.LayoutParams(dp(32), dp(32));
        down.setLayoutParams(downParams);
        down.setBackgroundColor(Color.TRANSPARENT);
        down.setImageResource(R.drawable.ic_down);
        down.setColorFilter(getColor(R.color.text_secondary));
        down.setPadding(dp(8), dp(8), dp(8), dp(8));
        down.setContentDescription(getString(R.string.cd_move_down));
        boolean canMoveDown = index < texts.size() - 1;
        down.setEnabled(canMoveDown);
        down.setAlpha(canMoveDown ? 1f : 0.25f);
        down.setOnClickListener(v -> moveContent(index, 1));
        row.addView(down);

        ImageButton delete = new ImageButton(this);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(dp(32), dp(32));
        deleteParams.setMarginStart(dp(6));
        delete.setLayoutParams(deleteParams);
        delete.setBackgroundColor(Color.TRANSPARENT);
        delete.setImageResource(R.drawable.ic_close);
        delete.setColorFilter(getColor(R.color.text_secondary));
        delete.setPadding(dp(8), dp(8), dp(8), dp(8));
        delete.setContentDescription(getString(R.string.cd_delete_content));
        delete.setOnClickListener(v -> deleteContent(index));
        row.addView(delete);

        row.setOnClickListener(v -> selectContent(index));
        return row;
    }

    private void updateRowLabel(int index) {
        View row = textList.getChildAt(index);
        if (!(row instanceof LinearLayout) || ((LinearLayout) row).getChildCount() == 0) {
            return;
        }
        TextView label = (TextView) ((LinearLayout) row).getChildAt(0);
        String text = texts.get(index).replace('\n', ' ').trim();
        label.setText(text.isEmpty() ? getString(R.string.empty_content) : text);
    }

    private void selectContent(int index) {
        // Chọn mục ở trang chủ thì bỏ từ vựng đang hiện nổi để hiện đúng text đó.
        Prefs.clearFloatOverride(this);
        if (index == currentIndex) {
            renderTextList();
            updatePreview();
            return;
        }
        currentIndex = index;
        Prefs.setIndex(this, index);
        renderTextList();
        syncInputFromPrefs();
        updatePreview();
    }

    private void addContent() {
        texts.add(getString(R.string.new_content));
        currentIndex = texts.size() - 1;
        Prefs.setTexts(this, texts);
        Prefs.setIndex(this, currentIndex);
        renderTextList();
        syncingInput = true;
        inputText.setText(texts.get(currentIndex));
        syncingInput = false;
        inputText.requestFocus();
        inputText.selectAll();
        updatePreview();
    }

    private void deleteContent(int index) {
        texts.remove(index);
        if (texts.isEmpty()) {
            texts.add("");
        }
        if (currentIndex > index) {
            currentIndex--;
        }
        if (currentIndex >= texts.size()) {
            currentIndex = texts.size() - 1;
        }
        Prefs.setTexts(this, texts);
        Prefs.setIndex(this, currentIndex);
        renderTextList();
        syncInputFromPrefs();
        updatePreview();
    }

    private void moveContent(int index, int delta) {
        int target = index + delta;
        if (target < 0 || target >= texts.size()) {
            return;
        }
        texts.add(target, texts.remove(index));
        if (currentIndex == index) {
            currentIndex = target;
        } else if (currentIndex == target) {
            currentIndex = index;
        }
        Prefs.setTexts(this, texts);
        Prefs.setIndex(this, currentIndex);
        renderTextList();
        syncInputFromPrefs();
        updatePreview();
    }

    private void onToggleClicked() {
        if (OverlayService.isRunning()) {
            stopService(new Intent(this, OverlayService.class));
            updateToggle();
            Toast.makeText(this, R.string.toast_stopped, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.toast_need_permission, Toast.LENGTH_SHORT).show();
            openOverlaySettings();
            return;
        }
        requestNotificationPermission();

        Intent intent = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        btnToggle.postDelayed(this::updateToggle, 400);
        Toast.makeText(this, R.string.toast_started, Toast.LENGTH_SHORT).show();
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

    // Mục Từ vựng chung trên màn hình chính: hiện các từ mới nhất, nội dung
    // tự cập nhật mỗi khi mở lại màn hình chính (sau khi thêm/xoá/đồng bộ
    // từ trong màn hình Từ vựng).
    private void renderVocabPreview() {
        List<VocabApi.Item> vocab = Prefs.getVocab(this);
        labelVocabSectionCount.setText(getString(R.string.vocab_count, vocab.size()));
        vocabPreviewList.removeAllViews();
        int shown = Math.min(vocab.size(), VOCAB_PREVIEW_MAX);
        for (int i = 0; i < shown; i++) {
            vocabPreviewList.addView(createVocabPreviewRow(i, vocab.get(i)));
        }
        vocabPreviewEmpty.setVisibility(vocab.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private View createVocabPreviewRow(int index, VocabApi.Item item) {
        TextView row = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(6);
        row.setLayoutParams(params);
        String shown = item.reading.isEmpty()
                ? item.word
                : item.word + " (" + item.reading + ")";
        String text = item.meaning.isEmpty() ? shown : shown + " \u2014 " + item.meaning;
        row.setText(text);
        row.setTextSize(14);
        row.setMaxLines(1);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setTextColor(getColor(R.color.text_primary));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackgroundResource(R.drawable.bg_field);
        row.setOnClickListener(v -> floatVocabWord(index, item));
        return row;
    }

    private void floatVocabWord(int index, VocabApi.Item item) {
        String shown = item.reading.isEmpty()
                ? item.word
                : item.word + " (" + item.reading + ")";
        String text = item.meaning.isEmpty() ? shown : shown + " \u2014 " + item.meaning;
        Prefs.setFloatOverride(this, text);
        Prefs.setFloatVocab(this, 0, index);
        if (!OverlayService.isRunning()) {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, R.string.toast_need_permission, Toast.LENGTH_SHORT).show();
                openOverlaySettings();
                return;
            }
            requestNotificationPermission();
            Intent intent = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            btnToggle.postDelayed(this::updateToggle, 400);
        }
        Toast.makeText(this, getString(R.string.vocab_float_started, item.word),
                Toast.LENGTH_SHORT).show();
    }

    private void resetDefaults() {
        textColor = Prefs.defaultTextColor();
        bgColor = Prefs.defaultBgColor();
        prefs.edit()
                .putInt(Prefs.KEY_TEXT_COLOR, textColor)
                .putInt(Prefs.KEY_BG_COLOR, bgColor)
                .putInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE)
                .putInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY)
                .putInt(Prefs.KEY_SPEED, Prefs.DEFAULT_SPEED)
                .putBoolean(Prefs.KEY_MARQUEE, false)
                .apply();
        checkMarquee.setChecked(false);
        seekSize.setProgress(Prefs.DEFAULT_SIZE - Prefs.MIN_SIZE);
        seekOpacity.setProgress(Prefs.DEFAULT_OPACITY);
        seekSpeed.setProgress(Prefs.DEFAULT_SPEED - Prefs.MIN_SPEED);
        refreshSwatches();
        refreshLabels();
        updatePreview();
        Toast.makeText(this, R.string.menu_reset_done, Toast.LENGTH_SHORT).show();
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.menu_help)
                .setMessage(R.string.menu_help_text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.menu_about)
                .setMessage(R.string.menu_about_text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (menuOpen) {
            closeMenu();
            return;
        }
        super.onBackPressed();
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        }
    }

    private void updateToggle() {
        boolean running = OverlayService.isRunning();
        btnToggle.setText(running ? R.string.turn_off : R.string.turn_on);
        btnToggle.setBackgroundResource(running ? R.drawable.bg_btn_stop : R.drawable.bg_btn_primary);
    }

    private void refreshPermissionHint() {
        permissionHint.setVisibility(Settings.canDrawOverlays(this) ? View.GONE : View.VISIBLE);
    }

    private void refreshLabels() {
        int size = prefs.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE);
        int opacity = prefs.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY);
        int speed = prefs.getInt(Prefs.KEY_SPEED, Prefs.DEFAULT_SPEED);
        labelSize.setText(getString(R.string.format_size, size));
        labelOpacity.setText(getString(R.string.format_opacity, opacity));
        labelSpeed.setText(getString(R.string.format_speed, speed));
    }

    private void updatePreview() {
        int size = prefs.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE);
        int opacity = prefs.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY);

        preview.setText(inputText.getText());
        preview.setTextSize(Math.min(size, 28));
        preview.setTextColor(textColor);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(14));
        background.setColor(withAlpha(bgColor, opacity));
        preview.setBackground(background);
        preview.setPadding(dp(12), dp(8), dp(12), dp(8));
        preview.setShadowLayer(6f, 0f, 2f, 0x66000000);
        preview.invalidate();
    }

    private void buildSwatches() {
        rowTextColors.removeAllViews();
        rowBgColors.removeAllViews();
        textSwatches = new View[TEXT_COLORS.length];
        bgSwatches = new View[BG_COLORS.length];

        for (int i = 0; i < TEXT_COLORS.length; i++) {
            textSwatches[i] = createSwatch(TEXT_COLORS[i], true);
            rowTextColors.addView(textSwatches[i]);
        }
        for (int i = 0; i < BG_COLORS.length; i++) {
            bgSwatches[i] = createSwatch(BG_COLORS[i], false);
            rowBgColors.addView(bgSwatches[i]);
        }
        refreshSwatches();
    }

    private View createSwatch(int color, boolean forText) {
        View swatch = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(30), dp(30));
        params.setMargins(0, dp(2), dp(8), dp(2));
        swatch.setLayoutParams(params);
        swatch.setTag(color);
        swatch.setOnClickListener(v -> {
            int picked = (int) v.getTag();
            if (forText) {
                textColor = picked;
                prefs.edit().putInt(Prefs.KEY_TEXT_COLOR, picked).apply();
            } else {
                bgColor = picked;
                prefs.edit().putInt(Prefs.KEY_BG_COLOR, picked).apply();
            }
            refreshSwatches();
            updatePreview();
        });
        return swatch;
    }

    private void refreshSwatches() {
        styleSwatches(textSwatches, textColor);
        styleSwatches(bgSwatches, bgColor);
    }

    private void styleSwatches(View[] swatches, int selected) {
        if (swatches == null) {
            return;
        }
        for (View swatch : swatches) {
            int color = (int) swatch.getTag();
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(color);
            if (color == selected) {
                drawable.setStroke(dp(3), getColor(R.color.primary));
                swatch.setScaleX(1.1f);
                swatch.setScaleY(1.1f);
            } else {
                drawable.setStroke(dp(1), 0x33000000);
                swatch.setScaleX(1f);
                swatch.setScaleY(1f);
            }
            swatch.setBackground(drawable);
        }
    }

    static int withAlpha(int color, int percent) {
        int alpha = Math.round(255f * Math.max(0, Math.min(100, percent)) / 100f);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
