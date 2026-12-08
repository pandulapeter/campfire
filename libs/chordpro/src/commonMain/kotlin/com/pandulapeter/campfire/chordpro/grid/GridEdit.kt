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

/**
 * One grid of a text being edited by [ChordProGridWriter]: its lines as read, the bars [ChordProGridBars] reads in them,
 * and the lines rewritten or taken out so far, applied at once so that every index stays the one the text was read with.
 */
internal class GridEdit(private val text: String, val lines: List<GridTextLine>) {

    /** The grid [environment] of [text], or none where it has no such grid. */
    constructor(text: String, environment: Int) : this(text, GridEnvironmentSpan.spansOf(text).getOrNull(environment)?.lines.orEmpty())

    val written = ChordProGridBars.linesOf(lines.map { it.text.tokens })
    private val edited = mutableMapOf<Int, GridLineText?>()

    val chordBarCount get() = written.filterNot { it.isStrumRow }.sumOf { it.bars.size }

    fun isChordLine(line: Int) = line in lines.indices && !written[line].isStrumRow && written[line].bars.isNotEmpty()

    /** The line as edited so far, null where it was taken out. */
    fun textOf(line: Int) = if (line in edited) edited[line] else lines[line].text

    fun write(line: Int, raw: String?) {
        edited[line] = raw?.let { lines[line].text.withRaw(it) }
    }

    /** The strum row directly under the chord line [line], which plays its bars, or null where there is none. */
    fun strumRowUnder(line: Int) = (line + 1).takeIf { it in lines.indices && written[it].isStrumRow }

    /** The bar before the one at [line] and [bar] among the chord lines, as [ChordProGridBars.linesOf] looks back for a `%%`. */
    fun barBefore(line: Int, bar: Int): Pair<Int, Int>? {
        if (bar > 0) return line to bar - 1
        return (line - 1 downTo 0).firstOrNull { isChordLine(it) }?.let { it to written[it].bars.lastIndex }
    }

    fun applied() = GridTextLines.applyTo(text, lines, edited.entries.associate { (line, text) -> lines[line].index to text?.raw })
}
