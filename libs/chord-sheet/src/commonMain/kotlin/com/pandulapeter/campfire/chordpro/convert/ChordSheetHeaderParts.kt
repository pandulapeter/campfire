/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.clean
import com.pandulapeter.campfire.chordpro.convert.PlacedLine.Companion.text

/**
 * The lines heading a page that are printed in parts, the way the ChordPro app sets each line of its header as a left,
 * a centre, and a right part (the title in the middle, the subtitle at the right margin). Only the lines above the
 * first chord row are read, and only a gap of [GAP] ems splits one: no line of text or of a song leaves one that wide, but
 * a chord row does, and a lyric whose chords are printed at the right margin, neither of which is split. A book's titles
 * lose what stands behind them on any line of a page ([titleParts]).
 */
internal object ChordSheetHeaderParts {
    private const val GAP = 3.0
    private const val MAX_LINES = 5
    private const val WORD_GAP = 0.1
    private val DASHES = setOf("-", "\u2013", "\u2014")

    /** The page's lines, each header line printed in parts split into one line per part, all but the first flagged. */
    fun split(lines: List<ChordSheet.Line>): List<PlacedLine> {
        var read = 0
        var inHeader = true
        return lines.flatMapIndexed { origin, line ->
            val text = clean(text(line.spans))
            if (text.isNotEmpty()) read++
            if (read > MAX_LINES || ChordSheetConverter.isChordRow(text)) inHeader = false
            if (!inHeader || line.spans.any { it.isMonospace && it.text.isNotBlank() }) return@flatMapIndexed listOf(PlacedLine(line, origin))
            val parts = parts(line, origin)
            if (!holdsChords(parts.map { clean(text(it.line.spans)) }, isTopLine = read == 1)) return@flatMapIndexed parts
            inHeader = false
            listOf(PlacedLine(line, origin))
        }
    }

    /**
     * Whether a line of [parts] is a song's by the chords in it: two of its parts are chords, in small letters too
     * (`la      mi-`), or one past the first is a row of them. A single chord beside the page's top line is the key printed
     * beside the title.
     */
    private fun holdsChords(parts: List<String>, isTopLine: Boolean): Boolean = parts.size > 1 && (parts.count(::isOfChords) > 1 ||
        parts.drop(1).any { part -> (isOfChords(part) || ChordSheetSpellings.isRow(part)) && rowTokens(part).distinctBy { it.text }.size > 1 || !isTopLine && ChordSheetConverter.isChordRow(part) })

    /** Whether [part] is a row of chords, in small letters or in brackets (`[Am] [C]`) too. */
    private fun isOfChords(part: String) = part.startsWith('[') && part.endsWith(']') && ChordSheetConverter.isChordRow(part.replace("[", "").replace("]", "")) ||
        ChordSheetConverter.isChordRow(part) || rowTokens(part).all { rowChord(it.text.replaceFirstChar(Char::uppercaseChar)) }

    /**
     * A book's title [line], and as a line of its own what is printed far behind the title and is none of it: the song's
     * chords, its capo, a label with what it names (`Intro: C G`), or figures. What stands before the title, its number as a rule, stays with it.
     */
    fun titleAndTail(line: ChordSheet.Line): List<ChordSheet.Line> {
        val parts = parts(line, origin = 0).map { it.line.spans }
        val end = if (parts.size == 1) 1 else parts.indexOfLast { !isTail(clean(text(it))) } + 1
        return if (end == 0 || end == parts.size) listOf(line) else listOf(parts.take(end), parts.drop(end)).map { line.copy(spans = it.flatten()) }
    }

    /**
     * The words [line] opens with in one weight, with the number before them in any: a title as far as its credit, a psalm,
     * or a tune's name set in another weight behind it. All of the line where its weight never changes.
     */
    fun leadingWords(line: ChordSheet.Line): List<ChordSheet.Span> {
        val first = line.spans.indexOfFirst { it.text.any(Char::isLetter) }
        if (first < 0) return line.spans
        val end = (first + 1..line.spans.lastIndex).firstOrNull { line.spans[it].isBold != line.spans[first].isBold && line.spans[it].text.any(Char::isLetterOrDigit) }
        return line.spans.subList(0, end ?: line.spans.size)
    }

