package com.textnoi.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import android.widget.Toast;

public class OverlayService extends Service implements SharedPreferences.OnSharedPreferenceChangeListener {

    public static final String ACTION_STOP = "com.textnoi.app.action.STOP";
    public static final String ACTION_STATE = "com.textnoi.app.action.STATE";
    private static final String CHANNEL_ID = "floating_text";
    private static final int NOTIFICATION_ID = 1;

    private static volatile boolean running;

    public static boolean isRunning() {
        return running;
    }

    private WindowManager windowManager;
    private View rootView;
    private LinearLayout cardView;
    private FrameLayout clipView;
    private TextView textView;
    private LinearLayout controlsView;
    private WindowManager.LayoutParams layoutParams;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean marquee;
    private int speed;

    private final Runnable marqueeRunnable = new Runnable() {
        @Override
        public void run() {
            if (!marquee || textView == null || clipView == null) {
                return;
            }
            if (clipView.getWidth() == 0 || textView.getWidth() == 0) {
                handler.postDelayed(this, 100);
                return;
            }
            if (textView.getWidth() <= clipView.getWidth()) {
                textView.setTranslationX(0f);
                return;
            }
            float next = textView.getTranslationX() - Math.max(1f, speed * 0.6f);
            if (next < -textView.getWidth()) {
                next = clipView.getWidth();
            }
            textView.setTranslationX(next);
            handler.postDelayed(this, 16);
        }
    };

