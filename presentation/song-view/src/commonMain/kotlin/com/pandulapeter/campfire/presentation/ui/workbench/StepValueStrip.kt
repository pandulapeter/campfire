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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_step_strip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice

/**
 * The value strip over the step grid's rows, for the track [selected] (none where the grid has no editable track),
 * under a line naming that track in the selected head's color, so that the strip and the row it acts on read as one,
 * appearing with the first track added and leaving with the last. While it leaves it keeps the track it last showed.
 * Between tracks it changes in place: the tap that moved it landed in the grid, and the tinted row says which track it
 * serves now.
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
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                val label = textResource(Res.string.backing_step_strip, trackNameOf(track))
                Text(
                    // The strip itself is named so to a screen reader, which would hear the line twice.
                    modifier = Modifier.padding(bottom = 4.dp).clearAndSetSemantics {},
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StepValueStrip(
                    track = track,
                    label = label,
                    stamp = stamps.stampOf(track),
                    onPicked = { stamp ->
                        println("Backing step value picked")
                        stamps.pick(track, stamp)
                    },
                )
            }
        }
    }
}

/**
 * The tokens [track] can hold, named [label] ([stepChoicesOf]), the cells' own ([stepMarkOf]), with [stamp], what a tap on its cells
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
    val isDrum = track.instrument?.isDrum == true
    val choices = stepChoicesOf(track.instrument)
    SegmentedChoice(
        modifier = modifier
            .widthIn(max = STRIP_SEGMENT_MAX_WIDTH * choices.size)
            .semantics { contentDescription = label },
        options = choices.map { it to stepMarkOf(it) },
        selected = stamp,
        shouldApplyPadding = false,
        isInline = true,
        describe = { stepChoiceNameOf(it, isDrum) },
        labelSidePadding = 1.dp,
        onSelected = onPicked,
    )
}

private class ShownTrack(var track: StepGridTrack?)
