package com.example.android.notepad;

import android.content.Context;
import android.content.SharedPreferences;

final class StudyPrefs {
    private static final String FILE = "studynote_prefs";
    private static final String KEY_PALETTE = "palette";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_SORT_MODE = "sort_mode";

    static final String PALETTE_SAGE = "sage";
    static final String PALETTE_MIST = "mist";
    static final String PALETTE_INK = "ink";

    static final String DARK_SYSTEM = "system";
    static final String DARK_LIGHT = "light";
    static final String DARK_DARK = "dark";

    static final String FONT_SMALL = "small";
    static final String FONT_MEDIUM = "medium";
    static final String FONT_LARGE = "large";

    static final String SORT_MODIFIED = "modified";
    static final String SORT_CREATED = "created";
    static final String SORT_TITLE = "title";
    static final String SORT_COLOR = "color";

    private StudyPrefs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String getPalette(Context context) {
        return prefs(context).getString(KEY_PALETTE, PALETTE_SAGE);
    }

    static void setPalette(Context context, String palette) {
        prefs(context).edit().putString(KEY_PALETTE, palette).apply();
    }

    static String getDarkMode(Context context) {
        return prefs(context).getString(KEY_DARK_MODE, DARK_SYSTEM);
    }

    static void setDarkMode(Context context, String mode) {
        prefs(context).edit().putString(KEY_DARK_MODE, mode).apply();
    }

    static String getFontSize(Context context) {
        return prefs(context).getString(KEY_FONT_SIZE, FONT_MEDIUM);
    }

    static void setFontSize(Context context, String size) {
        prefs(context).edit().putString(KEY_FONT_SIZE, size).apply();
    }

    static float editorBodySp(Context context) {
        String size = getFontSize(context);
        if (FONT_SMALL.equals(size)) {
            return 14f;
        }
        if (FONT_LARGE.equals(size)) {
            return 19f;
        }
        return 16f;
    }

    static String getSortMode(Context context) {
        return prefs(context).getString(KEY_SORT_MODE, SORT_MODIFIED);
    }

    static void setSortMode(Context context, String mode) {
        prefs(context).edit().putString(KEY_SORT_MODE, mode).apply();
    }
}
