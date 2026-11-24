package com.example.android.notepad;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.android.notepad.NotePad.Reviews;

import java.util.List;
import java.util.Map;

final class StatsView {
    private StatsView() {}

    static void bind(Context context, LinearLayout container, Bundle stats,
            List<StudyData.Course> courses, Map<Long, Integer> courseCounts) {
        container.removeAllViews();
        int pad = StudyUi.dp(context, 14);
        int text = StudyTheme.color(context, R.attr.studyText);
        int muted = StudyTheme.color(context, R.attr.studyMuted);
        int primary = StudyTheme.color(context, R.attr.studyPrimary);
        int accent = StudyTheme.color(context, R.attr.studyAccent);
        int surface = StudyTheme.color(context, R.attr.studySurface);
        int surfaceAlt = StudyTheme.color(context, R.attr.studySurfaceAlt);
        int outline = StudyTheme.color(context, R.attr.studyOutline);

        int totalReviews = stats == null ? 0 : stats.getInt(Reviews.TOTAL_REVIEWS);
        int streakDays = stats == null ? 0 : stats.getInt(Reviews.STREAK_DAYS);
        int totalPlans = stats == null ? 0 : stats.getInt(Reviews.TOTAL_PLANS);
        int mastered = stats == null ? 0 : stats.getInt(Reviews.MASTERED_PLANS);
        int dueNow = stats == null ? 0 : stats.getInt(Reviews.DUE_TODAY) + stats.getInt(Reviews.OVERDUE);
        int[] levels = stats == null ? new int[5] : stats.getIntArray(Reviews.LEVEL_COUNTS);
        if (levels == null || levels.length < 5) {
            levels = new int[5];
        }

        // 1. Top 2x2 KPI grid
        LinearLayout row1 = new LinearLayout(context);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(metricCard(context, String.valueOf(totalReviews), "累计复习次数", primary, surface, outline, muted),
                weightParams(context, 0, 6));
        row1.addView(metricCard(context, streakDays + " 天", "连续打卡", accent, surface, outline, muted),
                weightParams(context, 6, 0));
        container.addView(row1, blockParams(context, 12));

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(metricCard(context, String.valueOf(dueNow), "当前待复习", accent, surface, outline, muted),
                weightParams(context, 0, 6));
        row2.addView(metricCard(context, mastered + "/" + totalPlans, "已掌握（Lv3+）", primary, surface, outline, muted),
                weightParams(context, 6, 0));
        container.addView(row2, blockParams(context, 16));

        // 2. 5-stage mastery distribution card
        LinearLayout masteryCard = sectionCard(context, "遗忘曲线掌握度分布（Lv0 – Lv4）",
                surface, outline, text, pad);
        String[] stageLabels = {"Lv0 · 1天", "Lv1 · 3天", "Lv2 · 7天", "Lv3 · 14天", "Lv4 · 30天"};
        int maxLv = 1;
        for (int v : levels) {
            if (v > maxLv) {
                maxLv = v;
            }
        }
        for (int i = 0; i < 5; i++) {
            int barColor = i >= 3 ? primary : (i == 0 ? accent : StudyTheme.courseStripColor(context, i + 1));
            masteryCard.addView(barRow(context, stageLabels[i], levels[i], maxLv,
                    barColor, surfaceAlt, text, muted));
        }
        container.addView(masteryCard, blockParams(context, 16));

        // 3. Per-course notes distribution card
        LinearLayout courseCard = sectionCard(context, "各课程笔记分布", surface, outline, text, pad);
        int totalNotes = 0;
        for (int c : courseCounts.values()) {
            totalNotes += c;
        }
        if (totalNotes == 0) {
            TextView empty = new TextView(context);
            empty.setText("暂无笔记数据，去记录第一篇课堂笔记吧。");
            empty.setTextColor(muted);
            empty.setTextSize(13);
            courseCard.addView(empty);
        } else {
            for (StudyData.Course course : courses) {
                Integer cnt = courseCounts.get(course.id);
                int n = cnt == null ? 0 : cnt;
                courseCard.addView(barRow(context, course.name, n, totalNotes,
                        StudyTheme.courseStripColor(context, course.id), surfaceAlt, text, muted));
            }
            Integer unfiled = courseCounts.get(StudyData.UNFILED);
            if (unfiled != null && unfiled > 0) {
                courseCard.addView(barRow(context, "未分类", unfiled, totalNotes,
                        muted, surfaceAlt, text, muted));
            }
        }
        container.addView(courseCard, blockParams(context, 16));
    }

    private static LinearLayout.LayoutParams weightParams(Context ctx, int leftDp, int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = StudyUi.dp(ctx, leftDp);
        lp.rightMargin = StudyUi.dp(ctx, rightDp);
        return lp;
    }

    private static LinearLayout.LayoutParams blockParams(Context ctx, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = StudyUi.dp(ctx, bottomDp);
        return lp;
    }

    private static View metricCard(Context ctx, String value, String label, int valColor,
            int bg, int stroke, int muted) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StudyUi.roundedRect(bg, stroke, StudyUi.dp(ctx, 1), StudyUi.dp(ctx, 14)));
        int p = StudyUi.dp(ctx, 14);
        card.setPadding(p, p, p, p);

        TextView tvVal = new TextView(ctx);
        tvVal.setText(value);
        tvVal.setTextSize(22);
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvVal.setTextColor(valColor);
        card.addView(tvVal);

        TextView tvLabel = new TextView(ctx);
        tvLabel.setText(label);
        tvLabel.setTextSize(12);
        tvLabel.setTextColor(muted);
        tvLabel.setPadding(0, StudyUi.dp(ctx, 4), 0, 0);
        card.addView(tvLabel);
        return card;
    }

    private static LinearLayout sectionCard(Context ctx, String title, int bg, int stroke, int text, int pad) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StudyUi.roundedRect(bg, stroke, StudyUi.dp(ctx, 1), StudyUi.dp(ctx, 14)));
        card.setPadding(pad, pad, pad, pad);

        TextView heading = new TextView(ctx);
        heading.setText(title);
        heading.setTextSize(14);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(text);
        heading.setPadding(0, 0, 0, StudyUi.dp(ctx, 10));
        card.addView(heading);
        return card;
    }

    private static View barRow(Context ctx, String name, int count, int max,
            int barColor, int trackColor, int textColor, int mutedColor) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, StudyUi.dp(ctx, 5), 0, StudyUi.dp(ctx, 5));

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(ctx);
        tvName.setText(name);
        tvName.setTextSize(13);
        tvName.setTextColor(textColor);
        header.addView(tvName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvCount = new TextView(ctx);
        tvCount.setText(String.valueOf(count));
        tvCount.setTextSize(12);
        tvCount.setTextColor(mutedColor);
        header.addView(tvCount);
        row.addView(header);

        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(StudyUi.roundedRect(trackColor, 0, 0, StudyUi.dp(ctx, 4)));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, StudyUi.dp(ctx, 7));
        tp.topMargin = StudyUi.dp(ctx, 5);

        float ratio = max <= 0 ? 0f : Math.min(1f, count / (float) max);
        View fill = new View(ctx);
        fill.setBackground(StudyUi.roundedRect(barColor, 0, 0, StudyUi.dp(ctx, 4)));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, ratio));
        View rest = new View(ctx);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0f, 1f - ratio)));

        row.addView(track, tp);
        return row;
    }
}
