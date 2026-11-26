package com.example.android.notepad;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.test.ProviderTestCase2;

import androidx.test.platform.app.InstrumentationRegistry;

import com.example.android.notepad.NotePad.Courses;
import com.example.android.notepad.NotePad.Notes;
import com.example.android.notepad.NotePad.Reviews;

import java.io.File;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

public class StudyNoteDataTest extends ProviderTestCase2<NotePadProvider> {
    public StudyNoteDataTest() {
        super(NotePadProvider.class, NotePad.AUTHORITY);
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        NotePadProviderTest.openEmptyFixture(getProvider());
    }

    @Override
    protected void tearDown() throws Exception {
        getProvider().getOpenHelperForTest().close();
        super.tearDown();
    }

    public void testTitleAndBodySearchTreatsSqlWildcardsAsText() {
        StudyData.Note match = addNote("SQLite 事务", "示例：SQLite 的 100%_! 与 O'Reilly", 0);
        addNote("对照", "100abcx!", 0);
        assertMatch("事务", match.id);
        assertMatch("示例", match.id);
        assertMatch("sqlite", match.id);
        assertMatch("100%_!", match.id);
        assertMatch("O'Reilly", match.id);
        assertMatch("'% OR 1=1", -1);
        try (Cursor all = StudyData.search(getMockContentResolver(), "", StudyData.ALL_COURSES)) {
            assertEquals(2, all.getCount());
        }
    }

    public void testSavingTitleUpdatesModifiedAndAnEmptyBodyKeepsTheNote() {
        ContentResolver resolver = getMockContentResolver();
        StudyData.Note original = addNote("旧标题", "正文", 0);
        ContentValues timestamps = new ContentValues();
        timestamps.put(Notes.COLUMN_NAME_CREATE_DATE, 123L);
        timestamps.put(Notes.COLUMN_NAME_MODIFICATION_DATE, 456L);
        Uri uri = StudyData.noteUri(original.id);
        resolver.update(uri, timestamps, null, null);

        StudyData.Note renamed = StudyData.saveNote(resolver, original, "新标题", original.body, 0);
        assertEquals(original.id, renamed.id);
        long modified = date(uri, Notes.COLUMN_NAME_MODIFICATION_DATE);
        assertTrue(modified > 456L);
        StudyData.saveNote(resolver, renamed, renamed.title, renamed.body, 0);
        assertEquals(modified, date(uri, Notes.COLUMN_NAME_MODIFICATION_DATE));
        StudyData.saveNote(resolver, renamed, renamed.title, "", 0);
        assertEquals("", StudyData.loadNote(resolver, original.id).body);
        assertEquals(123L, date(uri, Notes.COLUMN_NAME_CREATE_DATE));

        StudyData.Note empty = new StudyData.Note(0, "", "", 0);
        assertEquals(0L, StudyData.saveNote(resolver, empty, " ", "\n", 0).id);
        StudyData.Note titleOnly = StudyData.saveNote(resolver, empty, "仅标题", "", 0);
        StudyData.saveNote(resolver, titleOnly, "仅标题", "", 0);
        assertMatch("仅标题", titleOnly.id);
    }

    public void testCourseAndSearchCombineAndDeletingCoursePreservesNotes() {
        ContentResolver resolver = getMockContentResolver();
        ContentValues value = new ContentValues();
        value.put(Courses.NAME, " Android ");
        Uri course = resolver.insert(Courses.URI, value);
        long id = ContentUris.parseId(course);
        value.put(Courses.NAME, "android");
        try {
            resolver.insert(Courses.URI, value);
            fail("Duplicate course name should be rejected");
        } catch (SQLiteConstraintException expected) {
            assertEquals(1, StudyData.courses(resolver).size());
        }

        StudyData.Note matched = addNote("Android", "Activity 生命周期", id);
        addNote("其他", "Activity 生命周期", 0);
        try (Cursor results = StudyData.search(resolver, "Activity", id)) {
            assertEquals(1, results.getCount());
            assertTrue(results.moveToFirst());
            assertEquals(matched.id, results.getLong(0));
        }
        resolver.delete(course, null, null);
        assertEquals(StudyData.UNFILED, StudyData.loadNote(resolver, matched.id).courseId);
        try (Cursor results = StudyData.search(resolver, "Activity", StudyData.UNFILED)) {
            assertEquals(2, results.getCount());
        }
    }

