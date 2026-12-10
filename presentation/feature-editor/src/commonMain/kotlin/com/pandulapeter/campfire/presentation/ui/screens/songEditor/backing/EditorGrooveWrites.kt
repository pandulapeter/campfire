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
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEdit
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveOutcome
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveWrite
import com.pandulapeter.campfire.presentation.ui.backing.songGrooveOutcomeOf
import com.pandulapeter.campfire.presentation.ui.chordProField.replaceChanged
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGroovePick
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveWrites
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The sheets of the song's grooves ([SongGrooveWrites]) over the editor's field rather than the file: they read the song
 * as the field holds it, in the standard notation, and write a groove picked, or the grooves the groove sheet edited as it
 * closes, into the field as the stretch that changed, one undo step each, as every Visual edit is; only Save writes the
 * file. Nothing is written while the app is paused: the field, the editor's draft, is what is kept, and the sheet writes
 * into it as it closes.
 */
internal class EditorGrooveWrites(
    private val textFieldState: TextFieldState,
    private val summaryCache: ChordProSummaryCache,
    private val songRenderer: SongRenderer,
    private val notation: UserPreferences.Notation,
    private val scope: CoroutineScope,
) : SongGrooveWrites {

    /** The field's text as the file would hold it. */
    fun fileText() = songRenderer.fileTextOf(textFieldState.text.toString(), notation)

    override fun textOf(fileName: String) = fileText()

    override fun pick(pick: SongGroovePick, groove: String?) {
        println(if (groove == null) "Editor section's groove cleared" else "Editor section's groove picked")
        val text = fileText()
        write(
            when (val place = pick.place) {
                is BackingPlace.Grids -> place.environments.fold(text) { written, environment -> SongBackingText.withSectionGroove(written, environment, groove) }
                is BackingPlace.Sung -> SongBackingText.withSungGroove(text, place.ordinal, groove)
            },
        )
    }

    override suspend fun writeEdited(edit: SongGrooveEdit): String? {
        val write = edit.write(file = fileText())
        val outcome = songGrooveOutcomeOf(write)
        println(outcome.breadcrumb)
        (write as? SongGrooveWrite.Write)?.text?.let(::write)
        return (outcome as? SongGrooveOutcome.Written)?.text
    }

    override fun launch(write: suspend () -> Unit) {
        scope.launch { write() }
    }

    override fun whileOpen(flush: suspend () -> Unit): () -> Unit = {}

    private fun write(fileText: String) {
        val written = songRenderer.editorTextOf(fileText, notation)
        if (written != textFieldState.text.toString()) {
            summaryCache.clear()
            textFieldState.replaceChanged(written)
        }
    }
}
