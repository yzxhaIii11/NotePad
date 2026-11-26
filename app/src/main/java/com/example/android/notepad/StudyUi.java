package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.android.notepad.NotePad.Reviews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

final class StudyUi {
    interface ColorCallback {
        void onSelected(int colorIndex);
    }

    private StudyUi() {}

    static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable roundedRect(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            d.setStroke(strokePx, stroke);
        }
        return d;
    }

    static String formatTimestamp(long timestamp) {
        if (timestamp <= 0) {
            return "";
        }
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(timestamp);
        if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)) {
            return "今天 " + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(timestamp));
        }
        if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
            return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(timestamp));
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(timestamp));
    }

    static void installInsets(Activity activity, View root) {
        int baseLeft = root.getPaddingLeft();
        int baseTop = root.getPaddingTop();
        int baseRight = root.getPaddingRight();
        int baseBottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets safeArea = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(
                    baseLeft + safeArea.left,
                    baseTop + safeArea.top,
                    baseRight + safeArea.right,
                    baseBottom + safeArea.bottom);
            return WindowInsets.CONSUMED;
        });
        root.requestApplyInsets();
    }

    static Dialog showBottomSheet(Activity activity, View content) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout wrapper = new LinearLayout(activity);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(StudyTheme.color(activity, R.attr.studySurface));
        float r = dp(activity, 20);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        wrapper.setBackground(bg);
        int pad = dp(activity, 18);
        wrapper.setPadding(pad, dp(activity, 10), pad, dp(activity, 22));

        View handle = new View(activity);
        handle.setBackground(roundedRect(StudyTheme.color(activity, R.attr.studyOutline), 0, 0, dp(activity, 3)));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(activity, 14);
        wrapper.addView(handle, hp);
        wrapper.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(wrapper);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
        return dialog;
    }

    static void showColorPickerSheet(Activity activity, int currentColor, ColorCallback callback) {
        String[] labels = {"默认", "米黄", "鼠尾草", "雾蓝", "藕粉", "薰衣草"};
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(activity);
        title.setText("选择卡片底色");
        title.setTextColor(StudyTheme.color(activity, R.attr.studyText));
        title.setTextSize(16);
        title.setPadding(0, 0, 0, dp(activity, 14));
        box.addView(title);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        box.addView(row);

        final Dialog[] holder = new Dialog[1];
        int primary = StudyTheme.color(activity, R.attr.studyPrimary);
        int outline = StudyTheme.color(activity, R.attr.studyOutline);
        int muted = StudyTheme.color(activity, R.attr.studyMuted);

        for (int i = 0; i < StudyTheme.COLOR_COUNT; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            item.setLayoutParams(lp);

            View dot = new View(activity);
            int size = dp(activity, 38);
            boolean selected = (idx == currentColor);
            dot.setBackground(roundedRect(
                    StudyTheme.cardColor(activity, idx),
                    selected ? primary : outline,
                    dp(activity, selected ? 2 : 1),
                    size / 2f));
            item.addView(dot, new LinearLayout.LayoutParams(size, size));

            TextView name = new TextView(activity);
            name.setText(labels[i]);
            name.setTextSize(11);
            name.setTextColor(selected ? primary : muted);
            name.setPadding(0, dp(activity, 6), 0, 0);
            item.addView(name);

            item.setOnClickListener(v -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                callback.onSelected(idx);
            });
            row.addView(item);
        }

        holder[0] = showBottomSheet(activity, box);
    }

    static void openNote(Activity activity, long id) {
        activity.startActivity(new Intent(activity, NoteEditor.class)
                .setAction(Intent.ACTION_EDIT).setData(StudyData.noteUri(id)));
    }

    static String displayTitle(Context context, String title) {
        return title == null || title.trim().isEmpty() ? context.getString(R.string.untitled_note) : title;
    }

    static String summary(Activity activity, Bundle counts) {
        if (counts == null) {
            return activity.getString(R.string.load_error);
        }
        return activity.getString(R.string.review_counts, counts.getInt(Reviews.DUE_TODAY),
                counts.getInt(Reviews.OVERDUE), counts.getInt(Reviews.COMPLETED));
    }

    static void bindReviewMetrics(Activity activity, Bundle counts) {
        int[] views = {R.id.metric_due, R.id.metric_overdue, R.id.metric_completed};
        String[] keys = {Reviews.DUE_TODAY, Reviews.OVERDUE, Reviews.COMPLETED};
        for (int i = 0; i < views.length; i++) {
            TextView metric = activity.findViewById(views[i]);
            if (metric != null) {
                if (counts == null) {
                    metric.setText(R.string.study_metric_unavailable);
                } else {
                    metric.setText(String.valueOf(counts.getInt(keys[i])));
                }
            }
        }
    }

    static void message(Context context, int resource) {
        Toast.makeText(context, resource, Toast.LENGTH_SHORT).show();
    }

    static void messageText(Context context, CharSequence text) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }

    static void error(Activity activity, int message, RuntimeException failure) {
        Log.w("StudyNote", activity.getString(message), failure);
        message(activity, message);
    }

    static void confirmDelete(Activity activity, long id, Runnable onDeleted) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.delete_note)
                .setMessage(R.string.delete_note_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.menu_delete, (dialog, which) -> {
                    try {
                        activity.getContentResolver().delete(StudyData.noteUri(id), null, null);
                        onDeleted.run();
                    } catch (RuntimeException failure) {
                        error(activity, R.string.delete_error, failure);
                    }
                }).show();
    }

    static void showKeyboard(AlertDialog dialog, View input) {
        input.requestFocus();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.show(WindowInsets.Type.ime());
            }
        }
    }
}
