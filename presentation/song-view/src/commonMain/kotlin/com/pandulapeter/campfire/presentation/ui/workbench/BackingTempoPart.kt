/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import com.pandulapeter.campfire.presentation.ui.components.controls.LabeledControlRow
import com.pandulapeter.campfire.presentation.ui.metronome.TEMPO_MARKING_NAMES
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.metronome.tempoMarking
import kotlin.math.roundToInt

/**
 * The tempo, a part of its own between the groove and the chart: it belongs to neither the style nor the sections, and is
 * where a tempo per section will be set. The Italian marking the tempo falls under stands beside the song's own tempo pill
 * (Tap and a typed number included), as on the Metronome tab (read from the felt beat of [timeSignature]), with its slider across the whole range under them for the
 * long way from one tempo to another, at most [TEMPO_SLIDER_MAX_WIDTH] wide; a run of steps, taps, or a drag is undone as one.
 */
@Composable
fun BackingTempoPart(
    modifier: Modifier = Modifier,
    bpm: Int,
    timeSignature: TimeSignature,
    isDefault: Boolean,
    onBpmChanged: (bpm: Int) -> Unit,
    onReset: (() -> Unit)?,
    contentPadding: PaddingValues,
) = BackingPart(
    modifier = modifier,
    title = stringResource(Res.string.song_editor_insert_tempo),
    contentPadding = contentPadding,
) {
    val layoutDirection = LocalLayoutDirection.current
    // The pill's number cross-fades for a change made on the pill and is replaced in place for one the slider makes: a
    // drag changes it many times a second, and a fade restarted that often never gets as far as showing a number.
    var pillChanges by remember { mutableIntStateOf(0) }
    val horizontalPadding = Modifier.padding(
        start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
        end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
    )
    LabeledControlRow(
        // As wide as the slider at most, so that on a wide window the stepper ends where the slider does.
        modifier = horizontalPadding.widthIn(max = TEMPO_SLIDER_MAX_WIDTH).fillMaxWidth(),
        label = { TempoMarking(markings = listOf(tempoMarking(bpm, timeSignature))) },
        // Every marking rather than the one shown, which changes many times a second under a dragged slider: the row
        // takes the form the widest of them needs, so it never changes form while the slider is dragged.
        decidingLabel = { TempoMarking(markings = TEMPO_MARKING_NAMES) },
    ) {
        TempoStepper(
            bpm = bpm,
            // The groovebox's tempo is nobody's override, as the Metronome tab's is not; a song's is this device's own.
            isDefault = isDefault,
            valueKey = pillChanges,
            onStep = { delta ->
                pillChanges++
                onBpmChanged(bpm + delta)
            },
            onSet = { set ->
                pillChanges++
                onBpmChanged(set)
            },
            onReset = onReset,
        )
    }
    val sliderDescription = stringResource(Res.string.metronome_tempo_slider)
    val sliderState = stringResource(Res.string.song_details_tempo, bpm.toString())
    CampfireSlider(
        // Capped, at the start edge, since a slider across a wide window moves the tempo by several beats a millimetre.
        modifier = horizontalPadding
            .widthIn(max = TEMPO_SLIDER_MAX_WIDTH)
            .fillMaxWidth()
            .semantics {
                contentDescription = sliderDescription
                // The range info alone is read as a percentage of the range, which says nothing about a tempo.
                stateDescription = sliderState
            },
        value = bpm.toFloat(),
        onValueChange = { onBpmChanged(it.roundToInt()) },
        valueRange = MetronomePattern.BPM_RANGE.first.toFloat()..MetronomePattern.BPM_RANGE.last.toFloat(),
    )
}

/** The Italian markings a tempo falls under, one a line. */
@Composable
private fun TempoMarking(
    markings: List<String>,
) = Column {
    markings.forEach { marking ->
        Text(
            text = marking,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The widest the tempo's slider gets, from the part's start edge, however wide the window. */
private val TEMPO_SLIDER_MAX_WIDTH = 480.dp
