package com.example.android.notepad;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.net.Uri;

import com.example.android.notepad.NotePad.Courses;
import com.example.android.notepad.NotePad.Notes;

import java.util.List;

final class DemoDataSeeder {
    private DemoDataSeeder() {}

    static int seed(ContentResolver resolver) {
        long androidCourse = findOrCreateCourse(resolver, "移动开发");
        long osCourse = findOrCreateCourse(resolver, "操作系统");
        long dbCourse = findOrCreateCourse(resolver, "数据库原理");

        long now = System.currentTimeMillis();
        long hour = 3600_000L;
        long day = 24 * hour;

        StudyData.Note n1 = insertDemoNote(resolver,
                "Android 四大组件与生命周期",
                "Activity 负责界面交互，经历 onCreate → onStart → onResume → onPause → onStop → onDestroy。\nContentProvider 封装 SQLite 数据共享，通过 UriMatcher 路由请求。",
                androidCourse, true, Notes.TYPE_TEXT, 2, now - 2 * day, now - 15 * 60_000L);

        insertDemoNote(resolver,
                "期中实验提交前检查清单",
                "- [x] 完成列表时间戳与标题正文搜索\n- [x] 实现双列瀑布流与 5 色卡片底色\n- [x] 验证 SQLite v4→v5 无损升级\n- [ ] 录制模拟器演示并完善 README 截图\n- [ ] 导出 JSON 备份做最终回归",
                androidCourse, true, Notes.TYPE_CHECKLIST, 1, now - day, now - 40 * 60_000L);

        StudyData.Note n3 = insertDemoNote(resolver,
                "进程与线程的核心区别",
                "进程是资源分配的最小单位，拥有独立虚拟地址空间；线程是 CPU 调度的最小单位，共享进程内存但拥有独立栈与寄存器上下文。",
                osCourse, false, Notes.TYPE_TEXT, 3, now - 3 * day, now - 5 * hour);

        StudyData.Note n4 = insertDemoNote(resolver,
                "SQLite 事务 ACID 特性",
                "原子性（Atomicity）、一致性（Consistency）、隔离性（Isolation）、持久性（Durability）。批处理写入务必包裹 beginTransaction() 与 setTransactionSuccessful()。",
                dbCourse, false, Notes.TYPE_TEXT, 4, now - 4 * day, now - day);

        insertDemoNote(resolver,
                "期末复习周计划",
                "- [x] 整理操作系统内存分页笔记\n- [ ] 刷完数据库范式与索引真题\n- [ ] 复盘 ContentProvider 源码解析",
                osCourse, false, Notes.TYPE_CHECKLIST, 5, now - 5 * day, now - 2 * day);

        StudyData.savePlan(resolver, n1.id, "简述 Activity 完整生命周期与 ContentProvider 的作用？");
        StudyData.savePlan(resolver, n3.id, "进程与线程最核心的区别是什么？");
        StudyData.savePlan(resolver, n4.id, "SQLite 事务的 ACID 分别指什么？");

        return 5;
    }

    private static long findOrCreateCourse(ContentResolver resolver, String name) {
        List<StudyData.Course> existing = StudyData.courses(resolver);
        for (StudyData.Course c : existing) {
            if (c.name.equalsIgnoreCase(name)) {
                return c.id;
            }
        }
        ContentValues cv = new ContentValues();
        cv.put(Courses.NAME, name);
        Uri uri = resolver.insert(Courses.URI, cv);
        return uri == null ? StudyData.UNFILED : ContentUris.parseId(uri);
    }

    private static StudyData.Note insertDemoNote(ContentResolver resolver, String title, String body,
            long courseId, boolean pinned, int noteType, int cardColor, long created, long modified) {
        ContentValues cv = new ContentValues();
        cv.put(Notes.COLUMN_NAME_TITLE, title);
        cv.put(Notes.COLUMN_NAME_NOTE, body);
        cv.put(Notes.COLUMN_NAME_CREATE_DATE, created);
        cv.put(Notes.COLUMN_NAME_MODIFICATION_DATE, modified);
        if (courseId != StudyData.UNFILED) {
            cv.put(Notes.COLUMN_NAME_CATEGORY_ID, courseId);
        }
        cv.put(Notes.COLUMN_NAME_PINNED, pinned ? 1 : 0);
        cv.put(Notes.COLUMN_NAME_NOTE_TYPE, noteType);
        cv.put(Notes.COLUMN_NAME_CARD_COLOR, cardColor);
        Uri uri = resolver.insert(Notes.CONTENT_URI, cv);
        long id = uri == null ? 0 : ContentUris.parseId(uri);
        return new StudyData.Note(id, title, body, courseId, pinned, noteType, cardColor, created, modified);
    }
}
