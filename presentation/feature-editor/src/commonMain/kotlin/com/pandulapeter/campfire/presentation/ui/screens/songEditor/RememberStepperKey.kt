/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProSummary
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.writtenKeyOfText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * The key the transposition stepper names, in the editor's [notation] (the summary reads it into the standard one): the
 * song's `{key}`, else, where it names none and has chords, the key its chords are in as a `{key}` would name it
 * (`writtenKeyOfText`), as song details' key chip names one. A `{key}` naming no key is shown as the question mark of no
 * key, as the field marks it as an error. The chords are read off the main thread, in the file's notation, each text typed
 * cancelling the read of the one before.
 */
@Composable
internal fun rememberStepperKey(summary: ChordProSummary, text: State<String>, songRenderer: SongRenderer, notation: UserPreferences.Notation): String? {
    val written = summary.metadata.key
    val infers = written == null && summary.hasChords
    // Started over whenever the song stops or starts naming its key, so that a key inferred before a `{key}` was written
    // and deleted again is not shown while its chords are read anew.
    var inferred by remember(infers, notation) { mutableStateOf<String?>(null) }
    LaunchedEffect(songRenderer, infers, notation) {
        if (!infers) return@LaunchedEffect
        snapshotFlow { text.value }.collectLatest { current ->
            // The field is in the reader's notation, the reading in the standard one: a German B is the standard Bb.
            inferred = withContext(Dispatchers.Default) { songRenderer.writtenKeyOfText(songRenderer.fileTextOf(current, notation)) }
        }
    }
    val key = if (infers) inferred else written?.takeIf(ChordProTransposer::isKey)
    return key?.let { songRenderer.editorKeyOf(it, notation) }?.let(ChordProNotation::keyWithAccidentalSigns)
}
