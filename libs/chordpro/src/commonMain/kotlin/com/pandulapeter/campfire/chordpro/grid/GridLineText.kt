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

import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * One grid line as written, with its words, its tokens, and where each bar stands among them, and the edits
 * [ChordProGridWriter] and [GridSectionPasses] make: each splices the line where the bar is written and keeps every
 * other character of it, its spacing, labels, and trailing count included.
 */
internal class GridLineText(val raw: String, val margins: GridShapes.Margins?) {
    val words = ChordProTokens.words(raw)
    val tokens = ChordProTokens.parseGridTokens(raw.trim(), margins)
    val bars = ChordProGridBars.barTokensOf(tokens)

    /** Whether the line is a strum row written with bar lines (`|S`), whose bars stand under the chord line's. */
    val isBarredStrumRow get() = (tokens.firstOrNull() as? GridToken.Bar)?.text?.lastOrNull() == STRUM_ROW_MARK

    fun withRaw(raw: String) = GridLineText(raw, margins)

    /**
     * What [edit], one of those below adding or taking bars or bar lines, makes of the line, which is to hold [barCount]
     * bars then. A row leaving out an outer bar line (`C | G |`, `C G`) has the cells there read as cells only while
     * nothing else on it claims the margins ([ChordProTokens.parseGridTokens]), so where an edit that writes a repeat sign,
     * a count, or the row's first bar line would make a label of them, it is made on the row with its outer bar lines
     * written.
     */
    private fun <T : String?> editedTo(barCount: Int, edit: (GridLineText) -> T): T {
        val edited = edit(this)
        return if (edited == null || withRaw(edited).bars.size == barCount) edited else edit(withOuterBarLines())
    }

    /** The line with the bar lines its first and last bars leave out written. */
    private fun withOuterBarLines(): GridLineText {
        val first = bars.firstOrNull() ?: return this
        val last = bars.last()
        val closed = if (last.closing == null) raw.insertAt(words[last.cells.last].range.last + 1, " $BAR_LINE") else raw
        return withRaw(if (first.opening == null) closed.insertAt(words[first.cells.first].range.first, "$BAR_LINE ") else closed)
    }

    /**
     * The line with the cells of [bar] written as [cells]. Where their number is the same, each is written in place of the
     * one before it, so that every other column stays where it was, and a strum row aligned under it with it; otherwise
     * they replace the cells, one space apart. [closesOpenEnds] writes the bar line a side of the bar leaves out (`G | D`),
     * since a cell there that is no chord would be read as a label.
     */
    fun withCells(bar: Int, cells: List<String>, closesOpenEnds: Boolean): String {
        val span = bars[bar]
        val old = span.cells.map { words[it] }
        if (!closesOpenEnds && cells.size == old.size) {
            var result = raw
            old.zip(cells).asReversed().forEach { (word, cell) -> if (word.value != cell) result = result.replaceRange(word.range, cell) }
            return result
        }
        val opening = span.opening?.let(words::get)
        val closing = span.closing?.let(words::get)
        val start = opening?.let { it.range.last + 1 } ?: old.first().range.first
        val end = closing?.range?.first ?: (old.last().range.last + 1)
        val body = cells.joinToString(" ")
        val replacement = when {
            body.isEmpty() -> " "
            else -> (if (opening != null) " " else if (closesOpenEnds) "$BAR_LINE " else "") + body + (if (closing != null) " " else if (closesOpenEnds) " $BAR_LINE" else "")
        }
        return raw.substring(0, start) + replacement + raw.substring(end)
    }

    /**
     * The line with a bar of [cells] written before [bar], taking its place and its opening bar line, or after the last bar
     * where [bar] is the number of bars, inside the bar line closing the line. [closesOpenEnds] is [withCells]'.
     */
    fun withBarAdded(bar: Int, cells: List<String>, closesOpenEnds: Boolean): String = editedTo(bars.size + 1) { it.barAdded(bar, cells, closesOpenEnds) }

