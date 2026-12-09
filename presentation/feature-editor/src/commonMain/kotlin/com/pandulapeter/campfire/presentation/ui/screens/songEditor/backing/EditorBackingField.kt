/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.foundation.text.input.TextFieldState
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftField
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.replaceAll

/**
 * The editor's field as the Backing page's draft sees it. The draft is the song's text in the standard notation, a
 * built-in the song or a section names by its id alone opened as a copy the step grid edits ([draftTextOf],
 * `SongBackingText.openedTextOf`); the field is the reader's notation, a groove equal to a built-in named by its id again
 * ([fieldTextOf], `SongBackingText.savedTextOf`), as a song names one.
 *
 * Every edit is a whole-text rewrite of the field keeping the caret, one step of the field's undo history, as the
 * editor's sheets write. An edit naming the [merge] of the one before it, with nothing else written in between, takes
 * that one's step back first and is written in its place, so that a run of tempo steps is undone as one.
 */
internal class EditorBackingField(
    private val textFieldState: TextFieldState,
    private val summaryCache: ChordProSummaryCache,
    private val songRenderer: SongRenderer,
    private val notation: UserPreferences.Notation,
    private val builtIns: List<Pair<String, BackingStyle>>,
) : BackingDraftField {

    private var lastMerge: Any? = null
    private var lastWritten: String? = null

    /** The draft the Backing page edits of the field's [text]. */
    fun draftTextOf(text: String) = SongBackingText.openedTextOf(songRenderer.fileTextOf(text, notation), builtIns, startingChart = emptyList())

    /** What the field holds of the draft's [text]. */
    fun fieldTextOf(text: String) = songRenderer.editorTextOf(SongBackingText.savedTextOf(text, builtIns), notation)

    override fun write(text: String, merge: Any?) {
        val written = fieldTextOf(text)
        val isMerged = merge != null && merge == lastMerge && textFieldState.text.toString() == lastWritten && textFieldState.undoState.canUndo
        if (isMerged) textFieldState.undoState.undo()
        if (written != textFieldState.text.toString()) {
            summaryCache.clear()
            textFieldState.replaceAll(written, isSelectionMapped = true)
        }
        lastMerge = merge
        lastWritten = written
    }
}
