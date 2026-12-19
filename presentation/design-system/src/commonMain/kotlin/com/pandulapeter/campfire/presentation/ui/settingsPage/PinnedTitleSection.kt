/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A section of a scrolling page whose [title] is pinned: it keeps its room at the section's start and is placed as far
 * down from it as the section has been scrolled past [pinTop] in the [viewport], at most to the end of the rows, above
 * them (z 1), so that it stays inside the page's scroll and every scroll over it reaches the page. A press on it takes
 * the page to the section's start ([pinnedTitlePress], on the modifier [title] is handed); a row brought into view, by
 * focus or a caret, is brought clear of it ([broughtIntoViewBelowTitle]). What is drawn is the caller's: [title] is
 * handed how far the section is scrolled past and how far it may travel, read while drawing, so a scroll composes
 * nothing.
 *
 * Where the section is in the page is read as it is placed, from its own coordinates, which places it again whenever it
 * moves (a scroll, a row above it folding away, the sections sliding into columns), so that the title is in the pinned
 * place in the frame the page is first drawn in, scrolled as it was left.
 *
 * @param viewport The page's edge, marked before its scrolling modifier; until it is known the title rests at the
 *   section's start.
 * @param pinTop Where the title's top rests once pinned, in pixels from the [viewport]'s top.
 * @param pinnedBottom How far down the page is hidden while the title is pinned, in pixels from the [viewport]'s top,
 *   where that is more than the title itself (the Backing screen's transport line); by default the title's bottom.
 */
@Composable
fun PinnedTitleSection(
    modifier: Modifier = Modifier,
    scrollState: ScrollState,
    viewport: () -> LayoutCoordinates?,
    pinTop: () -> Int,
    pinnedBottom: (() -> Int)? = null,
    title: @Composable (modifier: Modifier, place: PinnedTitlePlace) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val place = remember { PinnedTitlePlace() }
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            title(
                Modifier.pinnedTitlePress {
                    val target = sectionStartScroll(scrolled = scrollState.value, scrolledPast = place.scrolledPast)
                    scope.launch { scrollState.animateScrollTo(target) }
                },
                place,
            )
            Column(
                modifier = Modifier.fillMaxWidth().broughtIntoViewBelowTitle(
                    room = { belowRowsTop ->
                        val hidden = pinnedBottom?.invoke() ?: (pinTop() + place.titleHeight)
                        with(density) { pinnedTitleRoom(pinTop = hidden.toFloat(), titleHeight = 0f, fadeHeight = EDGE_FADE_SIZE.toPx(), belowRowsTop = belowRowsTop) }
                    },
                    viewportHeight = { viewport()?.takeIf { it.isAttached }?.size?.height?.toFloat() },
                ),
                content = content,
            )
        },
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minHeight = 0)
        val titlePlaceable = measurables[0].measure(looseConstraints)
        val rows = measurables[1].measure(looseConstraints)
        val width = constraints.constrainWidth(maxOf(titlePlaceable.width, rows.width))
        layout(width, constraints.constrainHeight(titlePlaceable.height + rows.height)) {
            val pageEdge = viewport()
            val section = coordinates
            place.scrolledPast = if (pageEdge != null && section != null && pageEdge.isAttached && section.isAttached) {
                pinTop() - pageEdge.localPositionOf(section, Offset.Zero).y.roundToInt()
            } else {
                0
            }
            place.travel = rows.height
            place.titleHeight = titlePlaceable.height
            rows.placeRelative(0, titlePlaceable.height)
            titlePlaceable.placeRelative(0, stickyTitleOffset(scrolledPast = place.scrolledPast, travel = rows.height), zIndex = 1f)
        }
    }
}

/** Where a [PinnedTitleSection]'s title is, written as the section is placed and read as the title is drawn. */
@Stable
class PinnedTitlePlace internal constructor() {

    /** How far the section's start has been scrolled past the pinned place, in pixels; negative while below it. */
    var scrolledPast by mutableIntStateOf(0)
        internal set

    /** How far the title may travel down the section, the height of its rows. */
    var travel by mutableIntStateOf(0)
        internal set

    /** How tall the title is. */
    var titleHeight by mutableIntStateOf(0)
        internal set
}

/**
 * The one press of a pinned title, with no feedback of its own but the pointer's hand, as a list's section header
 * shows, and no stop for the keyboard, since it is a title that happens to take the page somewhere rather than a control.
 */
private fun Modifier.pinnedTitlePress(onClick: () -> Unit) = pointerHoverIcon(PointerIcon.Hand).pointerInput(onClick) { detectTapGestures { onClick() } }
