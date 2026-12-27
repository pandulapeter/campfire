/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.presentation.ui.songView.TabEngraving
import com.pandulapeter.campfire.presentation.ui.songView.chordBackgroundBounds
import com.pandulapeter.campfire.presentation.ui.songView.chordBackgroundCorner
import com.pandulapeter.campfire.presentation.ui.songView.chordBackgroundMargin

/** The background of a chord's name [width] wide, in letters of [size], whose text is placed at [x], [y] of its row, as on screen. */
internal fun printChordBackground(x: Float, y: Float, width: Float, size: Float) =
    chordBackgroundBounds(left = x, width = width, baseline = y + size * TabEngraving.ASCENT_PER_EM, fontSize = size).let { bounds ->
        PrintBox(bounds.left, bounds.top, bounds.width, bounds.height, cornerRadius = chordBackgroundCorner(size), fillGray = CHORD_BACKGROUND_GRAY)
    }

/** The backgrounds of the chords named by the words of [text], a preformatted row of nothing else at [x], [y], its characters [characterWidth] wide. */
internal fun printChordBackgrounds(text: String, x: Float, y: Float, characterWidth: Float, size: Float) = CHORD_WORD.findAllInOnePass(text).map { word ->
    printChordBackground(x = x + word.range.first * characterWidth, y = y, width = word.value.length * characterWidth, size = size)
}.toList()

/** How far below the top of its text, in letters of [size], a chord's background ends. */
internal fun printChordBackgroundBottom(size: Float) = size * TabEngraving.ASCENT_PER_EM + chordBackgroundMargin(size)

/** The least room between two chords of a row whose backgrounds are in letters of [size], as on screen (`chordGapOf`). */
internal fun printChordBackgroundGap(size: Float) = 2 * chordBackgroundMargin(size) + BACKGROUND_GAP_POINTS

/**
 * The gray of a chord's background: a light one under the black name, where the screen has the chords' colour under a white
 * one, since a page of black boxes takes ink and photocopies badly, and the name stays the strongest thing on it.
 */
internal const val CHORD_BACKGROUND_GRAY = 210

private const val BACKGROUND_GAP_POINTS = 1f

private val CHORD_WORD = Regex("\\S+")
