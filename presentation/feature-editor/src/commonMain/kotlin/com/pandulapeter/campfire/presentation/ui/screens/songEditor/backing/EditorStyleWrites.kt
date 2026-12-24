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
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProTuneBacking
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleEdit
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleOutcome
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleWrite
import com.pandulapeter.campfire.presentation.ui.backing.songStyleOutcomeOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStylePick
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleWrites
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The sheets of the song's styles ([SongStyleWrites]) over the editor's field rather than the file: they read the song
 * as the field holds it, in the standard notation, and write a style picked, or the styles the style sheet edited as it
 * closes, through the Visual pane's draft ([session]) into the field as the stretch that changed, one undo step each, as
 * every Visual edit is; only Save writes the file.
 *
 * @param isHeard Whether the Visual pane is shown, so that its backing hears a write from the next beat.
 */
internal class EditorStyleWrites(
    private val textFieldState: TextFieldState,
    private val session: BackingSession,
    private val field: EditorBackingField,
    private val songRenderer: SongRenderer,
    private val notation: UserPreferences.Notation,
    private val scope: CoroutineScope,
    private val isHeard: () -> Boolean,
) : SongStyleWrites {

    /** The field's text as the file would hold it. */
    fun fileText() = songRenderer.fileTextOf(textFieldState.text.toString(), notation)

    override fun textOf(fileName: String) = fileText()

    override fun pick(pick: SongStylePick, styleName: String?) {
        val kind = if (pick.place is BackingPlace.Tune) "tune" else "section"
        println(if (styleName == null) "Editor $kind's style cleared" else "Editor $kind's style picked")
        write { text ->
            when (val place = pick.place) {
                is BackingPlace.Grids -> place.environments.fold(text) { written, environment -> SongBackingText.withSectionStyle(written, environment, styleName) }
                is BackingPlace.Sung -> SongBackingText.withSungStyle(text, place.ordinal, styleName)
                is BackingPlace.Tabs -> place.environments.fold(text) { written, environment -> ChordProTabBacking.withTabStyle(written, environment, styleName) }
                is BackingPlace.Tune -> pick.tune?.let { ChordProTunes.withTuneStyle(text, it, styleName) } ?: text
            }
        }
    }

    override fun playTabs(fileName: String, environments: List<Int>, isPlayed: Boolean) {
        println(if (isPlayed) "Editor tab played in the song" else "Editor tab no longer played in the song")
        write { text -> environments.fold(text) { written, environment -> ChordProTabBacking.withTabPlayed(written, environment, isPlayed) } }
    }

    override fun playTuneOn(fileName: String, tune: Int, instrument: BackingInstrument) {
        println("Editor tune's instrument picked: ${instrument.id}")
        write { text -> ChordProTuneBacking.withTuneInstrument(text, tune, instrument) }
    }

    override fun pickSongs(fileName: String, styleName: String) {
        println("Editor song's style picked")
        write { text -> ChordProBacking.withStyleName(text, styleName) }
    }

    override suspend fun writeEdited(edit: SongStyleEdit): String? {
        val write = edit.write(file = fileText())
        val outcome = songStyleOutcomeOf(write)
        println(outcome.breadcrumb)
        (write as? SongStyleWrite.Write)?.text?.let { written -> write { field.draftTextOf(songRenderer.editorTextOf(written, notation)) } }
        return (outcome as? SongStyleOutcome.Written)?.text
    }

    override fun launch(write: suspend () -> Unit) {
        scope.launch { write() }
    }

    /**
     * Writes what [change] makes of the draft's text as the Visual pane's own edit, which closes none of its open sheets
     * as a change from outside would (`rememberOpenedLyricSheets`). The draft first follows the field, which typing on
     * Text may have moved on while the pane was not shown.
     */
    private fun write(change: (String) -> String) {
        session.follow(field.draftTextOf(textFieldState.text.toString()), isHistoryMove = false)
        session.draft.update(change = change)?.let { written -> if (isHeard()) session.heard(written) }
    }
}
