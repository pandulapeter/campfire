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

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A [SettingsSection] whose title is pinned ([StickySectionTitles]): the title keeps its room at the start of the
 * section, and is placed as far down from it as the section has been scrolled past the pinned place, over the rows.
 * It paints the page's color behind itself and fades it out below, as strongly as rows have been scrolled under it, so
 * the rows are gone under the title and fade in below it; pushed out by the section's end, its words fade as they go.
 * A press on it scrolls the page to the section's start, with no feedback of its own but the pointer's hand, as a
 * list's section header shows, and no stop for the keyboard, since it is a title that happens to take the page
 * somewhere rather than a control. A row brought into view (focused from the keyboard, a caret) is brought clear of it
 * ([broughtIntoViewBelowTitle]), which the scroll alone would leave under it.
 *
 * Where the section is in the page is read as it is placed, from its own coordinates, which places it again whenever
 * it moves (a scroll, a row above it folding away, the sections sliding into columns), so that the title is in the
 * pinned place in the frame the page is first drawn in, scrolled as it was left.
 */
@Composable
internal fun StickySettingsSection(
    modifier: Modifier = Modifier,
    title: String,
    titlePadding: PaddingValues,
    titles: StickySectionTitles,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Written as the section is placed and read as the title is drawn, so a scroll composes nothing.
    var scrolledPast by remember { mutableIntStateOf(0) }
    var travel by remember { mutableIntStateOf(0) }
    var titleHeight by remember { mutableIntStateOf(0) }
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            SettingsSectionTitle(
                modifier = Modifier
                    .stickyTitleBackdrop(titles = titles, scrolledPast = { scrolledPast }, travel = { travel })
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(titles) {
                        detectTapGestures {
                            val target = sectionStartScroll(scrolled = titles.scrollState.value, scrolledPast = scrolledPast)
                            scope.launch { titles.scrollState.animateScrollTo(target) }
                        }
                    },
                text = title,
                contentPadding = titlePadding,
            )
            Column(
                modifier = Modifier.fillMaxWidth().broughtIntoViewBelowTitle(
                    room = { belowRowsTop ->
                        with(density) { pinnedTitleRoom(pinTop = titles.pinTop.toPx(), titleHeight = titleHeight.toFloat(), fadeHeight = EDGE_FADE_SIZE.toPx(), belowRowsTop = belowRowsTop) }
                    },
                    viewportHeight = { titles.viewport?.takeIf { it.isAttached }?.size?.height?.toFloat() },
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
            val viewport = titles.viewport
            val section = coordinates
            // Until the place is known the title rests at the section's start.
            scrolledPast = if (viewport != null && section != null && viewport.isAttached && section.isAttached) {
                titles.pinTop.roundToPx() - viewport.localPositionOf(section, Offset.Zero).y.roundToInt()
            } else {
                0
            }
            travel = rows.height
            titleHeight = titlePlaceable.height
            rows.placeRelative(0, titlePlaceable.height)
            titlePlaceable.placeRelative(0, stickyTitleOffset(scrolledPast = scrolledPast, travel = rows.height), zIndex = 1f)
        }
    }
}

/**
 * The backdrop of a pinned title: the page's color behind the title and the room the page keeps above it, and fading
 * out below it, over the rows scrolled under it, and the same color over its words as it leaves. Painted, as the page's top fade is, rather than masked.
 */
private fun Modifier.stickyTitleBackdrop(
    titles: StickySectionTitles,
    scrolledPast: () -> Int,
    travel: () -> Int,
) = drawWithCache {
    val fadeHeight = EDGE_FADE_SIZE.toPx()
    val roomAbove = titles.topRoom.toPx()
    val fade = Brush.verticalGradient(
        colors = listOf(titles.backgroundColor, titles.backgroundColor.copy(alpha = 0f)),
        startY = size.height,
        endY = size.height + fadeHeight,
    )
    onDrawWithContent {
        val strength = stickyTitleBackdropStrength(scrolledPast = scrolledPast(), fadeHeight = fadeHeight)
        if (strength > 0f) {
            drawRect(color = titles.backgroundColor, topLeft = Offset(0f, -roomAbove), size = Size(size.width, size.height + roomAbove), alpha = strength)
            drawRect(brush = fade, topLeft = Offset(0f, size.height), size = Size(size.width, fadeHeight), alpha = strength)
        }
        drawContent()
        val leaving = stickyTitleLeaving(scrolledPast = scrolledPast(), travel = travel(), titleHeight = size.height.roundToInt())
        if (leaving > 0f) drawRect(color = titles.backgroundColor, alpha = leaving)
    }
}
