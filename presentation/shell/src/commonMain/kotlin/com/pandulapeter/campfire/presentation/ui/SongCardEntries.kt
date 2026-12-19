/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.navigation3.runtime.EntryProviderScope
import com.pandulapeter.campfire.presentation.ui.components.WindowSize
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.SongEditorScreen

/**
 * The entry of the screen that edits a song's file over its details, the editor (its Backing pane included), a card over
 * the chrome ([cardScreen]) laid out edge to edge, ending above the keyboard ([contentPadding]).
 *
 * [windowSize] and [contentPadding] arrive as states read inside the entry, for the reason playingEntries gives: a value
 * captured here would keep the window and the insets the editor was opened with, through a rotation or a resize.
 */
internal fun EntryProviderScope<CampfireDestination>.songCardEntries(
    viewModel: CampfireViewModel,
    metadata: Map<String, Any>,
    windowSize: State<WindowSize>,
    contentPadding: State<PaddingValues>,
    urlOpener: (String) -> Unit,
    cardScreen: @Composable (@Composable () -> Unit) -> Unit,
) {
    entry<CampfireDestination.SongEditor>(metadata = metadata, clazzContentKey = { it.contentKey }) { destination ->
        cardScreen {
            SongEditorScreen(
                holders = viewModel.songEditorHolders(),
                destination = destination,
                windowSize = windowSize.value,
                contentPadding = contentPadding.value,
                urlOpener = urlOpener,
                onClose = { viewModel.navigator.navigateBack(isClosing = true) },
            )
        }
    }
}
