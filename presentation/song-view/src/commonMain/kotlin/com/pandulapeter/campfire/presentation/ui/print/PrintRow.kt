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

import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * A text of a [Row], placed relative to its top left corner, with [PrintText.formatting]'s markup, drawn as
 * [PrintText.isDrawn] and [PrintText.hidden] say.
 */
internal data class Part(
    val text: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val style: PrintStyle,
    val isSelectable: Boolean = true,
    val formatting: List<ChordProLine.Lyrics.Formatting> = emptyList(),
    val isDrawn: Boolean = true,
    val hidden: List<Int> = emptyList(),
)

/**
 * The unit the layout never splits: a lyric line with its chords, a tab system, a row of chord diagrams, a
 * staff system.
 */
internal data class Row(
    val parts: List<Part>,
    val height: Float,
    val rules: List<PrintRule> = emptyList(),
    val diagrams: List<PrintDiagram> = emptyList(),
    val notations: List<PrintNotation> = emptyList(),
    val boxes: List<PrintBox> = emptyList(),
    val images: List<PrintImage> = emptyList(),
    val marks: List<PrintMark> = emptyList(),
)
