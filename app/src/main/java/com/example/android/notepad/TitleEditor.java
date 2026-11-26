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
import android.content.ContentUris;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;

import java.util.Objects;

public class TitleEditor extends Activity {
    private EditText title;
    private StudyData.Note saved;

    @Override
    public void onCreate(Bundle state) {
        StudyTheme.applyDialog(this);
        super.onCreate(state);
        setContentView(R.layout.title_editor);
        title = findViewById(R.id.title);
        try {
            saved = StudyData.loadNote(getContentResolver(), ContentUris.parseId(Objects.requireNonNull(getIntent().getData())));
            if (saved == null) {
                StudyUi.message(this, R.string.note_missing);
                finish();
            } else if (state == null) {
                title.setText(saved.title);
            }
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.load_error, failure);
            finish();
        }
    }

    public void onClickOk(View view) {
        if (saveTitle()) {
            finish();
        }
    }

    private boolean saveTitle() {
        if (saved == null) {
            return true;
        }
        try {
            saved = StudyData.saveNote(getContentResolver(), saved, title.getText().toString(),
                    saved.body, saved.courseId);
            return true;
        } catch (RuntimeException failure) {
            StudyUi.error(this, R.string.save_error, failure);
            return false;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!isChangingConfigurations()) {
            saveTitle();
        }
    }
}
