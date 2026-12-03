/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.GridStrums

/** What the rows of a ChordPro text's grids hold, see [kindAt]. */
public object ChordProGridRows {

    public enum class Kind { CHORDS, STRUMS }

    /**
     * What the line of [text] holding [offset] is as a row of a grid, read by the parser's rule, or null where it is none:
     * outside every grid, and on a directive or a `#` line inside one. An empty line of a grid is a row of chords.
     */
    public fun kindAt(text: String, offset: Int): Kind? {
        val lineIndex = ChordProLines.splitLines(text.substring(0, offset.coerceIn(0, text.length)) + ".").lastIndex
        // A line break at the very end makes no line of its own, and a caret there may still stand in an unclosed grid.
        val line = ChordProLineScanner.scan("$text\n.").elementAtOrNull(lineIndex) ?: return null
        if (line.environment != GRID || line.directive != null || line.isSourceComment) return null
        val firstWord = ChordProTokens.words(line.trimmed).firstOrNull()?.value
        return if (firstWord != null && GridStrums.opensRow(firstWord)) Kind.STRUMS else Kind.CHORDS
    }
}
