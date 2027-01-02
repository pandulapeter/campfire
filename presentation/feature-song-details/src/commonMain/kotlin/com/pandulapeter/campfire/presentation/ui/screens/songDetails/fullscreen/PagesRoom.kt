/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockExtent

/**
 * The room the song's pages have once the bars and the dock are where the fullscreen mode puts them, known from the frame it is
 * entered or left in: the pages are laid out for it at once ([laidOutForRest]) while what is around them still glides, so that the
 * song moves once, together with it all. The heights are written as the bars are measured, which a column does before the pages.
 */
internal class PagesRoom {

    /** The size of the screen the bars and the pages share. */
    var screen by mutableStateOf(IntSize.Zero)
    var appBarHeight by mutableIntStateOf(0)
    var stripHeight by mutableIntStateOf(0)
    var pagerBarHeight by mutableIntStateOf(0)

    /** What the bars and the dock come to while they are on their way after the mode changed, null once the pages have that room. */
    var rest by mutableStateOf<BarsRest?>(null)
        private set

    private var isFullscreen: Boolean? = null

    /** Takes where the mode and the [dock] are headed, and whether all of it [isAtRest]. Written while composing, before it is read. */
    fun follow(isFullscreen: Boolean, isAtRest: Boolean, dock: DockExtent, hasPagerBar: Boolean) {
        val isSettingOff = !isAtRest && this.isFullscreen.let { it != null && it != isFullscreen }
        this.isFullscreen = isFullscreen
        if (rest == null && !isSettingOff) return
        rest = BarsRest(isFullscreen = isFullscreen, hasPagerBar = hasPagerBar && !isFullscreen, dockHeight = dock.heightTarget, panelWidth = dock.panelTarget)
    }

    /**
     * Has the pages take the room they are given again, a frame after that has come to rest: in the very frame, they are measured
     * with what the dock left them in the one before, and would be laid out for a pixel more or less.
     */
    suspend fun release() {
        withFrameNanos {}
        rest = null
    }
}

/** The bars the screen comes to rest with, and how much of it its dock then takes. */
internal data class BarsRest(val isFullscreen: Boolean, val hasPagerBar: Boolean, val dockHeight: Dp, val panelWidth: Dp) {

    /** What of the screen's own [contentPadding] is left for the pages then, the bars and the dock covering the rest of it. */
    fun pagesPadding(contentPadding: PaddingValues, layoutDirection: LayoutDirection): PaddingValues {
        val bottom = contentPadding.calculateBottomPadding()
        return PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = (contentPadding.calculateEndPadding(layoutDirection) - panelWidth).coerceAtLeast(0.dp),
            bottom = if (hasPagerBar) 0.dp else (bottom - dockHeight).coerceAtLeast(0.dp),
        )
    }
}

/** Lays the pages out at the size the bars and the dock of [stage] leave them at rest, whatever they have while those are on their way. */
internal fun Modifier.laidOutForRest(stage: SongFullscreenStage?) = stage?.rest.let { rest -> if (stage == null || rest == null) this else laidOutForRest(stage.pagesRoom, rest) }

private fun Modifier.laidOutForRest(room: PagesRoom, rest: BarsRest) = layout { measurable, constraints ->
    val bars = (if (rest.isFullscreen) room.stripHeight else room.appBarHeight) + if (rest.hasPagerBar) room.pagerBarHeight else 0
    val placeable = measurable.measure(
        Constraints.fixed(
            width = (room.screen.width - rest.panelWidth.roundToPx()).coerceAtLeast(0),
            height = (room.screen.height - bars - rest.dockHeight.roundToPx()).coerceAtLeast(0),
        ),
    )
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.placeRelative(0, 0) }
}

/** Tells [onMeasured] the height of what it is applied to in the pass that measures it. */
internal fun Modifier.measuredHeight(onMeasured: (Int) -> Unit) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    onMeasured(placeable.height)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Tells [room] the size of the screen in the pass that measures it, before its bars and its pages. */
internal fun Modifier.sharedBy(room: PagesRoom) = layout { measurable, constraints ->
    room.screen = IntSize(constraints.maxWidth, constraints.maxHeight)
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
