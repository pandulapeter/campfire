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
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProSummary
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.controls.keyOfTextChip
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.rendering.writtenKeyOfText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the transposition stepper says, in the editor's [notation] (the summary reads the text into the standard one): the
 * name of the song's `{key}` ([SongKeys.nameOf]), else, where it names none and has chords, the key its chords are in as
 * a `{key}` would name it ([writtenKeyOfText]), as song details' key chip names one, and its capo. Over a capo the key is
 * the one its shapes are in, whichever the file wrote ([SongKeys.capoChartKeyOf]). A `{key}` naming no key is shown as the
 * question mark of no key, as the field marks it as an error. The chords are read off the main thread, in the file's
 * notation: the text the editor opens with and one [stepper] wrote at once, any other once the typing pauses
 * ([collectOncePaused]). With it, every key a step can reach in that notation ([StepperKey.widestKeys]).
 */
@Composable
internal fun rememberStepperKey(
    summary: ChordProSummary,
    text: State<String>,
    songRenderer: SongRenderer,
    notation: UserPreferences.Notation,
    canTranspose: Boolean,
    stepper: TranspositionStepper,
): StepperKey {
    val written = summary.metadata.key
    val name = written?.takeIf(ChordProTransposer::isKey)?.let(SongKeys::nameOf)
    val infers = written == null && summary.hasChords
    val readsCapoChart = name != null && summary.hasChords && (summary.metadata.capo ?: 0) > 0
    // Started over whenever the song stops or starts naming its key, so that a key inferred before a `{key}` was written
    // and deleted again is not shown while its chords are read anew.
    var keyOfChords by remember(infers, readsCapoChart, notation) { mutableStateOf<String?>(null) }
    LaunchedEffect(songRenderer, infers, readsCapoChart, notation, stepper) {
        if (!infers && !readsCapoChart) return@LaunchedEffect
        snapshotFlow { text.value }.collectOncePaused(isReadAtOnce = stepper::isOwn) { current ->
            keyOfChords = withContext(Dispatchers.Default) {
                // The field is in the reader's notation, the reading in the standard one: a German B is the standard Bb.
                val fileText = songRenderer.fileTextOf(current, notation)
                if (infers) songRenderer.writtenKeyOfText(fileText) else SongKeys.capoChartKeyOf(ChordProParser.parse(fileText))
            }
        }
    }
    val key = (keyOfChords ?: name)?.let { songRenderer.editorKeyOf(it, notation) }
    // Each note spelled either way, major and minor.
    val widestKeys = remember(songRenderer, notation) {
        STEPPED_ROOTS.flatMap { root -> listOf(root, "${root}m") }.mapNotNull { songRenderer.editorKeyOf(it, notation) }
    }
    return StepperKey(text = keyOfTextChip(key = key, capo = summary.metadata.capo, canTranspose = canTranspose), widestKeys = widestKeys)
}

private val STEPPED_ROOTS = listOf("C", "C#", "Db", "D", "D#", "Eb", "E", "F", "F#", "Gb", "G", "G#", "Ab", "A", "A#", "Bb", "B")
