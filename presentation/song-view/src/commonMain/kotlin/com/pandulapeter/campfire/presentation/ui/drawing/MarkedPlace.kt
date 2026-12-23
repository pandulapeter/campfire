/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import com.pandulapeter.campfire.chordpro.model.LyricMark

/** What strokes hang from as it is on the page, a line of lyrics or a part of a tab, a grid, or notation, in coordinates of its own. */
internal interface MarkedPlace {

    var coordinates: LayoutCoordinates?

    /** The size of the lyrics' font in pixels, which a stroke is measured in. */
    val fontSize: Float

    /** Its room, null where nothing of it is drawn. */
    val bounds: Rect?

    /** Where [mark] is drawn on it, nowhere for one that is drawn on another part of what this is a part of. */
    fun piecesOf(mark: LyricMark): List<StrokePiece>

    /** The strokes hanging from lines above it that go on over it. */
    val passing: List<PassingStroke> get() = emptyList()

    /** The stroke through [points] as one of its own, null where it is not drawn. */
    fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color): LyricMark?
}

/** The stroke [mark] standing above the written line [writtenLine] (null where nobody draws on it), where it is drawn on a line below that: [pieces]. */
internal class PassingStroke(val mark: LyricMark, val writtenLine: Int?, val pieces: List<StrokePiece>)
