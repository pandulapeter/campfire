/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.metronome.tempoStepperWidth

/**
 * The chord lane's head, under the chart part's name: what belongs to the song rather than to the style, the draft's tempo (the song's
 * own tempo pill, Tap and a typed number included) and its key, the editor's text transposition stepper, which moves
 * every section's chords as the editor moves a file, never the style. Where the row cannot hold the whole tempo pill
 * beside the key (a phone's narrowest width), the tempo gives up its minus and plus, keeping its value to
 * type and Tap, as measured from what the row has left, not by a breakpoint.
 */
@Composable
internal fun BackingSongControls(
    modifier: Modifier = Modifier,
    bpm: Int,
    key: String?,
    onBpmChanged: (Int) -> Unit,
    onKeyMoved: (semitones: Int) -> Unit,
) = Row(
    modifier = modifier.fillMaxWidth().padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // Measured after the key, which is laid out first, so the room left decides the tempo's buttons.
    BoxWithConstraints(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        TempoStepper(
            bpm = bpm,
            // The draft's tempo is nobody's override, as the Metronome tab's is not.
            isDefault = true,
            onStep = { delta -> onBpmChanged(bpm + delta) },
            onSet = onBpmChanged,
            onReset = null,
            areButtonsShown = maxWidth >= tempoStepperWidth(isResettable = false),
        )
    }
    Spacer(modifier = Modifier.width(8.dp))
    TextTranspositionControls(
        key = key,
        isEnabled = true,
        widestValues = WIDEST_KEYS,
        onTransposed = onKeyMoved,
    )
}

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
