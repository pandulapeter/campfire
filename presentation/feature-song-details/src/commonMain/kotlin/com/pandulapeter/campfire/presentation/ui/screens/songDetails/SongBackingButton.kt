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

import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.rememberBackingButtonState
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * The song's backing's play and stop where it would be all the dock holds (`DockRows.isBackingButtonFloating`): a small
 * floating button beside the step buttons, so that no dock stays on the screen for one button. It is the dock's
 * `DockBackingChip` in every other way, filled as the auto scroll's play button is, so that it reads as something that
 * plays rather than as one more step; it comes and goes with the song's backing ([isVisible]) as the step buttons do.
 */
@Composable
internal fun SongBackingButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    backing: SongBackingControls,
    fileName: String,
) = FloatingControlVisibility(
    modifier = modifier,
    isVisible = isVisible,
    shape = FloatingActionButtonDefaults.smallShape,
) {
    val button = rememberBackingButtonState(backing, fileName, breadcrumb = "Song details: floating backing button played")
    val colors = IconButtonDefaults.filledIconButtonColors()
    CampfireTooltip(label = button.label, shortcut = button.shortcut) {
        SongFloatingButton(
            modifier = Modifier.semantics {
                contentDescription = button.label
                button.stateSemantics(this)
            },
            isEnabled = true,
            onClick = button.onClick,
            containerColor = colors.containerColor,
            contentColor = colors.contentColor,
        ) {
            BackingPlayMark(state = button.state, size = BACKING_MARK_SIZE)
        }
    }
}

private val BACKING_MARK_SIZE = 20.dp
