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

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.SimpleCursorAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.example.android.notepad.NotePad.Courses;
import com.example.android.notepad.NotePad.Notes;
import com.example.android.notepad.NotePad.Reviews;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotesList extends Activity {
    private static final String STATE_COURSE = "course";
    private static final String STATE_TAB = "tab";
    private static final long SEARCH_DEBOUNCE_MS = 160L;
    private static final long UNDO_DELAY_MS = 5000L;

    private static final int TAB_NOTES = 0;
    private static final int TAB_REVIEW = 1;
    private static final int TAB_STATS = 2;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable loadTask = this::loadData;

    private String appliedThemeSignature;
    private int currentTab = TAB_NOTES;
    private long selectedCourse = StudyData.ALL_COURSES;
    private int loadVersion;
    private boolean destroyed;

    private TextView topTitle;
    private View btnSort;
    private View btnCourses;
    private EditText searchInput;
    private View searchClear;
    private LinearLayout courseChips;
    private TextView notesCount;
    private TextView sortLabel;
    private View fabNew;

    // 3-state compact review banner
    private View reviewBanner;
    private RingProgressView reviewRing;
    private TextView reviewBannerTitle;
    private TextView reviewOverduePill;
    private TextView reviewBannerSub;
    private TextView reviewBannerAction;
    private View reviewEdgeTrack;
    private View reviewEdgeFill;
    private View reviewEdgeRest;

    // Notes list + empty + undo
    private NotesAdapter adapter;
    private View emptyContainer;
    private TextView emptyText;
    private View btnSeedDemo;
    private View undoBar;
    private TextView undoMessage;
    private long pendingDeleteId = -1;
    private final Runnable commitPendingDeleteTask = this::commitPendingDelete;

    // Tabs
    private View tabNotesContainer;
    private View tabReviewContainer;
    private View tabStatsContainer;
    private LinearLayout statsContent;
    private SimpleCursorAdapter reviewTabAdapter;
    private TextView reviewTabEmpty;

    // Bottom nav tabs
    private TextView navNotes, navReview, navStats;

    private final ContentObserver observer = new ContentObserver(main) {
        @Override
        public void onChange(boolean selfChange) {
            refresh(0);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        StudyTheme.apply(this);
        appliedThemeSignature = StudyTheme.themeSignature(this);
        super.onCreate(state);
        setContentView(R.layout.notes_list);
        StudyUi.installInsets(this, findViewById(android.R.id.content));

        if (state != null) {
            selectedCourse = state.getLong(STATE_COURSE, StudyData.ALL_COURSES);
            currentTab = state.getInt(STATE_TAB, TAB_NOTES);
        }

        bindViews();
        setupRecycler();
        setupReviewTabList();
        setupSearch();
        setupNavigation();
        selectTab(currentTab);

        getContentResolver().registerContentObserver(Notes.CONTENT_URI, true, observer);
        getContentResolver().registerContentObserver(Courses.URI, true, observer);
        getContentResolver().registerContentObserver(Reviews.PLANS_URI, true, observer);
        getContentResolver().registerContentObserver(Reviews.LOGS_URI, true, observer);
    }

    private void bindViews() {
        topTitle = findViewById(R.id.top_title);
        btnSort = findViewById(R.id.btn_sort);
        btnCourses = findViewById(R.id.btn_courses);
        searchInput = findViewById(R.id.search_input);
        searchClear = findViewById(R.id.search_clear);
        courseChips = findViewById(R.id.course_chips);
        notesCount = findViewById(R.id.notes_count);
        sortLabel = findViewById(R.id.sort_label);
        fabNew = findViewById(R.id.new_note);

        reviewBanner = findViewById(R.id.review_banner);
        reviewRing = findViewById(R.id.review_ring);
        reviewBannerTitle = findViewById(R.id.review_banner_title);
        reviewOverduePill = findViewById(R.id.review_overdue_pill);
        reviewBannerSub = findViewById(R.id.review_banner_sub);
        reviewBannerAction = findViewById(R.id.review_banner_action);
        reviewEdgeTrack = findViewById(R.id.review_edge_track);
        reviewEdgeFill = findViewById(R.id.review_edge_fill);
        reviewEdgeRest = findViewById(R.id.review_edge_rest);

        emptyContainer = findViewById(R.id.empty_container);
        emptyText = findViewById(R.id.empty_text);
        btnSeedDemo = findViewById(R.id.btn_seed_demo);
        undoBar = findViewById(R.id.undo_bar);
        undoMessage = findViewById(R.id.undo_message);

        tabNotesContainer = findViewById(R.id.tab_notes_container);
        tabReviewContainer = findViewById(R.id.tab_review_container);
        tabStatsContainer = findViewById(R.id.tab_stats_container);
        statsContent = findViewById(R.id.stats_content);
        reviewTabEmpty = findViewById(R.id.tab_review_empty);

        navNotes = findViewById(R.id.nav_notes);
        navReview = findViewById(R.id.nav_review);
        navStats = findViewById(R.id.nav_stats);
        int navIconSize = StudyUi.dp(this, 21);
        setNavIcon(navNotes, R.drawable.study_ic_note, navIconSize);
        setNavIcon(navReview, R.drawable.study_ic_review, navIconSize);
        setNavIcon(navStats, R.drawable.study_ic_stats, navIconSize);

        int snackBg = StudyTheme.isDark(this) ? 0xFF2D3833 : 0xFF23302B;
        undoBar.setBackground(StudyUi.roundedRect(snackBg, 0, 0, StudyUi.dp(this, 12)));
        undoMessage.setTextColor(Color.WHITE);
        TextView undoAction = findViewById(R.id.undo_action);
        undoAction.setTextColor(StudyTheme.color(this, R.attr.studyAccent));
        undoAction.setOnClickListener(v -> cancelPendingDelete());

        btnSort.setOnClickListener(this::showSortMenu);
        btnCourses.setOnClickListener(v -> CourseDialogs.manage(this, () -> refresh(0)));
        findViewById(R.id.btn_settings).setOnClickListener(
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        fabNew.setOnClickListener(v -> showCreateSheet());
        reviewBanner.setOnClickListener(v -> openReviewActivity(0));
        findViewById(R.id.btn_start_review_tab).setOnClickListener(v -> openReviewActivity(0));
        btnSeedDemo.setOnClickListener(v -> seedDemoData());
    }

    private void setupRecycler() {
        RecyclerView recycler = findViewById(R.id.notes_recycler);
        StaggeredGridLayoutManager lm = new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
        lm.setGapStrategy(StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS);
        recycler.setLayoutManager(lm);

        adapter = new NotesAdapter(this, new NotesAdapter.Listener() {
            @Override
            public void onClick(StudyData.Note note) {
                StudyUi.openNote(NotesList.this, note.id);
            }

            @Override
            public void onLongClick(StudyData.Note note) {
                showNoteActionSheet(note);
            }
        });
        recycler.setAdapter(adapter);

        ItemTouchHelper swipeHelper = new ItemTouchHelper(
                new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
                    @Override
                    public boolean onMove(@NonNull RecyclerView rv,
                            @NonNull RecyclerView.ViewHolder vh,
                            @NonNull RecyclerView.ViewHolder target) {
                        return false;
                    }

                    @Override
                    public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                        int pos = vh.getBindingAdapterPosition();
                        if (pos != RecyclerView.NO_POSITION && pos < adapter.visibleCount()) {
                            scheduleDelayedDelete(adapter.itemAt(pos));
                        }
                    }
                });
        swipeHelper.attachToRecyclerView(recycler);
    }

    private void setupReviewTabList() {
        ListView list = findViewById(R.id.tab_review_list);
        list.setEmptyView(reviewTabEmpty);
        reviewTabAdapter = new SimpleCursorAdapter(this, R.layout.review_queue_item, null,
                new String[]{Reviews.QUESTION, Reviews.DUE_ON},
                new int[]{android.R.id.text1, R.id.note_timestamp}, 0);
        reviewTabAdapter.setViewBinder((view, cursor, column) -> {
            TextView tv = (TextView) view;
            if (view.getId() == R.id.note_timestamp) {
                String due = cursor.getString(column);
                String today = ReviewSchedule.today();
                tv.setText(due != null && due.compareTo(today) < 0
                        ? getString(R.string.overdue_date, due) : getString(R.string.due_today));
            } else {
                String custom = StudyData.text(cursor, column);
                String title = StudyData.text(cursor, cursor.getColumnIndexOrThrow(Notes.COLUMN_NAME_TITLE));
                tv.setText(custom.isEmpty() ? StudyUi.displayTitle(this, title) : custom);
            }
            return true;
        });
        list.setAdapter(reviewTabAdapter);
        list.setOnItemClickListener((parent, view, position, id) -> openReviewActivity(id));
    }

    private void setupSearch() {
        searchClear.setOnClickListener(v -> searchInput.setText(""));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                searchClear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                refresh(SEARCH_DEBOUNCE_MS);
            }
        });
    }

    private void setupNavigation() {
        findViewById(R.id.nav_notes).setOnClickListener(v -> selectTab(TAB_NOTES));
        findViewById(R.id.nav_review).setOnClickListener(v -> selectTab(TAB_REVIEW));
        findViewById(R.id.nav_stats).setOnClickListener(v -> selectTab(TAB_STATS));
    }

    private void selectTab(int tab) {
        currentTab = tab;
        tabNotesContainer.setVisibility(tab == TAB_NOTES ? View.VISIBLE : View.GONE);
        tabReviewContainer.setVisibility(tab == TAB_REVIEW ? View.VISIBLE : View.GONE);
        tabStatsContainer.setVisibility(tab == TAB_STATS ? View.VISIBLE : View.GONE);
        fabNew.setVisibility(tab == TAB_NOTES ? View.VISIBLE : View.GONE);
        btnSort.setVisibility(tab == TAB_NOTES ? View.VISIBLE : View.GONE);
        btnCourses.setVisibility(tab == TAB_NOTES ? View.VISIBLE : View.GONE);

        if (tab == TAB_NOTES) {
            topTitle.setText(R.string.app_name);
        } else if (tab == TAB_REVIEW) {
            topTitle.setText(R.string.review_today);
        } else {
            topTitle.setText("学习统计");
        }

        int active = StudyTheme.color(this, R.attr.studyPrimary);
        int inactive = StudyTheme.color(this, R.attr.studyMuted);
        styleNavItem(navNotes, tab == TAB_NOTES, active, inactive);
        styleNavItem(navReview, tab == TAB_REVIEW, active, inactive);
        styleNavItem(navStats, tab == TAB_STATS, active, inactive);
        refresh(0);
    }

    private void setNavIcon(TextView tab, int drawableRes, int sizePx) {
        Drawable d = getDrawable(drawableRes);
        if (d != null) {
            d = d.mutate();
            d.setBounds(0, 0, sizePx, sizePx);
            tab.setCompoundDrawablesRelative(null, d, null, null);
        }
    }

    private void styleNavItem(TextView tab, boolean selected, int active, int inactive) {
        int c = selected ? active : inactive;
        tab.setTextColor(c);
        tab.setCompoundDrawableTintList(ColorStateList.valueOf(c));
    }

    private void showSortMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, "按修改时间");
        menu.getMenu().add(0, 2, 1, "按创建时间");
        menu.getMenu().add(0, 3, 2, "按标题排序");
        menu.getMenu().add(0, 4, 3, "按卡片颜色");
        menu.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1) {
                StudyPrefs.setSortMode(this, StudyPrefs.SORT_MODIFIED);
            } else if (id == 2) {
                StudyPrefs.setSortMode(this, StudyPrefs.SORT_CREATED);
            } else if (id == 3) {
                StudyPrefs.setSortMode(this, StudyPrefs.SORT_TITLE);
            } else if (id == 4) {
                StudyPrefs.setSortMode(this, StudyPrefs.SORT_COLOR);
            }
            refresh(0);
            return true;
        });
        menu.show();
    }

    private String sortDisplayName(String mode) {
        if (StudyPrefs.SORT_CREATED.equals(mode)) {
            return "按创建时间";
        }
        if (StudyPrefs.SORT_TITLE.equals(mode)) {
            return "按标题";
        }
        if (StudyPrefs.SORT_COLOR.equals(mode)) {
            return "按颜色";
        }
        return "按修改时间";
    }

    private void showCreateSheet() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView heading = new TextView(this);
        heading.setText("新建内容");
        heading.setTextSize(16);
        heading.setTextColor(StudyTheme.color(this, R.attr.studyText));
        heading.setPadding(0, 0, 0, StudyUi.dp(this, 10));
        box.addView(heading);

        final Dialog[] sheet = new Dialog[1];
        box.addView(sheetRow("新建普通笔记", "记录课堂要点与总结", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            createNote(Intent.ACTION_INSERT, Notes.TYPE_TEXT);
        }));
        box.addView(sheetRow("新建待办清单", "可视化勾选与完成度进度条", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            createNote(Intent.ACTION_INSERT, Notes.TYPE_CHECKLIST);
        }));
        box.addView(sheetRow("从剪贴板新建", "将剪贴板内容直接转为笔记", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            createNote(Intent.ACTION_PASTE, Notes.TYPE_TEXT);
        }));
        sheet[0] = StudyUi.showBottomSheet(this, box);
    }

    private void showNoteActionSheet(StudyData.Note note) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView heading = new TextView(this);
        heading.setText(StudyUi.displayTitle(this, note.title));
        heading.setTextSize(16);
        heading.setMaxLines(1);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setTextColor(StudyTheme.color(this, R.attr.studyText));
        heading.setPadding(0, 0, 0, StudyUi.dp(this, 10));
        box.addView(heading);

        final Dialog[] sheet = new Dialog[1];
        box.addView(sheetRow(note.pinned ? "取消置顶" : "置顶笔记",
                note.pinned ? "恢复按常规排序" : "始终显示在瀑布流最前方", () -> {
                    if (sheet[0] != null) sheet[0].dismiss();
                    StudyData.updatePin(getContentResolver(), note.id, !note.pinned);
                    refresh(0);
                }));
        box.addView(sheetRow("更换卡片底色", "自定义柔和便签底色", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            StudyUi.showColorPickerSheet(this, note.cardColor, color -> {
                StudyData.updateCardColor(getContentResolver(), note.id, color);
                refresh(0);
            });
        }));
        box.addView(sheetRow("修改标题", "快速重命名该笔记", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            startActivity(new Intent(this, TitleEditor.class).setData(StudyData.noteUri(note.id)));
        }));
        box.addView(sheetRow("复制正文", "复制内容到系统剪贴板", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(note.title, note.body));
                StudyUi.message(this, R.string.note_copied);
            }
        }));
        box.addView(sheetRow("删除笔记", "可 5 秒内撤销恢复", () -> {
            if (sheet[0] != null) sheet[0].dismiss();
            scheduleDelayedDelete(note);
        }));
        sheet[0] = StudyUi.showBottomSheet(this, box);
    }

    private View sheetRow(String title, String sub, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(StudyUi.roundedRect(
                StudyTheme.color(this, R.attr.studySurfaceAlt), 0, 0, StudyUi.dp(this, 12)));
        int p = StudyUi.dp(this, 12);
        row.setPadding(p, StudyUi.dp(this, 10), p, StudyUi.dp(this, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = StudyUi.dp(this, 8);
        row.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(14.5f);
        tvTitle.setTextColor(StudyTheme.color(this, R.attr.studyText));
        row.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(sub);
        tvSub.setTextSize(12f);
        tvSub.setTextColor(StudyTheme.color(this, R.attr.studyMuted));
        tvSub.setPadding(0, StudyUi.dp(this, 2), 0, 0);
        row.addView(tvSub);

        row.setOnClickListener(v -> action.run());
        return row;
    }

    private void createNote(String action, int noteType) {
        Intent intent = new Intent(this, NoteEditor.class)
                .setAction(action)
                .setData(Notes.CONTENT_URI)
                .putExtra(NoteEditor.EXTRA_NOTE_TYPE, noteType);
        if (selectedCourse > StudyData.UNFILED) {
            intent.putExtra(NoteEditor.EXTRA_COURSE, selectedCourse);
        }
        startActivity(intent);
    }

    private void openReviewActivity(long planId) {
        Intent intent = new Intent(this, ReviewActivity.class);
        if (planId > 0) {
            intent.putExtra(Reviews.PLAN_ID, planId);
        }
        startActivity(intent);
    }

    private void scheduleDelayedDelete(StudyData.Note note) {
        commitPendingDelete();
        pendingDeleteId = note.id;
        adapter.hideNote(note.id);
        updateEmptyAndCount(searchInput.getText().toString().trim());
        undoMessage.setText(getString(R.string.undo_deleted_format, StudyUi.displayTitle(this, note.title)));
        undoBar.setVisibility(View.VISIBLE);
        main.removeCallbacks(commitPendingDeleteTask);
        main.postDelayed(commitPendingDeleteTask, UNDO_DELAY_MS);
    }

    private void cancelPendingDelete() {
        main.removeCallbacks(commitPendingDeleteTask);
        if (pendingDeleteId > 0) {
            adapter.unhideNote(pendingDeleteId);
            pendingDeleteId = -1;
            undoBar.setVisibility(View.GONE);
            updateEmptyAndCount(searchInput.getText().toString().trim());
        }
    }

    private void commitPendingDelete() {
        main.removeCallbacks(commitPendingDeleteTask);
        if (pendingDeleteId > 0) {
            long idToDelete = pendingDeleteId;
            pendingDeleteId = -1;
            undoBar.setVisibility(View.GONE);
            io.execute(() -> {
                try {
                    getContentResolver().delete(StudyData.noteUri(idToDelete), null, null);
                } catch (RuntimeException ignored) {
                }
            });
        }
    }

    private void seedDemoData() {
        btnSeedDemo.setEnabled(false);
        io.execute(() -> {
            try {
                int added = DemoDataSeeder.seed(getContentResolver());
                main.post(() -> {
                    btnSeedDemo.setEnabled(true);
                    StudyUi.messageText(this, "已填充 " + added + " 篇示例笔记与复习题");
                    refresh(0);
                });
            } catch (RuntimeException failure) {
                main.post(() -> {
                    btnSeedDemo.setEnabled(true);
                    StudyUi.error(this, R.string.save_error, failure);
                });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!StudyTheme.themeSignature(this).equals(appliedThemeSignature)) {
            recreate();
            return;
        }
        refresh(0);
    }

    @Override
    protected void onStop() {
        commitPendingDelete();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(STATE_COURSE, selectedCourse);
        state.putInt(STATE_TAB, currentTab);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        main.removeCallbacks(loadTask);
        commitPendingDelete();
        getContentResolver().unregisterContentObserver(observer);
        reviewTabAdapter.changeCursor(null);
        io.shutdownNow();
        super.onDestroy();
    }

    private void refresh(long delayMs) {
        main.removeCallbacks(loadTask);
        if (delayMs <= 0) {
            loadTask.run();
        } else {
            main.postDelayed(loadTask, delayMs);
        }
    }

    private void loadData() {
        final int version = ++loadVersion;
        final String query = searchInput.getText().toString();
        final long course = selectedCourse;
        final String sortMode = StudyPrefs.getSortMode(this);

        io.execute(() -> {
            List<StudyData.Course> courses = new ArrayList<>();
            List<StudyData.Note> notes = new ArrayList<>();
            Bundle stats = null;
            Map<Long, Integer> courseCounts = new HashMap<>();
            Cursor reviewCursor = null;
            RuntimeException failure = null;

            try {
                courses = StudyData.courses(getContentResolver());
                long effectiveCourse = course;
                if (effectiveCourse > StudyData.UNFILED) {
                    boolean exists = false;
                    for (StudyData.Course c : courses) {
                        if (c.id == effectiveCourse) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) {
                        effectiveCourse = StudyData.ALL_COURSES;
                    }
                }
                notes = StudyData.queryNotes(getContentResolver(), query, effectiveCourse, sortMode);
                stats = StudyData.stats(getContentResolver());
                courseCounts = StudyData.courseNoteCounts(getContentResolver());
                String today = ReviewSchedule.today();
                reviewCursor = getContentResolver().query(Reviews.PLANS_URI,
                        new String[]{Reviews._ID, Reviews.QUESTION, Notes.COLUMN_NAME_TITLE, Reviews.DUE_ON},
                        "due_on <= ?", new String[]{today}, null);
                final long finalCourse = effectiveCourse;
                final List<StudyData.Course> finalCourses = courses;
                final List<StudyData.Note> finalNotes = notes;
                final Bundle finalStats = stats;
                final Map<Long, Integer> finalCounts = courseCounts;
                final Cursor finalReviewCursor = reviewCursor;

                main.post(() -> {
                    if (destroyed || version != loadVersion) {
                        if (finalReviewCursor != null) {
                            finalReviewCursor.close();
                        }
                        return;
                    }
                    selectedCourse = finalCourse;
                    bindCourseChips(finalCourses);
                    Map<Long, String> nameMap = new HashMap<>();
                    for (StudyData.Course c : finalCourses) {
                        nameMap.put(c.id, c.name);
                    }
                    adapter.submit(finalNotes, nameMap, query);
                    sortLabel.setText(sortDisplayName(sortMode));
                    updateEmptyAndCount(query.trim());
                    bindReviewBanner(finalStats);
                    StudyUi.bindReviewMetrics(this, finalStats);
                    reviewTabAdapter.changeCursor(finalReviewCursor);
                    if (currentTab == TAB_STATS) {
                        StatsView.bind(this, statsContent, finalStats, finalCourses, finalCounts);
                    }
                });
            } catch (RuntimeException e) {
                failure = e;
                if (reviewCursor != null) {
                    reviewCursor.close();
                }
                final RuntimeException finalFailure = failure;
                main.post(() -> {
                    if (!destroyed && version == loadVersion) {
                        StudyUi.error(this, R.string.load_error, finalFailure);
                    }
                });
            }
        });
    }

    private void bindCourseChips(List<StudyData.Course> courses) {
        courseChips.removeAllViews();
        courseChips.addView(makeChip(getString(R.string.all_courses), StudyData.ALL_COURSES));
        courseChips.addView(makeChip(getString(R.string.unfiled), StudyData.UNFILED));
        for (StudyData.Course c : courses) {
            courseChips.addView(makeChip(c.name, c.id));
        }
    }

    private View makeChip(String label, long courseId) {
        boolean selected = (courseId == selectedCourse);
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(12.5f);
        int bg = selected ? StudyTheme.color(this, R.attr.studyPrimary)
                : StudyTheme.color(this, R.attr.studySurface);
        int fg = selected ? StudyTheme.color(this, R.attr.studyOnPrimary)
                : StudyTheme.color(this, R.attr.studyMuted);
        int stroke = selected ? bg : StudyTheme.color(this, R.attr.studyOutline);
        chip.setTextColor(fg);
        chip.setBackground(StudyUi.roundedRect(bg, stroke, StudyUi.dp(this, 1), StudyUi.dp(this, 999)));
        chip.setPadding(StudyUi.dp(this, 13), StudyUi.dp(this, 6), StudyUi.dp(this, 13), StudyUi.dp(this, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = StudyUi.dp(this, 7);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> {
            if (selectedCourse != courseId) {
                selectedCourse = courseId;
                refresh(0);
            }
        });
        return chip;
    }

    private void updateEmptyAndCount(String trimmedQuery) {
        int count = adapter.visibleCount();
        if (!trimmedQuery.isEmpty()) {
            notesCount.setText(getString(R.string.search_result_count_format, count));
        } else {
            notesCount.setText(getString(R.string.study_notes_count, count));
        }

        if (count == 0) {
            emptyContainer.setVisibility(View.VISIBLE);
            if (!trimmedQuery.isEmpty()) {
                emptyText.setText(getString(R.string.search_no_match_format, trimmedQuery));
                btnSeedDemo.setVisibility(View.GONE);
            } else if (selectedCourse != StudyData.ALL_COURSES) {
                emptyText.setText("当前课程分类下还没有笔记");
                btnSeedDemo.setVisibility(View.GONE);
            } else {
                emptyText.setText("还没有笔记，点击右下角「新建」或一键填充示例数据体验全部亮点");
                btnSeedDemo.setVisibility(View.VISIBLE);
            }
        } else {
            emptyContainer.setVisibility(View.GONE);
        }
    }

    private void bindReviewBanner(Bundle stats) {
        int dueToday = stats == null ? 0 : stats.getInt(Reviews.DUE_TODAY);
        int overdue = stats == null ? 0 : stats.getInt(Reviews.OVERDUE);
        int completed = stats == null ? 0 : stats.getInt(Reviews.COMPLETED);
        int streak = stats == null ? 0 : stats.getInt(Reviews.STREAK_DAYS);
        int pending = dueToday + overdue;
        int totalToday = pending + completed;

        int primary = StudyTheme.color(this, R.attr.studyPrimary);
        int onPrimary = StudyTheme.color(this, R.attr.studyOnPrimary);
        int accent = StudyTheme.color(this, R.attr.studyAccent);
        int accentTint = StudyTheme.color(this, R.attr.studyAccentTint);
        int success = StudyTheme.color(this, R.attr.studySuccess);
        int successTint = StudyTheme.color(this, R.attr.studySuccessTint);
        int outline = StudyTheme.color(this, R.attr.studyOutline);
        int text = StudyTheme.color(this, R.attr.studyText);
        int heroStart = StudyTheme.color(this, R.attr.studyHeroStart);
        int heroEnd = StudyTheme.color(this, R.attr.studyHeroEnd);

        float ratio = totalToday == 0 ? 0f : (completed / (float) totalToday);
        GradientDrawable bannerBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{heroStart, heroEnd});
        bannerBg.setCornerRadius(StudyUi.dp(this, 14));
        bannerBg.setStroke(StudyUi.dp(this, 1), outline);

        int barColor;
        if (overdue > 0) {
            // Overdue state
            bannerBg.setColors(new int[]{accentTint, heroEnd});
            barColor = accent;
            reviewRing.setData(ratio, completed + "/" + totalToday, accent, outline, accent);
            reviewBannerTitle.setText(getString(R.string.review_pending_title_format, pending));
            reviewOverduePill.setVisibility(View.VISIBLE);
            reviewOverduePill.setText(getString(R.string.review_overdue_pill_format, overdue));
            reviewOverduePill.setTextColor(Color.WHITE);
            reviewOverduePill.setBackground(StudyUi.roundedRect(accent, 0, 0, StudyUi.dp(this, 999)));
            reviewBannerSub.setText(getString(R.string.review_streak_eta_format, streak, Math.max(1, pending)));
            reviewBannerAction.setText("优先复习");
            reviewBannerAction.setTextColor(Color.WHITE);
            reviewBannerAction.setBackground(StudyUi.roundedRect(accent, 0, 0, StudyUi.dp(this, 999)));
        } else if (pending > 0) {
            // Due state
            barColor = primary;
            reviewRing.setData(ratio, completed + "/" + totalToday, primary, outline, text);
            reviewBannerTitle.setText(getString(R.string.review_pending_title_format, pending));
            reviewOverduePill.setVisibility(View.GONE);
            reviewBannerSub.setText(getString(R.string.review_streak_eta_format, streak, Math.max(1, pending)));
            reviewBannerAction.setText(R.string.action_start);
            reviewBannerAction.setTextColor(onPrimary);
            reviewBannerAction.setBackground(StudyUi.roundedRect(primary, 0, 0, StudyUi.dp(this, 999)));
        } else if (completed > 0) {
            // Completed today state
            bannerBg.setColors(new int[]{successTint, heroStart});
            barColor = success;
            ratio = 1f;
            reviewRing.setData(1f, "✓", success, outline, success);
            reviewBannerTitle.setText("今日复习已完成 ✓");
            reviewOverduePill.setVisibility(View.GONE);
            reviewBannerSub.setText(getString(R.string.review_completed_sub_format, Math.max(1, streak), completed));
            reviewBannerAction.setText("回顾");
            reviewBannerAction.setTextColor(success);
            reviewBannerAction.setBackground(StudyUi.roundedRect(
                    Color.TRANSPARENT, success, StudyUi.dp(this, 1), StudyUi.dp(this, 999)));
        } else {
            // Idle (no plans due)
            barColor = primary;
            reviewRing.setData(0f, "0", primary, outline, text);
            reviewBannerTitle.setText("今日暂无到期复习");
            reviewOverduePill.setVisibility(View.GONE);
            reviewBannerSub.setText("打开任意笔记点击「加入复习」即可开启间隔记忆");
            reviewBannerAction.setText("查看");
            reviewBannerAction.setTextColor(primary);
            reviewBannerAction.setBackground(StudyUi.roundedRect(
                    Color.TRANSPARENT, primary, StudyUi.dp(this, 1), StudyUi.dp(this, 999)));
        }

        reviewBanner.setBackground(bannerBg);
        reviewEdgeTrack.setBackgroundColor(outline);
        reviewEdgeFill.setBackgroundColor(barColor);
        ((LinearLayout.LayoutParams) reviewEdgeFill.getLayoutParams()).weight = ratio;
        ((LinearLayout.LayoutParams) reviewEdgeRest.getLayoutParams()).weight = Math.max(0f, 1f - ratio);
        reviewEdgeFill.requestLayout();
    }
}
