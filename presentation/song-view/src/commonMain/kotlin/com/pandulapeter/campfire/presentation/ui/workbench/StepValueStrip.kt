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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_step_strip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice

/**
 * The value strip over the step grid's rows, for the track [selected] (none where the grid has no editable track),
 * under a line naming that track in the selected head's color, so that the strip and the row it acts on read as one,
 * appearing with the first track added and leaving with the last. While it leaves it keeps the track it last showed.
 * Between tracks of the same tokens it changes in place: the tap that moved it landed in the grid, and the tinted row
 * says which track it serves now. Between tracks of other tokens (a drum's and a strummed track's) the one row fades into
 * the other as the strip grows or shrinks to its new width.
 */
@Composable
internal fun StepValueStripHost(
    selected: StepGridTrack?,
    stamps: StepStamps,
) {
    val shown = remember { ShownTrack(selected) }
    if (selected != null) shown.track = selected
    AnimatedVisibility(
        visible = selected != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        shown.track?.let { track ->
            StepValueStrip(
                modifier = Modifier.padding(bottom = 8.dp),
                track = track,
                label = textResource(Res.string.backing_step_strip, trackNameOf(track)),
                stamp = stamps.stampOf(track),
                onPicked = { stamp ->
                    println("Backing step value picked")
                    stamps.pick(track, stamp)
                },
            )
        }
    }
}

/**
 * The tokens [track] can hold, named [label] ([stepChoicesOf]), the cells' own ([stepCellMarkOf]), with [stamp], what a tap on its cells
 * writes, selected: so that a run of steps takes a tap each, and the strip teaches the tokens a cell shows. A token is
 * one glyph, so its segments, at most [STRIP_SEGMENT_MAX_WIDTH] each, are padded 1 dp at their sides: a strummed
 * track's fourteen share 328 dp on a phone, 23.4 dp each, which holds `m` at the largest text. Each names itself in words, on hover and to a screen reader.
 */
@Composable
private fun StepValueStrip(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    label: String,
    stamp: BackingStep,
    onPicked: (BackingStep) -> Unit,
) {
    val choices = stepChoicesOf(track.instrument)
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    // Keyed by the tokens alone, so that a pick, or a track of the same tokens, changes the row in place.
    AnimatedContent(
        modifier = modifier,
        targetState = StripState(choices = choices, instrument = track.instrument, stamp = stamp),
        transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
        contentAlignment = Alignment.CenterStart,
        contentKey = { it.choices },
    ) { state ->
        SegmentedChoice(
            modifier = Modifier
                .widthIn(max = STRIP_SEGMENT_MAX_WIDTH * state.choices.size)
                .semantics { contentDescription = label },
            options = state.choices.map { it to stepCellMarkOf(it, state.instrument) },
            selected = state.stamp,
            shouldApplyPadding = false,
            isInline = true,
            describe = { stepChoiceNameOf(it, state.instrument) },
            labelSidePadding = 1.dp,
            onSelected = onPicked,
        )
    }
}

/** What the strip's row shows: the tokens of the track it serves, read as its instrument's, and the one selected. */
private data class StripState(
    val choices: List<BackingStep>,
    val instrument: BackingInstrument?,
    val stamp: BackingStep,
)

private class ShownTrack(var track: StepGridTrack?)
