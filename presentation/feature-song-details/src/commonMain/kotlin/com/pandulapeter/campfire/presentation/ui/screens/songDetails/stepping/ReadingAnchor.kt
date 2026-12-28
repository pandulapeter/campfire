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
 * Where the reader is in a song, in terms that outlive a new layout of it: the stop they are past - a row, or a section
 * where the song is not stepped through by rows - named by the section it starts with ([section], null above the first
 * one), and how far past it they are ([offset]). Sections are counted from the song's own first one
 * ([SongRows.offeredSectionCount]), so the card above them is before it, and its coming or going moves no reader;
 * [wasOffered] says whether that card was there, which a reader at the song's top is shown only as it arrives. A section
 * cut over several stops starts more than one of them, so one that goes on with it is also named by the first [item] of the
 * section it shows.
 *
 * Inside a stop that is taller than the screen that offset is a number of pixels, which is a different line at every
 * text size, so there the reader is also anchored by the [line] they are reading, and the stop only stands in for it
 * where the new layout has no such line.
 */
internal data class ReadingAnchor(val section: Int?, val offset: Int, val line: LineAnchor? = null, val wasOffered: Boolean = false, val item: Int? = null)

/**
 * The piece of a single column the reader is at (see [SongRows.lineTops]), named by its [section] and its [index] among
 * that section's pieces - both the same in every layout, since a section a single column holds is composed one chunk
 * per line whatever the width and the text size - with how far below its top the reading position is ([offset]) and
 * how tall it was then ([height]), so that the place inside a line that has wrapped differently is kept as a proportion.
 */
internal data class LineAnchor(val section: Int, val index: Int, val offset: Int, val height: Int)

/**
 * Where the reader is at [scroll] among the stops of [rows]: past the lowest one above it, which in columns read top to
 * bottom need not be the last one listed, and at the line that is under [readingTop], where reading starts below the
 * top of the viewport. A reader resting on the stop itself is anchored by the stop alone, so that they are put back on
 * it exactly. Null before the song has been laid out.
 */
internal fun readingAnchorOf(scroll: Int, rows: SongRows, readingTop: Int = 0): ReadingAnchor? {
    if (rows.stepOffsets.isEmpty() || rows.stepSections.size != rows.stepOffsets.size) return null
    val stop = stopAt(scroll, rows.stepOffsets)
    if (stop < 0) return ReadingAnchor(section = null, offset = scroll)
    val stopSection = rows.stepSections[stop]
    val offered = rows.offeredSectionCount
    val offset = scroll - rows.stepOffsets[stop]
    val anchor = ReadingAnchor(section = stopSection - offered, offset = offset.coerceAtLeast(0), wasOffered = offered > 0, item = continuedItemAt(stop, rows))
    if (offset <= POSITION_TOLERANCE || !rows.hasLines) return anchor
    // The rows before the stop hold only earlier sections, so a stop with no line of its own - a row of several
    // columns - finds none here and is anchored as before.
    val at = scroll + readingTop
    var line = -1
    rows.lineTops.forEachIndexed { index, top ->
        if (rows.lineSections[index] >= stopSection && top <= at) line = index
    }
    if (line < 0) return anchor
    val lineSection = rows.lineSections[line]
    return anchor.copy(
        line = LineAnchor(
            section = lineSection - offered,
            index = (0 until line).count { rows.lineSections[it] == lineSection },
            offset = at - rows.lineTops[line],
            height = rows.lineBottoms[line] - rows.lineTops[line],
        ),
    )
}

/**
 * The scroll position that puts the reader back where [anchor] says they were among [rows] laid out anew: on the same
 * line under [readingTop], as far into it as they were in proportion to its height, where the new layout still pages
 * through that line in a single column; otherwise past the stop that now holds the section theirs started with, as far
 * as they were past theirs. Never so far into a row that its content ends above the bottom of the viewport, and above
 * the first stop no further down than it. Null before the song has been laid out.
 */
