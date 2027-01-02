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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What a page of [SettingsSection]s hands them so that their titles are pinned as a list's section headers are: the
 * title of the section being read stays at the top of the page while its rows scroll on under it, and the next
 * section's pushes it out. A page that provides none ([LocalStickySectionTitles]) has plain titles.
 *
 * @param backgroundColor The one opaque color directly behind the page, which a pinned title paints behind itself and
 *   fades out below itself, the way the page's own top fade is painted.
 * @param topInset The inset the page's content starts below.
 * @param topRoom What the page keeps above its first section, under the inset. A pinned title keeps it above itself
 *   too, painted as the title is, so that the first title is in the pinned place before anything is scrolled and never
 *   moves until the next one pushes it out.
 */
@Stable
class StickySectionTitles(
    val scrollState: ScrollState,
    val backgroundColor: Color,
    val topInset: Dp,
    val topRoom: Dp,
) {
    /** How far below the page's top edge a pinned title rests. */
    internal val pinTop get() = topInset + topRoom

    /**
     * [topRoom] in whole pixels, which is where a pinned title's backdrop starts above it and the paint over the inset
     * ends. Titles are placed on whole pixels, so at a density that is not whole two edges worked out apart would leave
     * a row of pixels between them that neither covers.
     */
    internal fun topRoomPixels(density: Density) = with(density) { topRoom.roundToPx() }

    /** How far down the page is painted over above a pinned title's own backdrop, see [topRoomPixels]. */
    internal fun coveredInsetPixels(density: Density) = with(density) { pinTop.roundToPx() } - topRoomPixels(density)

    /**
     * The page's viewport, which the sections measure their places in. A state, so that a section placed before it is
     * known is placed again once it is.
     */
    internal var viewport by mutableStateOf<LayoutCoordinates?>(null)
}

/** The [StickySectionTitles] of the page a [SettingsSection] is on, null on one whose titles scroll with their rows. */
val LocalStickySectionTitles = compositionLocalOf<StickySectionTitles?> { null }

@Composable
fun rememberStickySectionTitles(
    scrollState: ScrollState,
    backgroundColor: Color,
    topInset: Dp = 0.dp,
    topRoom: Dp = 0.dp,
) = remember(scrollState, backgroundColor, topInset, topRoom) {
    StickySectionTitles(scrollState = scrollState, backgroundColor = backgroundColor, topInset = topInset, topRoom = topRoom)
}

/**
 * Marks the viewport the [titles] are pinned in. It belongs before the scrolling modifier, so that it is the page's
 * edge rather than its content's.
 *
 * The inset above the pinned place is painted over in the page's color, whole rather than as a fade: rows gone under a
 * title would otherwise come back into sight above it.
 */
fun Modifier.stickySectionTitlesViewport(titles: StickySectionTitles) = onPlaced { titles.viewport = it }.drawWithContent {
    drawContent()
    drawRect(color = titles.backgroundColor, size = Size(size.width, titles.coveredInsetPixels(this).toFloat()))
}

/**
 * How far down from the start of its section a title is placed, in pixels: not at all until the section's start has
 * been [scrolledPast] the pinned place, then as far as that, and no further than its rows reach ([travel]), from where
 * the end of the section takes it up and out.
 */
internal fun stickyTitleOffset(scrolledPast: Int, travel: Int) = scrolledPast.coerceIn(0, travel.coerceAtLeast(0))

/**
 * How much of a pinned title's backdrop is painted, 0 to 1: as far as its section's rows have been [scrolledPast] the
 * pinned place, in full once that is [fadeHeight].
 */
internal fun stickyTitleBackdropStrength(scrolledPast: Int, fadeHeight: Float) = (scrolledPast / fadeHeight).coerceIn(0f, 1f)

/**
 * How far a title pushed out by the end of its section is gone, 0 to 1: its words fade out over its own height as it
 * leaves, so that it never reaches the page's edge whole.
 */
internal fun stickyTitleLeaving(scrolledPast: Int, travel: Int, titleHeight: Int) =
    if (titleHeight <= 0) 0f else ((scrolledPast - travel.coerceAtLeast(0)) / titleHeight.toFloat()).coerceIn(0f, 1f)

/**
 * Where a page [scrolled] this far is scrolled to so that a section whose start has been [scrolledPast] the pinned
 * place (negative while it is still below it) starts there, nothing of the section before it in sight.
 */
internal fun sectionStartScroll(scrolled: Int, scrolledPast: Int) = (scrolled - scrolledPast).coerceAtLeast(0)
