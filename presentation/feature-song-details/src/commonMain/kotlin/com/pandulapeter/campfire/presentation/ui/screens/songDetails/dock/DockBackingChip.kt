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
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * The song's backing's play and stop in the tempo chip's place, where the dock has no tempo chip (the metronome off,
 * [DockRows.hasBackingButton]), so that the screen still has one pinned control stopping whatever plays: there for every
 * song with a backing, whether it plays or not, so that nothing pops in as it starts. Built as the tempo chip's play and
 * stop is, on the same [DockControlPill] at the same [height]: a [DockEndButton] where the chip is chip-high, a round
 * [DockRoundButton] where it is tall ([isTall], smaller on a narrow window, [isCompact]). Its mark is the section chips'
 * (play, the wait, the count-in, stop), primary while the backing sounds; it plays and stops the backing of the song
 * [fileName] as [rememberBackingButtonState] says. Where it would be all the dock holds, it floats beside the step buttons
 * instead (`SongBackingButton`, [DockRows.isBackingButtonFloating]).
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
    val button = rememberBackingButtonState(backing, fileName, breadcrumb = "Dock: backing played")
    Box(contentAlignment = Alignment.Center) {
        if (isTall) {
            val compactness = dockCompactness(isCompact)
            val size = dockRoundButtonSize(compactness)
            DockRoundButton(
                modifier = Modifier.padding(horizontal = dockTallButtonPadding(compactness)),
                label = button.label,
                shortcut = button.shortcut,
                size = size,
                isActive = button.isActive,
                onClick = button.onClick,
                stateSemantics = button.stateSemantics,
            ) {
                BackingPlayMark(state = button.state, size = dockRoundMarkSize(size))
            }
        } else {
            DockEndButton(
                modifier = Modifier.padding(horizontal = BACKING_CHIP_PADDING),
                label = button.label,
                shortcut = button.shortcut,
                isActive = button.isActive,
                onClick = button.onClick,
                stateSemantics = button.stateSemantics,
            ) {
                BackingPlayMark(state = button.state, size = DOCK_END_MARK_SIZE)
            }
        }
    }
}

private val BACKING_CHIP_PADDING = 4.dp

/** How wide the chip-high [DockBackingChip] is, which the dock weighs as it does the tempo chip's width. */
internal val DOCK_BACKING_CHIP_WIDTH = DOCK_END_BUTTON_WIDTH + BACKING_CHIP_PADDING * 2
