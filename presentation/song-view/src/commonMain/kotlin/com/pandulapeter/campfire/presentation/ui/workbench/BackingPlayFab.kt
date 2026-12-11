/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.withStopPreviewed
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * The song editor's play and stop of a song's backing, one floating action button over all of its panes, at the bottom
 * end of the song's own column (never over the Visual pane's side panel, [songColumnEndRoom]), [contentPadding]'s end and
 * bottom insets (the navigation bar, the keyboard) clear of it: an obvious stop wherever the backing was started, its
 * mark showing the wait for the first beat and the count-in ([BackingPlayMark]). The song under it gets
 * [BACKING_PLAY_FAB_ROOM] more room at its bottom, so its last part can be scrolled out from under it. Round and filled in
 * the primary color as the other play buttons are, its shadow drawn by [FloatingControlVisibility], there from the
 * editor's first frame where [isVisible], and leaving and coming back as it changes. [shortcut] is the key pressing it
 * on the pane shown, null where none does (the text field takes every key).
 */
@Composable
fun BackingPlayFab(
    modifier: Modifier = Modifier,
    playState: BackingPlayState,
    onPlayStop: () -> Unit,
    shortcut: KeyShortcut?,
    contentPadding: PaddingValues,
    isVisible: Boolean,
) = FloatingControlVisibility(
    modifier = modifier.padding(
        end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + FAB_MARGIN,
        bottom = contentPadding.calculateBottomPadding() + FAB_MARGIN,
    ),
    isVisible = isVisible,
    isFirstShownAtOnce = true,
    shape = CircleShape,
) {
    val shownState = playState.withStopPreviewed()
    val label = stringResource(if (shownState.isStoppable) Res.string.metronome_stop else Res.string.metronome_start)
    CampfireTooltip(label = label, shortcut = shortcut) {
        FloatingActionButton(
            modifier = Modifier.semantics { contentDescription = label },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // The shadow is drawn around the button by FloatingControlVisibility.
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            onClick = onPlayStop,
        ) {
            BackingPlayMark(state = shownState)
        }
    }
}

/** How far the button stands from the bottom and end insets, as the list screens' floating buttons do. */
internal val FAB_MARGIN = 16.dp

/** The play button's size, a standard floating action button's. */
internal val FAB_SIZE = 56.dp

/** The room the song's bottom keeps for [BackingPlayFab]: the button, its margin, and a gap above it. */
val BACKING_PLAY_FAB_ROOM = FAB_SIZE + FAB_MARGIN + 16.dp
