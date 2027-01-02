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

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.WindowSize
import com.pandulapeter.campfire.presentation.ui.components.interfaceWindowSize

/**
 * Whether a song's Visual page in a [windowWidth] window has its side panel: a wide window, with the backing shown. A
 * song with no backing yet ([hasBacking] false) has nothing to edit there, so it gives half its page to the panel only
 * where the half it keeps is no phone's width.
 */
internal fun isSongPanelShown(windowWidth: Dp, isBackingShown: Boolean, hasBacking: Boolean) = isBackingShown &&
    WindowSize.fromWidth(windowWidth) == WindowSize.EXPANDED &&
    (hasBacking || WindowSize.fromWidth(windowWidth - songPanelWidthOf(windowWidth)) != WindowSize.COMPACT)

/**
 * How much nearer the window's middle than its end inset the song's own column ends on a song's Visual page
 * ([SongVisualLayout]): the side panel's width where the page has one, else nothing. The song editor's play and stop
 * ([BackingPlayFab]) stands that far in on the Visual pane, never over the panel.
 */
@Composable
fun songColumnEndRoom(isBackingShown: Boolean, hasBacking: Boolean): Dp {
    val windowWidth = interfaceWindowSize.width
    return if (isSongPanelShown(windowWidth = windowWidth, isBackingShown = isBackingShown, hasBacking = hasBacking)) songPanelWidthOf(windowWidth) else 0.dp
}
