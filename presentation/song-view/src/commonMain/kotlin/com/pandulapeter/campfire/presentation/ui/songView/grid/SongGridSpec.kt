/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.grid

/**
 * Every dimension and switch the search is decided by, in pixels. A song that is stepped through leaves the buttons
 * [endInset] of the width it is given, and has left them [bottomInset] under [availableHeight] and [maxRowHeight] already.
 */
internal data class SongGridSpec(
    val minColumnWidth: Int,
    val narrowColumnWidth: Int,
    val maxColumnWidth: Int,
    val columnGap: Int,
    val sectionGap: Int,
    val rowGap: Int,
    val availableHeight: Int,
    val maxRowHeight: Int,
    val endInset: Int,
    val bottomInset: Int,
    val keepsInsets: Boolean,
    val cardPadding: Int,
    val lyricsLineHeight: Int,
    val canCutSections: Boolean,
    val isSingleColumn: Boolean,
    val turnsByColumn: Boolean,
    /** The narrowest a column may be at all, about a section's chip and its play button, and only where nothing wraps in it. */
    val leastColumnWidth: Int = narrowColumnWidth / 2,
)
