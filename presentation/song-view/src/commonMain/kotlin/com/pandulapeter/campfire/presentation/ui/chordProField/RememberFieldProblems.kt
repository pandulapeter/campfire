/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.abc.api.AbcMessage
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.chordpro.edit.ChordProAbcTunes
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.notation.LocalAbcRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * What the checks find in a ChordPro field's [text] (the song editor's, or the lines of an item the Visual pane types as
 * written), [CHECK_DELAY_MILLIS] after typing stops, read as snapshot state by the field's output transformation
 * ([FieldProblems]); null before the first check. The ChordPro problem reader reads the
 * backing lines and grids off the main thread (a song's chords over its lyrics are never checked), and where something
 * renders notation the notation engine's complaints about the tunes are merged in.
 *
 * Each tune is engraved for its messages alone, apart from the ones the Visual pane draws, which are the reader's (a song
 * title left out, one part of a score): the positions reported have to be of the text as typed. The messages of the last
 * tunes are kept by their text, so an edit outside a tune engraves nothing again. The song editor remembers it where the
 * editor is, not in a pane, which is composed afresh whenever Text and Visual change places.
 */
@Composable
fun rememberFieldProblems(text: State<String>, tabPlayer: TabPlayer?): () -> FieldProblems? {
    val renderer = LocalAbcRenderer.current
    var problems by remember { mutableStateOf<FieldProblems?>(null) }
    LaunchedEffect(renderer, text, tabPlayer) {
        val messagesByTune = LinkedHashMap<String, List<AbcMessage>>()
        snapshotFlow { text.value }.collectLatest { current ->
            delay(CHECK_DELAY_MILLIS)
            val chordPro = FieldProblems.readChordPro(current, tabPlayer)
            if (renderer == null) {
                problems = chordPro
                return@collectLatest
            }
            val tunes = ChordProAbcTunes.of(current)
            val messages = tunes.associate { tune ->
                tune.text to (
                    messagesByTune[tune.text] ?: when (val rendering = renderer.render(tune = tune.text, width = AbcRenderer.TEXT_LINE_WIDTH, transposition = 0)) {
                        is AbcRendering.Systems -> rendering.messages
                        is AbcRendering.Failed -> rendering.messages
                    }
                )
            }
            messagesByTune.clear()
            messagesByTune.putAll(messages)
            problems = FieldProblems.ofNotation(text = current, tunes = tunes, messagesOf = { messages[it.text].orEmpty() }) + chordPro
        }
    }
    return remember { { problems } }
}

private const val CHECK_DELAY_MILLIS = 500L
