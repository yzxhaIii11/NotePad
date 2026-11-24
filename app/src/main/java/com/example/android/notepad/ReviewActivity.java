package com.example.android.notepad;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentUris;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import com.example.android.notepad.NotePad.Notes;
import com.example.android.notepad.NotePad.Reviews;

public class ReviewActivity extends Activity {
    private static final String[] QUEUE_COLUMNS = {Reviews._ID, Reviews.QUESTION,
            Notes.COLUMN_NAME_TITLE, Reviews.DUE_ON};
    private static final String[] CARD_COLUMNS = {Reviews.NOTE_ID, Reviews.ROUND, Reviews.DUE_ON,
            Reviews.QUESTION, Notes.COLUMN_NAME_TITLE, Notes.COLUMN_NAME_NOTE};

    private SimpleCursorAdapter adapter;
    private View queue;
    private View card;
    private View answerArea;
    private View reveal;
    private TextView summary;
    private TextView emptyQueue;
    private TextView receipt;
    private TextView question;
    private TextView answer;
    private TextView dueLabel;
    private TextView progressText;
    private TextView remainingText;
    private View progressTrack;
    private View progressFill;
    private View progressRest;
    private long planId;
    private long noteId;
    private long round;
    private boolean answerVisible;
    private String today;

    @Override
    protected void onCreate(Bundle state) {
        StudyTheme.apply(this);
        super.onCreate(state);
        setContentView(R.layout.review_activity);
        StudyUi.installInsets(this, findViewById(R.id.screen));
        queue = findViewById(R.id.review_queue);
        card = findViewById(R.id.review_card);
        answerArea = findViewById(R.id.answer_area);
        reveal = findViewById(R.id.reveal_answer);
        summary = findViewById(R.id.review_queue_counts);
        emptyQueue = findViewById(R.id.empty_reviews);
        receipt = findViewById(R.id.review_receipt);
        question = findViewById(R.id.review_question);
        answer = findViewById(R.id.review_answer);
        dueLabel = findViewById(R.id.card_due_label);
        progressText = findViewById(R.id.review_progress_text);
        remainingText = findViewById(R.id.review_remaining_text);
        progressTrack = findViewById(R.id.review_progress_track);
        progressFill = findViewById(R.id.review_progress_fill);
        progressRest = findViewById(R.id.review_progress_rest);

        ListView list = findViewById(R.id.review_list);
        list.setEmptyView(emptyQueue);
        adapter = new SimpleCursorAdapter(this, R.layout.review_queue_item, null,
                new String[]{Reviews.QUESTION, Reviews.DUE_ON},
                new int[]{android.R.id.text1, R.id.note_timestamp}, 0);
        adapter.setViewBinder((view, cursor, column) -> {
            TextView text = (TextView) view;
            if (view.getId() == R.id.note_timestamp) {
                text.setText(dueText(cursor.getString(column)));
            } else {
                text.setText(questionText(StudyData.text(cursor, column),
                        StudyData.text(cursor, cursor.getColumnIndexOrThrow(Notes.COLUMN_NAME_TITLE))));
            }
            return true;
        });
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> openCard(id, false));

        findViewById(R.id.review_back).setOnClickListener(view -> goBack());
        findViewById(R.id.open_source_note).setOnClickListener(view -> StudyUi.openNote(this, noteId));
        reveal.setOnClickListener(view -> showAnswer(true));
        findViewById(R.id.rate_hard).setOnClickListener(view -> rate(ReviewSchedule.HARD, R.string.rating_hard));
        findViewById(R.id.rate_normal).setOnClickListener(view -> rate(ReviewSchedule.NORMAL, R.string.rating_normal));
        findViewById(R.id.rate_familiar).setOnClickListener(view -> rate(ReviewSchedule.FAMILIAR, R.string.rating_familiar));
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
        if (state != null) {
            planId = state.getLong(Reviews.PLAN_ID);
            answerVisible = state.getBoolean("revealed");
            setReceipt(state.getString("receipt", ""));
        } else {
            planId = getIntent().getLongExtra(Reviews.PLAN_ID, 0);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (planId == 0) {
            showQueue();
        } else {
            openCard(planId, answerVisible);
        }
    }