    public void testReviewSubmissionIsAtomicAndOneLogPerRound() {
        ContentResolver resolver = getMockContentResolver();
        StudyData.Note note = addNote("Provider", "答案", 0);
        Bundle plan = new Bundle();
        plan.putLong(Reviews.NOTE_ID, note.id);
        plan.putString(Reviews.QUESTION, "Provider 的职责？");
        getProvider().call(Reviews.SAVE_PLAN, null, plan);
        getProvider().call(Reviews.SAVE_PLAN, null, plan);
        assertEquals(1, count(Reviews.PLANS_URI));
        assertEquals(1, getProvider().call(Reviews.SUMMARY, null, null).getInt(Reviews.DUE_TODAY));

        SQLiteDatabase database = getProvider().getOpenHelperForTest().getWritableDatabase();
        long planId;
        try (Cursor cursor = resolver.query(Reviews.PLANS_URI, new String[]{Reviews._ID},
                null, null, null)) {
            assertTrue(cursor.moveToFirst());
            planId = cursor.getLong(0);
        }
        database.execSQL("UPDATE review_plans SET due_on = '2000-01-01'");
        assertEquals(1, getProvider().call(Reviews.SUMMARY, null, null).getInt(Reviews.OVERDUE));

        Bundle rating = new Bundle();
        rating.putLong(Reviews.PLAN_ID, planId);
        rating.putLong(Reviews.ROUND, 0);
        rating.putInt(Reviews.RATING, ReviewSchedule.HARD);
        database.execSQL("CREATE TRIGGER reject_review_log BEFORE INSERT ON review_logs "
                + "BEGIN SELECT RAISE(ABORT, 'test rollback'); END");
        try {
            getProvider().call(Reviews.RATE_PLAN, null, rating);
            fail("The review log insert should fail");
        } catch (SQLiteConstraintException expected) {
            try (Cursor cursor = resolver.query(Reviews.PLANS_URI,
                    new String[]{Reviews.ROUND, Reviews.DUE_ON}, null, null, null)) {
                assertTrue(cursor.moveToFirst());
                assertEquals(0L, cursor.getLong(0));
                assertEquals("2000-01-01", cursor.getString(1));
            }
        } finally {
            database.execSQL("DROP TRIGGER reject_review_log");
        }
        assertEquals(0, count(Reviews.LOGS_URI));

        Bundle receipt = getProvider().call(Reviews.RATE_PLAN, null, rating);
        assertEquals(1, receipt.getInt(Reviews.DAYS));
        assertTrue(receipt.getString(Reviews.NEXT_DUE_ON).compareTo(ReviewSchedule.today()) > 0);
        assertTrue(getProvider().call(Reviews.RATE_PLAN, null, rating).isEmpty());
        assertEquals(1, count(Reviews.LOGS_URI));
        assertEquals(1, getProvider().call(Reviews.SUMMARY, null, null).getInt(Reviews.COMPLETED));
        resolver.delete(StudyData.noteUri(note.id), null, null);
        assertEquals(0, count(Reviews.PLANS_URI));
        assertEquals(0, count(Reviews.LOGS_URI));
    }

