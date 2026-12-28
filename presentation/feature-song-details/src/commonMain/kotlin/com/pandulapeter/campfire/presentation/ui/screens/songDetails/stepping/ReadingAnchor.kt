/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import com.pandulapeter.campfire.presentation.ui.songView.SongRows

/**
 * Where the reader is in a song, in terms that outlive a new layout of it: the [line] they are at, which is the first one of
 * the stop they rest on - a row, or a section where the song is not stepped through by rows - or, inside a stop that is
 * taller than the screen, the one being read. Where the new layout has nothing of its section, the stop stands in for it, named
 * by the section it starts with ([section], null above the first one), and how far past it they are ([offset]).
 *
 * Sections are counted from the song's own first one ([SongRows.offeredSectionCount]), so the card above them is before it,
 * and its coming or going moves no reader; [wasOffered] says whether that card was there, which a reader at the song's top is
 * shown only as it arrives.
 */
internal data class ReadingAnchor(val section: Int?, val offset: Int, val line: LineAnchor? = null, val wasOffered: Boolean = false)

/**
 * The piece of the song the reader is at (see [SongRows.pieces]), named by its [section] and the first [item] of it the piece
 * holds - both the same in every layout, whichever page or column holds the piece - with how far below its top the
 * reading position is ([offset], negative above it) and how tall it was then ([height]), so that the place inside a line that
 * has wrapped differently is kept as a proportion: the number of pixels is a different line at every text size.
 */
internal data class LineAnchor(val section: Int, val item: Int, val offset: Int, val height: Int)

/**
 * Where the reader is at [scroll] among the stops of [rows]: past the lowest one above it, which in columns read top to
 * bottom need not be the last one listed, and at the line that reading starts at, under what the top edge fades out: up to
 * [readingTop] of the viewport, and no more than is scrolled past the row's own top. A reader resting on the stop itself is
 * at its first line. Null before the song has been laid out.
 */
internal fun readingAnchorOf(scroll: Int, rows: SongRows, readingTop: Int = 0): ReadingAnchor? {
    if (rows.stepOffsets.isEmpty() || rows.stepSections.size != rows.stepOffsets.size) return null
    val stop = stopAt(scroll, rows.stepOffsets)
    if (stop < 0) return ReadingAnchor(section = null, offset = scroll)
    val offered = rows.offeredSectionCount
    val offset = scroll - rows.stepOffsets[stop]
    val isAtStop = offset <= POSITION_TOLERANCE
    val position = scroll + minOf(readingTop, rows.scrolledIntoRow(scroll))
    val pieces = piecesOf(stop, rows)
    // The last one starting above the position, or the first one in the gap over it.
    val line = if (isAtStop) pieces.firstOrNull() else pieces.filter { it.start <= position }.maxByOrNull { it.start } ?: pieces.firstOrNull()
    return ReadingAnchor(
        section = rows.stepSections[stop] - offered,
        offset = offset.coerceAtLeast(0),
        line = line?.let {
            LineAnchor(
                section = it.section - offered,
                item = it.items.first,
                offset = if (isAtStop) 0 else position - it.start,
                height = it.end - it.start,
            )
        },
        wasOffered = offered > 0,
    )
}

/**
 * The scroll position that puts the reader back where [anchor] says they were among [rows] laid out anew: on the same
 * line under the top edge's fade, as far into it as they were in proportion to its height, the first line of a stop being read
 * from the stop itself, but never so far into a row that its content ends above the bottom of what can be read. Where the line
 * is no longer a piece of its own, its section folded since, at the piece of the section that comes before it; without any,
 * past the stop that now holds the section theirs started with, as far as they were past theirs; and above the first stop no
 * further down than it. Null before the song has been laid out.
 */