    private void showQueue() {
        planId = 0;
        answerVisible = false;
        today = ReviewSchedule.today();
        card.setVisibility(View.GONE);
        queue.setVisibility(View.VISIBLE);
        try {
            Bundle counts = StudyData.summary(getContentResolver());
            summary.setText(counts == null ? R.string.load_error : R.string.study_review_queue_hint);
            StudyUi.bindReviewMetrics(this, counts);
            emptyQueue.setText(R.string.no_due_reviews);
            adapter.changeCursor(getContentResolver().query(Reviews.PLANS_URI, QUEUE_COLUMNS,
                    "due_on <= ?", new String[]{today}, null));
        } catch (RuntimeException failure) {
            adapter.changeCursor(null);
            emptyQueue.setText(R.string.load_error);
            summary.setText(R.string.load_error);
            StudyUi.bindReviewMetrics(this, null);
            StudyUi.error(this, R.string.load_error, failure);
        }
    }

    private void openCard(long id, boolean revealed) {
        today = ReviewSchedule.today();
        try (Cursor cursor = getContentResolver().query(ContentUris.withAppendedId(Reviews.PLANS_URI, id),
                CARD_COLUMNS, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst() || cursor.getString(2).compareTo(today) > 0) {
                showQueue();
                return;
            }
            planId = id;
            noteId = cursor.getLong(0);
            round = cursor.getLong(1);
            dueLabel.setText(dueText(cursor.getString(2)));
            question.setText(questionText(StudyData.text(cursor, 3), StudyData.text(cursor, 4)));
            String body = StudyData.text(cursor, 5);
            answer.setText(body.isEmpty() ? getString(R.string.empty_answer) : body);
            queue.setVisibility(View.GONE);
            card.setVisibility(View.VISIBLE);
            card.scrollTo(0, 0);
            bindCardProgress();
            showAnswer(revealed);
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.load_error, failure);
            showQueue();
        }
    }

    private void bindCardProgress() {
        Bundle counts = StudyData.summary(getContentResolver());
        int due = counts == null ? 0 : counts.getInt(Reviews.DUE_TODAY) + counts.getInt(Reviews.OVERDUE);
        int done = counts == null ? 0 : counts.getInt(Reviews.COMPLETED);
        int total = Math.max(1, due + done);
        progressText.setText("本轮已完成 " + done + "/" + total);
        remainingText.setText("剩余 " + due + " 题");
        progressTrack.setBackground(StudyUi.roundedRect(
                StudyTheme.color(this, R.attr.studyOutline), 0, 0, StudyUi.dp(this, 3)));
        progressFill.setBackground(StudyUi.roundedRect(
                StudyTheme.color(this, R.attr.studyPrimary), 0, 0, StudyUi.dp(this, 3)));
        float ratio = Math.min(1f, done / (float) total);
        ((android.widget.LinearLayout.LayoutParams) progressFill.getLayoutParams()).weight = ratio;
        ((android.widget.LinearLayout.LayoutParams) progressRest.getLayoutParams()).weight = Math.max(0f, 1f - ratio);
        progressFill.requestLayout();
    }

    private String dueText(String date) {
        return date.compareTo(today) < 0 ? getString(R.string.overdue_date, date)
                : getString(R.string.due_today);
    }

    private String questionText(String custom, String title) {
        return custom.isEmpty() ? StudyUi.displayTitle(this, title) : custom;
    }

    private void showAnswer(boolean visible) {
        answerVisible = visible;
        reveal.setVisibility(visible ? View.GONE : View.VISIBLE);
        answerArea.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void rate(int rating, int label) {
        if (!answerVisible || planId == 0) {
            return;
        }
        try {
            Bundle result = StudyData.ratePlan(getContentResolver(), planId, round, rating);
            if (!result.containsKey(Reviews.NEXT_DUE_ON)) {
                setReceipt(getString(R.string.review_already_updated));
            } else {
                setReceipt(getString(R.string.review_result, getString(label),
                        result.getString(Reviews.NEXT_DUE_ON), result.getInt(Reviews.DAYS)));
            }
            showQueue();
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.review_save_error, failure);
        }
    }

    private void setReceipt(String text) {
        receipt.setText(text);
        receipt.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void goBack() {
        if (planId == 0) {
            finish();
        } else {
            showQueue();
        }
    }

    // Android 13 and newer use the registered OnBackInvokedDispatcher callback.
    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(Reviews.PLAN_ID, planId);
        state.putBoolean("revealed", answerVisible);
        state.putString("receipt", receipt.getText().toString());
    }

    @Override
    protected void onDestroy() {
        adapter.changeCursor(null);
        super.onDestroy();
    }
}
