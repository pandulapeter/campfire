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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_muted
import com.pandulapeter.campfire.presentation.resources.backing_track_not_heard
import com.pandulapeter.campfire.presentation.resources.backing_track_settings
import com.pandulapeter.campfire.presentation.resources.backing_track_soloed
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel

/**
 * A track's pinned head: its name ([trackNameOf]) in up to two lines, cut short after the second, a row growing taller
 * rather than cutting the first at a large text size, opening the track's sheet (its mute, solo, volume, and
 * instrument). A track the mix silences, muted or left out of a solo, is drawn faded, so what is heard can be read off
 * the grid, and a screen reader hears it muted, soloed, or not heard. Always on the left of its row, its steps running
 * rightwards in every language, so its gap before the steps is on its right.
 */
@Composable
internal fun StepTrackHead(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    level: BackingTrackLevel,
    isHeard: Boolean,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (isHeard) 1f else SILENT_ALPHA,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val state = when {
        level.isMuted -> Res.string.backing_track_muted
        level.isSoloed -> Res.string.backing_track_soloed
        !isHeard -> Res.string.backing_track_not_heard
        else -> null
    }?.let { stringResource(it) }
    Box(
        modifier = modifier
            .width(TRACK_HEAD_WIDTH)
            .heightIn(min = CELL_HEIGHT)
            .absolutePadding(right = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(Res.string.backing_track_settings), role = Role.Button, onClick = onClick)
            .semantics { if (state != null) stateDescription = state }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            modifier = Modifier.alpha(alpha),
            text = trackNameOf(track),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How faded the head of a track the mix silences is, as a disabled control's content. */
private const val SILENT_ALPHA = 0.38f
