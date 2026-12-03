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

import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB

/** Where the sections of a ChordPro text end, see [endAfter]. */
public object ChordProSectionEnds {

    /**
     * The end of the `{end_of_…}` line of the section of [text] that [offset] stands inside, or null where it stands in none
     * or in one the file never closes. A tab, a grid, or delegated notation written in a section is part of it, and one
     * written outside every section counts as a section of its own.
     */
    public fun endAfter(text: String, offset: Int): Int? {
        val lineStarts = ChordProLines.lineStartOffsets(text)
        var sectionStart: Int? = null
        var notationStart: Int? = null
        ChordProLineScanner.scan(text).forEach { line ->
            val name = line.directive?.name ?: return@forEach
            val lineStart = lineStarts[line.index]
            val started = ChordProEnvironments.startOfEnvironment(name)?.lowercase()
            val ended = ChordProEnvironments.endOfEnvironment(name)?.lowercase()
            if (started != null) {
                if (isNotation(started)) {
                    notationStart = lineStart
                } else {
                    sectionStart = lineStart
                    notationStart = null
                }
            } else if (ended != null) {
                val start = sectionStart ?: notationStart
                if (sectionStart == null || !isNotation(ended)) {
                    val lineEnd = lineStart + line.raw.length
                    if (start != null && offset > start && offset < lineEnd) return lineEnd
                    sectionStart = null
                }
                notationStart = null
            }
        }
        return null
    }

    private fun isNotation(environment: String) = environment == TAB || environment == GRID || environment in ChordProEnvironments.delegateEnvironments
}
