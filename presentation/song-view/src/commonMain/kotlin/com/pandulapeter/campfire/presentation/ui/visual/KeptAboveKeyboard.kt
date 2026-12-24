/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * Keeps the line typed into in view above the touch keyboard, for the modifier this returns to be set on its field: as the
 * line starts being typed into, and whenever the keyboard's height, the window's size (the phone turned), its text
 * ([typed]), or its place on the page changes, what comes in above it (a first chord's offer of a backing) pushing it down
 * and its words wrapping onto another row pushing its actions. A place on the page is the same however the page is
 * scrolled, so the scroll made here is never taken for a move. Once the page is scrolled away from the line, what moves it
 * leaves the page alone, the parts scrolled to changing their heights as they are composed ([PartWindow]). With no touch
 * keyboard the line is followed only from the first time the window is resized.
 *
 * What stands under the line and goes with it (its actions), whose bottom in the window [below] answers while it is placed,
 * is kept above the keyboard too, the line itself going first where there is no room for both.
 */
@Composable
internal fun rememberKeptAboveKeyboard(typed: () -> CharSequence, below: () -> Float?): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val page = LocalVisualPage.current
    // Some platforms hand out a new insets object on every composition: read through the latest.
    val ime by rememberUpdatedState(WindowInsets.ime)
    val density = LocalDensity.current
    val window by rememberUpdatedState(LocalWindowInfo.current.containerSize)
    val margin = with(density) { KEYBOARD_MARGIN.toPx() }
    val currentBelow by rememberUpdatedState(below)
    val placed = remember(page, density) { PlacedField(page, below = { currentBelow() }) { window.height - ime.getBottom(density) - margin } }
    val currentTyped by rememberUpdatedState(typed)
    LaunchedEffect(requester, placed, density) {
        var last: FollowedChange? = null
        var isResized = false
        snapshotFlow {
            FollowedChange(
                keyboard = ime.getBottom(density),
                window = window,
                topOnPage = placed.topOnPage,
                height = placed.heightWithActions(),
                typed = currentTyped().toString(),
            )
        }.collectLatest { change ->
            val before = last
            last = change
            if (before != null && change.window != before.window) isResized = true
            if (before == null || !change.isMoveAfter(before)) placed.isLeft = false
            if (placed.isLeft || change.keyboard <= 0 && !isResized) return@collectLatest
            // The room the keyboard's height makes under the song is laid out in the next frame, which the scroll would
            // otherwise be clamped short of.
            repeat(2) { withFrameNanos { } }
            val field = placed.coordinates?.takeIf { it.isAttached } ?: return@collectLatest
            val roomBottom = placed.roomBottom()
            val width = field.size.width.toFloat()
            // The pane runs on under the keyboard to the window's bottom edge, the room the keyboard takes being the editor's
            // content padding under the song, so a request reaching the window's bottom scrolls the line just above the
            // keyboard; one that only brought the line itself into view would leave it under the keyboard, the pane seeing it
            // within its bounds.
            val height = placed.heightWithActions()
            if (field.positionInWindow().y + height > roomBottom) requester.bringIntoView(Rect(0f, 0f, width, height + change.keyboard + margin))
            // A line taller than the room is the field's own to scroll, by its caret.
            val pageTop = placed.pageTop
            if (field.isAttached && field.positionInWindow().y < pageTop && field.size.height <= roomBottom - pageTop) {
                requester.bringIntoView(Rect(0f, 0f, width, field.size.height.toFloat()))
            }
        }
    }
    return remember(requester, placed) { Modifier.bringIntoViewRequester(requester).onGloballyPositioned(placed::onPlaced) }
}

/** What the line typed into is brought back into view after a change of. */
private data class FollowedChange(val keyboard: Int, val window: IntSize, val topOnPage: Int, val height: Float, val typed: String) {

    /** Whether nothing but the line's place and height changed since [before]. */
    fun isMoveAfter(before: FollowedChange) = copy(topOnPage = before.topOnPage, height = before.height) == before
}

/**
 * Where the field was last placed on the [page], states only the effect reads, so a move recomposes nothing. [roomBottom]
 * is where in the window the room it is kept in ends, [pageTop] where that begins.
 */
private class PlacedField(private val page: SectionDragScroll?, private val below: () -> Float?, val roomBottom: () -> Float) {

    var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
        private set

    // Taken as the field is placed: the page's offset is ahead of its layout in between.
    var topOnPage by mutableIntStateOf(0)
        private set

    /** Whether the page was scrolled away from the field, which has not been in the room since. */
    var isLeft = false

    val pageTop get() = page?.viewport?.top ?: 0f

    private var lastTop = 0f
    private var lastOffset = 0

    fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        topOnPage = page?.contentTopOf(coordinates) ?: coordinates.positionInWindow().y.roundToInt()
        val top = coordinates.positionInWindow().y
        val offset = page?.offset ?: 0
        val roomBottom = roomBottom()
        // Its actions are left out where there is no room for both, as the line then goes first.
        val height = heightWithActions().takeIf { it <= roomBottom - pageTop } ?: coordinates.size.height.toFloat()
        // Only a scroll moves both the page's offset and the field in the window: what is pushed down moves without one, and
        // a part measured anew above the viewport changes the offset for the field to stay where it is.
        isLeft = when {
            top + height > roomBottom -> isLeft || (offset < lastOffset && top > lastTop)
            top < pageTop -> isLeft || (offset > lastOffset && top < lastTop)
            else -> false
        }
        lastTop = top
        lastOffset = offset
    }

    /** The field's height in pixels with what stands under it down to [below] in the window. */
    fun heightWithActions(): Float {
        val field = coordinates?.takeIf { it.isAttached } ?: return 0f
        return maxOf(field.size.height.toFloat(), (below() ?: 0f) - field.positionInWindow().y)
    }
}

/** The room kept between the line typed into and the keyboard's top. */
private val KEYBOARD_MARGIN = 16.dp
