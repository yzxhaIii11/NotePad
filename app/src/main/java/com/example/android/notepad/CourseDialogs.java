package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.sqlite.SQLiteConstraintException;
import android.net.Uri;
import android.view.View;
import android.widget.EditText;

import com.example.android.notepad.NotePad.Courses;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;

final class CourseDialogs {
    private CourseDialogs() {}

    static void choose(Activity activity, long selectedId, boolean filter, LongConsumer choose) {
        List<StudyData.Course> options = new ArrayList<>();
        if (filter) {
            options.add(new StudyData.Course(StudyData.ALL_COURSES,
                    activity.getString(R.string.all_courses)));
        }
        options.add(new StudyData.Course(StudyData.UNFILED, activity.getString(R.string.unfiled)));
        options.addAll(StudyData.courses(activity.getContentResolver()));
        CharSequence[] names = new CharSequence[options.size()];
        int checked = 0;
        for (int i = 0; i < options.size(); i++) {
            StudyData.Course course = options.get(i);
            names[i] = course.name;
            if (course.id == selectedId) {
                checked = i;
            }
        }
        new AlertDialog.Builder(activity).setTitle(R.string.choose_course)
                .setSingleChoiceItems(names, checked, (dialog, position) -> {
                    dialog.dismiss();
                    choose.accept(options.get(position).id);
                }).setNegativeButton(R.string.cancel, null).show();
    }

    static String courseName(Activity activity, long id) {
        if (id == StudyData.ALL_COURSES) {
            return activity.getString(R.string.all_courses);
        }
        if (id != StudyData.UNFILED) {
            for (StudyData.Course course : StudyData.courses(activity.getContentResolver())) {
                if (course.id == id) {
                    return course.name;
                }
            }
        }
        return activity.getString(R.string.unfiled);
    }

    static void chooseBottomSheet(Activity activity, long selectedId, LongConsumer choose) {
        List<StudyData.Course> options = new ArrayList<>();
        options.add(new StudyData.Course(StudyData.UNFILED, activity.getString(R.string.unfiled)));
        options.addAll(StudyData.courses(activity.getContentResolver()));

        android.widget.LinearLayout box = new android.widget.LinearLayout(activity);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);

        android.widget.TextView title = new android.widget.TextView(activity);
        title.setText(R.string.choose_course);
        title.setTextSize(16);
        title.setTextColor(StudyTheme.color(activity, R.attr.studyText));
        title.setPadding(0, 0, 0, StudyUi.dp(activity, 12));
        box.addView(title);

        final android.app.Dialog[] sheet = new android.app.Dialog[1];
        int primary = StudyTheme.color(activity, R.attr.studyPrimary);
        int text = StudyTheme.color(activity, R.attr.studyText);
        int tint = StudyTheme.color(activity, R.attr.studyTint);
        int alt = StudyTheme.color(activity, R.attr.studySurfaceAlt);

        for (StudyData.Course c : options) {
            boolean selected = (c.id == selectedId);
            android.widget.TextView row = new android.widget.TextView(activity);
            row.setText(selected ? "✓  " + c.name : c.name);
            row.setTextSize(14.5f);
            row.setTextColor(selected ? primary : text);
            row.setBackground(StudyUi.roundedRect(selected ? tint : alt, 0, 0, StudyUi.dp(activity, 10)));
            int p = StudyUi.dp(activity, 12);
            row.setPadding(p, StudyUi.dp(activity, 10), p, StudyUi.dp(activity, 10));
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = StudyUi.dp(activity, 8);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> {
                if (sheet[0] != null) sheet[0].dismiss();
                choose.accept(c.id);
            });
            box.addView(row);
        }
        sheet[0] = StudyUi.showBottomSheet(activity, box);
    }

    static void manage(Activity activity, Runnable onChanged) {
        manage(activity);
    }

    static void manage(Activity activity) {
        List<StudyData.Course> courses = StudyData.courses(activity.getContentResolver());
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.manage_courses)
                .setPositiveButton(R.string.new_course, (window, which) -> edit(activity, null))
                .setNegativeButton(R.string.close, null);
        if (courses.isEmpty()) {
            dialog.setMessage(R.string.no_courses);
        } else {
            CharSequence[] names = courses.stream().map(course -> course.name).toArray(CharSequence[]::new);
            dialog.setItems(names, (window, position) -> actions(activity, courses.get(position)));
        }
        dialog.show();
    }

    private static void actions(Activity activity, StudyData.Course course) {
        new AlertDialog.Builder(activity).setTitle(course.name)
                .setItems(new CharSequence[]{activity.getString(R.string.rename_course),
                        activity.getString(R.string.delete_course)}, (window, which) -> {
                    if (which == 0) {
                        edit(activity, course);
                    } else {
                        delete(activity, course);
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private static void edit(Activity activity, StudyData.Course course) {
        View form = activity.getLayoutInflater().inflate(R.layout.dialog_text_input, null);
        EditText input = form.findViewById(R.id.dialog_input);
        input.setHint(R.string.course_name);
        if (course != null) {
            input.setText(course.name);
            input.selectAll();
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(course == null ? R.string.new_course : R.string.rename_course)
                .setView(form).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.menu_save, null).create();
        dialog.setOnShowListener(window -> {
            StudyUi.showKeyboard(dialog, input);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) {
                    input.setError(activity.getString(R.string.course_name_required));
                    return;
                }
                ContentValues values = new ContentValues();
                values.put(Courses.NAME, name);
                try {
                    if (course == null) {
                        activity.getContentResolver().insert(Courses.URI, values);
                    } else if (activity.getContentResolver().update(courseUri(course), values, null, null) == 0) {
                        throw new IllegalStateException("Course no longer exists");
                    }
                    dialog.dismiss();
                } catch (SQLiteConstraintException duplicate) {
                    input.setError(activity.getString(R.string.course_name_duplicate));
                } catch (RuntimeException failure) {
                    StudyUi.error(activity, R.string.save_error, failure);
                }
            });
        });
        dialog.show();
    }

    private static void delete(Activity activity, StudyData.Course course) {
        new AlertDialog.Builder(activity).setTitle(R.string.delete_course)
                .setMessage(activity.getString(R.string.delete_course_message, course.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.menu_delete, (dialog, which) -> {
                    try {
                        activity.getContentResolver().delete(courseUri(course), null, null);
                    } catch (RuntimeException failure) {
                        StudyUi.error(activity, R.string.delete_error, failure);
                    }
                }).show();
    }

    private static Uri courseUri(StudyData.Course course) {
        return ContentUris.withAppendedId(Courses.URI, course.id);
    }

}
