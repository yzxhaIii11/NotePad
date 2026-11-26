/*
 * Copyright (C) 2009 The Android Open Source Project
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
import android.content.Intent;
import android.content.Intent.ShortcutIconResource;
import android.os.Bundle;

/**
 * This Activity creates a live folder Intent and
 * sends it back to HOME. From the data in the Intent, HOME creates a live folder and displays
 * its icon in the Home view.
 */
public class NotesLiveFolder extends Activity {
    private static final String ACTION_CREATE_LIVE_FOLDER =
            "android.intent.action.CREATE_LIVE_FOLDER";
    private static final String EXTRA_LIVE_FOLDER_NAME =
            "android.intent.extra.livefolder.NAME";
    private static final String EXTRA_LIVE_FOLDER_ICON =
            "android.intent.extra.livefolder.ICON";
    private static final String EXTRA_LIVE_FOLDER_DISPLAY_MODE =
            "android.intent.extra.livefolder.DISPLAY_MODE";
    private static final String EXTRA_LIVE_FOLDER_BASE_INTENT =
            "android.intent.extra.livefolder.BASE_INTENT";
    private static final int DISPLAY_MODE_LIST = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Intent intent = getIntent();
        final String action = intent.getAction();

        if (ACTION_CREATE_LIVE_FOLDER.equals(action)) {
            final Intent liveFolderIntent = new Intent();
            liveFolderIntent.setData(NotePad.Notes.LIVE_FOLDER_URI);

            String foldername = getString(R.string.live_folder_name);
            liveFolderIntent.putExtra(EXTRA_LIVE_FOLDER_NAME, foldername);

            ShortcutIconResource foldericon =
                Intent.ShortcutIconResource.fromContext(this, R.drawable.study_note_icon);
            liveFolderIntent.putExtra(EXTRA_LIVE_FOLDER_ICON, foldericon);

            liveFolderIntent.putExtra(EXTRA_LIVE_FOLDER_DISPLAY_MODE, DISPLAY_MODE_LIST);

            Intent returnIntent =
                    new Intent(Intent.ACTION_EDIT, NotePad.Notes.CONTENT_ID_URI_PATTERN);
            liveFolderIntent.putExtra(EXTRA_LIVE_FOLDER_BASE_INTENT, returnIntent);

            setResult(RESULT_OK, liveFolderIntent);
        } else {
            setResult(RESULT_CANCELED);
        }

        finish();
    }
}