internal fun anchoredScrollOffset(anchor: ReadingAnchor, rows: SongRows, viewportHeight: Int, maxValue: Int, window: ReadingWindow): Int? {
    if (rows.stepOffsets.isEmpty() || rows.stepSections.size != rows.stepOffsets.size) return null
    if (anchor.section == null) return anchor.offset.coerceIn(0, rows.stepOffsets.min().coerceAtLeast(0)).coerceIn(0, maxValue)
    // A reader resting on the song's first section is at its top, where a card that arrives above it is shown.
    val isAtSongTop = !anchor.wasOffered && anchor.section == 0 && anchor.offset <= POSITION_TOLERANCE && (anchor.line == null || anchor.line.item == 0)
    if (isAtSongTop) return rows.stepOffsets[stopHolding(0, rows)].coerceIn(0, maxValue)
    val offered = rows.offeredSectionCount
    val section = anchor.section + offered
    // The reader was on the card, which this layout has none of: the song's top is what took its place.
    if (section < 0) return rows.stepOffsets[stopHolding(0, rows)].coerceIn(0, maxValue)
    val line = anchor.line
    val piece = line?.let { rows.pieces.lastOrNull { piece -> piece.section == it.section + offered && piece.items.first <= it.item } }
    if (line == null || piece == null) {
        // Songs not read in rows have a stop at every section, and in columns side by side another's can be the lower one.
        val stop = stopHolding(section, rows)
        return (rows.stepOffsets[stop] + anchor.offset).coerceAtMost(lastFreeOffset(stop, rows, viewportHeight, window)).coerceIn(0, maxValue)
    }
    // A reader resting on a stop is at the start of its line, and so is one whose line this layout has no piece for.
    val isAtLineStart = anchor.offset <= POSITION_TOLERANCE || line.item != piece.items.first
    val offset = if (isAtLineStart) 0 else line.offset
    val stop = stopAt(piece.start, rows.stepOffsets).coerceAtLeast(0)
    if (isAtLineStart && piece == piecesOf(stop, rows).firstOrNull()) return rows.stepOffsets[stop].coerceIn(0, maxValue)
    val height = piece.end - piece.start
    // Rounded down, towards what has been read. A reader in the gap before or after the line keeps their distance from it in
    // pixels, since a gap does not grow with the text.
    val position = piece.start + when {
        offset <= 0 -> offset
        offset >= line.height -> height + (offset - line.height)
        else -> (offset.toLong() * height / line.height).toInt()
    }
    // The scroll that has reading start there: near the top of a row the fade is only as long as the row is scrolled past it.
    val rowTop = piece.start - rows.scrolledIntoRow(piece.start)
    val target = rowTop + maxOf(position - rowTop - window.top, (position - rowTop) / 2)
    return target.coerceAtMost(lastFreeOffset(stop, rows, viewportHeight, window)).coerceIn(0, maxValue)
}

/**
 * The pieces of the song read from the [stop] of [rows], in the song's order: all of its row, or its section where the song is
 * not stepped through by rows.
 */
private fun piecesOf(stop: Int, rows: SongRows) = if (rows.isSteppedByRow) {
    rows.pieces.filter { stopAt(it.start, rows.stepOffsets) == stop }
} else {
    rows.pieces.filter { it.section == rows.stepSections[stop] }
}

/** The index of the stop of [rows] that holds [section]: the one starting with the latest section not after it. */
private fun stopHolding(section: Int, rows: SongRows): Int {
    var stop = 0
    rows.stepSections.forEachIndexed { index, stopSection ->
        if (stopSection <= section && stopSection > rows.stepSections[stop]) stop = index
    }
    return stop
}

/** The furthest a reader in the [stop] of [rows] may be scrolled, which in a row is where its content ends at the bottom of what can be read. */
private fun lastFreeOffset(stop: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow): Int {
    val bottom = if (rows.isSteppedByRow) rows.bottoms.getOrNull(stop) else null
    return bottom?.let { window.scrollToEnd(it, viewportHeight).coerceAtLeast(rows.stepOffsets[stop]) } ?: Int.MAX_VALUE
}
