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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets

/**
 * The line song details shows a song at once its editor has left: the written line the editor's caret was on, where the
 * editor wrote the song ([onSaved]) and was left with that text kept, onto the song's details. The line is one of the
 * text just written, which song details reads it against, and is held only until the back stack changes again, so a
 * screen showing the song later never takes it. An editor closed without a Save, or whose unsaved changes were thrown
 * away ([onDiscarded]), leaves nothing: song details keeps the place it was left at.
 */
class EditorReturn {
    /** The song the open editor has written since it opened, null where it has written nothing. */
    private var savedFileName: String? = null

    /** The song, the line song details is to show it at, and the text it is a line of, see [take]. */
    private var line by mutableStateOf<Triple<String, Int, String>?>(null)

    /** Called as the editor of [fileName] writes its text. */
    fun onSaved(fileName: String) {
        savedFileName = fileName
    }

    /** Called as the editor's unsaved changes are thrown away, which leaves its caret on a line the file does not hold. */
    fun onDiscarded() {
        savedFileName = null
    }

    /**
     * Called on every change of the back stack: [leftFileName] is the song whose editor has just been left onto its details
     * screen, if one has, its [field] the editor's, and [hasEditor] whether an editor is still on the stack.
     */
    fun onBackStackChanged(leftFileName: String?, field: TextFieldState?, hasEditor: Boolean) {
        line = if (leftFileName != null && leftFileName == savedFileName && field != null) {
            Triple(leftFileName, ChordProLineOffsets.lineOf(field.text, field.selection.min), field.text.toString())
        } else {
            null
        }
        if (!hasEditor) savedFileName = null
    }

    /** Whether there is a line for the song [fileName] to be shown at, read as state so that its details screen hears it. */
    fun isWaitingFor(fileName: String) = line?.first == fileName

    /**
     * The line the song [fileName] is to be shown at and the text written that it is a line of, once: null for any other
     * song, and after the first time. The page may still show the song as it was before the Save for a while, which the
     * text tells apart.
     */
    fun take(fileName: String): Pair<Int, String>? = line?.takeIf { it.first == fileName }?.let { it.second to it.third }?.also { line = null }
}
