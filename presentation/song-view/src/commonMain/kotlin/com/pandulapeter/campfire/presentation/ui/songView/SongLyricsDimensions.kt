/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.unit.dp

internal val CARD_PADDING = 12.dp

internal val HEADER_GAP = 4.dp

/**
 * Under a card's title row, outside what its backing's progress fills, so that the fill never touches the light of the
 * first line's words. Every chorus pays it in height: 8 dp already costs a long song a page in a small desktop window.
 */
internal val CARD_HEADER_GAP = 6.dp

/** How far apart two sections of a song are, which the song editor's Visual pane keeps between its parts too. */
internal val SECTION_GAP = 16.dp

/**
 * The least two sections of a song read in pages are apart: what its pages are planned with, so that they hold as much of
 * it as they can. A page with room left takes its gaps back up to [SECTION_GAP].
 */
private val TIGHT_SECTION_GAP = 8.dp

/**
 * How far apart the sections of a song are at the least: [TIGHT_SECTION_GAP] where it [isPaged], while a column scrolled
 * freely has no pages to save, and no room of its own to widen the gaps with.
 */
internal fun leastSectionGapOf(isPaged: Boolean) = if (isPaged) TIGHT_SECTION_GAP else SECTION_GAP

/**
 * How far apart two columns of a song are; a strip turned by column (`grid.placeStrip`) also leaves this much at its
 * reading end, where the next column comes in, which the song details screen fades it out over.
 */
val COLUMN_GAP = 16.dp
