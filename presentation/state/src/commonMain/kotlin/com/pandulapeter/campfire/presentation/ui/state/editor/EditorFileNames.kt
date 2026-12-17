/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * Which file a name the open editor was asked under means by now. A new song's editor goes by
 * [CampfireDestination.SongEditor.NEW_SONG_FILE_NAME] until its first Save names its file, and what was asked of it
 * before that - a picture still being picked or downloaded, a details sheet still open - arrives under the old name.
 */
class EditorFileNames {

    private var firstSavedFileName: String? = null

    /** The new song the editor is open on was written as [fileName], which the editor goes on under. */
    internal fun onFirstSaved(fileName: String) {
        firstSavedFileName = fileName
    }

    /** No editor is left, or another new song's opens: nothing asked of the last one is for it. */
    internal fun reset() {
        firstSavedFileName = null
    }

    internal fun currentOf(fileName: String) = firstSavedFileName?.takeIf { fileName == CampfireDestination.SongEditor.NEW_SONG_FILE_NAME } ?: fileName

    /**
     * Whether what was asked under [askedFileName] is for the editor of [editorFileName]. Both are brought up to date, since
     * the editor on screen follows its file's name a composition later than the Save.
     */
    fun isSameEditor(askedFileName: String, editorFileName: String) = currentOf(askedFileName) == currentOf(editorFileName)
}
