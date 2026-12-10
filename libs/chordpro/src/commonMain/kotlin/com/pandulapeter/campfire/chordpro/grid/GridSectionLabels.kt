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
     * after them, and a label its `shape` goes on with (`shape="2 Chorus"`) taken out of it. A value that is not
     * attributes keeps its shape ([GridShapes]: `{start_of_grid: 2 Chorus}`, `{start_of_grid 1+4x2+4 Intro}`) as a
     * `shape` attribute beside a `label` one, which ChordPro reads back as the same shape whatever the label says. A grid
     * whose start line says nothing else, or a label alone (`{sog: Verse}`), is labelled by its plain argument
     * (`{start_of_grid: Chorus}`) where that reads back as the label ([GridShapes.isPlainLabel]), else by a `label`
     * attribute, which is also how any other environment is labelled. A label is written as a directive's value may hold
     * it ([ChordProDirectiveValues.name]: one line, no braces), an attribute's quoted with whichever quote it does not hold.
     * A reserved label ([SungOverDirectives.isReserved]) is numbered (`None 2`), as a grid's name it would find nothing.
     */
    fun directiveOf(name: String, value: String?, label: String?): String {
        val cleaned = ChordProDirectiveValues.name(label)?.let { if (SungOverDirectives.isReserved(it)) "$it 2" else it }
        val wanted = cleaned?.let { "label=" + quoted(it) }
        val isGrid = ChordProEnvironments.startOfEnvironment(name) == ChordProVocabulary.GRID
        val plain = cleaned?.takeIf { isGrid && GridShapes.isPlainLabel(it) }
        val trimmed = value?.trim().orEmpty()
        val written = when {
            trimmed.isEmpty() -> plain ?: wanted.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val shaped = withShapeAlone(trimmed)
                val attribute = ChordProEnvironments.attributeOf(shaped, ChordProEnvironments.LABEL)
                when {
                    attribute == null -> listOfNotNull(shaped.takeIf { it.isNotEmpty() }, wanted).joinToString(" ")
                    wanted == null -> shaped.removeRange(shaped.spacesBefore(attribute.start), attribute.end).trim()
                    else -> shaped.replaceRange(attribute.start, attribute.end, wanted)
                }
            }
            else -> GridShapes.shapeOf(trimmed)?.let { shape -> listOfNotNull("shape=" + quoted(shape), wanted).joinToString(" ") }
                ?: plain
                ?: wanted.orEmpty()
        }
        return if (written.isEmpty()) "{$name}" else "{$name: $written}"
    }

    /**
     * The start directive [name] (as written) with [value] (as written) giving [attribute] the [wanted] value (written as
     * it goes into the line, quoted), or without it where that is null. An attribute value keeps every other attribute,
     * this one replaced where it stands or added after them, or taken out with the spaces before it. A value that is not
     * attributes (a plain label, a shape and a label) is written as `shape` and `label` attributes beside it, which
     * ChordPro reads back as the same shape and label; taking the attribute out leaves such a value as it is.
     */
    fun withAttribute(name: String, value: String?, attribute: String, wanted: String?): String {
        val written = wanted?.let { "$attribute=$it" }
        val trimmed = value?.trim().orEmpty()
        val line = when {
            trimmed.isEmpty() -> written.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val found = ChordProEnvironments.attributeOf(trimmed, attribute)
                when {
                    found == null -> listOfNotNull(trimmed, written).joinToString(" ")
                    written == null -> trimmed.removeRange(trimmed.spacesBefore(found.start), found.end).trim()
                    else -> trimmed.replaceRange(found.start, found.end, written)
                }
            }
            written == null -> trimmed
            else -> listOfNotNull(
                GridShapes.shapeOf(trimmed)?.let { "shape=" + quoted(it) },
                GridShapes.labelOf(trimmed)?.let { "${ChordProEnvironments.LABEL}=" + quoted(it) },
                written,
            ).joinToString(" ")
        }
        return if (line.isEmpty()) "{$name}" else "{$name: $line}"
    }

    /** [trimmed], a value made of attributes, with its `shape` naming the shape alone, or without it where it names none. */
    private fun withShapeAlone(trimmed: String): String {
        val attribute = GridShapes.shapeAttributeOf(trimmed) ?: return trimmed
        val shape = GridShapes.shapeOfAttributeValue(attribute.value)
        return when (shape) {
            attribute.value -> trimmed
            null -> trimmed.removeRange(trimmed.spacesBefore(attribute.start), attribute.end).trim()
            else -> trimmed.replaceRange(attribute.start, attribute.end, "shape=" + quoted(shape))
        }
    }

    /** Where the run of whitespace ending at [index] starts, so that a label taken out takes the space before it along. */
    fun String.spacesBefore(index: Int): Int {
        var start = index
        while (start > 0 && this[start - 1].isWhitespace()) start--
        return start
    }

    /** [text] as an attribute's value, in whichever quote it does not hold, a double one dropped where it holds both. */
    fun quoted(text: String) = when {
        '"' !in text -> "\"$text\""
        '\'' !in text -> "'$text'"
        else -> "\"" + text.filterNot { it == '"' } + "\""
    }
}
