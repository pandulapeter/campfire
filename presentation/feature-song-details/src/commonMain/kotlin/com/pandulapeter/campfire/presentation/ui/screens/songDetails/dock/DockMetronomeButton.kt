/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIcon

/**
 * Play and stop for the click, as the end of the dock's tempo chip and of its metronome panel: the metronome mark rather
 * than a play mark, which the dock's other play buttons (a section's backing, auto scroll) already draw, swinging with
 * the click ([DockMetronome.iconBeat], where the visual beat is on) and in the primary color while it sounds
 * ([DockEndButton]'s active color), as the Backing screen's click is, so that a click without the visual beat still
 * shows. It takes the press over the row's whole height, M said as its key. The tall tempo chip's is
 * [DockRoundMetronomeButton]. While the song's backing sounds, both are its stop instead ([DockBackingStop]: the section
 * chips' stop mark, primary, Space said as its key), so that the screen's one pinned play control stops whatever plays;
 * the click is then the Tempo sheet's and M's.
 */
@Composable
internal fun DockMetronomeButton(
    modifier: Modifier = Modifier,
    metronome: DockMetronome,
) {
    val isSounding = metronome.panel.isClickSounding
    val backingStop = rememberDockBackingStop(metronome.backing)
    if (backingStop != null) {
        return DockEndButton(
            modifier = modifier,
            label = stringResource(Res.string.song_details_backing_stop),
            shortcut = KeyShortcut.PLAY,
            isActive = true,
            onClick = backingStop.stop,
            stateSemantics = dockBackingStopSemantics(backingStop),
        ) {
            BackingPlayMark(state = backingStop.state, size = DOCK_END_MARK_SIZE)
        }
    }
    DockEndButton(
        modifier = modifier,
        label = stringResource(if (isSounding) Res.string.metronome_stop else Res.string.metronome_start),
        shortcut = KeyShortcut.METRONOME,
        isActive = isSounding,
        onClick = metronome.onPlayStop,
    ) {
        MetronomeIcon(
            modifier = Modifier.size(DOCK_END_MARK_SIZE),
            beat = metronome.iconBeat,
            contentDescription = null,
        )
    }
}

/**
 * Play and stop for the click as a round button ([DockRoundButton], [size] wide, active while the click sounds): the end
 * of the tall tempo chip beside the diagrams, where there is room for a button a finger finds without looking. Its mark
 * is [DockMetronomeButton]'s.
 */
@Composable
internal fun DockRoundMetronomeButton(
    modifier: Modifier = Modifier,
    metronome: DockMetronome,
    size: Dp,
) {
    val isSounding = metronome.panel.isClickSounding
    val backingStop = rememberDockBackingStop(metronome.backing)
    if (backingStop != null) {
        return DockRoundButton(
            modifier = modifier,
            label = stringResource(Res.string.song_details_backing_stop),
            shortcut = KeyShortcut.PLAY,
            size = size,
            isActive = true,
            onClick = backingStop.stop,
            stateSemantics = dockBackingStopSemantics(backingStop),
        ) {
            BackingPlayMark(state = backingStop.state, size = dockRoundMarkSize(size))
        }
    }
    DockRoundButton(
        modifier = modifier,
        label = stringResource(if (isSounding) Res.string.metronome_stop else Res.string.metronome_start),
        shortcut = KeyShortcut.METRONOME,
        size = size,
        isActive = isSounding,
        onClick = metronome.onPlayStop,
    ) {
        val contentColor = LocalContentColor.current
        MetronomeIcon(
            modifier = Modifier.size(dockRoundMarkSize(size)),
            beat = metronome.iconBeat,
            contentDescription = null,
            // The primary pulse would vanish into the sounding button's primary fill: the beat is its swing and growth.
            pulseColor = contentColor,
        )
    }
}
