package com.example.android.notepad;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;

import com.example.android.notepad.NotePad.Courses;
import com.example.android.notepad.NotePad.Notes;
import com.example.android.notepad.NotePad.Reviews;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class StudyData {
    static final long ALL_COURSES = -1;
    static final long UNFILED = 0;

    static final String[] LIST_COLUMNS = {
            Notes._ID,
            Notes.COLUMN_NAME_TITLE,
            Notes.COLUMN_NAME_NOTE,
            Notes.COLUMN_NAME_MODIFICATION_DATE,
            Notes.COLUMN_NAME_CREATE_DATE,
            Notes.COLUMN_NAME_CATEGORY_ID,
            Notes.COLUMN_NAME_PINNED,
            Notes.COLUMN_NAME_NOTE_TYPE,
            Notes.COLUMN_NAME_CARD_COLOR
    };

    private static final String[] EDIT_COLUMNS = {
            Notes.COLUMN_NAME_TITLE,
            Notes.COLUMN_NAME_NOTE,
            Notes.COLUMN_NAME_CATEGORY_ID,
            Notes.COLUMN_NAME_PINNED,
            Notes.COLUMN_NAME_NOTE_TYPE,
            Notes.COLUMN_NAME_CARD_COLOR,
            Notes.COLUMN_NAME_CREATE_DATE,
            Notes.COLUMN_NAME_MODIFICATION_DATE
    };

    private StudyData() {}

    static Cursor search(ContentResolver resolver, String keyword, long courseId) {
        return search(resolver, keyword, courseId, StudyPrefs.SORT_MODIFIED);
    }

    static Cursor search(ContentResolver resolver, String keyword, long courseId, String sortMode) {
        List<String> conditions = new ArrayList<>();
        List<String> args = new ArrayList<>();
        String trimmed = keyword == null ? "" : keyword.trim();
        if (!trimmed.isEmpty()) {
            conditions.add("(title LIKE ? ESCAPE '!' OR note LIKE ? ESCAPE '!')");
            String pattern = "%" + trimmed.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            args.add(pattern);
            args.add(pattern);
        }
        if (courseId == UNFILED) {
            conditions.add("category_id IS NULL");
        } else if (courseId != ALL_COURSES) {
            conditions.add("category_id = ?");
            args.add(Long.toString(courseId));
        }
        return resolver.query(Notes.CONTENT_URI, LIST_COLUMNS,
                conditions.isEmpty() ? null : TextUtils.join(" AND ", conditions),
                args.toArray(new String[0]), sortClause(sortMode));
    }

    static String sortClause(String sortMode) {
        if (StudyPrefs.SORT_CREATED.equals(sortMode)) {
            return "pinned DESC, created DESC, _id DESC";
        }
        if (StudyPrefs.SORT_TITLE.equals(sortMode)) {
            return "pinned DESC, title COLLATE NOCASE ASC, _id DESC";
        }
        if (StudyPrefs.SORT_COLOR.equals(sortMode)) {
            return "pinned DESC, CASE WHEN card_color = 0 THEN 99 ELSE card_color END ASC, modified DESC, _id DESC";
        }
        return "pinned DESC, " + Notes.DEFAULT_SORT_ORDER + ", _id DESC";
    }

    static List<Note> queryNotes(ContentResolver resolver, String keyword, long courseId, String sortMode) {
        List<Note> list = new ArrayList<>();
        try (Cursor c = search(resolver, keyword, courseId, sortMode)) {
            if (c != null) {
                while (c.moveToNext()) {
                    list.add(new Note(
                            c.getLong(0),
                            text(c, 1),
                            text(c, 2),
                            c.isNull(5) ? UNFILED : c.getLong(5),
                            c.getInt(6) != 0,
                            c.getInt(7),
                            c.getInt(8),
                            c.getLong(4),
                            c.getLong(3)
                    ));
                }
            }
        }
        return list;
    }

    static Uri noteUri(long id) {
        return ContentUris.withAppendedId(Notes.CONTENT_URI, id);
    }

    static Note loadNote(ContentResolver resolver, long id) {
        try (Cursor cursor = resolver.query(noteUri(id), EDIT_COLUMNS, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return null;
            }
            return new Note(
                    id,
                    text(cursor, 0),
                    text(cursor, 1),
                    cursor.isNull(2) ? UNFILED : cursor.getLong(2),
                    cursor.getInt(3) != 0,
                    cursor.getInt(4),
                    cursor.getInt(5),
                    cursor.getLong(6),
                    cursor.getLong(7)
            );
        }
    }

    static Note saveNote(ContentResolver resolver, Note saved, String title, String body,
            long courseId) {
        return saveNote(resolver, saved, title, body, courseId, saved.pinned, saved.noteType, saved.cardColor);
    }

    static Note saveNote(ContentResolver resolver, Note saved, String title, String body,
            long courseId, boolean pinned, int noteType, int cardColor) {
        ContentValues changes = new ContentValues();
        long now = System.currentTimeMillis();
        if (saved.id == 0) {
            if (title.trim().isEmpty() && body.trim().isEmpty()) {
                return saved;
            }
            if (title.trim().isEmpty()) {
                String firstLine = body.trim().split("\n", 2)[0]
                        .replaceFirst("^-\\s*\\[[ xX]]\\s*", "").trim();
                if (!firstLine.isEmpty()) {
                    int characters = firstLine.codePointCount(0, firstLine.length());
                    title = firstLine.substring(0, firstLine.offsetByCodePoints(0, Math.min(30, characters)));
                }
            }
            changes.put(Notes.COLUMN_NAME_TITLE, title);
            changes.put(Notes.COLUMN_NAME_NOTE, body);
            changes.put(Notes.COLUMN_NAME_PINNED, pinned ? 1 : 0);
            changes.put(Notes.COLUMN_NAME_NOTE_TYPE, noteType);
            changes.put(Notes.COLUMN_NAME_CARD_COLOR, cardColor);
            setCourse(changes, courseId);
            Uri uri = resolver.insert(Notes.CONTENT_URI, changes);
            if (uri == null) {
                throw new IllegalStateException("Note insert did not return a URI");
            }
            return new Note(ContentUris.parseId(uri), title, body, courseId, pinned, noteType, cardColor, now, now);
        }

        boolean contentChanged = false;
        if (!saved.title.equals(title)) {
            changes.put(Notes.COLUMN_NAME_TITLE, title);
            contentChanged = true;
        }
        if (!saved.body.equals(body)) {
            changes.put(Notes.COLUMN_NAME_NOTE, body);
            contentChanged = true;
        }
        if (contentChanged) {
            changes.put(Notes.COLUMN_NAME_MODIFICATION_DATE, now);
        }
        if (courseId != saved.courseId) {
            setCourse(changes, courseId);
        }
        if (pinned != saved.pinned) {
            changes.put(Notes.COLUMN_NAME_PINNED, pinned ? 1 : 0);
        }
        if (noteType != saved.noteType) {
            changes.put(Notes.COLUMN_NAME_NOTE_TYPE, noteType);
        }
        if (cardColor != saved.cardColor) {
            changes.put(Notes.COLUMN_NAME_CARD_COLOR, cardColor);
        }
        if (changes.size() != 0 && resolver.update(noteUri(saved.id), changes, null, null) != 1) {
            throw new IllegalStateException("Note no longer exists");
        }
        long modified = contentChanged ? now : saved.modified;
        return new Note(saved.id, title, body, courseId, pinned, noteType, cardColor, saved.created, modified);
    }

    static void updatePin(ContentResolver resolver, long id, boolean pinned) {
        ContentValues values = new ContentValues();
        values.put(Notes.COLUMN_NAME_PINNED, pinned ? 1 : 0);
        resolver.update(noteUri(id), values, null, null);
    }

    static void updateCardColor(ContentResolver resolver, long id, int cardColor) {
        ContentValues values = new ContentValues();
        values.put(Notes.COLUMN_NAME_CARD_COLOR, cardColor);
        resolver.update(noteUri(id), values, null, null);
    }

    private static void setCourse(ContentValues values, long courseId) {
        if (courseId == UNFILED) {
            values.putNull(Notes.COLUMN_NAME_CATEGORY_ID);
        } else {
            values.put(Notes.COLUMN_NAME_CATEGORY_ID, courseId);
        }
    }

    static List<Course> courses(ContentResolver resolver) {
        List<Course> courses = new ArrayList<>();
        try (Cursor cursor = resolver.query(Courses.URI, new String[]{Courses._ID, Courses.NAME},
                null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    courses.add(new Course(cursor.getLong(0), cursor.getString(1)));
                }
            }
        }
        return courses;
    }

    static Map<Long, Integer> courseNoteCounts(ContentResolver resolver) {
        Map<Long, Integer> map = new LinkedHashMap<>();
        try (Cursor c = resolver.query(Notes.CONTENT_URI,
                new String[]{Notes.COLUMN_NAME_CATEGORY_ID}, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    long cid = c.isNull(0) ? UNFILED : c.getLong(0);
                    Integer prev = map.get(cid);
                    map.put(cid, prev == null ? 1 : prev + 1);
                }
            }
        }
        return map;
    }

    static Bundle summary(ContentResolver resolver) {
        return resolver.call(NotePad.AUTHORITY_URI, Reviews.SUMMARY, null, null);
    }

    static Bundle stats(ContentResolver resolver) {
        return resolver.call(NotePad.AUTHORITY_URI, Reviews.STATS, null, null);
    }

    static int restoreBackup(ContentResolver resolver, String json) {
        Bundle request = new Bundle();
        request.putString(Reviews.BACKUP_JSON, json);
        Bundle result = resolver.call(NotePad.AUTHORITY_URI, Reviews.RESTORE_BACKUP, null, request);
        if (result == null) {
            throw new IllegalStateException("Backup restore failed");
        }
        return result.getInt("restored_notes", 0);
    }

    static String planQuestion(ContentResolver resolver, long noteId) {
        try (Cursor cursor = resolver.query(Reviews.PLANS_URI, new String[]{Reviews.QUESTION},
                "note_id = ?", new String[]{Long.toString(noteId)}, null)) {
            return cursor != null && cursor.moveToFirst() ? text(cursor, 0) : null;
        }
    }

    static void savePlan(ContentResolver resolver, long noteId, String question) {
        Bundle request = new Bundle();
        request.putLong(Reviews.NOTE_ID, noteId);
        request.putString(Reviews.QUESTION, question.trim());
        if (resolver.call(NotePad.AUTHORITY_URI, Reviews.SAVE_PLAN, null, request) == null) {
            throw new IllegalStateException("Review plan could not be saved");
        }
    }

    static Bundle ratePlan(ContentResolver resolver, long planId, long round, int rating) {
        Bundle request = new Bundle();
        request.putLong(Reviews.PLAN_ID, planId);
        request.putLong(Reviews.ROUND, round);
        request.putInt(Reviews.RATING, rating);
        Bundle result = resolver.call(NotePad.AUTHORITY_URI, Reviews.RATE_PLAN, null, request);
        if (result == null) {
            throw new IllegalStateException("Review result could not be saved");
        }
        return result;
    }

    static List<ChecklistItem> parseChecklist(String body) {
        List<ChecklistItem> items = new ArrayList<>();
        if (body == null || body.trim().isEmpty()) {
            return items;
        }
        String[] lines = body.split("\r?\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("- [x] ") || line.startsWith("- [X] ")) {
                items.add(new ChecklistItem(true, line.substring(6).trim()));
            } else if (line.equals("- [x]") || line.equals("- [X]")) {
                items.add(new ChecklistItem(true, ""));
            } else if (line.startsWith("- [ ] ")) {
                items.add(new ChecklistItem(false, line.substring(6).trim()));
            } else if (line.equals("- [ ]")) {
                items.add(new ChecklistItem(false, ""));
            } else {
                items.add(new ChecklistItem(false, line));
            }
        }
        return items;
    }

    static String serializeChecklist(List<ChecklistItem> items) {
        StringBuilder sb = new StringBuilder();
        for (ChecklistItem item : items) {
            String text = item.text == null ? "" : item.text.trim();
            if (text.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(item.checked ? "- [x] " : "- [ ] ").append(text);
        }
        return sb.toString();
    }

    static ChecklistProgress checklistProgress(String body) {
        List<ChecklistItem> items = parseChecklist(body);
        int done = 0;
        for (ChecklistItem item : items) {
            if (item.checked) {
                done++;
            }
        }
        return new ChecklistProgress(done, items.size(), items);
    }

    static String text(Cursor cursor, int column) {
        return cursor.isNull(column) ? "" : cursor.getString(column);
    }

    static final class Note {
        final long id;
        final String title;
        final String body;
        final long courseId;
        final boolean pinned;
        final int noteType;
        final int cardColor;
        final long created;
        final long modified;

        Note(long id, String title, String body, long courseId) {
            this(id, title, body, courseId, false, Notes.TYPE_TEXT, 0, 0L, 0L);
        }

        Note(long id, String title, String body, long courseId, boolean pinned,
                int noteType, int cardColor, long created, long modified) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.courseId = courseId;
            this.pinned = pinned;
            this.noteType = noteType;
            this.cardColor = cardColor;
            this.created = created;
            this.modified = modified;
        }

        boolean isChecklist() {
            return noteType == Notes.TYPE_CHECKLIST;
        }
    }

    static final class Course {
        final long id;
        final String name;

        Course(long id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    static final class ChecklistItem {
        boolean checked;
        String text;

        ChecklistItem(boolean checked, String text) {
            this.checked = checked;
            this.text = text;
        }
    }

    static final class ChecklistProgress {
        final int done;
        final int total;
        final List<ChecklistItem> items;

        ChecklistProgress(int done, int total, List<ChecklistItem> items) {
            this.done = done;
            this.total = total;
            this.items = items;
        }

        int percent() {
            return total == 0 ? 0 : Math.round((done * 100f) / total);
        }
    }
}
