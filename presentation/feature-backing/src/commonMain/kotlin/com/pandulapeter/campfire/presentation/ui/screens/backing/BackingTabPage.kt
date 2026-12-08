/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_edit
import com.pandulapeter.campfire.presentation.resources.song_editor_preview
import com.pandulapeter.campfire.presentation.resources.song_editor_split
import com.pandulapeter.campfire.presentation.ui.components.WindowSize
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPaneLayout
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import com.pandulapeter.campfire.presentation.ui.components.panes.shownPanes

/**
 * One of the Backing screen's tabs: the editor's Edit, Preview, and Split choice over [editor] and the [preview] of
 * what it writes, laid out as the editor lays out its panes. Split is offered only where the editor offers it (an
 * expanded window), and the choice outlives a window too narrow for it, as the editor's does. Each tab keeps its own
 * choice, starting on Edit: the groovebox is played first and read second.
 */
@Composable
internal fun BackingTabPage(
    modifier: Modifier = Modifier,
    tab: BackingTab,
    contentPadding: PaddingValues,
    editor: @Composable (Modifier) -> Unit,
    preview: @Composable (Modifier) -> Unit,
) = Column(modifier = modifier.fillMaxSize()) {
    val hasRoomForSplitPanes = WindowSize.fromWidth(LocalWindowInfo.current.containerDpSize.width) == WindowSize.EXPANDED
    var selectedPanes by rememberSaveable(stateSaver = EditorPanes.Saver) { mutableStateOf(EditorPanes.EDIT) }
    val panes = shownPanes(selected = selectedPanes, hasRoomForSplitPanes = hasRoomForSplitPanes)
    val layoutDirection = LocalLayoutDirection.current
    SegmentedChoice(
        // Not the whole of a desktop window's width, as the editor's: three words a hand's width apart read as a bar.
        modifier = Modifier
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = 8.dp,
            )
            .widthIn(max = PANE_CHOICE_MAX_WIDTH),
        options = listOfNotNull(
            EditorPanes.EDIT to stringResource(Res.string.song_editor_edit),
            EditorPanes.PREVIEW to stringResource(Res.string.song_editor_preview),
            if (hasRoomForSplitPanes) EditorPanes.SPLIT to stringResource(Res.string.song_editor_split) else null,
        ),
        selected = panes,
        isInline = true,
        shouldApplyPadding = false,
        onSelected = { picked ->
            if (picked != panes) {
                println("Backing ${tab.id} panes picked: ${picked.name.lowercase()}")
                selectedPanes = picked
            }
        },
    )
    EditorPaneLayout(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        panes = panes,
        editor = editor,
        preview = preview,
    )
}

private val PANE_CHOICE_MAX_WIDTH = 400.dp
