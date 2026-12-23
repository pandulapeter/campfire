/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

/**
 * A tab, a grid, or a block of notation of a song as what a stroke is drawn on ([LyricMark]): the [index]-th of its [kind],
 * counted from 0 in the order the file writes them, one holding no line counting none. A recalled chorus holds the same ones
 * again.
 */
public data class DrawnRun(val kind: Kind, val index: Int) {

    public enum class Kind { TAB, GRID, NOTATION }
}

/** What of the song this line is of that is drawn on as a whole; null for lyrics, and for a grid that is never drawn. */
public val ChordProLine.drawnRun: DrawnRun?
    get() = when (this) {
        is ChordProLine.Tab -> DrawnRun(DrawnRun.Kind.TAB, environment)
        is ChordProLine.Grid -> if (isHidden) null else DrawnRun(DrawnRun.Kind.GRID, environment)
        is ChordProLine.Verbatim -> DrawnRun(DrawnRun.Kind.NOTATION, block)
        is ChordProLine.Lyrics, ChordProLine.Blank -> null
    }

/** The strokes drawn on the [drawnRun] this line is the first of; none on any other line of it. */
public val ChordProLine.runMarks: List<LyricMark>
    get() = when (this) {
        is ChordProLine.Tab -> marks
        is ChordProLine.Grid -> marks
        is ChordProLine.Verbatim -> marks
        is ChordProLine.Lyrics, ChordProLine.Blank -> emptyList()
    }
