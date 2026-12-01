package com.textnoi.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Prefs {
    static final String NAME = "textnoi";

    static final String KEY_TEXT = "text";
    static final String KEY_TEXTS = "texts";
    static final String KEY_INDEX = "current_index";
    static final String KEY_API_URL = "api_url";
    static final String KEY_SIZE = "size";
    static final String KEY_TEXT_COLOR = "text_color";
    static final String KEY_BG_COLOR = "bg_color";
    static final String KEY_OPACITY = "opacity";
    static final String KEY_MARQUEE = "marquee";
    static final String KEY_SPEED = "speed";
    static final String KEY_VOCAB = "vocab_items";
    static final String KEY_FLOAT_OVERRIDE = "float_override";
    static final String KEY_FLOAT_VOCAB_LESSON = "float_vocab_lesson";
    static final String KEY_FLOAT_VOCAB_INDEX = "float_vocab_index";
    static final String KEY_X = "pos_x";
    static final String KEY_Y = "pos_y";

    static final int MIN_SIZE = 16;
    static final int MAX_SIZE = 96;
    static final int DEFAULT_SIZE = 30;
    static final int DEFAULT_OPACITY = 72;
    static final int MIN_SPEED = 1;
    static final int MAX_SPEED = 20;
    static final int DEFAULT_SPEED = 8;

    static int defaultTextColor() {
        return Color.WHITE;
    }

    static int defaultBgColor() {
        return Color.BLACK;
    }

    private Prefs() {
    }

    static SharedPreferences get(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static List<String> getTexts(Context context) {
        SharedPreferences prefs = get(context);
        String raw = prefs.getString(KEY_TEXTS, null);
        List<String> texts = new ArrayList<>();
        if (raw != null) {
            try {
                JSONArray array = new JSONArray(raw);
                for (int i = 0; i < array.length(); i++) {
                    texts.add(array.optString(i, ""));
                }
            } catch (JSONException ignored) {
                // Fall back to the legacy single text below.
            }
        }
        if (texts.isEmpty()) {
            texts.add(prefs.getString(KEY_TEXT, context.getString(R.string.default_text)));
            prefs.edit()
                    .putString(KEY_TEXTS, toJson(texts))
                    .putInt(KEY_INDEX, 0)
                    .apply();
        }
        return texts;
    }

    static void setTexts(Context context, List<String> texts) {
        if (texts.isEmpty()) {
            texts.add("");
        }
        get(context).edit().putString(KEY_TEXTS, toJson(texts)).apply();
    }

    static int getIndex(Context context) {
        int count = getTexts(context).size();
        int index = get(context).getInt(KEY_INDEX, 0);
        return Math.max(0, Math.min(index, count - 1));
    }

    static void setIndex(Context context, int index) {
        int count = getTexts(context).size();
        get(context).edit()
                .putInt(KEY_INDEX, Math.max(0, Math.min(index, count - 1)))
                .apply();
    }

    static String getCurrentText(Context context) {
        List<String> texts = getTexts(context);
        return texts.get(getIndex(context));
    }

    static List<VocabApi.Item> getVocab(Context context) {
        return getVocab(context, 0);
    }

    // lesson = 0: từ vựng chung; lesson 1–25: từ vựng riêng của bài đó.
    static List<VocabApi.Item> getVocab(Context context, int lesson) {
        SharedPreferences prefs = get(context);
        String raw = prefs.getString(lessonKey(lesson), null);
        List<VocabApi.Item> items = new ArrayList<>();
        if (raw != null) {
            try {
                JSONArray array = new JSONArray(raw);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject entry = array.optJSONObject(i);
                    if (entry != null) {
                        items.add(new VocabApi.Item(
                                entry.optString("word", ""),
                                entry.optString("reading", ""),
                                entry.optString("meaning", "")));
                    }
                }
            } catch (JSONException ignored) {
                // Fall back to an empty vocabulary list.
            }
        }
        return items;
    }

    static void setVocab(Context context, List<VocabApi.Item> items) {
        setVocab(context, 0, items);
    }

    static void setVocab(Context context, int lesson, List<VocabApi.Item> items) {
        JSONArray array = new JSONArray();
        for (VocabApi.Item item : items) {
            try {
                JSONObject entry = new JSONObject();
                entry.put("word", item.word);
                entry.put("reading", item.reading);
                entry.put("meaning", item.meaning);
                array.put(entry);
            } catch (JSONException ignored) {
                // Skip the broken entry.
            }
        }
        get(context).edit().putString(lessonKey(lesson), array.toString()).apply();
    }

    private static String lessonKey(int lesson) {
        return lesson > 0 ? KEY_VOCAB + "_lesson_" + lesson : KEY_VOCAB;
    }

    // Từ đang được hiện nổi từ màn hình Từ vựng; null = dùng nội dung đang chọn.
    static String getFloatOverride(Context context) {
        return get(context).getString(KEY_FLOAT_OVERRIDE, null);
    }

    static void setFloatOverride(Context context, String text) {
        get(context).edit().putString(KEY_FLOAT_OVERRIDE, text).apply();
    }

    static void clearFloatOverride(Context context) {
        get(context).edit()
                .remove(KEY_FLOAT_OVERRIDE)
                .remove(KEY_FLOAT_VOCAB_LESSON)
                .remove(KEY_FLOAT_VOCAB_INDEX)
                .apply();
    }

    // Bài và vị trí của từ vựng đang hiện nổi (-1 = không phải từ vựng).
    static void setFloatVocab(Context context, int lesson, int index) {
        get(context).edit()
                .putInt(KEY_FLOAT_VOCAB_LESSON, lesson)
                .putInt(KEY_FLOAT_VOCAB_INDEX, index)
                .apply();
    }

    static int getFloatVocabLesson(Context context) {
        return get(context).getInt(KEY_FLOAT_VOCAB_LESSON, -1);
    }

    static int getFloatVocabIndex(Context context) {
        return get(context).getInt(KEY_FLOAT_VOCAB_INDEX, -1);
    }

    static String getFloatText(Context context) {
        String override = getFloatOverride(context);
        return override != null && !override.trim().isEmpty()
                ? override
                : getCurrentText(context);
    }

    private static String toJson(List<String> texts) {
        JSONArray array = new JSONArray();
        for (String text : texts) {
            array.put(text);
        }
        return array.toString();
    }
}