internal fun anchoredScrollOffset(anchor: ReadingAnchor, rows: SongRows, viewportHeight: Int, maxValue: Int, readingTop: Int = 0): Int? {
    if (rows.stepOffsets.isEmpty() || rows.stepSections.size != rows.stepOffsets.size) return null
    val offered = rows.offeredSectionCount
    val line = anchor.line?.let { it.copy(section = it.section + offered) }
    // A reader resting on the song's first section is at its top, where a card that arrives above it is shown.
    val isAtSongTop = !anchor.wasOffered && anchor.section == 0 && anchor.offset <= POSITION_TOLERANCE && line == null && anchor.item == null
    val section = (anchor.section ?: return anchor.offset.coerceIn(0, rows.stepOffsets.min().coerceAtLeast(0)).coerceIn(0, maxValue)) +
        if (isAtSongTop) 0 else offered
    // The reader was on the card, which this layout has none of: the song's top is what took its place.
    if (section < 0) return rows.stepOffsets[stopHolding(0, rows)].coerceIn(0, maxValue)
    val lineIndex = if (line != null && rows.hasLines) {
        // A section folded since lists one piece where it listed many, and one now in a row of several lists none.
        var seen = 0
        rows.lineSections.indices.firstOrNull { index -> rows.lineSections[index] == line.section && seen++ == line.index }
    } else {
        null
    }
    if (line == null || lineIndex == null) {
        // Songs not read in rows have a stop at every section, and in columns side by side another's can be the lower one.
        val stop = (if (rows.isSteppedByRow) stopShowing(section, anchor.item ?: 0, rows) else null) ?: stopHolding(section, rows)
        return (rows.stepOffsets[stop] + anchor.offset).coerceAtMost(lastFreeOffset(stop, rows, viewportHeight)).coerceIn(0, maxValue)
    }
    val top = rows.lineTops[lineIndex]
    val height = rows.lineBottoms[lineIndex] - rows.lineTops[lineIndex]
    // Rounded down, towards what has been read. A reader in the gap after the line keeps their distance from it in
    // pixels, since a gap does not grow with the text.
    val mapped = when {
        line.offset >= line.height -> height + (line.offset - line.height)
        else -> (line.offset.toLong() * height / line.height).toInt()
    }
    // The line may now be in a row that starts with another section, or on a later page of its own.
    val stop = stopAt(top, rows.stepOffsets).coerceAtLeast(0)
    return (top + mapped - readingTop).coerceAtMost(lastFreeOffset(stop, rows, viewportHeight)).coerceIn(0, maxValue)
}

/** The first item of its section that the [stop] of [rows] shows where it goes on with one an earlier stop started, null on any other. */
private fun continuedItemAt(stop: Int, rows: SongRows): Int? {
    val section = rows.stepSections[stop]
    val top = rows.stepOffsets[stop]
    return rows.pieces.filter { it.section == section && it.start >= top }.minOfOrNull { it.items.first }?.takeIf { it > 0 }
}

/** The index of the stop of [rows] that shows the [item] of [section], null where the section is not among their pieces. */
private fun stopShowing(section: Int, item: Int, rows: SongRows): Int? {
    val piece = rows.pieces.filter { it.section == section && it.items.first <= item }.maxByOrNull { it.items.first } ?: return null
    return stopAt(piece.start, rows.stepOffsets).takeIf { it >= 0 }
}

/** The index of the stop of [rows] that holds [section]: the one starting with the latest section not after it. */
private fun stopHolding(section: Int, rows: SongRows): Int {
    var stop = 0
    rows.stepSections.forEachIndexed { index, stopSection ->
        if (stopSection <= section && stopSection > rows.stepSections[stop]) stop = index
    }
    return stop
}

/** The furthest a reader in the [stop] of [rows] may be scrolled, which in a row is where its content meets the bottom of the viewport. */
private fun lastFreeOffset(stop: Int, rows: SongRows, viewportHeight: Int): Int {
    val stepOffset = rows.stepOffsets[stop]
    val bottom = if (rows.isSteppedByRow) rows.bottoms.getOrNull(stop) else null
    return bottom?.let { it - viewportHeight }?.coerceAtLeast(stepOffset) ?: Int.MAX_VALUE
}
