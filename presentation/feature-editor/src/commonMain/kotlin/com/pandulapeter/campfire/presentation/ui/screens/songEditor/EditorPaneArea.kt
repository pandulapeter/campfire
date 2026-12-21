/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorImagePick
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPaneLayout
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import com.pandulapeter.campfire.presentation.ui.players.WritingFor
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorBacking
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorBackingPage
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorPlayFab
import kotlinx.coroutines.flow.StateFlow

/**
 * The song editor's [panes], the one shown ([EditorPaneLayout]: the [editor]'s field or the Visual pane,
 * [EditorBackingPage], once there is a [backing], adding parts for the players [writingFor] names and pictures through
 * [imagePick]), and over them all
 * the backing's one play and stop ([EditorPlayFab]), which stays put as they change places rather than leaving and
 * arriving with each, and leaves while a touch keyboard is up.
 */
@Composable
internal fun EditorPaneArea(
    modifier: Modifier = Modifier,
    panes: EditorPanes,
    imagePick: EditorImagePick?,
    editor: @Composable (Modifier) -> Unit,
    backing: EditorBacking?,
    onOpenSongDefaults: () -> Unit,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
    isBackingShown: Boolean,
    writingFor: WritingFor,
) = Box(modifier = modifier) {
    EditorPaneLayout(modifier = Modifier.fillMaxSize(), panes = panes, editor = editor) { paneModifier ->
        if (backing != null) {
            EditorBackingPage(
                modifier = paneModifier,
                backing = backing,
                onOpenSongDefaults = onOpenSongDefaults,
                imagePick = imagePick,
                userPreferences = userPreferences,
                contentPadding = contentPadding,
                isBackingShown = isBackingShown,
                writingFor = writingFor,
            )
        }
    }
    backing?.let {
        EditorPlayFab(
            modifier = Modifier.align(Alignment.BottomEnd),
            backing = it,
            panes = panes,
            isBackingShown = isBackingShown,
            contentPadding = contentPadding,
        )
    }
}