    private final Runnable hideControlsRunnable = () -> {
        if (controlsView != null) {
            controlsView.setVisibility(View.GONE);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        prefs = Prefs.get(this);
        prefs.registerOnSharedPreferenceChangeListener(this);
        startForeground(NOTIFICATION_ID, buildNotification());
        showOverlay();
        notifyStateChanged();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void showOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.overlay_failed, Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        rootView = LayoutInflater.from(this).inflate(R.layout.overlay_view, null);
        cardView = rootView.findViewById(R.id.overlay_card);
        clipView = rootView.findViewById(R.id.overlay_clip);
        textView = rootView.findViewById(R.id.overlay_text);
        controlsView = rootView.findViewById(R.id.overlay_controls);

        ImageButton prevButton = rootView.findViewById(R.id.btn_prev);
        ImageButton nextButton = rootView.findViewById(R.id.btn_next);
        ImageButton editButton = rootView.findViewById(R.id.btn_edit);
        ImageButton closeButton = rootView.findViewById(R.id.btn_close);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = Gravity.TOP | Gravity.START;

        int screenHeight = displayMetrics().heightPixels;
        layoutParams.x = prefs.getInt(Prefs.KEY_X, dp(16));
        layoutParams.y = prefs.getInt(Prefs.KEY_Y, screenHeight / 4);

        setupTouch();
        applySettings();

        try {
            windowManager.addView(rootView, layoutParams);
        } catch (Exception e) {
            Toast.makeText(this, R.string.overlay_failed, Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }
        rootView.post(this::clampIntoViewport);

        editButton.setOnClickListener(v -> {
            controlsView.setVisibility(View.GONE);
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });
        closeButton.setOnClickListener(v -> stopSelf());
        prevButton.setOnClickListener(v -> switchContent(-1));
        nextButton.setOnClickListener(v -> switchContent(1));
    }

    private void switchContent(int delta) {
        // Đang hiện nổi từ vựng: bấm ‹ › chuyển sang từ trước/sau trong cùng bài.
        int vocabLesson = Prefs.getFloatVocabLesson(this);
        int vocabIndex = Prefs.getFloatVocabIndex(this);
        if (vocabLesson >= 0 && vocabIndex >= 0) {
            List<VocabApi.Item> vocab = Prefs.getVocab(this, vocabLesson);
            if (vocab.size() >= 2 && vocabIndex < vocab.size()) {
                int next = (vocabIndex + delta + vocab.size()) % vocab.size();
                VocabApi.Item item = vocab.get(next);
                String shown = item.reading.isEmpty()
                        ? item.word
                        : item.word + " (" + item.reading + ")";
                String text = item.meaning.isEmpty() ? shown : shown + " \u2014 " + item.meaning;
                Prefs.setFloatOverride(this, text);
                Prefs.setFloatVocab(this, vocabLesson, next);
                handler.removeCallbacks(hideControlsRunnable);
                handler.postDelayed(hideControlsRunnable, 4000);
                return;
            }
        }
        // Không phải từ vựng (hoặc bài chỉ còn dưới 2 từ): quay lại danh sách chữ nổi.
        Prefs.clearFloatOverride(this);
        int count = Prefs.getTexts(this).size();
        if (count < 2) {
            return;
        }
        int next = (Prefs.getIndex(this) + delta + count) % count;
        Prefs.setIndex(this, next);
        handler.removeCallbacks(hideControlsRunnable);
        handler.postDelayed(hideControlsRunnable, 4000);
    }

    private void setupTouch() {
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        rootView.setOnTouchListener(new View.OnTouchListener() {
            float downRawX;
            float downRawY;
            int startX;
            int startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = layoutParams.x;
                        startY = layoutParams.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(event.getRawX() - downRawX);
                        int dy = Math.round(event.getRawY() - downRawY);
                        if (!moved && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                            moved = true;
                        }
                        if (moved) {
                            DisplayMetrics metrics = displayMetrics();
                            layoutParams.x = clamp(startX + dx, 0,
                                    Math.max(0, metrics.widthPixels - rootView.getWidth()));
                            layoutParams.y = clamp(startY + dy, 0,
                                    Math.max(0, metrics.heightPixels - rootView.getHeight()));
                            windowManager.updateViewLayout(rootView, layoutParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            prefs.edit()
                                    .putInt(Prefs.KEY_X, layoutParams.x)
                                    .putInt(Prefs.KEY_Y, layoutParams.y)
                                    .apply();
                        } else {
                            controlsView.setVisibility(controlsView.getVisibility() == View.VISIBLE
                                    ? View.GONE : View.VISIBLE);
                            handler.removeCallbacks(hideControlsRunnable);
                            if (controlsView.getVisibility() == View.VISIBLE) {
                                handler.postDelayed(hideControlsRunnable, 4000);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (moved) {
                            prefs.edit()
                                    .putInt(Prefs.KEY_X, layoutParams.x)
                                    .putInt(Prefs.KEY_Y, layoutParams.y)
                                    .apply();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void applySettings() {
        if (textView == null) {
            return;
        }
        String text = Prefs.getFloatText(this);
        int size = prefs.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE);
        int textColor = prefs.getInt(Prefs.KEY_TEXT_COLOR, Prefs.defaultTextColor());
        int bgColor = prefs.getInt(Prefs.KEY_BG_COLOR, Prefs.defaultBgColor());
        int opacity = prefs.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY);
        marquee = prefs.getBoolean(Prefs.KEY_MARQUEE, false);
        speed = prefs.getInt(Prefs.KEY_SPEED, Prefs.DEFAULT_SPEED);

        String displayText = marquee ? text.replace('\n', ' ') : text;

        textView.setText(displayText);
        textView.setTextSize(size);
        textView.setTextColor(textColor);
        textView.setShadowLayer(dp(3), 0f, dp(1), 0x99000000);
        textView.setSingleLine(marquee);
        textView.setMaxLines(marquee ? 1 : 6);
        textView.setEllipsize(null);
        textView.setTranslationX(0f);

        int maxWidth = displayMetrics().widthPixels - dp(80);

        ViewGroup.LayoutParams clipParams = clipView.getLayoutParams();
        FrameLayout.LayoutParams textParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
        if (marquee) {
            Paint paint = new Paint();
            paint.setTextSize(size * getResources().getDisplayMetrics().scaledDensity);
            int measuredWidth = (int) Math.ceil(paint.measureText(displayText)) + dp(8);
            textParams.width = measuredWidth;
            clipParams.width = Math.min(maxWidth, Math.max(dp(96), measuredWidth));
            textView.setMaxWidth(Integer.MAX_VALUE);
        } else {
            clipParams.width = FrameLayout.LayoutParams.WRAP_CONTENT;
            textParams.width = FrameLayout.LayoutParams.WRAP_CONTENT;
            textView.setMaxWidth(maxWidth);
        }
        clipView.setLayoutParams(clipParams);
        textView.setLayoutParams(textParams);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(18));
        background.setColor(withAlpha(bgColor, opacity));
        cardView.setBackground(background);

        handler.removeCallbacks(marqueeRunnable);
        if (marquee) {
            handler.postDelayed(marqueeRunnable, 500);
        }
    }

    private void clampIntoViewport() {
        if (rootView == null) {
            return;
        }
        DisplayMetrics metrics = displayMetrics();
        layoutParams.x = clamp(layoutParams.x, 0,
                Math.max(0, metrics.widthPixels - rootView.getWidth()));
        layoutParams.y = clamp(layoutParams.y, 0,
                Math.max(0, metrics.heightPixels - rootView.getHeight()));
        windowManager.updateViewLayout(rootView, layoutParams);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key == null) {
            return;
        }
        if (Prefs.KEY_X.equals(key) || Prefs.KEY_Y.equals(key)) {
            return;
        }
        applySettings();
        if (rootView != null) {
            rootView.post(this::clampIntoViewport);
        }
        updateNotification();
    }

    private void notifyStateChanged() {
        sendBroadcast(new Intent(ACTION_STATE).setPackage(getPackageName()));
    }

    private Notification buildNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.channel_name),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.channel_desc));
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        }

        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this,
                0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this,
                1,
                new Intent(this, OverlayService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_stat_text)
                .setContentTitle(getString(R.string.noti_title))
                .setContentText(currentTextSnippet())
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .setShowWhen(false)
                .setPriority(Notification.PRIORITY_LOW)
                .addAction(0, getString(R.string.noti_stop), stopPendingIntent);
        return builder.build();
    }

    private String currentTextSnippet() {
        if (prefs == null) {
            return "";
        }
        String text = Prefs.getFloatText(this)
                .replace('\n', ' ')
                .trim();
        return text.length() > 60 ? text.substring(0, 60) + "…" : text;
    }

    private void updateNotification() {
        try {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.notify(NOTIFICATION_ID, buildNotification());
        } catch (Exception ignored) {
            // Notification permission can be denied; the overlay keeps working.
        }
    }

    private DisplayMetrics displayMetrics() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        return metrics;
    }

    private static int withAlpha(int color, int percent) {
        int alpha = Math.round(255f * Math.max(0, Math.min(100, percent)) / 100f);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(this);
        }
        if (rootView != null && windowManager != null) {
            try {
                windowManager.removeView(rootView);
            } catch (Exception ignored) {
                // View may already be detached.
            }
        }
        stopForeground(true);
        notifyStateChanged();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
