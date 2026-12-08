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

    private const val SHAPE = "shape"

    /** The margins a shape gives a grid's lines, in cells; 0 for a side it gives none. */
    data class Margins(val left: Int, val right: Int)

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
        return ChordProEnvironments.attributeOf(trimmed, SHAPE)?.value ?: legacyShapeOf(trimmed)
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

    /**
     * Whether [label] can be a `{start_of_grid}`'s whole value (`{start_of_grid: Chorus}`) and be read back as that label
     * alone, by Campfire and by ChordPro's own reader alike: not empty, no space around it, no `"` or `=` (which could
     * make it attributes), and nothing either reader takes for a shape. ChordPro reads a bare value as its legacy shape
     * followed by a label where it starts like one, and as the label otherwise.
     */
    fun isPlainLabel(label: String): Boolean = label.isNotEmpty() && label.trim() == label && '"' !in label && '=' !in label &&
        !startsWithShape(label) && labelOf(label) == label && shapeOf(label) == null

    /**
     * Whether ChordPro's reader takes the start of a bare value for a shape: its pattern, `(\d+\+)?\d+(x\d+)?(\+\d+)?`
     * then the end or one of space, `:`, and `+` before a label, comes down to a number, an `x` and a number where one
     * follows, then the end, a space, `:`, or `+` (`4`, `4x2`, `2 Chorus`, `3+Intro`). Walked by hand, since the
     * platforms' regex engines disagree on digits and spaces.
     */
    private fun startsWithShape(text: String): Boolean {
        val bars = text.digitsEnd(0)
        if (bars == 0) return false
        val beats = if (text.getOrNull(bars)?.let { it == 'x' || it == 'X' } == true) text.digitsEnd(bars + 1) else bars
        val end = if (beats == bars + 1) bars else beats
        return end == text.length || text[end].let { it == ':' || it == '+' || it.isWhitespace() }
    }

    private fun String.digitsEnd(start: Int): Int {
        var index = start
        while (index < length && this[index].isDigit()) index++
        return index
    }

    /** The shape the older form writes as the first word of the value, which only one with a `+` or an `x` is. */
    private fun legacyShapeOf(trimmed: String) = ChordProTokens.words(trimmed).firstOrNull()?.value
        ?.takeIf { word -> (word.contains('+') || word.contains('x') || word.contains('X')) && shapeRegex.matches(word) }
}
