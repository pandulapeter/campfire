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
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/** The `{start_of_grid}` line of a section written with a new label, every other thing it says kept. */
internal object GridSectionLabels {

    /**
     * The start directive [name] (as written) with [value] (as written) labelling its grid [label], or no label where that
     * is null or blank. An attribute value keeps its other attributes, the label's replaced where it stands or added
     * after them; the older form's shape (`{start_of_grid 1+4x2+4 Intro}`) becomes a `shape` attribute beside it. A grid
     * whose start line says nothing else, or a label alone (`{sog: Verse}`), is labelled by its plain argument
     * (`{start_of_grid: Chorus}`) where that reads back as the label ([GridShapes.isPlainLabel]), else by a `label`
     * attribute, which is also how any other environment is labelled. A label is written as a directive's value may hold
     * it ([ChordProDirectiveValues.name]: one line, no braces), an attribute's quoted with whichever quote it does not hold.
     */
    fun directiveOf(name: String, value: String?, label: String?): String {
        val cleaned = ChordProDirectiveValues.name(label)
        val wanted = cleaned?.let { "label=" + quoted(it) }
        val isGrid = ChordProEnvironments.startOfEnvironment(name) == ChordProVocabulary.GRID
        val plain = cleaned?.takeIf { isGrid && GridShapes.isPlainLabel(it) }
        val trimmed = value?.trim().orEmpty()
        val written = when {
            trimmed.isEmpty() -> plain ?: wanted.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val attribute = ChordProEnvironments.attributeOf(trimmed, ChordProEnvironments.LABEL)
                when {
                    attribute == null -> listOfNotNull(trimmed, wanted).joinToString(" ")
                    wanted == null -> trimmed.removeRange(trimmed.spacesBefore(attribute.start), attribute.end).trim()
                    else -> trimmed.replaceRange(attribute.start, attribute.end, wanted)
                }
            }
            else -> GridShapes.shapeOf(trimmed)?.let { shape -> listOfNotNull("shape=" + quoted(shape), wanted).joinToString(" ") }
                ?: plain
                ?: wanted.orEmpty()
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
