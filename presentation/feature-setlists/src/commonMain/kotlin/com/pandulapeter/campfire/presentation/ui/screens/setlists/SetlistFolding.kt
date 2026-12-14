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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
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
import kotlinx.coroutines.coroutineScope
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
 * The change is staged, as a whole-page rearrangement is: the open setlist's songs fade out where they stand, then
 * they leave and everything under them glides up, then the new one's songs take their room with the rest gliding down
 * while they are still invisible, and only then fade in as its header scrolls up. Nothing moves over a song that is
 * still drawn, which the transparent headers and summaries would otherwise show through.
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
    /** The setlist drawn open while a stage holds it apart from the controller's, the reorder mode aside. */
    private var heldOpen by mutableStateOf<HeldOpen?>(null)
    private var leavingFileName by mutableStateOf<String?>(null)
    private var arrivingFileName by mutableStateOf<String?>(null)
    private val leavingAlpha = Animatable(1f)
    private val arrivingAlpha = Animatable(1f)
    private var job: Job? = null

    /**
     * True while a change is staged, when the headers glide with the items around them rather than only fading: a
     * pinned one never does (`pinnedItemAnimation`), and one that stood still while its summary glided would come apart
     * from it.
     */
    var isStaging by mutableStateOf(false)
        private set

    /**
     * Room after the end of the list, in pixels, held while a change is staged: a list made shorter than its viewport by a
     * fold would otherwise be clamped back at once, everything on screen jumping, so it is let down by a scroll at the end
     * ([settleRoom]) instead.
     */
    var roomPx by mutableStateOf(0)
        private set

    /** The setlist drawn open, [openFileName] being the one the controller holds open; the reorder mode overrides the staging. */
    fun shownOpenFileName(openFileName: String?, isReordering: Boolean): String? {
        val held = heldOpen
        return if (held == null || isReordering) openFileName else held.fileName
    }

    /** How opaque the songs and the description of [fileName] are drawn, read while drawing. */
    fun contentAlpha(fileName: String) = when (fileName) {
        arrivingFileName -> arrivingAlpha.value
        leavingFileName -> leavingAlpha.value
        else -> 1f
    }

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
        if (!isAnimated) {
            reset()
            if (shownOpenFileName != null) keepFoldedHeaderInPlace(shownOpenFileName, nextOpenFileName = opened, setlists, isPerformanceModeEnabled)
            return
        }
        heldOpen = HeldOpen(shownOpenFileName)
        arrivingFileName = null
        isStaging = true
        roomPx = listState.layoutInfo.viewportSize.height
        job = coroutineScope.launch {
            try {
                if (shownOpenFileName != null) {
                    if (leavingFileName != shownOpenFileName) leavingAlpha.snapTo(1f)
                    leavingFileName = shownOpenFileName
                    leavingAlpha.animateTo(0f, tween(FADE_MILLIS.toInt()))
                    heldOpen = HeldOpen(null)
                    keepFoldedHeaderInPlace(shownOpenFileName, nextOpenFileName = null, setlists, isPerformanceModeEnabled)
                    // The songs that left are still drawn by the grid as they fade out, held invisible until it is done.
                    delay(if (opened == null) GLIDE_MILLIS + FADE_MILLIS else GLIDE_MILLIS)
                }
                if (opened != null) {
                    arrivingAlpha.snapTo(0f)
                    arrivingFileName = opened
                    heldOpen = null
                    delay(GLIDE_MILLIS)
                    coroutineScope {
                        launch { arrivingAlpha.animateTo(1f, tween(FADE_MILLIS.toInt())) }
                        withFrameNanos { }
                        setlists.headerIndexOf(opened, openFileName = opened, isPerformanceModeEnabled = isPerformanceModeEnabled)?.let { scrollTo(it) }
                    }
                }
                settleRoom()
            } finally {
                if (job == currentCoroutineContext()[Job]) reset()
            }
        }
    }

    /** Ends every stage at once, as the controller has it. */
    private fun reset() {
        heldOpen = null
        leavingFileName = null
        arrivingFileName = null
        isStaging = false
        roomPx = 0
    }

    /** Scrolls back by as much of [roomPx] as the list's end has come into, so that taking the room away moves nothing. */
    private suspend fun settleRoom() {
        val layoutInfo = listState.layoutInfo
        val last = layoutInfo.visibleItemsInfo.lastOrNull()?.takeIf { it.index == layoutInfo.totalItemsCount - 1 } ?: return
        val contentEnd = layoutInfo.viewportEndOffset - (layoutInfo.afterContentPadding - roomPx)
        val gap = contentEnd - (last.offset.y + last.size.height)
        if (gap > 0) scrollBy(-gap.toFloat())
    }

    private suspend fun scrollTo(index: Int) = scrolling { listState.animateScrollToItem(index) }

    private suspend fun scrollBy(pixels: Float) = scrolling { listState.animateScrollBy(pixels) }

    private suspend fun scrolling(scroll: suspend () -> Unit) = try {
        scroll()
    } catch (exception: CancellationException) {
        // A scroll of the user's own, or the reorder mode's, takes over from this one.
        currentCoroutineContext().ensureActive()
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

    private class HeldOpen(val fileName: String?)
}

/** How long the songs take to fade out or in. */
private const val FADE_MILLIS = 150L

/** About as long as the items take to glide into their new places ([listItemAnimation]'s placement spring). */
private const val GLIDE_MILLIS = 300L