    /**
     * A book's title [line] as [titleAndTail] cuts it, its title cut once more behind [leadingWords] where the words after them,
     * all of them in the other weight, are its credit, its tune, or a psalm. The dash between the two, or the bracket opening
     * in their weight, goes with those. A letter whose font fails to say it is bold is no change of weight, as it stands
     * inside a word.
     */
    fun titleParts(line: ChordSheet.Line): List<PlacedLine> {
        val parts = titleAndTail(line)
        val title = parts.first()
        val lead = leadingWords(title)
        val isBold = lead.firstOrNull { span -> span.text.any(Char::isLetter) }?.isBold
        val end = lead.indexOfLast { it.text.isNotBlank() && it.isBold == isBold && it.text.trim() !in DASHES } + 1
        val words = title.spans.take(end)
        val rest = title.spans.drop(end)
        val credit = if (isBehind(words, rest)) listOf(PlacedLine(title.copy(spans = rest), origin = 0, isHeaderPart = true)) else emptyList()
        return listOf(PlacedLine(if (credit.isEmpty()) title else title.copy(spans = words), origin = 0)) + credit + parts.drop(1).map { PlacedLine(it, origin = 0) }
    }

    private fun isBehind(words: List<ChordSheet.Span>, rest: List<ChordSheet.Span>): Boolean {
        val last = words.lastOrNull() ?: return false
        val next = rest.firstOrNull { it.text.isNotBlank() } ?: return false
        val isApart = rest.first().text.firstOrNull()?.isWhitespace() == true || last.text.lastOrNull()?.isWhitespace() == true || maxOf(next.start - last.end, last.start - next.end) > last.size * WORD_GAP
        val isBold = words.firstOrNull { span -> span.text.any(Char::isLetter) }?.isBold ?: return false
        return isApart && rest.none { span -> span.isBold == isBold && span.text.any(Char::isLetterOrDigit) } && rest.sumOf { span -> span.text.count(Char::isLetter) } >= 2
    }

    private fun isTail(part: String) = part.none(Char::isLetter) || ':' in part || ChordSheetConverter.isSongPart(part) || ChordSheetSpellings.isRow(part)

    /** [line] cut at each gap of [GAP] ems, all but its first part flagged. */
    private fun parts(line: ChordSheet.Line, origin: Int): List<PlacedLine> {
        val parts = mutableListOf(mutableListOf<ChordSheet.Span>())
        var previous: ChordSheet.Span? = null
        for (span in line.spans.flatMap(::drawnParts)) {
            if (span.text.isBlank()) { parts.last() += span; continue }
            // A right-to-left line's parts come in reading order, each left of the one before.
            if (previous != null && maxOf(span.start - previous.end, previous.start - span.end) >= previous.size * GAP) parts += mutableListOf<ChordSheet.Span>()
            parts.last() += span
            previous = span
        }
        return parts.mapIndexed { index, spans -> PlacedLine(line.copy(spans = spans), origin, isHeaderPart = index > 0) }
    }

    /**
     * A span written in reading order over its glyphs ([ChordSheet.Span.pieces]), a right-to-left line, cut where its
     * glyphs leave a gap of [GAP] ems, each part in reading order: the gaps between its parts are in its pieces, not
     * between spans. Its glyphs read in an order that jumps across the line (a Latin word inside a Hebrew line), so a
     * gap is found among them by where they are drawn, and the span is cut only where every part's glyphs are read one
     * after another.
     */
    private fun drawnParts(span: ChordSheet.Span): List<ChordSheet.Span> {
        if (span.pieces.size < 2 || span.pieces.joinToString("") { it.text } != span.text) return listOf(span)
        val ink = span.pieces.filter { it.text.isNotBlank() }.sortedBy { it.start }
        val cuts = ink.zipWithNext().filter { (left, right) -> right.start - left.end >= span.size * GAP }.map { (_, right) -> right.start }
        if (cuts.isEmpty()) return listOf(span)
        // The cuts are in the order they are drawn in, so a piece's part is found among them without counting every one.
        val partOf = span.pieces.map { piece -> cuts.binarySearch { if (it <= piece.start) -1 else 1 }.let { -(it + 1) } }
        val parts = mutableListOf<MutableList<ChordSheet.Span>>()
        var current = -1
        span.pieces.forEachIndexed { index, piece ->
            // A space between two parts goes with neither, so a part ends at its last letter.
            if (piece.text.isBlank() && partOf.getOrNull(index + 1) != current) return@forEachIndexed
            if (partOf[index] != current) {
                if (parts.size > cuts.size) return listOf(span)
                current = partOf[index]
                parts += mutableListOf<ChordSheet.Span>()
            }
            parts.last() += piece
        }
        if (parts.size != cuts.size + 1) return listOf(span)
        return parts.map { pieces ->
            span.copy(text = pieces.joinToString("") { it.text }, start = pieces.minOf { it.start }, end = pieces.maxOf { it.end }, pieces = pieces)
        }
    }
}
