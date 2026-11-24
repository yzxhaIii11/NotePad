package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SettingsActivity extends Activity {
    private static final int REQ_EXPORT_BACKUP = 301;
    private static final int REQ_RESTORE_BACKUP = 302;

    @Override
    protected void onCreate(Bundle state) {
        StudyTheme.apply(this);
        super.onCreate(state);
        setContentView(R.layout.settings_activity);
        StudyUi.installInsets(this, findViewById(R.id.screen));

        findViewById(R.id.settings_back).setOnClickListener(v -> finish());
        bindPalettes();
        bindDarkModes();
        bindFontSizes();

        findViewById(R.id.btn_backup_export).setOnClickListener(v -> startBackupExport());
        findViewById(R.id.btn_backup_restore).setOnClickListener(v -> startBackupRestore());
        findViewById(R.id.btn_settings_seed).setOnClickListener(v -> {
            int added = DemoDataSeeder.seed(getContentResolver());
            StudyUi.messageText(this, "已填充 " + added + " 篇示例笔记，返回首页即可查看");
        });
    }

    private void bindPalettes() {
        LinearLayout container = findViewById(R.id.palette_cards);
        container.removeAllViews();
        String current = StudyPrefs.getPalette(this);

        String[][] defs = {
                {StudyPrefs.PALETTE_SAGE, "鼠尾草·陶土"},
                {StudyPrefs.PALETTE_MIST, "雾蓝·燕麦"},
                {StudyPrefs.PALETTE_INK, "墨灰·奶油"}
        };
        int[][] swatches = {
                {0xFF4E7062, 0xFF7D9BA8, 0xFFB56A4A},
                {0xFF4E6B84, 0xFF8E8AA6, 0xFFB08949},
                {0xFF494E52, 0xFF6B8478, 0xFFA96A6E}
        };

        int primary = StudyTheme.color(this, R.attr.studyPrimary);
        int outline = StudyTheme.color(this, R.attr.studyOutline);
        int surface = StudyTheme.color(this, R.attr.studySurface);
        int text = StudyTheme.color(this, R.attr.studyText);

        for (int i = 0; i < defs.length; i++) {
            final String key = defs[i][0];
            boolean selected = key.equals(current);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(StudyUi.roundedRect(surface,
                    selected ? primary : outline,
                    StudyUi.dp(this, selected ? 2 : 1),
                    StudyUi.dp(this, 14)));
            int p = StudyUi.dp(this, 10);
            card.setPadding(p, StudyUi.dp(this, 12), p, StudyUi.dp(this, 12));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = StudyUi.dp(this, 8);
            }
            card.setLayoutParams(lp);

            LinearLayout dots = new LinearLayout(this);
            dots.setOrientation(LinearLayout.HORIZONTAL);
            dots.setGravity(Gravity.CENTER);
            for (int c : swatches[i]) {
                View dot = new View(this);
                int sz = StudyUi.dp(this, 16);
                dot.setBackground(StudyUi.roundedRect(c, 0, 0, sz / 2f));
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(sz, sz);
                dp.leftMargin = StudyUi.dp(this, 2);
                dp.rightMargin = StudyUi.dp(this, 2);
                dots.addView(dot, dp);
            }
            card.addView(dots);

            TextView label = new TextView(this);
            label.setText(defs[i][1]);
            label.setTextSize(12);
            label.setTextColor(selected ? primary : text);
            label.setPadding(0, StudyUi.dp(this, 8), 0, 0);
            card.addView(label);

            card.setOnClickListener(v -> {
                if (!key.equals(StudyPrefs.getPalette(this))) {
                    StudyPrefs.setPalette(this, key);
                    recreate();
                }
            });
            container.addView(card);
        }
    }

    private void bindDarkModes() {
        String[][] options = {
                {StudyPrefs.DARK_SYSTEM, "跟随系统"},
                {StudyPrefs.DARK_LIGHT, "浅色"},
                {StudyPrefs.DARK_DARK, "深色"}
        };
        bindSegmentGroup(findViewById(R.id.dark_mode_group), options, StudyPrefs.getDarkMode(this), key -> {
            StudyPrefs.setDarkMode(this, key);
            recreate();
        });
    }

    private void bindFontSizes() {
        String[][] options = {
                {StudyPrefs.FONT_SMALL, "小 (14sp)"},
                {StudyPrefs.FONT_MEDIUM, "中 (16sp)"},
                {StudyPrefs.FONT_LARGE, "大 (19sp)"}
        };
        bindSegmentGroup(findViewById(R.id.font_size_group), options, StudyPrefs.getFontSize(this), key -> {
            StudyPrefs.setFontSize(this, key);
            bindFontSizes();
            StudyUi.messageText(this, "编辑器字号已更新");
        });
    }

    private interface KeySelected {
        void onSelect(String key);
    }

    private void bindSegmentGroup(LinearLayout container, String[][] options, String current, KeySelected cb) {
        container.removeAllViews();
        int primary = StudyTheme.color(this, R.attr.studyPrimary);
        int onPrimary = StudyTheme.color(this, R.attr.studyOnPrimary);
        int surface = StudyTheme.color(this, R.attr.studySurface);
        int outline = StudyTheme.color(this, R.attr.studyOutline);
        int text = StudyTheme.color(this, R.attr.studyText);

        for (int i = 0; i < options.length; i++) {
            final String key = options[i][0];
            boolean selected = key.equals(current);
            TextView tv = new TextView(this);
            tv.setText(options[i][1]);
            tv.setTextSize(13);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(selected ? onPrimary : text);
            tv.setBackground(StudyUi.roundedRect(
                    selected ? primary : surface,
                    selected ? primary : outline,
                    StudyUi.dp(this, 1),
                    StudyUi.dp(this, 12)));
            tv.setPadding(0, StudyUi.dp(this, 11), 0, StudyUi.dp(this, 11));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = StudyUi.dp(this, 8);
            }
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> cb.onSelect(key));
            container.addView(tv);
        }
    }

    private void startBackupExport() {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "StudyNote_Backup_" + stamp + ".json");
        startActivityForResult(intent, REQ_EXPORT_BACKUP);
    }

    private void startBackupRestore() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain"});
        startActivityForResult(intent, REQ_RESTORE_BACKUP);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_BACKUP) {
            try {
                String json = BackupManager.exportBackupJson(getContentResolver());
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(json.getBytes(StandardCharsets.UTF_8));
                        StudyUi.messageText(this, "整库 JSON 备份导出成功");
                    }
                }
            } catch (Exception e) {
                StudyUi.messageText(this, "备份导出失败：" + e.getMessage());
            }
        } else if (requestCode == REQ_RESTORE_BACKUP) {
            new AlertDialog.Builder(this)
                    .setTitle("确认恢复备份？")
                    .setMessage("恢复将用备份文件中的课程、笔记和复习记录替换当前数据，是否继续？")
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton("确认恢复", (d, w) -> performRestore(uri))
                    .show();
        }
    }

    private void performRestore(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) {
                StudyUi.messageText(this, "无法读取备份文件");
                return;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
            int count = StudyData.restoreBackup(getContentResolver(), json);
            StudyUi.messageText(this, "已成功恢复 " + count + " 篇笔记及关联数据");
        } catch (Exception e) {
            StudyUi.messageText(this, "恢复失败，请检查文件格式");
        }
    }
}
