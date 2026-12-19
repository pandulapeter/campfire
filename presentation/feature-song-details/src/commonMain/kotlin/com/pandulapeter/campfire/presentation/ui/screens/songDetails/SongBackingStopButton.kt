/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * The song's backing's stop, beside its play and pause ([SongBackingButton]), there while [isVisible]
 * ([rememberHasBackingStop]): it stops the backing, or forgets where it was paused, which the page's light goes with, and
 * [onStopped] takes the page back to the song's start, so that the next play starts there too. A plain stop: playing from
 * the start is the first section's chip's. Smaller than the buttons beside it and in their colour, not the primary one of
 * what plays.
 */
@Composable
internal fun SongBackingStopButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    backing: SongBackingControls,
    fileName: String,
    onStopped: () -> Unit,
) = FloatingControlVisibility(
    modifier = modifier,
    isVisible = isVisible,
    shape = CircleShape,
) {
    val label = stringResource(Res.string.song_details_backing_stop)
    CampfireTooltip(label = label) {
        SongFloatingButton(
            modifier = Modifier.semantics { contentDescription = label },
            isEnabled = true,
            onClick = {
                println("Song details: backing stop button pressed")
                backing.playback.stop(fileName)
                onStopped()
            },
            shape = CircleShape,
            size = BACKING_STOP_SIZE,
        ) {
            BackingPlayMark(state = BackingPlayState.Playing, size = STOP_MARK_SIZE)
        }
    }
}

/**
 * Whether the song [fileName] has something for [SongBackingStopButton] to stop: its backing playing (counting in
 * included), or paused. A tab looping alone has none, its play button being its stop already.
 */
@Composable
internal fun rememberHasBackingStop(backing: SongBackingControls?, fileName: String?): Boolean {
    if (backing == null || fileName == null) return false
    val playing by backing.playback.song.collectAsStateWithLifecycle()
    val paused by backing.playback.paused.collectAsStateWithLifecycle()
    val tabAlone by backing.playback.tab.collectAsStateWithLifecycle()
    return (playing == fileName && tabAlone == null) || paused?.fileName == fileName
}

private val STOP_MARK_SIZE = 16.dp
