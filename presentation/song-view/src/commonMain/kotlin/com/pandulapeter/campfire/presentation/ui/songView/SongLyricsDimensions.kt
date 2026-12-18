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
 * Under a card's title: more than [HEADER_GAP], since the title has no pill whose own padding would set its name apart
 * from the first line. Every chorus pays it in height: 8 dp already costs a long song a page in a small desktop window.
 */
internal val CARD_HEADER_GAP = 6.dp

/** How far apart two sections of a song are, which the song editor's Visual pane keeps between its parts too. */
internal val SECTION_GAP = 16.dp

/**
 * How far apart two columns of a song are; a strip turned by column (`grid.placeStrip`) also leaves this much at its
 * reading end, where the next column comes in, which the song details screen fades it out over.
 */
val COLUMN_GAP = 16.dp
