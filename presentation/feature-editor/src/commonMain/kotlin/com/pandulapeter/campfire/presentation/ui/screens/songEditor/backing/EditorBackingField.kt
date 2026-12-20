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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftField
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.chordProField.replaceChanged

/**
 * The editor's field as the Visual pane's draft sees it. The draft is the song's text in the standard notation, a
 * built-in the song or a section names by its id alone opened as a copy the step grid edits ([draftTextOf],
 * `SongBackingText.openedTextOf`); the field is the reader's notation, every style written in full but the built-ins the
 * field named by id, still unchanged, named so again ([fieldTextOf], `SongBackingText.savedTextOf`).
 *
 * Every edit is written into the field as the stretch of it that changed, keeping the caret, one step of the field's
 * undo history however long the song. An edit naming the [merge] of the one before it, with nothing else written in
 * between, takes that one's step back first and is written in its place, so that a run of tempo steps is undone as one.
 */
internal class EditorBackingField(
    private val textFieldState: TextFieldState,
    val songRenderer: SongRenderer,
    private val notation: UserPreferences.Notation,
    private val builtIns: List<Pair<String, BackingStyle>>,
) : BackingDraftField {

    private var lastMerge: Any? = null
    private var lastWritten: String? = null

    /**
     * The readings [draftTextOf] and [fieldTextOf] make, kept across the field's lyric edits, since each would read the
     * whole song again for every letter typed on either pane ([LineWiseMemo], [KeptAcrossLyricEdits]). Called on the main
     * thread only, as the draft is: [standardTextOf] is not kept, since the Text pane's playhead asks it off the main thread.
     */
    private val standardTexts = LineWiseMemo { songRenderer.fileTextOf(it, notation) }
    private val openedTexts = LineWiseMemo { SongBackingText.openedTextOf(it, builtIns) }
    private val builtInCopies = KeptAcrossLyricEdits { SongBackingText.builtInCopiesOf(it, builtIns) }
    private val savedTexts = LineWiseMemo { text -> SongBackingText.savedTextOf(text, builtIns, savedCopies) }
    private val fieldTexts = LineWiseMemo { songRenderer.editorTextOf(it, notation) }
    private var savedCopies = emptyMap<String, String>()

    /** The field's [text] in the standard notation, line for line: what the file would hold. */
    fun standardTextOf(text: String) = songRenderer.fileTextOf(text, notation)

    /** The draft the Visual pane edits of the field's [text]. */
    fun draftTextOf(text: String) = openedTexts.of(standardTexts.of(text))

    /** What the field holds of the draft's [text], the built-ins the field names by id now read off it. */
    fun fieldTextOf(text: String): String {
        savedCopies = builtInCopies.of(standardTexts.of(textFieldState.text.toString()))
        return fieldTexts.of(savedTexts.of(text, key = savedCopies))
    }

    /** Whether an edit naming [merge] would be one undo step with the last one written. */
    private fun continues(merge: Any?) = merge != null && merge == lastMerge && textFieldState.text.toString() == lastWritten

    override fun write(text: String, merge: Any?) {
        val written = fieldTextOf(text)
        val isMerged = continues(merge) && textFieldState.undoState.canUndo
        if (isMerged) textFieldState.undoState.undo()
        val isChanged = written != textFieldState.text.toString()
        // Only the stretch that changed is replaced, which the editor's summary follows by itself, reading the song again
        // only where the edit is more than a letter of a lyric line.
        if (isChanged) textFieldState.replaceChanged(written)
        // An edit that leaves the field as it was (a run of steps back where it began) has no step of its own in the history,
        // so the next one naming its merge must not take back the step before it, which is something else the player wrote.
        lastMerge = merge.takeIf { isChanged }
        lastWritten = written
    }
}
