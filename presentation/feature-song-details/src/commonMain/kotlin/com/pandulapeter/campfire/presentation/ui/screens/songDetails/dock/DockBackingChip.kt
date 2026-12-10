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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * The song's backing's play and stop in the tempo chip's place, where the dock has no tempo chip (the metronome off,
 * [DockRows.hasBackingButton]), so that the screen still has one pinned control stopping whatever plays: there for every
 * song with a backing, whether it plays or not, so that nothing pops in as it starts. Built as the tempo chip's play and
 * stop is, on the same [DockControlPill] at the same [height]: a [DockEndButton] where the chip is chip-high, a round
 * [DockRoundButton] where it is tall ([isTall], smaller on a narrow window, [isCompact]). Its mark is the section chips'
 * (play, the wait, the count-in, stop), primary while the backing sounds; it plays the backing of the song [fileName] from
 * the loop's first bar, as Space does, and stops whichever song's plays ([rememberDockBackingStop]).
 */
@Composable
internal fun DockBackingChip(
    modifier: Modifier = Modifier,
    backing: SongBackingControls,
    fileName: String,
    height: Dp,
    isTall: Boolean = false,
    isCompact: Boolean = false,
) = DockControlPill(
    modifier = modifier.height(height),
    shape = if (isTall) RoundedCornerShape(DOCK_TALL_CORNER) else CircleShape,
    onClickLabel = "",
    onClick = null,
) {
    val stop = rememberDockBackingStop(backing)
    val label = stringResource(if (stop == null) Res.string.song_details_backing_play else Res.string.song_details_backing_stop)
    // Space is auto scroll's while the song scrolls by itself and no backing plays.
    val shortcut = KeyShortcut.PLAY.takeIf { stop != null || !backing.isAutoScrollTaking() }
    val onClick: () -> Unit = stop?.stop ?: {
        println("Dock: backing played")
        backing.starts[fileName]?.invoke()
    }
    val state = stop?.state ?: BackingPlayState.Stopped
    val stateSemantics = stop?.let { dockBackingStopSemantics(it) } ?: {}
    Box(contentAlignment = Alignment.Center) {
        if (isTall) {
            val compactness = dockCompactness(isCompact)
            val size = dockRoundButtonSize(compactness)
            DockRoundButton(
                modifier = Modifier.padding(horizontal = dockTallButtonPadding(compactness)),
                label = label,
                shortcut = shortcut,
                size = size,
                isActive = stop != null,
                onClick = onClick,
                stateSemantics = stateSemantics,
            ) {
                BackingPlayMark(state = state, size = dockRoundMarkSize(size))
            }
        } else {
            DockEndButton(
                modifier = Modifier.padding(horizontal = BACKING_CHIP_PADDING),
                label = label,
                shortcut = shortcut,
                isActive = stop != null,
                onClick = onClick,
                stateSemantics = stateSemantics,
            ) {
                BackingPlayMark(state = state, size = DOCK_END_MARK_SIZE)
            }
        }
    }
}

private val BACKING_CHIP_PADDING = 4.dp

/** How wide the chip-high [DockBackingChip] is, which the dock weighs as it does the tempo chip's width. */
internal val DOCK_BACKING_CHIP_WIDTH = DOCK_END_BUTTON_WIDTH + BACKING_CHIP_PADDING * 2
