/*
 * Copyright (C) 2007 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.android.notepad;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import com.example.android.notepad.NotePad.Notes;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class NoteEditor extends Activity {
    static final String EXTRA_COURSE = "course";
    static final String EXTRA_NOTE_TYPE = "note_type";
    private static final String NOTE_ID = "note_id";
    private static final String STATE_PINNED = "pinned";
    private static final String STATE_COLOR = "card_color";
    private static final String STATE_TYPE = "note_type";
    private static final int REQ_EXPORT_MD = 201;
    private static final int REQ_EXPORT_TXT = 202;

    private View screen;
    private EditText title;
    private EditText body;
    private Button course;
    private Button review;
    private TextView heading;
    private TextView timestamps;
    private ImageButton pinBtn;

    // Checklist views
    private View checklistContainer;
    private LinearLayout checklistList;
    private EditText checklistNewInput;
    private TextView checklistSummary;
    private TextView checklistPct;
    private View checklistTrack;
    private View checklistFill;
    private View checklistRest;
    private final List<StudyData.ChecklistItem> checklistItems = new ArrayList<>();

    private StudyData.Note saved;
    private long courseId;
    private boolean pinned;
    private int noteType;
    private int cardColor;
    private boolean leaving;

    @Override
    protected void onCreate(Bundle state) {
        StudyTheme.apply(this);
        super.onCreate(state);
        setContentView(R.layout.note_editor);
        screen = findViewById(R.id.screen);
        StudyUi.installInsets(this, screen);

        title = findViewById(R.id.editor_title);
        body = findViewById(R.id.note);
        course = findViewById(R.id.editor_course);
        review = findViewById(R.id.editor_review);
        heading = findViewById(R.id.editor_heading);
        timestamps = findViewById(R.id.editor_timestamps);
        pinBtn = findViewById(R.id.editor_pin);

        checklistContainer = findViewById(R.id.checklist_editor_container);
        checklistList = findViewById(R.id.checklist_items_list);
        checklistNewInput = findViewById(R.id.checklist_new_input);
        checklistSummary = findViewById(R.id.editor_checklist_summary);
        checklistPct = findViewById(R.id.editor_checklist_pct);
        checklistTrack = findViewById(R.id.editor_checklist_track);
        checklistFill = findViewById(R.id.editor_checklist_fill);
        checklistRest = findViewById(R.id.editor_checklist_rest);

        body.setTextSize(StudyPrefs.editorBodySp(this));

        findViewById(R.id.editor_back).setOnClickListener(view -> finishAfterSave());
        findViewById(R.id.editor_save).setOnClickListener(view -> {
            if (saveChanges()) {
                StudyUi.message(this, R.string.note_saved);
            }
        });
        pinBtn.setOnClickListener(v -> {
            pinned = !pinned;
            bindPinState();
            if (saved != null && saved.id != 0) {
                saveChanges();
            }
        });
        findViewById(R.id.editor_color).setOnClickListener(v ->
                StudyUi.showColorPickerSheet(this, cardColor, selected -> {
                    cardColor = selected;
                    applyCardCanvasColor();
                    if (saved != null && saved.id != 0) {
                        saveChanges();
                    }
                }));
        findViewById(R.id.editor_more).setOnClickListener(this::showMenu);
        course.setOnClickListener(view -> CourseDialogs.chooseBottomSheet(this, courseId, chosen -> {
            courseId = chosen;
            bindCourse();
            if (saved != null && saved.id != 0) {
                saveChanges();
            }
        }));
        review.setOnClickListener(view -> editReviewQuestion());

        findViewById(R.id.checklist_add_btn).setOnClickListener(v -> addChecklistItemFromInput());
        checklistNewInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN)) {
                addChecklistItemFromInput();
                return true;
            }
            return false;
        });

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::finishAfterSave);
        }

        if (!load(state)) {
            finish();
            return;
        }
        applyCardCanvasColor();
        bindPinState();
        bindCourse();
        bindTimestamps();
        bindModeViews();
        bindReviewButton();
    }

    private boolean load(Bundle state) {
        try {
            long id = state != null ? state.getLong(NOTE_ID) : noteIdFromIntent();
            if (id != 0) {
                saved = StudyData.loadNote(getContentResolver(), id);
                if (saved == null) {
                    StudyUi.message(this, R.string.note_missing);
                    return false;
                }
            } else {
                int initialType = getIntent().getIntExtra(EXTRA_NOTE_TYPE, Notes.TYPE_TEXT);
                saved = new StudyData.Note(0, "", "",
                        getIntent().getLongExtra(EXTRA_COURSE, StudyData.UNFILED),
                        false, initialType, 0, System.currentTimeMillis(), System.currentTimeMillis());
            }
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.load_error, failure);
            return false;
        }

        courseId = state != null ? state.getLong(EXTRA_COURSE, saved.courseId) : saved.courseId;
        pinned = state != null ? state.getBoolean(STATE_PINNED, saved.pinned) : saved.pinned;
        noteType = state != null ? state.getInt(STATE_TYPE, saved.noteType) : saved.noteType;
        cardColor = state != null ? state.getInt(STATE_COLOR, saved.cardColor) : saved.cardColor;

        String draftBody = saved.body;
        if (state != null) {
            title.setText(state.getString("title", saved.title));
            draftBody = state.getString("body", saved.body);
        } else if (saved.id == 0 && Intent.ACTION_PASTE.equals(getIntent().getAction())) {
            draftBody = clipboardText();
        } else {
            title.setText(saved.title);
        }

        if (noteType == Notes.TYPE_CHECKLIST) {
            checklistItems.clear();
            checklistItems.addAll(StudyData.parseChecklist(draftBody));
            sortChecklistItems();
        } else {
            body.setText(draftBody);
        }
        return true;
    }

    private long noteIdFromIntent() {
        Intent intent = getIntent();
        if (Intent.ACTION_EDIT.equals(intent.getAction()) && intent.getData() != null) {
            return ContentUris.parseId(intent.getData());
        }
        return 0;
    }

    private String clipboardText() {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return "";
        }
        CharSequence text = clip.getItemAt(0).coerceToText(this);
        return text == null ? "" : text.toString();
    }

    private void applyCardCanvasColor() {
        int bg = cardColor == 0
                ? StudyTheme.color(this, R.attr.studyPage)
                : StudyTheme.cardColor(this, cardColor);
        screen.setBackgroundColor(bg);
    }

    private void bindPinState() {
        pinBtn.setAlpha(pinned ? 1f : 0.42f);
    }

    private void bindCourse() {
        course.setText(CourseDialogs.courseName(this, courseId));
    }

    private void bindTimestamps() {
        String createdStr = StudyUi.formatTimestamp(saved.created);
        String modifiedStr = StudyUi.formatTimestamp(saved.modified);
        if (saved.id == 0) {
            timestamps.setText("新建 · " + createdStr);
        } else {
            timestamps.setText("创建 " + createdStr + "  ·  修改 " + modifiedStr);
        }
    }

    private void bindModeViews() {
        if (noteType == Notes.TYPE_CHECKLIST) {
            heading.setText(saved.id == 0 ? "新建待办清单" : "编辑待办清单");
            body.setVisibility(View.GONE);
            checklistContainer.setVisibility(View.VISIBLE);
            renderChecklistRows();
        } else {
            heading.setText(saved.id == 0 ? R.string.title_create : R.string.edit_note);
            body.setVisibility(View.VISIBLE);
            checklistContainer.setVisibility(View.GONE);
        }
    }

    private void sortChecklistItems() {
        List<StudyData.ChecklistItem> unchecked = new ArrayList<>();
        List<StudyData.ChecklistItem> checked = new ArrayList<>();
        for (StudyData.ChecklistItem item : checklistItems) {
            if (item.checked) {
                checked.add(item);
            } else {
                unchecked.add(item);
            }
        }
        checklistItems.clear();
        checklistItems.addAll(unchecked);
        checklistItems.addAll(checked);
    }

    private void addChecklistItemFromInput() {
        String text = checklistNewInput.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        checklistItems.add(0, new StudyData.ChecklistItem(false, text));
        sortChecklistItems();
        checklistNewInput.setText("");
        renderChecklistRows();
    }

    private void renderChecklistRows() {
        checklistList.removeAllViews();
        int textColor = StudyTheme.color(this, R.attr.studyText);
        int muted = StudyTheme.color(this, R.attr.studyMuted);
        float bodySp = StudyPrefs.editorBodySp(this);

        for (int i = 0; i < checklistItems.size(); i++) {
            final StudyData.ChecklistItem item = checklistItems.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, StudyUi.dp(this, 4), 0, StudyUi.dp(this, 4));

            CheckBox cb = new CheckBox(this);
            cb.setChecked(item.checked);
            cb.setOnCheckedChangeListener((btn, isChecked) -> {
                item.checked = isChecked;
                sortChecklistItems();
                renderChecklistRows();
            });
            row.addView(cb);

            EditText edit = new EditText(this);
            edit.setBackground(null);
            edit.setText(item.text);
            edit.setTextSize(bodySp);
            edit.setTextColor(item.checked ? muted : textColor);
            if (item.checked) {
                edit.setPaintFlags(edit.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            edit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    item.text = s.toString();
                }
            });
            row.addView(edit, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageButton del = new ImageButton(this);
            del.setImageResource(R.drawable.study_ic_close);
            del.setBackgroundColor(0);
            del.setPadding(StudyUi.dp(this, 8), StudyUi.dp(this, 8), StudyUi.dp(this, 8), StudyUi.dp(this, 8));
            del.setOnClickListener(v -> {
                checklistItems.remove(item);
                renderChecklistRows();
            });
            row.addView(del);

            checklistList.addView(row);
        }
        updateChecklistProgressUi();
    }

    private void updateChecklistProgressUi() {
        int total = checklistItems.size();
        int done = 0;
        for (StudyData.ChecklistItem item : checklistItems) {
            if (item.checked) {
                done++;
            }
        }
        int pct = total == 0 ? 0 : Math.round((done * 100f) / total);
        boolean allDone = total > 0 && done == total;
        int primary = StudyTheme.color(this, R.attr.studyPrimary);
        int success = StudyTheme.color(this, R.attr.studySuccess);
        int outline = StudyTheme.color(this, R.attr.studyOutline);
        int muted = StudyTheme.color(this, R.attr.studyMuted);
        int barColor = allDone ? success : primary;

        checklistSummary.setText("✓ " + done + "/" + total + " 已完成");
        checklistSummary.setTextColor(allDone ? success : muted);
        checklistPct.setText(pct + "%");
        checklistPct.setTextColor(barColor);

        checklistTrack.setBackground(StudyUi.roundedRect(outline, 0, 0, StudyUi.dp(this, 3)));
        checklistFill.setBackground(StudyUi.roundedRect(barColor, 0, 0, StudyUi.dp(this, 3)));
        float ratio = total == 0 ? 0f : (done / (float) total);
        ((LinearLayout.LayoutParams) checklistFill.getLayoutParams()).weight = ratio;
        ((LinearLayout.LayoutParams) checklistRest.getLayoutParams()).weight = Math.max(0f, 1f - ratio);
        checklistFill.requestLayout();
    }

    private String currentBodyText() {
        if (noteType == Notes.TYPE_CHECKLIST) {
            String pendingInput = checklistNewInput.getText().toString().trim();
            if (!pendingInput.isEmpty()) {
                checklistItems.add(new StudyData.ChecklistItem(false, pendingInput));
                checklistNewInput.setText("");
            }
            return StudyData.serializeChecklist(checklistItems);
        }
        return body.getText().toString();
    }

    private void bindReviewButton() {
        String existing = saved.id == 0 ? null : StudyData.planQuestion(getContentResolver(), saved.id);
        review.setText(existing == null ? R.string.join_review : R.string.edit_review_question);
    }

    private boolean saveChanges() {
        try {
            saved = StudyData.saveNote(getContentResolver(), saved,
                    title.getText().toString(), currentBodyText(), courseId, pinned, noteType, cardColor);
            if (saved.id != 0) {
                heading.setText(noteType == Notes.TYPE_CHECKLIST ? "编辑待办清单" : getString(R.string.edit_note));
                bindTimestamps();
                bindReviewButton();
            }
            return true;
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.save_error, failure);
            return false;
        }
    }

    private void finishAfterSave() {
        if (saveChanges()) {
            leaving = true;
            finish();
        }
    }

    private void editReviewQuestion() {
        if (currentBodyText().trim().isEmpty()) {
            StudyUi.message(this, R.string.answer_required);
            return;
        }
        if (!saveChanges() || saved.id == 0) {
            return;
        }
        String existing = StudyData.planQuestion(getContentResolver(), saved.id);
        View form = getLayoutInflater().inflate(R.layout.dialog_text_input, null);
        EditText input = form.findViewById(R.id.dialog_input);
        input.setHint(R.string.question_hint);
        if (existing != null) {
            input.setText(existing);
            input.setSelection(existing.length());
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? R.string.join_review : R.string.edit_review_question)
                .setMessage(existing == null ? R.string.review_starts_today : R.string.question_help)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.menu_save, (window, which) -> {
                    try {
                        StudyData.savePlan(getContentResolver(), saved.id, input.getText().toString());
                        bindReviewButton();
                        StudyUi.message(this, existing == null ? R.string.review_added : R.string.question_saved);
                    } catch (RuntimeException failure) {
                        StudyUi.error(this, R.string.save_error, failure);
                    }
                }).create();
        StudyUi.showKeyboard(dialog, input);
        dialog.show();
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.inflate(R.menu.editor_options_menu);
        menu.getMenu().findItem(R.id.menu_delete).setVisible(saved.id != 0);
        menu.setOnMenuItemClickListener(item -> {
            int action = item.getItemId();
            if (action == R.id.menu_export_md) {
                launchSingleExport(REQ_EXPORT_MD, "text/markdown", ".md");
            } else if (action == R.id.menu_export_txt) {
                launchSingleExport(REQ_EXPORT_TXT, "text/plain", ".txt");
            } else if (action == R.id.menu_revert) {
                title.setText(saved.title);
                courseId = saved.courseId;
                pinned = saved.pinned;
                cardColor = saved.cardColor;
                if (noteType == Notes.TYPE_CHECKLIST) {
                    checklistItems.clear();
                    checklistItems.addAll(StudyData.parseChecklist(saved.body));
                    sortChecklistItems();
                    renderChecklistRows();
                } else {
                    body.setText(saved.body);
                }
                applyCardCanvasColor();
                bindPinState();
                bindCourse();
            } else if (action == R.id.menu_delete) {
                StudyUi.confirmDelete(this, saved.id, () -> {
                    leaving = true;
                    finish();
                });
            } else {
                return false;
            }
            return true;
        });
        menu.show();
    }

    private void launchSingleExport(int requestCode, String mime, String ext) {
        saveChanges();
        String base = title.getText().toString().trim();
        if (base.isEmpty()) {
            base = "StudyNote";
        }
        String safe = base.replaceAll("[\\\\/:*?\"<>|]", "_");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mime);
        intent.putExtra(Intent.EXTRA_TITLE, safe + ext);
        startActivityForResult(intent, requestCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode == REQ_EXPORT_MD || requestCode == REQ_EXPORT_TXT) {
            Uri uri = data.getData();
            StudyData.Note snapshot = new StudyData.Note(
                    saved.id, title.getText().toString(), currentBodyText(),
                    courseId, pinned, noteType, cardColor, saved.created, saved.modified);
            String courseName = courseId == StudyData.UNFILED ? "" : CourseDialogs.courseName(this, courseId);
            String out = requestCode == REQ_EXPORT_MD
                    ? BackupManager.formatSingleNoteMarkdown(snapshot, courseName)
                    : BackupManager.formatSingleNotePlainText(snapshot, courseName);
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    os.write(out.getBytes(StandardCharsets.UTF_8));
                    StudyUi.messageText(this, "导出成功");
                }
            } catch (Exception e) {
                StudyUi.messageText(this, "导出失败，请重试");
            }
        }
    }

    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        finishAfterSave();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (saved != null && saved.id != 0 && !leaving && !isChangingConfigurations()) {
            saveChanges();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (saved != null) {
            state.putLong(NOTE_ID, saved.id);
            state.putLong(EXTRA_COURSE, courseId);
            state.putBoolean(STATE_PINNED, pinned);
            state.putInt(STATE_TYPE, noteType);
            state.putInt(STATE_COLOR, cardColor);
            String draftTitle = title.getText().toString();
            String draftBody = currentBodyText();
            if (!draftTitle.equals(saved.title)) {
                state.putString("title", draftTitle);
            }
            if (!draftBody.equals(saved.body)) {
                state.putString("body", draftBody);
            }
        }
    }
}
