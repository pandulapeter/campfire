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
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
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
 * is kept above the keyboard too, the line itself going first where there is no room for both, and the caret's line alone
 * where the whole line is taller than the room ([PlacedField.kept]). The caret is followed as it moves by the field
 * itself, which asks the page for it and is told of the keyboard on the way ([CaretAboveKeyboardNode]).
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
    val placed = remember(page, density) {
        PlacedField(page, below = { currentBelow() }, windowHeight = { window.height }) { window.height - ime.getBottom(density) - margin }
    }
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
            placed.kept()?.let { requester.bringIntoView(placed.withRoomUnder(it)) }
        }
    }
    return remember(requester, placed) {
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned(placed::onPlaced).then(CaretAboveKeyboardElement(placed))
    }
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
private class PlacedField(
    private val page: SectionDragScroll?,
    private val below: () -> Float?,
    private val windowHeight: () -> Int,
    private val roomBottom: () -> Float,
) {

    private var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())

    // Taken as the field is placed: the page's offset is ahead of its layout in between.
    var topOnPage by mutableIntStateOf(0)
        private set

    /** Whether the page was scrolled away from the field, which has not been in the room since. */
    var isLeft = false

    /** The caret's bounds in the field, as the field last asked for them, or null before it has. */
    var caret: () -> Rect? = { null }

    private val pageTop get() = page?.viewport?.top ?: 0f

    private var lastTop = 0f
    private var lastOffset = 0

    fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        topOnPage = page?.contentTopOf(coordinates) ?: coordinates.positionInWindow().y.roundToInt()
        val top = coordinates.positionInWindow().y
        val offset = page?.offset ?: 0
        val kept = kept() ?: return
        // Only a scroll moves both the page's offset and the field in the window: what is pushed down moves without one, and
        // a part measured anew above the viewport changes the offset for the field to stay where it is.
        isLeft = when {
            top + kept.bottom > roomBottom() -> isLeft || (offset < lastOffset && top > lastTop)
            top + kept.top < pageTop -> isLeft || (offset > lastOffset && top < lastTop)
            else -> false
        }
        lastTop = top
        lastOffset = offset
    }

    /**
     * What of the field is kept in the room, in its own coordinates and never taller than the room: all of it, or from the
     * caret's line on where it is taller, with what stands under it down to [below] where that fits as well.
     */
    fun kept(): Rect? {
        val field = coordinates?.takeIf { it.isAttached } ?: return null
        val room = (roomBottom() - pageTop).coerceAtLeast(0f)
        val caret = if (field.size.height > room) caret() else null
        val top = caret?.top ?: 0f
        val height = heightWithActions()
        val bottom = if (caret != null && height - top > room) caret.bottom else height
        return Rect(0f, top, field.size.width.toFloat(), bottom.coerceAtMost(top + room))
    }

    /**
     * [bounds] of the field with what the keyboard covers of the page added under them, but for what would make them
     * taller than the page. The pane runs on under the keyboard to the window's bottom edge, the room the keyboard takes
     * being the editor's content padding under the song, so whatever is under the keyboard is in view to the page.
     */
    fun withRoomUnder(bounds: Rect): Rect {
        val pageBottom = page?.viewport?.bottom ?: windowHeight().toFloat()
        val covered = (pageBottom - roomBottom()).coerceAtLeast(0f)
        return bounds.copy(bottom = bounds.bottom + covered.coerceAtMost((pageBottom - pageTop - bounds.height).coerceAtLeast(0f)))
    }

    /** The bounds a [child] of the field asks for, in the field's own coordinates. */
    fun boundsOf(child: LayoutCoordinates, bounds: Rect): Rect? {
        val field = coordinates?.takeIf { it.isAttached && child.isAttached } ?: return null
        return bounds.translate(field.localBoundingBoxOf(child, clipBounds = false).topLeft)
    }

    /** Whether [bounds] in the field reach from its top to its bottom. */
    fun isWhole(bounds: Rect?) = bounds == null || bounds.height >= (coordinates?.size?.height ?: 0)

    /** The field's height in pixels with what stands under it down to [below] in the window. */
    fun heightWithActions(): Float {
        val field = coordinates?.takeIf { it.isAttached } ?: return 0f
        return maxOf(field.size.height.toFloat(), (below() ?: 0f) - field.positionInWindow().y)
    }
}

/**
 * Stands between the field and the page as the field asks for its caret to be brought into view, which it does whenever the
 * caret moves, and adds what the keyboard covers ([PlacedField.withRoomUnder]), of which the page's scroll knows nothing.
 */
private data class CaretAboveKeyboardElement(private val placed: PlacedField) : ModifierNodeElement<CaretAboveKeyboardNode>() {

    override fun create() = CaretAboveKeyboardNode(placed)

    override fun update(node: CaretAboveKeyboardNode) {
        node.placed = placed
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "caretAboveKeyboard"
    }
}

private class CaretAboveKeyboardNode(var placed: PlacedField) : Modifier.Node(), BringIntoViewModifierNode {

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val bounds = { boundsProvider()?.let { placed.boundsOf(childCoordinates, it) } }
        // The whole field is asked for as it takes the focus, which says nothing of the caret.
        if (!placed.isWhole(bounds())) placed.caret = bounds
        bringIntoView { bounds()?.let(placed::withRoomUnder) }
    }
}

/** The room kept between the line typed into and the keyboard's top. */
private val KEYBOARD_MARGIN = 16.dp
