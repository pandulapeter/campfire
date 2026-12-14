/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistExpansion
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
internal fun rememberSetlistFolding(listState: LazyGridState, setlistsController: SetlistsController): SetlistFolding {
    val coroutineScope = rememberCoroutineScope()
    return remember(listState, setlistsController) { SetlistFolding(listState, setlistsController, coroutineScope) }
}

/**
 * A header's click on the setlists screen, which opens its setlist and folds the open one away, or folds its own away.
 * The change is staged rather than made at once: the open setlist's songs leave first, then the new one's come in and
 * its header is scrolled up to the top, so the list never rearranges everything in one go.
 *
 * Folding a setlist read from deep inside it would leave the grid without the item it keeps its place by, and the grid
 * would fall back to that item's index somewhere further down the list; the header is put at the top in the same frame
 * instead, where its pinned copy already stood, so nothing on screen jumps.
 */
@Stable
internal class SetlistFolding(
    private val listState: LazyGridState,
    private val setlistsController: SetlistsController,
    private val coroutineScope: CoroutineScope,
) {
    /** True while the folding stage of a change runs, which shows no setlist open whatever the controller says. */
    private var isFolding by mutableStateOf(false)
    private var job: Job? = null

    /** The setlist drawn open, [openFileName] being the one the controller holds open; the reorder mode overrides the staging. */
    fun shownOpenFileName(openFileName: String?, isReordering: Boolean) = if (isFolding && !isReordering) null else openFileName

    fun toggle(
        fileName: String,
        shownOpenFileName: String?,
        setlists: List<SetlistWithSongs>,
        isPerformanceModeEnabled: Boolean,
        isAnimated: Boolean,
    ) {
        job?.cancel()
        val opened = fileName.takeUnless { it == shownOpenFileName }
        println(if (opened == null) "Setlist folded" else "Setlist opened")
        setlistsController.setlistExpansion = SetlistExpansion.Chosen(opened)
        isFolding = isAnimated && shownOpenFileName != null && opened != null
        if (shownOpenFileName != null) {
            keepFoldedHeaderInPlace(shownOpenFileName, nextOpenFileName = opened.takeUnless { isFolding }, setlists, isPerformanceModeEnabled)
        }
        if (!isAnimated || opened == null) return
        job = coroutineScope.launch {
            if (isFolding) {
                delay(FOLD_STAGE_DURATION_MILLIS)
                isFolding = false
            }
            withFrameNanos { }
            val headerIndex = setlists.headerIndexOf(opened, openFileName = opened, isPerformanceModeEnabled = isPerformanceModeEnabled) ?: return@launch
            try {
                listState.animateScrollToItem(headerIndex)
            } catch (exception: CancellationException) {
                // A scroll of the user's own, or the reorder mode's, takes over from this one.
                currentCoroutineContext().ensureActive()
            }
        }
    }

    /** Puts the header of [foldedFileName] at the top, counted as the next frame lists it, where its songs held the place. */
    private fun keepFoldedHeaderInPlace(
        foldedFileName: String,
        nextOpenFileName: String?,
        setlists: List<SetlistWithSongs>,
        isPerformanceModeEnabled: Boolean,
    ) {
        val firstKey = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listState.firstVisibleItemIndex }?.key
        if (SetlistItemKey.setlistFileNameOf(firstKey) != foldedFileName || firstKey == SetlistItemKey.header(foldedFileName)) return
        setlists.headerIndexOf(foldedFileName, openFileName = nextOpenFileName, isPerformanceModeEnabled = isPerformanceModeEnabled)?.let { listState.requestScrollToItem(it) }
    }
}

/** About as long as the songs of the folded setlist take to fade out ([listItemAnimation]'s spring). */
private const val FOLD_STAGE_DURATION_MILLIS = 250L
