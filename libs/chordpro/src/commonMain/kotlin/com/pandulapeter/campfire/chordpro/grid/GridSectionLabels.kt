/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/** The `{start_of_grid}` line of a section written with a new label, every other thing it says kept. */
internal object GridSectionLabels {

    /**
     * The start directive [name] (as written) with [value] (as written) labelling its grid [label], or no label where that
     * is null or blank. An attribute value keeps its other attributes, the label's replaced where it stands or added
     * after them; the older form's shape (`{start_of_grid 1+4x2+4 Intro}`) becomes a `shape` attribute beside it; a value
     * that is a label alone (`{sog: Verse}`) is replaced. A label is written as a directive's value may hold it
     * ([ChordProDirectiveValues.name]: one line, no braces), quoted with whichever quote it does not hold.
     */
    fun directiveOf(name: String, value: String?, label: String?): String {
        val wanted = ChordProDirectiveValues.name(label)?.let { "label=" + quoted(it) }
        val trimmed = value?.trim().orEmpty()
        val written = when {
            trimmed.isEmpty() -> wanted.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val attribute = ChordProEnvironments.attributeOf(trimmed, ChordProEnvironments.LABEL)
                when {
                    attribute == null -> listOfNotNull(trimmed, wanted).joinToString(" ")
                    wanted == null -> trimmed.removeRange(trimmed.spacesBefore(attribute.start), attribute.end).trim()
                    else -> trimmed.replaceRange(attribute.start, attribute.end, wanted)
                }
            }
            else -> listOfNotNull(GridShapes.shapeOf(trimmed)?.let { "shape=" + quoted(it) }, wanted).joinToString(" ")
        }
        return if (written.isEmpty()) "{$name}" else "{$name: $written}"
    }

    /** Where the run of whitespace ending at [index] starts, so that a label taken out takes the space before it along. */
    private fun String.spacesBefore(index: Int): Int {
        var start = index
        while (start > 0 && this[start - 1].isWhitespace()) start--
        return start
    }

    private fun quoted(text: String) = when {
        '"' !in text -> "\"$text\""
        '\'' !in text -> "'$text'"
        else -> "\"" + text.filterNot { it == '"' } + "\""
    }
}
