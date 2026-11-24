package com.example.android.notepad;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.util.TypedValue;

final class StudyTheme {
    static final int COLOR_COUNT = 6; // 0 = default, 1..5 = pastel

    private static final int[] CARD_LIGHT = {
            0,          // default -> use ?attr/studySurface
            0xFFFBF5DF, // 柔和米黄
            0xFFE8F2EA, // 淡鼠尾草
            0xFFE6EFF7, // 雾天蓝
            0xFFF6EAEB, // 淡藕粉
            0xFFEFEAF7  // 浅薰衣草
    };

    private static final int[] CARD_DARK = {
            0,
            0xFF2F2B1E,
            0xFF1E2C23,
            0xFF1D2834,
            0xFF312225,
            0xFF292334
    };

    private static final int[] COURSE_STRIPS_LIGHT = {
            0xFF5D8574, 0xFF5D7E99, 0xFFB57758, 0xFF8C739C, 0xFFA68B52, 0xFF6B8A82
    };

    private static final int[] COURSE_STRIPS_DARK = {
            0xFF7FA896, 0xFF7FA2BD, 0xFFD19374, 0xFFAE96BD, 0xFFC7AC72, 0xFF8AA8A0
    };

    private StudyTheme() {}

    static boolean isDark(Context context) {
        String mode = StudyPrefs.getDarkMode(context);
        if (StudyPrefs.DARK_DARK.equals(mode)) {
            return true;
        }
        if (StudyPrefs.DARK_LIGHT.equals(mode)) {
            return false;
        }
        int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    static String themeSignature(Context context) {
        return StudyPrefs.getPalette(context) + ":" + isDark(context) + ":" + StudyPrefs.getFontSize(context);
    }

    static void apply(Activity activity) {
        boolean dark = isDark(activity);
        String palette = StudyPrefs.getPalette(activity);
        int themeRes;
        if (StudyPrefs.PALETTE_MIST.equals(palette)) {
            themeRes = dark ? R.style.Theme_StudyNote_Mist_Dark : R.style.Theme_StudyNote_Mist_Light;
        } else if (StudyPrefs.PALETTE_INK.equals(palette)) {
            themeRes = dark ? R.style.Theme_StudyNote_Ink_Dark : R.style.Theme_StudyNote_Ink_Light;
        } else {
            themeRes = dark ? R.style.Theme_StudyNote_Sage_Dark : R.style.Theme_StudyNote_Sage_Light;
        }
        activity.setTheme(themeRes);
    }

    static void applyDialog(Activity activity) {
        activity.setTheme(isDark(activity) ? R.style.Theme_StudyNote_Dialog_Dark : R.style.Theme_StudyNote_Dialog_Light);
    }

    static int color(Context context, int attr) {
        TypedValue tv = new TypedValue();
        if (context.getTheme().resolveAttribute(attr, tv, true)) {
            return tv.data;
        }
        return Color.GRAY;
    }

    static int cardColor(Context context, int index) {
        if (index <= 0 || index >= COLOR_COUNT) {
            return color(context, R.attr.studySurface);
        }
        return isDark(context) ? CARD_DARK[index] : CARD_LIGHT[index];
    }

    static int courseStripColor(Context context, long courseId) {
        if (courseId <= 0) {
            return color(context, R.attr.studyOutline);
        }
        int[] palette = isDark(context) ? COURSE_STRIPS_DARK : COURSE_STRIPS_LIGHT;
        int idx = (int) (Math.abs(courseId) % palette.length);
        return palette[idx];
    }
}
