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

import com.pandulapeter.campfire.chordpro.convert.PlacedLine.Companion.text

/**
 * The lines heading a page that are printed in parts, the way the ChordPro app sets each line of its header as a left,
 * a centre, and a right part (the title in the middle, the subtitle at the right margin). Only the lines above the
 * first chord row are read, and only a gap of [GAP] ems splits one: no line of text or of a song leaves one that wide.
 */
internal object ChordSheetHeaderParts {
    private const val GAP = 3.0
    private const val MAX_LINES = 5

    /** The page's lines, each header line printed in parts split into one line per part, all but the first flagged. */
    fun split(lines: List<ChordSheet.Line>): List<PlacedLine> {
        var read = 0
        var inHeader = true
        return lines.flatMapIndexed { origin, line ->
            val text = text(line.spans)
            if (text.isNotEmpty()) read++
            if (read > MAX_LINES || ChordSheetConverter.isChordRow(text)) inHeader = false
            if (!inHeader || line.spans.any { it.isMonospace }) listOf(PlacedLine(line, origin)) else parts(line, origin)
        }
    }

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
