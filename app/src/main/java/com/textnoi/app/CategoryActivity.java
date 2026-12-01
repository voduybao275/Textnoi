package com.textnoi.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

// Màn hình Danh mục: danh sách Bài 1–Bài 25. Bấm vào 1 bài sẽ mở màn
// hình Từ vựng của bài đó (từ vựng riêng từng bài, đồng bộ theo bài).
public class CategoryActivity extends Activity {

    public static final int LESSON_COUNT = 25;

    private LinearLayout lessonList;
    private TextView labelCount;
    private ImageButton btnMenu;
    private LinearLayout menuPanel;
    private boolean menuOpen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);

        lessonList = findViewById(R.id.category_list);
        labelCount = findViewById(R.id.label_category_count);
        btnMenu = findViewById(R.id.btn_menu);
        menuPanel = findViewById(R.id.menu_panel);
        // Mở từ menu ở màn hình chính: menu vẫn còn mở sẵn ở màn hình này.
        if (getIntent().getBooleanExtra("menu_open", false)) {
            menuOpen = true;
            menuPanel.setVisibility(View.VISIBLE);
            btnMenu.setImageResource(R.drawable.ic_close);
        }

        labelCount.setText(getString(R.string.category_count, LESSON_COUNT));
        renderLessonList();

        findViewById(R.id.btn_category_back).setOnClickListener(v -> finish());
        // Menu chung giống màn hình chính: chọn mục nào menu vẫn còn mở.
        btnMenu.setOnClickListener(v -> toggleMenu());
        findViewById(R.id.menu_home).setOnClickListener(v -> goToMain("home"));
        findViewById(R.id.menu_add).setOnClickListener(v -> goToMain("add"));
        findViewById(R.id.menu_vocab).setOnClickListener(v -> goToVocab());
        findViewById(R.id.menu_danhmuc).setOnClickListener(v -> {
            // Đang ở màn hình Danh mục: menu vẫn còn.
        });
        findViewById(R.id.menu_pull).setOnClickListener(v -> goToMain("pull"));
        findViewById(R.id.menu_push).setOnClickListener(v -> goToMain("push"));
        findViewById(R.id.menu_marquee).setOnClickListener(v -> goToMain("marquee"));
        findViewById(R.id.menu_reset).setOnClickListener(v -> goToMain("reset"));
        findViewById(R.id.menu_help).setOnClickListener(v -> goToMain("help"));
        findViewById(R.id.menu_about).setOnClickListener(v -> goToMain("about"));
        findViewById(R.id.menu_update).setOnClickListener(v -> goToMain("update"));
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

    // Menu là phần chung: chọn mục của màn hình chính thì quay về màn hình
    // chính và thực hiện mục đó, menu vẫn còn mở ở bên đó.
    private void goToMain(String action) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("menu_action", action);
        startActivity(intent);
    }

    private void goToVocab() {
        Intent intent = new Intent(this, VocabularyActivity.class);
        intent.putExtra("menu_open", true);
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

    private void renderLessonList() {
        lessonList.removeAllViews();
        for (int i = 1; i <= LESSON_COUNT; i++) {
            lessonList.addView(createLessonRow(i));
        }
    }

    private View createLessonRow(int number) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(6);
        row.setLayoutParams(rowParams);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setBackgroundResource(R.drawable.bg_field);

        TextView title = new TextView(this);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(titleParams);
        title.setText(getString(R.string.lesson_title, number));
        title.setTextSize(16);
        title.setTextColor(getColor(R.color.text_primary));
        row.addView(title);

        TextView chevron = new TextView(this);
        chevron.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        chevron.setText("›");
        chevron.setTextSize(20);
        chevron.setTextColor(getColor(R.color.text_secondary));
        row.addView(chevron);

        row.setOnClickListener(v -> {
            Intent intent = new Intent(this, VocabularyActivity.class);
            intent.putExtra("lesson", number);
            startActivity(intent);
        });
        return row;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
