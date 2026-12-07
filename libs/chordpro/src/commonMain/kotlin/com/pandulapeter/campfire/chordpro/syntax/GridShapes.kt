/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

/**
 * The shape a `{start_of_grid}` gives its grid, `shape="1+4x2+4"` or the older `{start_of_grid 1+4x2+4}`: cells in the
 * left margin, the bars (measures times beats, or cells), and cells in the right margin. Only the margins are read, since
 * a grid's lines say their bars themselves; what a margin holds is a label (`A`, `Coda`), never a cell of the grid, which
 * [ChordProTokens.parseGridTokens] keeps out of the bars on the screen, in the PDF, and in playing alike.
 */
internal object GridShapes {

    /** The margins a shape gives a grid's lines, in cells; 0 for a side it gives none. */
    data class Margins(val left: Int, val right: Int)

    /** Read as [ChordProEnvironments] reads a label attribute, and for the same reason. */
    private val shapeAttributeRegex = Regex("(?:^|\\s)shape\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
    private val shapeRegex = Regex("(?:(\\d{1,4})\\+)?\\d{1,4}(?:[xX]\\d{1,4})?(?:\\+(\\d{1,4}))?")

    /** The margins the value of a `{start_of_grid}` gives its lines, or null where it names no shape. */
    fun marginsOf(value: String?): Margins? {
        val shape = shapeOf(value) ?: return null
        val match = shapeRegex.matchEntire(shape.filterNot(Char::isWhitespace)) ?: return null
        return Margins(left = match.groupValues[1].toIntOrNull() ?: 0, right = match.groupValues[2].toIntOrNull() ?: 0)
    }

    /** The shape the value of a `{start_of_grid}` names, as an attribute or in the older form, or null where it names none. */
    fun shapeOf(value: String?): String? {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return shapeAttributeRegex.find(trimmed)?.let { match -> match.groupValues[1].ifEmpty { match.groupValues[2] } } ?: legacyShapeOf(trimmed)
    }

    /**
     * The label of a `{start_of_grid}` written with [value]: what [ChordProEnvironments.label] reads, but for the older
     * form's shape before it (`{start_of_grid 1+4x2+4 Intro}`), which is no part of the label.
     */
    fun labelOf(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        if (legacyShapeOf(trimmed) == null) return ChordProEnvironments.label(value)
        return ChordProEnvironments.label(ChordProTokens.words(trimmed).drop(1).joinToString(" ") { it.value })
    }

    /** The shape the older form writes as the first word of the value, which only one with a `+` or an `x` is. */
    private fun legacyShapeOf(trimmed: String) = ChordProTokens.words(trimmed).firstOrNull()?.value
        ?.takeIf { word -> (word.contains('+') || word.contains('x') || word.contains('X')) && shapeRegex.matches(word) }
}
