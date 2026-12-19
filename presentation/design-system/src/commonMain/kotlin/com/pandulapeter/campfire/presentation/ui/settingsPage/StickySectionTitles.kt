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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What a page of [SettingsSection]s hands them so that their titles are pinned as a list's section headers are: the
 * title of the section being read stays at the top of the page while its rows scroll on under it, and the next
 * section's pushes it out. A page that provides none ([LocalStickySectionTitles]) has plain titles.
 *
 * @param backgroundColor The one opaque color directly behind the page, which a pinned title paints behind itself and
 *   fades out below itself, the way the page's own top fade is painted.
 * @param pinTop How far below the page's top edge a pinned title rests: the inset the page's content starts below.
 * @param startRoom What the page keeps above its first section, so that a section starting within it is scrolled to by
 *   going to the page's very top.
 */
@Stable
class StickySectionTitles(
    val scrollState: ScrollState,
    val backgroundColor: Color,
    val pinTop: Dp,
    val startRoom: Dp,
) {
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
    pinTop: Dp = 0.dp,
    startRoom: Dp = 0.dp,
) = remember(scrollState, backgroundColor, pinTop, startRoom) {
    StickySectionTitles(scrollState = scrollState, backgroundColor = backgroundColor, pinTop = pinTop, startRoom = startRoom)
}

/**
 * Marks the viewport the [titles] are pinned in. It belongs before the scrolling modifier, so that it is the page's
 * edge rather than its content's.
 */
fun Modifier.stickySectionTitlesViewport(titles: StickySectionTitles) = onPlaced { titles.viewport = it }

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
 * place (negative while it is still below it) starts there, nothing of the section before it in sight: the page's very
 * top for a section that starts within the [startRoom] the page keeps above its first one.
 */
internal fun sectionStartScroll(scrolled: Int, scrolledPast: Int, startRoom: Int) = (scrolled - scrolledPast).let { if (it <= startRoom) 0 else it }
