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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlayChip
import com.pandulapeter.campfire.presentation.ui.songView.GridBackingControls
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking

/**
 * What a part's head plays and with what, as song details' headings show it ([GridBackingControls]): song details' play
 * button and the chip naming the groove the part plays, which opens the song's grooves for it. A hidden grid has the
 * play button alone ([isHidden]): it plays no groove at a place of its own, the parts played over it naming theirs.
 * Level with the pencil on the head's top line ([isOnOwnLine] false), or on a line of its own under the pill, starting
 * at the pill's edge, where the window is too narrow to keep the name whole beside them ([isSectionHeadNarrow]).
 */
@Composable
internal fun SectionHeadControls(
    modifier: Modifier = Modifier,
    place: BackingPlace,
    isHidden: Boolean,
    isOnOwnLine: Boolean,
) {
    val backing = LocalGridBacking.current ?: return
    val style = MaterialTheme.typography.titleSmall
    Box(
        modifier = modifier.heightIn(min = if (isOnOwnLine) 0.dp else SECTION_HEAD_HEIGHT),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (isHidden) {
            BackingPlayChip(backing = backing, place = place, style = style)
        } else {
            // The controls keep a gap before them, which on a line of their own would set them in from the pill's edge.
            GridBackingControls(modifier = if (isOnOwnLine) Modifier.offset(x = -CONTROLS_GAP) else Modifier, place = place, style = style)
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

private val CONTROLS_GAP = 8.dp
private val NARROW_HEAD_WIDTH = 600.dp
