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
 * What the value of a `{start_of_grid}` says, read as ChordPro's own reader reads it (`Song.pm`): its shape and its label.
 * A shape is the cells of the left margin, the bars (measures times beats), and the cells of the right margin
 * (`1+4x2+4`); only the margins are read, since a grid's lines say their bars themselves, and what a margin holds is a
 * label (`A`, `Coda`), never a cell of the grid, which [ChordProTokens.parseGridTokens] keeps out of the bars on the
 * screen, in the PDF, and in playing alike. A shape without margins (`4`, `4x2`) changes nothing about how a row is read.
 *
 * A value that is not attributes is a shape where it starts with one, followed by its end or by one `:`, `+`, or space
 * and the label (`4`, `2 Chorus`, `1+4x2+4 Intro`, `3+Intro`, `1:Intro`), and is the label as a whole otherwise
 * (`Intro`, `2nd chorus`, `4X2`: ChordPro's `x` is lowercase). A value made of attributes takes its shape from `shape`,
 * read the same way (so `shape="2 Chorus"` is labelled too), and its label from `label` where it has one. ChordPro refuses
 * a shape of no cells (`0 Chorus`, `shape="0"`, `noshape`) with the whole value, label and all; here the grid keeps its
 * label and has no shape, and [StartLine.shapeWithoutCells] says so, for the editor to mark ([shapeWithoutCellsIn]).
 */
internal object GridShapes {

    private const val SHAPE = "shape"

    /** The margins a shape gives a grid's lines, in cells; 0 for a side it gives none. */
    data class Margins(val left: Int, val right: Int)

    /**
     * What a `{start_of_grid}`'s value says: its [shape] as written (`1+4x2+4`), the [margins] it gives, the [measures]
     * of one that counts them (the `4` of `4x2`; a shape without beats counts cells), and its [label].
     * [shapeWithoutCells] is a shape as written that gives the grid no cells, which it then has no shape for.
     */
    data class StartLine(
        val shape: String?,
        val margins: Margins?,
        val label: String?,
        val shapeWithoutCells: String? = null,
        val measures: Int? = null,
    )

    private val none = StartLine(shape = null, margins = null, label = null)

    /**
     * What [value], the value of a `{start_of_grid}` as written, says: its attributes read as ChordPro reads them
     * ([ChordProKeyValues], a bare value being its `shape`), any but `shape` and `label` changing nothing.
     */
    fun read(value: String?): StartLine {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return none
        val attributes = ChordProKeyValues.read(trimmed, SHAPE)
        val shaped = attributes[SHAPE]?.takeIf { it.isNotEmpty() }?.let(::readBare) ?: none
        return shaped.copy(label = attributes[ChordProEnvironments.LABEL]?.takeIf { it.isNotEmpty() } ?: shaped.label)
    }

    /**
     * ChordPro's pattern, `(?:(\d+)\+)?(\d+)(?:x(\d+))?(?:\+(\d+))?(?:[:\s+](.*))?` matched against the whole value,
     * walked by hand so that its space is [Char.isWhitespace] on every platform. Its optional parts are tried in the
     * order Perl's backtracking tries them, so `3+Intro` is the shape `3` labelled `Intro` and `1+4x2+4Intro` the shape
     * `1+4x2` labelled `4Intro`, as ChordPro reads them; a run of digits never gives one back, since no part of the
     * pattern starts with a digit where a run ends. Digits are ASCII: Perl's `\d` also matches the digits of other
     * scripts, which no shape written in practice uses.
     */
    private fun readBare(text: String): StartLine {
        val trimmed = text.trim()
        for (hasLeft in BOTH) for (hasBeats in BOTH) for (hasRight in BOTH) {
            var index = 0
            val left = if (hasLeft) trimmed.digitsFollowedBy(0, '+') ?: continue else null
            if (left != null) index = left.last + 2
            val cells = trimmed.digitsAt(index) ?: continue
            index = cells.last + 1
            if (hasBeats) index = (trimmed.digitsAfter(index, 'x') ?: continue).last + 1
            val right = if (hasRight) trimmed.digitsAfter(index, '+') ?: continue else null
            if (right != null) index = right.last + 1
            val separator = trimmed.getOrNull(index)
            if (separator != null && separator != ':' && separator != '+' && !separator.isWhitespace()) continue
            val label = trimmed.substring(minOf(index + 1, trimmed.length)).trim().takeIf { it.isNotEmpty() }
            // ChordPro refuses a cell count that Perl reads as false, which is the text `0` alone (`00` is true to it).
            if (trimmed.substring(cells) == "0") {
                return StartLine(shape = null, margins = null, label = label, shapeWithoutCells = trimmed.substring(0, index))
            }
            return StartLine(
                shape = trimmed.substring(0, index),
                margins = Margins(left = trimmed.cellCount(left), right = trimmed.cellCount(right)),
                label = label,
                measures = if (hasBeats) trimmed.cellCount(cells) else null,
            )
        }
        return StartLine(shape = null, margins = null, label = trimmed)
    }

    /** Whether an optional part of the pattern is there, in the order Perl tries it: greedily, so first with it. */
    private val BOTH = listOf(true, false)

    /** The run of ASCII digits starting at [from], or null where none does. */
    private fun String.digitsAt(from: Int): IntRange? {
        var end = from
        while (end < length && this[end] in '0'..'9') end++
        return if (end > from) from until end else null
    }

    /** The run of digits starting at [from] where [mark] follows it, or null. */
    private fun String.digitsFollowedBy(from: Int, mark: Char) = digitsAt(from)?.takeIf { getOrNull(it.last + 1) == mark }

    /** The run of digits after a [mark] at [index], or null. */
    private fun String.digitsAfter(index: Int, mark: Char) = if (getOrNull(index) == mark) digitsAt(index + 1) else null

    private fun String.cellCount(digits: IntRange?) = if (digits == null) 0 else substring(digits).toIntOrNull() ?: Int.MAX_VALUE

    /**
     * Where [value], the value of a `{start_of_grid}` as written, writes a shape of no cells ([StartLine.shapeWithoutCells]):
     * the shape of a bare value, or the last word setting `shape` among attributes. Null where it writes none.
     */
    fun shapeWithoutCellsIn(value: String): IntRange? {
        val shape = read(value).shapeWithoutCells ?: return null
        val words = ChordProKeyValues.wordsOf(value) ?: return value.indexOf(shape).let { it until it + shape.length }
        return words.lastOrNull { it.key == SHAPE }?.range
    }

    /** The margins the value of a `{start_of_grid}` gives its lines, or null where it names no shape. */
    fun marginsOf(value: String?) = read(value).margins

    /** The shape the value of a `{start_of_grid}` names, or null where it names none. */
    fun shapeOf(value: String?) = read(value).shape

    /** The measures a row of the grid holds by the shape the value of a `{start_of_grid}` names (`8x4`), or null where it names none. */
    fun measuresOf(value: String?) = read(value).measures?.takeIf { it > 0 }

    /** The label of a `{start_of_grid}` written with [value], or null where it gives none. */
    fun labelOf(value: String?) = read(value).label

    /** The `shape` attribute of [trimmed], a value made of attributes, or null where it has none. */
    fun shapeAttributeOf(trimmed: String) = ChordProEnvironments.attributeOf(trimmed, SHAPE)

    /** The shape alone that the value of a `shape` attribute names, without a label it may go on with, or null. */
    fun shapeOfAttributeValue(value: String) = readBare(value).shape

    /**
     * Whether [label], written as the whole value of a `{start_of_grid}` (`{start_of_grid: Intro}`), reads back as that
     * label alone, by Campfire and by ChordPro's own reader alike: not empty, no space around it, nothing taken for a shape
     * (`2 Chorus`), and no `"` or `=`, which could make it attributes to one reader or the other.
     */
    fun isPlainLabel(label: String) = label.isNotEmpty() && '"' !in label && '=' !in label &&
        read(label) == StartLine(shape = null, margins = null, label = label)
}
