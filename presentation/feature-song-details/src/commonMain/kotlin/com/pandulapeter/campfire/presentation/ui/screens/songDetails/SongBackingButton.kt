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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * The song's backing's play and pause, the screen's own for every song with a backing whatever the dock holds, never the
 * dock's (whose tempo chip's play and stop is the click's alone): the last of the step buttons. Round and filled in the
 * primary color, as the Backing screen's play button is, which sets it apart from the step buttons beside it and reads
 * as what plays. It is there from the screen's first frame where the song has a backing, then comes and goes with the
 * song's backing ([isVisible]) as the pager turns, the step buttons giving way. A press tells [onPressed] (which ends its
 * halo for good, `SongBackingInvitation`), [onCentered] hears where its middle is in the window, and [onShownChange]
 * whether it stands whole on the screen, done arriving, which the halo waits for.
 */
@Composable
internal fun SongBackingButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    backing: SongBackingControls,
    fileName: String,
    onPressed: () -> Unit,
    onCentered: (Offset) -> Unit,
    onShownChange: (Boolean) -> Unit,
) = FloatingControlVisibility(
    modifier = modifier,
    isVisible = isVisible,
    isFirstShownAtOnce = true,
    shape = CircleShape,
    onShownChange = onShownChange,
) {
    val button = rememberBackingButtonState(backing, fileName)
    val colorScheme = MaterialTheme.colorScheme
    CampfireTooltip(label = button.label, shortcut = button.shortcut) {
        SongFloatingButton(
            modifier = Modifier
                .onGloballyPositioned { onCentered(it.boundsInRoot().center) }
                .semantics {
                    contentDescription = button.label
                    button.stateSemantics(this)
                },
            isEnabled = true,
            onClick = {
                onPressed()
                button.onClick()
            },
            shape = CircleShape,
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary,
        ) {
            BackingPlayMark(state = button.state, size = BACKING_MARK_SIZE, isPausing = button.isPausing)
        }
    }
}

private val BACKING_MARK_SIZE = 20.dp
