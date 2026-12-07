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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_settings

/**
 * A track's pinned head: its instrument alone, cut short rather than wrapped, so every row keeps one height, opening the
 * track's sheet (its mute, solo, volume, and instrument). A track the mix silences, muted or left out of a solo, is
 * drawn faded, so what is heard can be read off the grid. Always on the left of its row, its steps running rightwards
 * in every language, so its gap before the steps is on its right.
 */
@Composable
internal fun StepTrackHead(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    isHeard: Boolean,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (isHeard) 1f else SILENT_ALPHA,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    Box(
        modifier = modifier
            .width(TRACK_HEAD_WIDTH)
            .height(CELL_HEIGHT)
            .absolutePadding(right = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(Res.string.backing_track_settings), role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            modifier = Modifier.alpha(alpha),
            text = trackNameOf(track),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How faded the head of a track the mix silences is, as a disabled control's content. */
private const val SILENT_ALPHA = 0.38f
