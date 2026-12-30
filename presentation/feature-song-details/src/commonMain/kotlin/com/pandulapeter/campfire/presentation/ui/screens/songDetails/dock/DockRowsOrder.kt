/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.songView.model.ScaleChipBlock

/**
 * What a page's dock draws in which order: its chord [cells] with the chords on the screen first, and its scale rows
 * by [groupOrder] ([dockScaleRowOrder]), both following the screen only as [rememberSettledForDockOrder] lets them,
 * while the dimming follows it at once ([chordsOnScreen], [groupsOnScreen]). [scaleWidths] are the scale rows' drawn
 * widths, by which the row scrolls past a dimmed home group to the first group on the screen. While the dock [isArriving]
 * ([rememberIsDockArriving]) the scale rows are not drawn yet, and take every order at once, as
 * the chords do where [areChordsArriving], sharing that row.
 */
@Stable
internal class DockRowsOrder(
    val cells: List<ChordCell>,
    val chordsOnScreen: Set<String>,
    val groupsOnScreen: Set<Int>?,
    val groupOrder: Set<Int>?,
    val scaleWidths: ScaleRowWidths,
    val isArriving: Boolean,
    val areChordsArriving: Boolean,
)

/** The drawn widths of a dock's scale rows' titles and chips, by row and place in it. Not a state: read only to scroll. */
internal class ScaleRowWidths {
    private val widths = mutableMapOf<Pair<ScaleChipBlock, Int>, Int>()

    fun record(row: ScaleChipBlock, index: Int, width: Int) {
        widths[row to index] = width
    }

    /** How far the rows of the groups [isHome] says run, each element with the [gap] after it, in pixels. */
    fun widthOf(isHome: (Int) -> Boolean, gap: Int) = widths.entries.filter { isHome(it.key.first.groupIndex) }.sumOf { it.value + gap }
}

/**
 * [DockRowsOrder] for a page's [content], the screen [stepper] shows, and its chord [cells], the order waiting while
 * [isHeld].
 */
@Composable
internal fun rememberDockRowsOrder(content: DockContent?, stepper: SongStepper?, cells: List<ChordCell>, isHeld: () -> Boolean, isArriving: Boolean = false, areChordsArriving: Boolean = false): DockRowsOrder {
    val names = remember(cells) { cells.mapTo(mutableSetOf()) { it.name } }
    val chordsOnScreen = rememberChordsOnScreen(stepper, content?.model?.sections.orEmpty(), names, content?.model?.notation ?: ChordNotation.STANDARD)
    val groupsOnScreen = rememberScaleGroupsOnScreen(stepper, content?.model?.scaleGroups.orEmpty())
    val chordOrder = rememberSettledForDockOrder(chordsOnScreen, isHeld, isTakenAtOnce = areChordsArriving)
    val groupOrder = rememberSettledForDockOrder(groupsOnScreen, isHeld, isTakenAtOnce = isArriving)
    val orderedCells = remember(cells, chordOrder) { dockCellOrder(cells, chordOrder) }
    val scaleWidths = remember { ScaleRowWidths() }
    return DockRowsOrder(orderedCells, chordsOnScreen, groupsOnScreen, groupOrder, scaleWidths, isArriving, areChordsArriving)
}

/**
 * Scrolls [scrollState] to [target] (in pixels, read once the new order is laid out) whenever [order] changes after the
 * first frame: the row brought back to what the reader is now playing, its first item on the screen. It glides there,
 * but jumps where the order before this one was not [isKnown] (the song not yet laid out as the screen came in) or the row
 * is not drawn yet ([glides]): that is the order the row starts in, not one the reader moved to. A row whose first order is
 * known starts there too, unless it was restored where the reader had scrolled it.
 */
@Composable
internal fun ScrollWithDockOrder(order: Any?, isKnown: Boolean, scrollState: ScrollState, glides: Boolean = true, target: () -> Int) {
    val last = remember { LastOrder() }
    LaunchedEffect(order) {
        val isFirst = !last.isSet
        val wasKnown = last.isKnown
        last.isSet = true
        last.isKnown = isKnown
        if (isFirst && (!isKnown || scrollState.value != 0)) return@LaunchedEffect
        // The new order is placed in the frame after the one it was composed in.
        withFrameNanos { }
        val position = target().coerceIn(0, scrollState.maxValue)
        if (wasKnown && glides) scrollState.animateScrollTo(position) else scrollState.scrollTo(position)
    }
}

/**
 * Where the scale row ([order]'s) scrolls to after a reorder: its start, unless the home group, which keeps its place
 * first, is dimmed while another group is on the screen, when it is that group's first row, past the home group's.
 */
@Composable
internal fun scaleRowTarget(order: DockRowsOrder, content: DockContent?): () -> Int {
    val gap = with(LocalDensity.current) { DOCK_ITEM_GAP.roundToPx() }
    return {
        val groups = content?.model?.scaleGroups.orEmpty()
        val groupOrder = order.groupOrder
        val homeIndex = groups.indexOfFirst { it.isHome }
        if (groupOrder == null || homeIndex < 0 || homeIndex in groupOrder) 0 else order.scaleWidths.widthOf({ it == homeIndex }, gap)
    }
}

/** Whether [ScrollWithDockOrder] has seen its first order, and whether the last one it saw was known. Not a state. */
private class LastOrder(var isSet: Boolean = false, var isKnown: Boolean = false)
