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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.metronome.tempoStepperWidth
import kotlin.math.roundToInt

/**
 * The chord lane's head, under the chart part's name: what belongs to the song rather than to the style, the draft's key,
 * the editor's text transposition stepper, which moves every section's chords as the editor moves a file, never the
 * style; and its tempo (the song's own tempo pill, Tap and a typed number included) at the row's end, with the Metronome
 * tab's slider across the whole range under them for the long way from one tempo to another. Where the row cannot hold
 * the whole tempo pill beside the key (a phone's narrowest width), the tempo gives up its minus and plus, keeping its
 * value to type and Tap, as measured from what the row has left, not by a breakpoint.
 */
@Composable
internal fun BackingSongControls(
    modifier: Modifier = Modifier,
    bpm: Int,
    key: String?,
    onBpmChanged: (Int) -> Unit,
    onKeyMoved: (semitones: Int) -> Unit,
) = Column(
    modifier = modifier.fillMaxWidth().padding(top = 8.dp),
) {
    // The pill's number cross-fades for a change made on the pill and is replaced in place for one the slider makes: a
    // drag changes it many times a second, and a fade restarted that often never gets as far as showing a number.
    var pillChanges by remember { mutableIntStateOf(0) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextTranspositionControls(
            key = key,
            isEnabled = true,
            widestValues = WIDEST_KEYS,
            onTransposed = onKeyMoved,
        )
        Spacer(modifier = Modifier.width(8.dp))
        // Measured after the key, which is laid out first, so the room left decides the tempo's buttons.
        BoxWithConstraints(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            TempoStepper(
                bpm = bpm,
                // The draft's tempo is nobody's override, as the Metronome tab's is not.
                isDefault = true,
                valueKey = pillChanges,
                onStep = { delta ->
                    pillChanges++
                    onBpmChanged(bpm + delta)
                },
                onSet = { set ->
                    pillChanges++
                    onBpmChanged(set)
                },
                onReset = null,
                areButtonsShown = maxWidth >= tempoStepperWidth(isResettable = false),
            )
        }
    }
    TempoSlider(
        bpm = bpm,
        onBpmChanged = onBpmChanged,
    )
}

/** The Metronome tab's tempo slider, read out as the tempo it sets rather than as a share of the range. */
@Composable
private fun TempoSlider(
    bpm: Int,
    onBpmChanged: (Int) -> Unit,
) {
    val sliderDescription = stringResource(Res.string.metronome_tempo_slider)
    val sliderState = stringResource(Res.string.song_details_tempo, bpm.toString())
    CampfireSlider(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = sliderDescription
                stateDescription = sliderState
            },
        value = bpm.toFloat(),
        onValueChange = { onBpmChanged(it.roundToInt()) },
        valueRange = MetronomePattern.BPM_RANGE.first.toFloat()..MetronomePattern.BPM_RANGE.last.toFloat(),
    )
}

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
