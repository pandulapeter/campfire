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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.PaddingBesidePanel
import com.pandulapeter.campfire.presentation.ui.components.SlidingSidePanel
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.only

/**
 * A song's Visual page: the song's [page], whose [head] (its styles; told whether it is the panel's) scrolls at its top,
 * right under the editor's control row, nothing pinned over it, and where [isBackingShown] the page's bottom given
 * [BACKING_PLAY_FAB_ROOM] more, for the editor's play and stop ([BackingPlayFab]) at the bottom end of the song's own
 * column ([songColumnEndRoom]), and there [playNote], what is said beside that button. In a wide window
 * ([isSongPanelShown], wider for a song that [hasBacking] none of) with the backing shown the head is a side panel's instead, at the end edge
 * ([SlidingSidePanel], half the window, [songPanelWidthOf], with its own scroll, from the top too), and the
 * song beside it, its sections' drag scrolling the song alone. Crossing the width travels in stages ([SongPanelMotion]).
 * With the backing hidden there is no panel, and nothing heads the song.
 *
 * @param page The song's page, laid out with the padding it is handed (its end inset what the panel leaves of it) and
 *   the head to draw at its top, which draws nothing once the head is the panel's.
 */
@Composable
internal fun SongVisualLayout(
    modifier: Modifier,
    isBackingShown: Boolean,
    hasBacking: Boolean,
    contentPadding: PaddingValues,
    head: @Composable (contentPadding: PaddingValues, isPanel: Boolean) -> Unit,
    page: @Composable (contentPadding: PaddingValues, head: @Composable () -> Unit) -> Unit,
    playNote: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit,
) = Box(modifier = modifier.fillMaxSize()) {
    // In the interface's dp, as the window size classes are counted (ProvideInterfaceScale), not the window's own.
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val motion = rememberSongPanelMotion(isPanel = isSongPanelShown(windowWidth = windowWidth, isBackingShown = isBackingShown, hasBacking = hasBacking))
    val endInset = contentPadding.calculateEndPadding(LocalLayoutDirection.current)
    val fullWidth = songPanelWidthOf(windowWidth) + endInset
    val currentFullWidth by rememberUpdatedState(fullWidth)
    val pagePadding = remember(contentPadding, motion) { PaddingBesidePanel(contentPadding) { currentFullWidth * motion.glide.value } }
    val songPadding = remember(pagePadding, isBackingShown) {
        if (isBackingShown) pagePadding.only(start = true, top = true, end = true, bottom = true, extraBottom = BACKING_PLAY_FAB_ROOM) else pagePadding
    }
    val glide = motion.glide.value
    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            page(songPadding) {
                if (glide < 1f) {
                    Box(modifier = Modifier.shownOfItsHeight { 1f - motion.glide.value }.graphicsLayer { alpha = motion.headAlpha.value }) {
                        head(pagePadding.only(start = true, end = true), false)
                    }
                }
            }
            if (isBackingShown) playNote(pagePadding)
        }
        if (glide > 0f) SongSidePanel(
            width = fullWidth * glide,
            fullWidth = fullWidth,
            contentPadding = contentPadding,
            alpha = { motion.panelAlpha.value },
            head = head,
        )
    }
}

/**
 * The side panel of [SongVisualLayout]: the head, scrolling on its own, its end inset and the window's bottom one its own
 * padding, fading in and out by [alpha] as it arrives and leaves.
 */
@Composable
private fun SongSidePanel(
    width: Dp,
    fullWidth: Dp,
    contentPadding: PaddingValues,
    alpha: () -> Float,
    head: @Composable (contentPadding: PaddingValues, isPanel: Boolean) -> Unit,
) = SlidingSidePanel(width = width, fullWidth = fullWidth, corner = SONG_PANEL_CORNER) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha() }
            .fadingTopEdge(scrollState)
            .verticalScroll(scrollState)
            .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
    ) {
        head(contentPadding.only(end = true), true)
    }
}

/** Song details' dock panel's corner, so that the two screens' panels are one shape. */
private val SONG_PANEL_CORNER = 16.dp
