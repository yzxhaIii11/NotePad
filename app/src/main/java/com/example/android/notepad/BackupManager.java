package com.example.android.notepad;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.android.notepad.NotePad.Courses;
import com.example.android.notepad.NotePad.Notes;
import com.example.android.notepad.NotePad.Reviews;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class BackupManager {
    private static final int BACKUP_VERSION = 5;

    private BackupManager() {}

    static String formatSingleNoteMarkdown(StudyData.Note note, String courseName) {
        StringBuilder sb = new StringBuilder();
        String title = note.title.trim().isEmpty() ? "未命名笔记" : note.title.trim();
        sb.append("# ").append(title).append("\n\n");
        if (courseName != null && !courseName.isEmpty()) {
            sb.append("- 课程：").append(courseName).append('\n');
        }
        if (note.modified > 0) {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            sb.append("- 更新时间：").append(fmt.format(new Date(note.modified))).append('\n');
        }
        sb.append('\n').append(note.body == null ? "" : note.body).append('\n');
        return sb.toString();
    }

    static String formatSingleNotePlainText(StudyData.Note note, String courseName) {
        StringBuilder sb = new StringBuilder();
        String title = note.title.trim().isEmpty() ? "未命名笔记" : note.title.trim();
        sb.append(title).append('\n');
        if (courseName != null && !courseName.isEmpty()) {
            sb.append("课程：").append(courseName).append('\n');
        }
        if (note.modified > 0) {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            sb.append("更新时间：").append(fmt.format(new Date(note.modified))).append('\n');
        }
        sb.append("\n").append(note.body == null ? "" : note.body).append('\n');
        return sb.toString();
    }

    static String exportBackupJson(ContentResolver resolver) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", BACKUP_VERSION);
        root.put("exported_at", System.currentTimeMillis());

        JSONArray coursesArr = new JSONArray();
        for (StudyData.Course c : StudyData.courses(resolver)) {
            JSONObject obj = new JSONObject();
            obj.put("id", c.id);
            obj.put("name", c.name);
            coursesArr.put(obj);
        }
        root.put("courses", coursesArr);

        JSONArray notesArr = new JSONArray();
        try (Cursor c = resolver.query(Notes.CONTENT_URI, StudyData.LIST_COLUMNS, null, null, "_id ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    JSONObject obj = new JSONObject();
                    obj.put("id", c.getLong(0));
                    obj.put("title", StudyData.text(c, 1));
                    obj.put("note", StudyData.text(c, 2));
                    obj.put("modified", c.getLong(3));
                    obj.put("created", c.getLong(4));
                    if (!c.isNull(5)) {
                        obj.put("category_id", c.getLong(5));
                    }
                    obj.put("pinned", c.getInt(6));
                    obj.put("note_type", c.getInt(7));
                    obj.put("card_color", c.getInt(8));
                    notesArr.put(obj);
                }
            }
        }
        root.put("notes", notesArr);

        JSONArray plansArr = new JSONArray();
        String[] planCols = {Reviews._ID, Reviews.NOTE_ID, Reviews.QUESTION,
                Reviews.LEVEL, Reviews.DUE_ON, Reviews.ROUND};
        try (Cursor c = resolver.query(Reviews.PLANS_URI, planCols, null, null, "p._id ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    JSONObject obj = new JSONObject();
                    obj.put("id", c.getLong(0));
                    obj.put("note_id", c.getLong(1));
                    obj.put("question", StudyData.text(c, 2));
                    obj.put("level", c.getInt(3));
                    obj.put("due_on", StudyData.text(c, 4));
                    obj.put("round", c.getLong(5));
                    plansArr.put(obj);
                }
            }
        }
        root.put("review_plans", plansArr);

        JSONArray logsArr = new JSONArray();
        String[] logCols = {Reviews.PLAN_ID, Reviews.ROUND, Reviews.RATING,
                Reviews.REVIEWED_AT, Reviews.REVIEWED_ON, Reviews.NEXT_DUE_ON};
        try (Cursor c = resolver.query(Reviews.LOGS_URI, logCols, null, null, "_id ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    JSONObject obj = new JSONObject();
                    obj.put("plan_id", c.getLong(0));
                    obj.put("round", c.getLong(1));
                    obj.put("rating", c.getInt(2));
                    obj.put("reviewed_at", c.getLong(3));
                    obj.put("reviewed_on", StudyData.text(c, 4));
                    obj.put("next_due_on", StudyData.text(c, 5));
                    logsArr.put(obj);
                }
            }
        }
        root.put("review_logs", logsArr);
        return root.toString(2);
    }

    static int restoreIntoDatabase(SQLiteDatabase db, String json) {
        try {
            JSONObject root = new JSONObject(json);
            JSONArray coursesArr = root.optJSONArray("courses");
            JSONArray notesArr = root.optJSONArray("notes");
            JSONArray plansArr = root.optJSONArray("review_plans");
            JSONArray logsArr = root.optJSONArray("review_logs");
            if (notesArr == null) {
                throw new IllegalArgumentException("Invalid backup format: missing notes array");
            }

            db.beginTransaction();
            try {
                db.delete(Reviews.LOGS_TABLE, null, null);
                db.delete(Reviews.PLANS_TABLE, null, null);
                db.delete(Notes.TABLE_NAME, null, null);
                db.delete(Courses.TABLE, null, null);

                Map<Long, Long> courseMap = new HashMap<>();
                if (coursesArr != null) {
                    for (int i = 0; i < coursesArr.length(); i++) {
                        JSONObject c = coursesArr.getJSONObject(i);
                        String name = c.optString("name", "").trim();
                        if (name.isEmpty()) {
                            continue;
                        }
                        ContentValues cv = new ContentValues();
                        cv.put(Courses.NAME, name);
                        long newId = db.insertOrThrow(Courses.TABLE, null, cv);
                        courseMap.put(c.optLong("id", -1), newId);
                    }
                }

                Map<Long, Long> noteMap = new HashMap<>();
                int restoredNotes = 0;
                for (int i = 0; i < notesArr.length(); i++) {
                    JSONObject n = notesArr.getJSONObject(i);
                    ContentValues cv = new ContentValues();
                    cv.put(Notes.COLUMN_NAME_TITLE, n.optString("title", ""));
                    cv.put(Notes.COLUMN_NAME_NOTE, n.optString("note", ""));
                    long now = System.currentTimeMillis();
                    cv.put(Notes.COLUMN_NAME_CREATE_DATE, n.optLong("created", now));
                    cv.put(Notes.COLUMN_NAME_MODIFICATION_DATE, n.optLong("modified", now));
                    if (n.has("category_id") && !n.isNull("category_id")) {
                        Long mapped = courseMap.get(n.optLong("category_id"));
                        if (mapped != null) {
                            cv.put(Notes.COLUMN_NAME_CATEGORY_ID, mapped);
                        }
                    }
                    cv.put(Notes.COLUMN_NAME_PINNED, n.optInt("pinned", 0));
                    cv.put(Notes.COLUMN_NAME_NOTE_TYPE, n.optInt("note_type", Notes.TYPE_TEXT));
                    cv.put(Notes.COLUMN_NAME_CARD_COLOR, n.optInt("card_color", 0));
                    long newId = db.insertOrThrow(Notes.TABLE_NAME, null, cv);
                    noteMap.put(n.optLong("id", -1), newId);
                    restoredNotes++;
                }

                Map<Long, Long> planMap = new HashMap<>();
                if (plansArr != null) {
                    for (int i = 0; i < plansArr.length(); i++) {
                        JSONObject p = plansArr.getJSONObject(i);
                        Long mappedNoteId = noteMap.get(p.optLong("note_id", -1));
                        if (mappedNoteId == null) {
                            continue;
                        }
                        ContentValues cv = new ContentValues();
                        cv.put(Reviews.NOTE_ID, mappedNoteId);
                        cv.put(Reviews.QUESTION, p.optString("question", ""));
                        int level = Math.max(0, Math.min(4, p.optInt("level", 0)));
                        cv.put(Reviews.LEVEL, level);
                        cv.put(Reviews.DUE_ON, p.optString("due_on", ReviewSchedule.today()));
                        cv.put(Reviews.ROUND, p.optLong("round", 0));
                        long newPlanId = db.insertOrThrow(Reviews.PLANS_TABLE, null, cv);
                        planMap.put(p.optLong("id", -1), newPlanId);
                    }
                }

                if (logsArr != null) {
                    for (int i = 0; i < logsArr.length(); i++) {
                        JSONObject l = logsArr.getJSONObject(i);
                        Long mappedPlanId = planMap.get(l.optLong("plan_id", -1));
                        if (mappedPlanId == null) {
                            continue;
                        }
                        ContentValues cv = new ContentValues();
                        cv.put(Reviews.PLAN_ID, mappedPlanId);
                        cv.put(Reviews.ROUND, l.optLong("round", 0));
                        int rating = Math.max(0, Math.min(2, l.optInt("rating", 1)));
                        cv.put(Reviews.RATING, rating);
                        cv.put(Reviews.REVIEWED_AT, l.optLong("reviewed_at", System.currentTimeMillis()));
                        cv.put(Reviews.REVIEWED_ON, l.optString("reviewed_on", ReviewSchedule.today()));
                        cv.put(Reviews.NEXT_DUE_ON, l.optString("next_due_on", ReviewSchedule.today()));
                        db.insertWithOnConflict(Reviews.LOGS_TABLE, null, cv,
                                SQLiteDatabase.CONFLICT_IGNORE);
                    }
                }

                db.setTransactionSuccessful();
                return restoredNotes;
            } finally {
                db.endTransaction();
            }
        } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid backup JSON", e);
        }
    }
}
