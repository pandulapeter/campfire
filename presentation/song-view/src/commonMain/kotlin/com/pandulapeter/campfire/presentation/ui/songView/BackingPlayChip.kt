/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.withStopPreviewed
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * Play of the song's backing from [place], or stop, its mark read from the player only here, so a beat
 * recomposes nothing else: song details' beside a heading ([GridBackingControls]), and the song editor's Visual pane's
 * beside a part's head.
 */
@Composable
internal fun BackingPlayChip(
    backing: GridBacking,
    place: BackingPlace,
    style: TextStyle,
) {
    val heardState by remember(backing, place) { derivedStateOf { backing.playStateOf(place) } }
    val playState = heardState.withStopPreviewed()
    val isPressedBySpace by remember(backing, place) { derivedStateOf { backing.isPressedBySpace(place) } }
    val label = stringResource(if (playState.isStoppable) Res.string.song_details_backing_stop else Res.string.song_details_backing_play)
    CampfireTooltip(label = label, shortcut = KeyShortcut.PLAY.takeIf { isPressedBySpace }) {
        // Pressed through its content rather than the surface's own click, which would grow it to the 48 dp touch target
        // and the heading with it; the part picker's chip is pressed the same way.
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            BackingPlayMark(
                modifier = Modifier
                    .semantics { contentDescription = label }
                    .clickable(role = Role.Button, onClick = { backing.onPlayStop(place) })
                    .padding(horizontal = PLAY_HORIZONTAL_PADDING, vertical = BACKING_CHIP_VERTICAL_PADDING),
                state = playState,
                size = lineHeightOf(style),
            )
        }
    }
}

/**
 * The play chip of a tune's heading while the song's tunes are still to be heard ([LocalTunesPending]): [BackingPlayChip]'s
 * own, where that one will stand, faded as a disabled control is and pressed by nothing.
 */
@Composable
internal fun PendingPlayChip(
    modifier: Modifier = Modifier,
    style: TextStyle,
) {
    val label = stringResource(Res.string.song_details_backing_play)
    Surface(
        modifier = modifier.alpha(DISABLED_ALPHA),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        BackingPlayMark(
            modifier = Modifier
                .semantics {
                    contentDescription = label
                    role = Role.Button
                    disabled()
                }
                .padding(horizontal = PLAY_HORIZONTAL_PADDING, vertical = BACKING_CHIP_VERTICAL_PADDING),
            state = BackingPlayState.Stopped,
            size = lineHeightOf(style),
        )
    }
}

private val PLAY_HORIZONTAL_PADDING = 8.dp

/** Material's disabled content. */
private const val DISABLED_ALPHA = 0.38f
