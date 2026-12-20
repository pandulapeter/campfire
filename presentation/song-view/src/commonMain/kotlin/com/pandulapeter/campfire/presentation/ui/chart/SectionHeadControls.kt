/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlayChip
import com.pandulapeter.campfire.presentation.ui.songView.GridBackingControls
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.TabSilenceChip

/**
 * What a part's head plays and with what, as song details' headings show it ([GridBackingControls]): song details' play
 * button and the chip naming the style the part plays, which opens the song's styles for it, travelling in as a part is
 * given backing ([place] arriving). A hidden grid has the play button alone ([isHidden]): it plays no style at a place
 * of its own, the parts played over it naming theirs. What a part is played over is never said here but in the head's
 * notes, as a grid's parts are, so that the bars and the style they play in never stand in each other's place.
 * A tab with silent bars has the chip that says why after them, or in their place ([TabSilenceChip]).
 * Level with the pencil on the head's top line ([isOnOwnLine] false), or on a line of its own under the pill, starting
 * at the pill's edge, where the window is too narrow to keep the name whole beside them ([isSectionHeadNarrow]).
 */
@Composable
internal fun SectionHeadControls(
    modifier: Modifier = Modifier,
    place: BackingPlace?,
    isHidden: Boolean,
    isOnOwnLine: Boolean,
) {
    val backing = LocalGridBacking.current
    val style = MaterialTheme.typography.titleSmall
    Box(
        // The song details' controls keep a gap before them, the play button alone none.
        modifier = modifier
            .offset(x = controlsOffsetOf(isOnOwnLine, lead = if (isHidden) 0.dp else CONTROLS_GAP))
            .heightIn(min = if (isOnOwnLine) 0.dp else SECTION_HEAD_HEIGHT),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (isHidden) {
            if (backing != null && place != null) BackingPlayChip(backing = backing, place = place, style = style)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GridBackingControls(modifier = Modifier.weight(1f, fill = false), place = place, style = style)
                TabSilenceChip(place = place, style = style)
            }
        }
    }
}

/**
 * Whether a part's head is too narrow for its controls beside the name: a window under 600 dp of the interface (the
 * window size classes' compact width), where a name and two chips on one line would cut the name short.
 */
@Composable
internal fun isSectionHeadNarrow(): Boolean =
    with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } < NARROW_HEAD_WIDTH

/**
 * How far the controls are moved towards the start of their line, which keeps a [lead] gap before them of its own: to the
 * pill's edge on a line of their own, and beside the pencil to a chip's gap from its icon, the pencil's touch target
 * reaching well past its icon and leaving room that only reads as a gap between two unrelated groups.
 */
private fun controlsOffsetOf(isOnOwnLine: Boolean, lead: Dp): Dp =
    if (isOnOwnLine) -lead else CONTROLS_GAP - EDIT_PENCIL_MARGIN - lead

private val CONTROLS_GAP = 8.dp
private val NARROW_HEAD_WIDTH = 600.dp
