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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.playInvitation
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.NEW_BUTTON_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeContent
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeElement
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.drawnContainerColor
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.rememberSharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.sharedTabChrome

/**
 * The Metronome tab's play button, drawn the same, so that a tab swap carries it over as that button; its mark also shows
 * the wait for the first beat and the count-in ([BackingPlayMark]). The Backing screen's transport ends in it, M said as
 * its key; the song editor's panes have a floating one instead ([BackingPlayFab]).
 */
@Composable
fun BackingPlayStopButton(
    modifier: Modifier = Modifier,
    playState: BackingPlayState,
    onPlayStop: () -> Unit,
) {
    val shownState = playState.withStopPreviewed()
    val isPlaying = shownState.isStoppable
    val label = stringResource(if (isPlaying) Res.string.metronome_stop else Res.string.metronome_start)
    CampfireTooltip(modifier = modifier, label = label, shortcut = KeyShortcut.METRONOME) {
        val colors = IconButtonDefaults.filledIconButtonColors()
        val chrome = rememberSharedTabChrome(
            element = TabChromeElement.NEW_BUTTON,
            containerColor = colors.containerColor,
            content = if (isPlaying) TabChromeContent.STOP else TabChromeContent.PLAY,
        )
        FilledIconButton(
            modifier = Modifier
                .playInvitation(isStopped = !isPlaying, chrome = chrome)
                .sharedTabChrome(chrome = chrome, zIndex = NEW_BUTTON_Z_INDEX, isContainerDrawnOutsideSwaps = true)
                .size(NEW_ITEM_BUTTON_SIZE)
                .semantics { contentDescription = label },
            onClick = onPlayStop,
            colors = colors.copy(containerColor = chrome.drawnContainerColor(colors.containerColor)),
        ) {
            BackingPlayMark(state = shownState, size = 24.dp)
        }
    }
}