    public void testRatingAndDateUseCalendarDays() {
        TimeZone zone = TimeZone.getTimeZone("America/New_York");
        Calendar calendar = new GregorianCalendar(zone);
        calendar.clear();
        calendar.set(2028, Calendar.MARCH, 11, 23, 30);
        long nightBeforeDst = calendar.getTimeInMillis();
        assertEquals("2028-03-11", ReviewSchedule.dateOf(nightBeforeDst, zone));
        ReviewSchedule.NextReview hard = ReviewSchedule.next(4, ReviewSchedule.HARD, nightBeforeDst, zone);
        assertEquals(0, hard.level);
        assertEquals("2028-03-12", hard.dueOn);
        ReviewSchedule.NextReview normal = ReviewSchedule.next(0, ReviewSchedule.NORMAL, nightBeforeDst, zone);
        assertEquals(3, normal.days);
        assertEquals("2028-03-14", normal.dueOn);
        assertEquals(7, ReviewSchedule.next(0, ReviewSchedule.FAMILIAR, nightBeforeDst, zone).days);
        assertEquals(30, ReviewSchedule.next(4, ReviewSchedule.FAMILIAR, nightBeforeDst, zone).days);
    }

    public void testMigrationDirectlyFromV2RetainsOriginalRow() throws Exception {
        Context targetContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File databaseFile = File.createTempFile("studynote-v2-", ".db", targetContext.getCacheDir());
        try {
            try (SQLiteDatabase original = SQLiteDatabase.openOrCreateDatabase(databaseFile, null)) {
                original.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY, title TEXT, note TEXT, "
                        + "created INTEGER, modified INTEGER)");
                original.execSQL("INSERT INTO notes VALUES (42, '旧笔记', '保留正文', 123, 456)");
                original.setVersion(2);
            }
            Context directory = new ContextWrapper(targetContext) {
                @Override
                public File getDatabasePath(String name) {
                    return databaseFile;
                }

                @Override
                public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                        SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler errorHandler) {
                    return SQLiteDatabase.openOrCreateDatabase(databaseFile.getPath(), factory, errorHandler);
                }
            };
            try (NotePadProvider.DatabaseHelper helper = new NotePadProvider.DatabaseHelper(directory)) {
                SQLiteDatabase upgraded = helper.getWritableDatabase();
                assertEquals(5, upgraded.getVersion());
                try (Cursor cursor = upgraded.rawQuery("SELECT * FROM notes", null)) {
                    assertEquals(1, cursor.getCount());
                    assertTrue(cursor.moveToFirst());
                    assertEquals(42L, cursor.getLong(0));
                    assertEquals("旧笔记", cursor.getString(1));
                    assertEquals("保留正文", cursor.getString(2));
                    assertEquals(123L, cursor.getLong(3));
                    assertEquals(456L, cursor.getLong(4));
                    assertTrue(cursor.isNull(5));
                    assertEquals(0, cursor.getInt(6)); // pinned
                    assertEquals(0, cursor.getInt(7)); // note_type
                    assertEquals(0, cursor.getInt(8)); // card_color
                }
            }
        } finally {
            SQLiteDatabase.deleteDatabase(databaseFile);
        }
    }

    public void testPinnedAndSortModesIncludingCardColor() {
        ContentResolver resolver = getMockContentResolver();
        StudyData.Note blank = new StudyData.Note(0, "", "", 0);
        StudyData.Note a = StudyData.saveNote(resolver, blank, "Beta", "b", 0, false, Notes.TYPE_TEXT, 3);
        StudyData.Note b = StudyData.saveNote(resolver, blank, "Alpha", "a", 0, false, Notes.TYPE_TEXT, 1);
        StudyData.Note c = StudyData.saveNote(resolver, blank, "Gamma", "g", 0, true, Notes.TYPE_TEXT, 5);

        java.util.List<StudyData.Note> byTitle = StudyData.queryNotes(
                resolver, "", StudyData.ALL_COURSES, StudyPrefs.SORT_TITLE);
        assertEquals(3, byTitle.size());
        assertEquals(c.id, byTitle.get(0).id); // pinned first
        assertEquals(b.id, byTitle.get(1).id); // Alpha
        assertEquals(a.id, byTitle.get(2).id); // Beta

        java.util.List<StudyData.Note> byColor = StudyData.queryNotes(
                resolver, "", StudyData.ALL_COURSES, StudyPrefs.SORT_COLOR);
        assertEquals(c.id, byColor.get(0).id); // pinned first
        assertEquals(b.id, byColor.get(1).id); // color 1
        assertEquals(a.id, byColor.get(2).id); // color 3
    }

    public void testChecklistSerializationAndProgressStats() {
        java.util.List<StudyData.ChecklistItem> items = new java.util.ArrayList<>();
        items.add(new StudyData.ChecklistItem(true, "完成数据库迁移"));
        items.add(new StudyData.ChecklistItem(false, "编写单元测试"));
        items.add(new StudyData.ChecklistItem(true, "检查深色模式"));
        String serialized = StudyData.serializeChecklist(items);
        StudyData.ChecklistProgress progress = StudyData.checklistProgress(serialized);
        assertEquals(3, progress.total);
        assertEquals(2, progress.done);
        assertEquals(67, progress.percent());
    }

    public void testJsonBackupAndRestorePreservesCoursesNotesAndReviews() throws Exception {
        ContentResolver resolver = getMockContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(Courses.NAME, "算法设计");
        long courseId = ContentUris.parseId(resolver.insert(Courses.URI, cv));

        StudyData.Note blank = new StudyData.Note(0, "", "", 0);
        StudyData.Note saved = StudyData.saveNote(resolver, blank, "动态规划", "- [x] 状态转移\n- [ ] 边界条件",
                courseId, true, Notes.TYPE_CHECKLIST, 4);
        Bundle plan = new Bundle();
        plan.putLong(Reviews.NOTE_ID, saved.id);
        plan.putString(Reviews.QUESTION, "DP 的两个核心性质？");
        getProvider().call(Reviews.SAVE_PLAN, null, plan);

        String json = BackupManager.exportBackupJson(resolver);
        assertTrue(json.contains("算法设计"));
        assertTrue(json.contains("动态规划"));

        resolver.delete(Notes.CONTENT_URI, null, null);
        assertEquals(0, count(Notes.CONTENT_URI));

        int restored = BackupManager.restoreIntoDatabase(
                getProvider().getOpenHelperForTest().getWritableDatabase(), json);
        assertEquals(1, restored);
        assertEquals(1, count(Notes.CONTENT_URI));
        assertEquals(1, count(Reviews.PLANS_URI));
        java.util.List<StudyData.Note> notes = StudyData.queryNotes(
                resolver, "", StudyData.ALL_COURSES, StudyPrefs.SORT_MODIFIED);
        assertEquals(1, notes.size());
        assertTrue(notes.get(0).pinned);
        assertEquals(Notes.TYPE_CHECKLIST, notes.get(0).noteType);
        assertEquals(4, notes.get(0).cardColor);
    }

    private StudyData.Note addNote(String title, String body, long courseId) {
        StudyData.Note blank = new StudyData.Note(0, "", "", 0);
        return StudyData.saveNote(getMockContentResolver(), blank, title, body, courseId);
    }

    private void assertMatch(String keyword, long match) {
        try (Cursor cursor = StudyData.search(getMockContentResolver(), keyword, StudyData.ALL_COURSES)) {
            assertEquals(match == -1 ? 0 : 1, cursor.getCount());
            if (match != -1) {
                assertTrue(cursor.moveToFirst());
                assertEquals(match, cursor.getLong(0));
            }
        }
    }

    private long date(Uri uri, String column) {
        try (Cursor cursor = getMockContentResolver().query(uri, new String[]{column}, null, null, null)) {
            assertTrue(cursor.moveToFirst());
            return cursor.getLong(0);
        }
    }

    private int count(Uri uri) {
        try (Cursor cursor = getMockContentResolver().query(uri, new String[]{"_id"}, null, null, null)) {
            return cursor.getCount();
        }
    }
}
