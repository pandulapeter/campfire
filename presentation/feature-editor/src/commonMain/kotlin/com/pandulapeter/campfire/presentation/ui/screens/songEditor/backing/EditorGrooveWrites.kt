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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEdit
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveOutcome
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveWrite
import com.pandulapeter.campfire.presentation.ui.backing.songGrooveOutcomeOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGroovePick
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveWrites
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The sheets of the song's grooves ([SongGrooveWrites]) over the editor's field rather than the file: they read the song
 * as the field holds it, in the standard notation, and write a groove picked, or the grooves the groove sheet edited as it
 * closes, through the Visual pane's draft ([session]) into the field as the stretch that changed, one undo step each, as
 * every Visual edit is; only Save writes the file. Nothing is written while the app is paused: the field, the editor's
 * draft, is what is kept, and the sheet writes into it as it closes.
 *
 * @param isHeard Whether the Visual pane is shown, so that its transport hears a write from the next beat; the Preview's
 * player is song details' and plays the file as it was started.
 */
internal class EditorGrooveWrites(
    private val textFieldState: TextFieldState,
    private val session: BackingSession,
    private val field: EditorBackingField,
    private val songRenderer: SongRenderer,
    private val notation: UserPreferences.Notation,
    private val scope: CoroutineScope,
    private val isHeard: () -> Boolean,
) : SongGrooveWrites {

    /** The field's text as the file would hold it. */
    fun fileText() = songRenderer.fileTextOf(textFieldState.text.toString(), notation)

    override fun textOf(fileName: String) = fileText()

    override fun pick(pick: SongGroovePick, groove: String?) {
        println(if (groove == null) "Editor section's groove cleared" else "Editor section's groove picked")
        write { text ->
            when (val place = pick.place) {
                is BackingPlace.Grids -> place.environments.fold(text) { written, environment -> SongBackingText.withSectionGroove(written, environment, groove) }
                is BackingPlace.Sung -> SongBackingText.withSungGroove(text, place.ordinal, groove)
            }
        }
    }

    override fun pickSongs(fileName: String, groove: String) {
        println("Editor song's groove picked")
        write { text -> ChordProBacking.withStyleName(text, groove) }
    }

    override suspend fun writeEdited(edit: SongGrooveEdit): String? {
        val write = edit.write(file = fileText())
        val outcome = songGrooveOutcomeOf(write)
        println(outcome.breadcrumb)
        (write as? SongGrooveWrite.Write)?.text?.let { written -> write { field.draftTextOf(songRenderer.editorTextOf(written, notation)) } }
        return (outcome as? SongGrooveOutcome.Written)?.text
    }

    override fun launch(write: suspend () -> Unit) {
        scope.launch { write() }
    }

    override fun whileOpen(flush: suspend () -> Unit): () -> Unit = {}

    /**
     * Writes what [change] makes of the draft's text as the Visual pane's own edit, which closes none of its open sheets
     * as a change from outside would (`rememberOpenedLyricSheets`). The draft first follows the field, which typing on
     * Text or the Preview's sheets may have moved on while the pane was not shown.
     */
    private fun write(change: (String) -> String) {
        session.follow(field.draftTextOf(textFieldState.text.toString()), isHistoryMove = false)
        session.draft.update(change = change)?.let { written -> if (isHeard()) session.heard(written) }
    }
}
