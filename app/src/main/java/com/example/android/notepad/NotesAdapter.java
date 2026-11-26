package com.example.android.notepad;

import android.content.Context;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class NotesAdapter extends RecyclerView.Adapter<NotesAdapter.Holder> {
    interface Listener {
        void onClick(StudyData.Note note);
        void onLongClick(StudyData.Note note);
    }

    private final Context context;
    private final Listener listener;
    private final List<StudyData.Note> allItems = new ArrayList<>();
    private final List<StudyData.Note> visibleItems = new ArrayList<>();
    private final Set<Long> hiddenIds = new HashSet<>();
    private final Map<Long, String> courseNames = new HashMap<>();
    private final Map<Long, String> renderedCourseNames = new HashMap<>();
    private String keyword = "";
    private String renderedKeyword = "";

    NotesAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        setHasStableIds(true);
    }

    void submit(List<StudyData.Note> notes, Map<Long, String> courses, String query) {
        allItems.clear();
        allItems.addAll(notes);
        courseNames.clear();
        courseNames.putAll(courses);
        keyword = query == null ? "" : query.trim();
        rebuildVisible();
    }

    void hideNote(long id) {
        hiddenIds.add(id);
        rebuildVisible();
    }

    void unhideNote(long id) {
        if (hiddenIds.remove(id)) {
            rebuildVisible();
        }
    }

    int visibleCount() {
        return visibleItems.size();
    }

    StudyData.Note itemAt(int position) {
        return visibleItems.get(position);
    }

    private void rebuildVisible() {
        List<StudyData.Note> oldItems = new ArrayList<>(visibleItems);
        Map<Long, String> oldCourses = new HashMap<>(renderedCourseNames);
        String oldKeyword = renderedKeyword;

        List<StudyData.Note> newItems = new ArrayList<>();
        for (StudyData.Note n : allItems) {
            if (!hiddenIds.contains(n.id)) {
                newItems.add(n);
            }
        }

        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldItems.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                return oldItems.get(oldPos).id == newItems.get(newPos).id;
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                StudyData.Note o = oldItems.get(oldPos);
                StudyData.Note n = newItems.get(newPos);
                return o.pinned == n.pinned
                        && o.noteType == n.noteType
                        && o.cardColor == n.cardColor
                        && o.courseId == n.courseId
                        && o.modified == n.modified
                        && Objects.equals(o.title, n.title)
                        && Objects.equals(o.body, n.body)
                        && Objects.equals(oldCourses.get(o.courseId), courseNames.get(n.courseId))
                        && Objects.equals(oldKeyword, keyword);
            }
        });

        visibleItems.clear();
        visibleItems.addAll(newItems);
        renderedCourseNames.clear();
        renderedCourseNames.putAll(courseNames);
        renderedKeyword = keyword;
        diff.dispatchUpdatesTo(this);
    }

    @Override
    public long getItemId(int position) {
        return visibleItems.get(position).id;
    }

    @Override
    public int getItemCount() {
        return visibleItems.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.noteslist_item, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        StudyData.Note note = visibleItems.get(position);
        int bg = StudyTheme.cardColor(context, note.cardColor);
        int outline = StudyTheme.color(context, R.attr.studyOutline);
        int primary = StudyTheme.color(context, R.attr.studyPrimary);
        int accent = StudyTheme.color(context, R.attr.studyAccent);
        int accentTint = StudyTheme.color(context, R.attr.studyAccentTint);
        int tint = StudyTheme.color(context, R.attr.studyTint);
        int textColor = StudyTheme.color(context, R.attr.studyText);
        int muted = StudyTheme.color(context, R.attr.studyMuted);
        int success = StudyTheme.color(context, R.attr.studySuccess);

        h.root.setBackground(StudyUi.roundedRect(bg, outline, StudyUi.dp(context, 1), StudyUi.dp(context, 14)));
        h.strip.setBackgroundColor(StudyTheme.courseStripColor(context, note.courseId));

        String titleStr = StudyUi.displayTitle(context, note.title);
        h.title.setText(highlight(titleStr, keyword, accentTint, accent));
        h.pinIcon.setVisibility(note.pinned ? View.VISIBLE : View.GONE);

        if (note.isChecklist()) {
            h.typeBadge.setVisibility(View.VISIBLE);
            h.typeBadge.setTextColor(primary);
            h.typeBadge.setBackground(StudyUi.roundedRect(tint, 0, 0, StudyUi.dp(context, 6)));
            h.preview.setVisibility(View.GONE);
            h.checklistBox.setVisibility(View.VISIBLE);
            bindChecklistCard(h, note, primary, success, textColor, muted, outline, accentTint, accent);
        } else {
            h.typeBadge.setVisibility(View.GONE);
            h.checklistBox.setVisibility(View.GONE);
            h.progressBox.setVisibility(View.GONE);
            String body = note.body == null ? "" : note.body.trim();
            if (body.isEmpty()) {
                h.preview.setVisibility(View.GONE);
            } else {
                h.preview.setVisibility(View.VISIBLE);
                h.preview.setText(highlight(body, keyword, accentTint, accent));
            }
        }

        String courseName = courseNames.get(note.courseId);
        if (courseName != null && !courseName.isEmpty()) {
            h.course.setVisibility(View.VISIBLE);
            h.course.setText(courseName);
            h.course.setTextColor(primary);
            h.course.setBackground(StudyUi.roundedRect(tint, 0, 0, StudyUi.dp(context, 6)));
        } else {
            h.course.setVisibility(View.GONE);
        }

        h.timestamp.setText(StudyUi.formatTimestamp(note.modified));
        h.itemView.setOnClickListener(v -> listener.onClick(note));
        h.itemView.setOnLongClickListener(v -> {
            listener.onLongClick(note);
            return true;
        });
    }

    private void bindChecklistCard(Holder h, StudyData.Note note, int primary, int success,
            int textColor, int muted, int outline, int accentTint, int accent) {
        StudyData.ChecklistProgress prog = StudyData.checklistProgress(note.body);
        h.checklistBox.removeAllViews();

        int maxShow = Math.min(4, prog.items.size());
        for (int i = 0; i < maxShow; i++) {
            StudyData.ChecklistItem item = prog.items.get(i);
            TextView tv = new TextView(context);
            tv.setTextSize(12f);
            tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            String prefix = item.checked ? "☑ " : "☐ ";
            CharSequence highlighted = highlight(prefix + item.text, keyword, accentTint, accent);
            tv.setText(highlighted);
            tv.setTextColor(item.checked ? muted : textColor);
            if (item.checked) {
                tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            tv.setPadding(0, StudyUi.dp(context, 2), 0, StudyUi.dp(context, 2));
            h.checklistBox.addView(tv);
        }
        if (prog.total > maxShow) {
            TextView more = new TextView(context);
            more.setText(context.getString(R.string.checklist_more_items, prog.total - maxShow));
            more.setTextSize(11f);
            more.setTextColor(muted);
            more.setPadding(0, StudyUi.dp(context, 2), 0, 0);
            h.checklistBox.addView(more);
        }

        if (prog.total > 0) {
            h.progressBox.setVisibility(View.VISIBLE);
            int pct = prog.percent();
            boolean allDone = prog.done == prog.total;
            int barColor = allDone ? success : primary;
            h.progressText.setText(context.getString(R.string.checklist_progress_format, prog.done, prog.total));
            h.progressText.setTextColor(allDone ? success : muted);
            h.progressPct.setText(context.getString(R.string.percent_format, pct));
            h.progressPct.setTextColor(barColor);

            h.progressTrack.setBackground(StudyUi.roundedRect(outline, 0, 0, StudyUi.dp(context, 3)));
            h.progressFill.setBackground(StudyUi.roundedRect(barColor, 0, 0, StudyUi.dp(context, 3)));
            float ratio = prog.done / (float) prog.total;
            ((LinearLayout.LayoutParams) h.progressFill.getLayoutParams()).weight = ratio;
            ((LinearLayout.LayoutParams) h.progressRest.getLayoutParams()).weight = Math.max(0f, 1f - ratio);
            h.progressFill.requestLayout();
        } else {
            h.progressBox.setVisibility(View.GONE);
        }
    }

    private CharSequence highlight(String source, String query, int bgColor, int fgColor) {
        if (source == null || source.isEmpty() || query == null || query.isEmpty()) {
            return source == null ? "" : source;
        }
        String lowerSrc = source.toLowerCase(Locale.ROOT);
        String lowerQ = query.toLowerCase(Locale.ROOT);
        int index = lowerSrc.indexOf(lowerQ);
        if (index < 0) {
            return source;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder(source);
        while (index >= 0) {
            int end = index + lowerQ.length();
            sb.setSpan(new BackgroundColorSpan(bgColor), index, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(fgColor), index, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            index = lowerSrc.indexOf(lowerQ, end);
        }
        return sb;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final View root;
        final View strip;
        final TextView title;
        final TextView typeBadge;
        final ImageView pinIcon;
        final TextView preview;
        final LinearLayout checklistBox;
        final View progressBox;
        final TextView progressText;
        final TextView progressPct;
        final View progressTrack;
        final View progressFill;
        final View progressRest;
        final TextView course;
        final TextView timestamp;

        Holder(View view) {
            super(view);
            root = view.findViewById(R.id.card_root);
            strip = view.findViewById(R.id.card_strip);
            title = view.findViewById(android.R.id.text1);
            typeBadge = view.findViewById(R.id.card_type_badge);
            pinIcon = view.findViewById(R.id.card_pin_icon);
            preview = view.findViewById(R.id.card_preview);
            checklistBox = view.findViewById(R.id.card_checklist_box);
            progressBox = view.findViewById(R.id.card_progress_box);
            progressText = view.findViewById(R.id.card_progress_text);
            progressPct = view.findViewById(R.id.card_progress_pct);
            progressTrack = view.findViewById(R.id.card_progress_track);
            progressFill = view.findViewById(R.id.card_progress_fill);
            progressRest = view.findViewById(R.id.card_progress_rest);
            course = view.findViewById(R.id.card_course);
            timestamp = view.findViewById(R.id.note_timestamp);
        }
    }
}