    private fun barAdded(bar: Int, cells: List<String>, closesOpenEnds: Boolean): String {
        val body = cells.joinToString(" ")
        if (bar < bars.size) {
            val span = bars[bar]
            val opening = span.opening?.let(words::get)
            if (opening != null) return raw.insertAt(opening.range.last + 1, if (body.isEmpty()) " $BAR_LINE" else " $body $BAR_LINE")
            val prefix = if (closesOpenEnds) "$BAR_LINE " else ""
            return raw.insertAt(words[span.cells.first].range.first, "$prefix$body $BAR_LINE ")
        }
        val span = bars.last()
        val closing = span.closing?.let(words::get)
        if (closing != null) return raw.insertAt(closing.range.first, if (body.isEmpty()) "$BAR_LINE " else "$BAR_LINE $body ")
        val suffix = if (closesOpenEnds) " $BAR_LINE" else ""
        return raw.insertAt(words[span.cells.last].range.last + 1, " $BAR_LINE $body$suffix")
    }

    /**
     * The line without [bar], or null where it was the line's only one. Of the two bar lines around it one is kept: the
     * one that says more than a plain `|` (a repeat, a volta, a double or final bar line, a strum row's `|S`), the closing
     * one where both do, but for a repeat of the bar alone (`|: C :|`), which goes with it.
     */
    fun withBarRemoved(bar: Int): String? = editedTo(bars.size - 1) { it.barRemoved(bar) }

    private fun barRemoved(bar: Int): String? {
        if (bars.size <= 1) return null
        val span = bars[bar]
        val opening = span.opening
        val closing = span.closing
        if (opening == null) return raw.removeRange(words[span.cells.first].range.first, words[closing!! + 1].range.first)
        if (closing == null) return raw.removeRange(words[opening - 1].range.last + 1, words[span.cells.last].range.last + 1)
        val openingWord = words[opening]
        val closingWord = words[closing]
        val keepsOpening = (opening == 0 && isBarredStrumRow) || (openingWord.value != BAR_LINE && closingWord.value == BAR_LINE)
        return when {
            keepsOpening -> raw.removeRange(openingWord.range.last + 1, closingWord.range.last + 1)
            openingWord.value != BAR_LINE && isRepeatOfOneBar(openingWord.value, closingWord.value) ->
                raw.replaceRange(openingWord.range.first, closingWord.range.last + 1, BAR_LINE)
            else -> raw.removeRange(openingWord.range.first, closingWord.range.first)
        }
    }

    /** The line with its last bar closed by [closing] and [count], where not null, written after it in place of any text there. */
    fun withEnd(closing: String, count: Int?): String = editedTo(bars.size) { it.endWritten(closing, count) }

    private fun endWritten(closing: String, count: Int?): String {
        val span = bars.last()
        val closingWord = span.closing?.let(words::get)
        val end = closingWord?.range?.last ?: words[span.cells.last].range.last
        val head = if (closingWord == null) raw.substring(0, end + 1) + " " + closing else raw.replaceRange(closingWord.range, closing).substring(0, closingWord.range.first + closing.length)
        return if (count == null) head else "$head x$count"
    }

    /** The line with its first bar opened by [opening], written before its first cell where it has no bar line. */
    fun withStart(opening: String): String = editedTo(bars.size) { it.startWritten(opening) }

    private fun startWritten(opening: String): String {
        val span = bars.first()
        val openingWord = span.opening?.let(words::get)
        if (openingWord != null) return raw.replaceRange(openingWord.range, opening)
        return raw.insertAt(words[span.cells.first].range.first, "$opening ")
    }

    private fun isRepeatOfOneBar(opening: String, closing: String) = ChordProGridBars.kindOf(opening) == GridBarLineKind.REPEAT_START &&
        ChordProGridBars.kindOf(closing) == GridBarLineKind.REPEAT_END && (opening + closing).none { it.isDigit() }

    private fun String.insertAt(index: Int, text: String) = substring(0, index) + text + substring(index)

    private companion object {
        const val BAR_LINE = "|"
        const val STRUM_ROW_MARK = 'S'
    }
}
