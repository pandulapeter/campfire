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

import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * Which change of tempo or time signature ([SongRows.timingSections]) a song read in pages is played under while
 * [pieces] are on the screen: the one the first of their played lines ([SongPiece.playedLines]) is under, -1 being the
 * song's opening. A page is read from its top, so the click is right as the reader arrives and never ahead of the band; a
 * change further down the screen is theirs to pick with its line's button. Where nothing on the screen is played (a
 * picture, folded sections), the change the first piece is under; -1 where there are no pieces or no changes.
 */
internal fun timingIndexOf(pieces: List<SongPiece>, timingSections: List<Int>): Int {
    val first = pieces.filter { it.playedLines > 0 }.ifEmpty { pieces }.minOfOrNull { it.section } ?: return -1
    return timingIndexOfSection(first, timingSections)
}

/** The change of [timingSections] the section of index [section] is played under, -1 being the song's opening. */
internal fun timingIndexOfSection(section: Int, timingSections: List<Int>) = timingSections.indexOfLast { it <= section }

/**
 * [timingIndexOf] for a song in one column, which has no pages to say where the band is: the change in force at the line
 * being played ([ReadingWindow.readingLine]) with the song scrolled to [offset], so the click changes as the change's
 * line is played rather than once it leaves the top of the screen. A scroll at the end of the song, [maxValue], is under
 * its last change, since the reading line never comes to the last screen's lower lines; a song that fits the screen
 * scrolls nowhere and is read from its top, so it stays in its opening.
 */
internal fun timingIndexAtReadingLine(offset: Int, rows: SongRows, window: ReadingWindow, viewportHeight: Int, maxValue: Int): Int {
    if (rows.timingSections.isEmpty() || !rows.hasLines) return -1
    if (maxValue > 0 && offset >= maxValue - POSITION_TOLERANCE) return rows.timingSections.lastIndex
    val line = if (maxValue > 0) window.readingLine(offset, viewportHeight) else 0
    val chunk = rows.lineTops.indexOfLast { it <= line }.coerceAtLeast(0)
    return timingIndexOfSection(rows.lineSections[chunk], rows.timingSections)
}

/**
 * Where a fling of the song that set off from [start] and would come to rest at [target] stops instead, when the song
 * is read across the columns: at a scroll position that puts one of the [rows] right under the top of the viewport,
 * or at either end of the song.
 *
 * A row whose content is taller than the viewport cannot be read from its resting offset alone, so once the reader is
 * in it, anywhere from there down to where its content's bottom meets the bottom of what can be read of the viewport
 * ([window]) is left where the fling takes it. Snapping then only decides where the reader lands between that and the
 * next row, which is the stretch where the row below is already coming into view. A fling that comes into such a row
 * from another one still lands on its top, since that is where it is read from. Only the content counts, never the empty
 * space a row is followed by to keep the next one out of view: that is not something to read.
 */
internal fun snappedScrollTarget(
    start: Float,
    target: Float,
    rows: SongRows,
    viewportHeight: Int,
    window: ReadingWindow,
    maxValue: Int,
): Float {
    val rowOffsets = rows.restingOffsets.map { it.coerceIn(0, maxValue) }
    val points = (listOf(0, maxValue) + rowOffsets).distinct().sorted()
    val clampedTarget = target.coerceIn(0f, maxValue.toFloat())
    val next = points.indexOfFirst { it >= clampedTarget }
    if (next <= 0) return points.first().toFloat()
    val rowStart = points[next - 1].toFloat()
    val nextPoint = points[next].toFloat()
    // A stretch that starts at no row - the end of the song - is read as a whole.
    val bottom = rowOffsets.indexOf(points[next - 1]).takeIf { it >= 0 }?.let { rows.bottoms.getOrNull(it) } ?: points[next]
    val lastFree = window.scrollToEnd(bottom, viewportHeight).toFloat().coerceIn(rowStart, nextPoint)
    val isStartInRow = start >= rowStart - POSITION_TOLERANCE && start < nextPoint - POSITION_TOLERANCE
    return when {
        clampedTarget <= lastFree -> if (isStartInRow) clampedTarget else rowStart
        clampedTarget - lastFree < nextPoint - clampedTarget -> if (isStartInRow) lastFree else rowStart
        else -> nextPoint
    }
}

/**
 * Where a scroll put at [target] by something other than the reader - the song laid out anew under a window resized,
 * the reader brought back to their place in it - comes to rest when the song is read across the columns: where it is,
 * anywhere a fling ending there could have left it, and otherwise on the nearer end of the dead stretch it is in, so that
 * no divider is left showing with nothing to move it on. Where the song is not read in rows, wherever it was put.
 */
internal fun settledScrollTarget(target: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Int {
    if (rows.restingOffsets.isEmpty()) return target
    val position = target.toFloat()
    return snappedScrollTarget(start = position, target = position, rows = rows, viewportHeight = viewportHeight, window = window, maxValue = maxValue).roundToInt()
}

/**
 * Where a fling of the song that set off from [start] towards [target] may go: no further than a press of a step button
 * would take it from there ([nextStepTarget], [previousStepTarget]). A song not laid out yet has no steps, and one already
 * at the end it is flung towards has none left that way, so neither is held back.
 */
internal fun oneStepCappedTarget(start: Float, target: Float, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Float {
    val from = start.toInt()
    return when {
        target > start -> nextStepTarget(from, rows, viewportHeight, window, maxValue)?.let { minOf(target, it.toFloat()) } ?: target
        target < start -> previousStepTarget(from, rows, viewportHeight, window, maxValue)?.let { maxOf(target, it.toFloat()) } ?: target
        else -> target
    }
}

/**
 * How much of the viewport a step reads the song through: all of it but what the top edge fades out ([top]) and what
 * the system bars cover at its bottom ([bottom]). A step that goes on within what did not fit on the screen moves the
 * song by that much less [overlap], the last line or two read, which the eye finds its place again by. [end] is the
 * empty space the scroll holds after the last line, above what the system bars cover, which is nothing to read. [sides]
 * is the padding a strip scrolled sideways has at its two sides, inside its scroll, which no column is read through and
 * no step counts.
 */
internal data class ReadingWindow(val top: Int = 0, val bottom: Int = 0, val end: Int = 0, val overlap: Int = 0, val sides: Int = 0) {

    /** How much of the song can be read at once. */
    fun visibleHeight(viewportHeight: Int) = viewportHeight - top - bottom

    /** The scroll that has what ends at [contentBottom] end at the bottom of what can be read. */
    fun scrollToEnd(contentBottom: Int, viewportHeight: Int) = contentBottom - (viewportHeight - bottom)

    /**
     * How far a step within a stop moves the song: never less than half of what can be read at once, since at a large
     * text size on a small screen two lines of overlap would leave a page smaller than a line, and never more than what
     * leaves a chorded line (two lines of lyrics tall) of overlap wherever that half allows, or a wrapped line that a page
     * cuts across at the bottom would be cut across by the top edge's fade on the next.
     */
    fun pageHeight(viewportHeight: Int): Int {
        val visibleHeight = visibleHeight(viewportHeight)
        return (visibleHeight - overlap.coerceAtMost(visibleHeight / 2)).coerceAtLeast(visibleHeight / 2).coerceAtLeast(MIN_PAGE_HEIGHT)
    }

    /**
     * Where the line being played is with a song in one column scrolled to [scroll]: a third of the way down what can be
     * read at once, with what comes next under it. It is what a song scrolling by itself moves on, and what its click
     * follows.
     */
    fun readingLine(scroll: Int, viewportHeight: Int) = scroll + top + visibleHeight(viewportHeight) / READING_LINE_FRACTION

    /** The height of a line of lyrics, which [overlap] is two of: the least a press should move the song by. */
    val lineHeight get() = overlap / 2

    /**
     * This window for a strip scrolled sideways, which no edge fades, no bar covers, and no space follows: only the least
     * a press moves the strip by is left, which a column is always wider than, and the strip's [sides].
     */
    fun across(sides: Int) = ReadingWindow(overlap = overlap, sides = sides)

    /** This window less the room [rows] leave the step buttons under the song, which a strip's window, sideways, has none of. */
    fun above(rows: SongRows) = if (rows.isAcross || rows.roomUnder == 0) this else copy(bottom = bottom + rows.roomUnder)
}

/**
 * The scroll position the next button and Page Down move the song at [scroll] to, or null only where the whole of it has
 * been on screen: a song may be read with nothing but a pedal pressing those keys, so no line of it may be out of their
 * reach, whatever the size of the screen and of the text.
 *
 * That is the next stop ([nextStepOffset]) wherever all of the stop the reader is in is on screen. A row or a section
 * that is taller than what can be read at once - a long verse on a phone held sideways, or any section at a large
 * enough text size - is paged through first, [ReadingWindow.pageHeight] at a time - or less, to bring the start of a line to
 * the top ([SongRows.lineTops]) - and the next stop is only stepped to
 * once its content's end is in view: from the top of a row taller than the screen the next row's divider is further
 * than the screen, and stepping to it would skip the part of this row in between. Only the content of a row counts,
 * never the empty space it is followed by (see [SongRows.bottoms]); a section, which is followed by nothing but the
 * gap before the next one, is all in view once the next one's top is. The last stop is paged through to the end of
 * the song, which is also why there is always a step left while any of the song is below the screen.
 *
 * A press that would move the song by less than a line - stops that the end of the song has clamped to within a few
 * pixels of each other, a fling that came to rest just above one - goes on from where it would have stopped, step by
 * step, for as long as that stays within what can be read at once past the reader, so that the walk passes over no
 * line the reader has not had on screen. A step that is small for a reason - the end of a row's content just below -
 * is taken as it is. Null is only returned once all of the song's content is on screen, or once the scroll is at its end.
 */
internal fun nextStepTarget(scroll: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Int? {
    var target = nextStepTargetOnce(scroll, rows, viewportHeight, window, maxValue) ?: return null
    while (target - scroll < window.lineHeight) {
        val further = nextStepTargetOnce(target, rows, viewportHeight, window, maxValue)
            ?: return if (maxValue - window.end <= scroll + POSITION_TOLERANCE) null else target
        // Asked in derived state on the main thread, so the walk has to end whatever rows it is handed.
        if (further <= target || further > scroll + window.visibleHeight(viewportHeight)) break
        target = further
    }
    return target
}

/** One step of [nextStepTarget], however small. */
private fun nextStepTargetOnce(scroll: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Int? {
    if (rows.stepOffsets.isEmpty()) return null
    // A scroll at its end has nowhere to go, whatever the end of a row's content says: rows can run on past it where
    // they were laid out for another scroll, as a song turned by column is laid out down the screen for the frame its
    // sideways scroll waits for the layout to say it is no strip, and a step to where the scroll already is moves nothing.
    if (maxValue <= scroll + POSITION_TOLERANCE) return null
    // Near the end of the song the next stop is further than the scroll goes. What is read before it ends at the stop's own
    // place, not at the one the scroll can bring it to.
    val nextStop = nextStepOffset(scroll, rows.stepOffsets, maxValue = Int.MAX_VALUE)
    val next = nextStop?.coerceAtMost(maxValue)
    var limit = minOf(maxValue, next ?: Int.MAX_VALUE)
    // Where the last of the stop's content is at the bottom of what can be read, from which on there is nothing left to
    // page to. Past the last stop that is short of the end of the song by the space after it, so that a fling that
    // stopped a few pixels short has shown all there is and the next press goes on to the next song rather than
    // nudging this one; a page that reaches that space still goes on to the end, where the song always ends.
    var lastContent = if (nextStop != null) nextStop - window.visibleHeight(viewportHeight) else maxValue - window.end
    if (rows.isSteppedByRow) {
        val stop = stopAt(scroll, rows.stepOffsets)
        val bottom = if (stop >= 0) rows.bottoms.getOrNull(stop) else null
        if (bottom != null) {
            lastContent = window.scrollToEnd(bottom, viewportHeight)
            limit = minOf(limit, lastContent)
        }
    }
    if (lastContent <= scroll + POSITION_TOLERANCE) return next
    // The furthest start of a line that a page reaches, so that the page begins with a whole line rather than with the
    // bottom half of one. None within the page - a staff of tablature taller than it - and the page is taken as it is.
    val pageHeight = window.pageHeight(viewportHeight)
    var page = scroll + pageHeight
    var lineStart: Int? = null
    for (top in rows.lineTops) {
        val candidate = top - window.top
        if (candidate > scroll + pageHeight / 2 && candidate <= page && (lineStart == null || candidate > lineStart)) lineStart = candidate
    }
    page = lineStart ?: page
    return minOf(page, limit)
}

/**
 * The scroll position the previous button and Page Up move the song at [scroll] to, or null only at the very top of it:
 * [nextStepTarget] the other way. The stop the reader is in, or the one before it, is paged back through where it does
 * not fit the screen, so that stepping back from a row lands on the end of a tall row before it rather than on its
 * top, and a short row before it is stepped to whole, never to the empty space that follows it. A press that would move
 * the song by less than a line goes on the same way as there.
 */
internal fun previousStepTarget(scroll: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Int? {
    var target = previousStepTargetOnce(scroll, rows, viewportHeight, window, maxValue) ?: return null
    while (scroll - target < window.lineHeight) {
        // Only the very top of the song hands off backwards, so a step that finds nothing further keeps the one it has.
        val further = previousStepTargetOnce(target, rows, viewportHeight, window, maxValue) ?: break
        if (further < scroll - wholeStepBack(scroll, rows, viewportHeight, window)) break
        target = further
    }
    return target
}

/** One step of [previousStepTarget], however small. */
private fun previousStepTargetOnce(scroll: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow, maxValue: Int): Int? {
    if (rows.stepOffsets.isEmpty()) return null
    val previous = previousStepOffset(scroll, rows.stepOffsets, maxValue) ?: return null
    val pageHeight = window.pageHeight(viewportHeight)
    // Everything between the two is in view from the stop before.
    val wholeStep = wholeStepBack(scroll, rows, viewportHeight, window)
    if (scroll - previous <= wholeStep) return previous
    val furthest = scroll - minOf(pageHeight, wholeStep)
    // A page back begins with a whole line as well: the one nearest to a page above, but never further than that.
    var lineStart: Int? = null
    for (top in rows.lineTops) {
        val candidate = top - window.top
        if (candidate >= furthest && candidate < scroll - pageHeight / 2 && (lineStart == null || candidate < lineStart)) lineStart = candidate
    }
    var target = maxOf(lineStart ?: furthest, previous)
    if (rows.isSteppedByRow) {
        val stop = stopAt(target, rows.stepOffsets)
        val bottom = if (stop >= 0) rows.bottoms.getOrNull(stop) else null
        if (bottom != null) target = minOf(target, maxOf(previous, window.scrollToEnd(bottom, viewportHeight)))
    }
    return target.coerceIn(0, maxValue)
}

/**
 * How far back from [scroll] a step may go with every line between the two whole on one of them. Resting on a stop, the
 * top edge fades nothing of the song, but inside one it fades part of it, and a line it cuts across is read whole only
 * from a view that reaches past it: by as much as a page does, or by less where the line, a system of tablature, goes on for
 * longer than a page overlaps. The end of the song is inside one where it is short of the
 * last stops, whose tops are then further down the screen.
 */
private fun wholeStepBack(scroll: Int, rows: SongRows, viewportHeight: Int, window: ReadingWindow): Int {
    val isOnStop = rows.stepOffsets.any { abs(it.coerceAtLeast(0) - scroll) <= POSITION_TOLERANCE }
    if (isOnStop) return window.visibleHeight(viewportHeight)
    val readingTop = scroll + window.top
    val cutLineEnd = if (rows.hasLines) rows.lineTops.indices
        .firstOrNull { rows.lineTops[it] < readingTop && rows.lineBottoms[it] > readingTop && rows.lineBottoms[it] - rows.lineTops[it] <= window.visibleHeight(viewportHeight) }
        ?.let(rows.lineBottoms::get) else null
    val pageHeight = window.pageHeight(viewportHeight)
    return cutLineEnd?.let { minOf(pageHeight, scroll - window.scrollToEnd(it, viewportHeight)) } ?: pageHeight
}

/** Whether [offset] is where a stop of [rows] is rested on, the top of the song counting as one. */
internal fun isStepStop(offset: Int, rows: SongRows, maxValue: Int) = offset == 0 || rows.stepOffsets.any { it.coerceIn(0, maxValue) == offset }

/**
 * The index of the stop the reader at [scroll] is past among [stepOffsets]: the lowest one above it, which in columns
 * read top to bottom need not be the last one listed. -1 above all of them.
 */
internal fun stopAt(scroll: Int, stepOffsets: List<Int>): Int {
    var stop = -1
    stepOffsets.forEachIndexed { index, offset ->
        if (offset <= scroll + POSITION_TOLERANCE && (stop < 0 || offset > stepOffsets[stop])) stop = index
    }
    return stop
}

/**
 * The scroll position that puts the stop after the one at [scroll] - a row, or a section of a single column - under the
 * top of the viewport, or null where there is none left to step to: the last one is on screen, or the song cannot be
 * scrolled far enough for another one.
 */
internal fun nextStepOffset(scroll: Int, stepOffsets: List<Int>, maxValue: Int): Int? {
    // Queried on every scroll update. Sections in different columns need not arrive in vertical order, but finding
    // the nearest stop needs neither a sorted copy nor a list of clamped offsets.
    var next: Int? = null
    for (offset in stepOffsets) {
        val candidate = offset.coerceIn(0, maxValue)
        if (candidate > scroll + POSITION_TOLERANCE && (next == null || candidate < next)) next = candidate
    }
    return next
}

/**
 * The scroll position that puts the stop the one at [scroll] comes after under the top of the viewport - or the stop at
 * [scroll] itself, where the reader is past its top - and null only at the very top of the song, which is always one.
 */
internal fun previousStepOffset(scroll: Int, stepOffsets: List<Int>, maxValue: Int): Int? {
    var previous: Int? = if (scroll > POSITION_TOLERANCE) 0 else null
    for (offset in stepOffsets) {
        val candidate = offset.coerceIn(0, maxValue)
        if (candidate < scroll - POSITION_TOLERANCE && (previous == null || candidate > previous)) previous = candidate
    }
    return previous
}

/**
 * The stops of [rows] a song that scrolls no further than [maxValue] can be brought to, ascending and each once: a stop
 * too close to the end of the song to reach the top of the screen is rested on where the song ends, together with any
 * other that is, since that is where the steps take the reader to both. Of a run of stops each closer than [minGap] to
 * the one before, only the last is kept, since a press walks through the others (see [nextStepTarget]). What the
 * progress indicator counts, so a song that does not scroll at all has one.
 */
internal fun reachableStops(rows: SongRows, maxValue: Int, minGap: Int = 0): List<Int> {
    val stops = rows.stepOffsets.map { it.coerceIn(0, maxValue) }.distinct().sorted()
    if (minGap <= 0) return stops
    val kept = mutableListOf<Int>()
    stops.forEachIndexed { index, stop ->
        if (index > 0 && stop - stops[index - 1] < minGap) kept[kept.lastIndex] = stop else kept += stop
    }
    return kept
}

/**
 * Where the reader at [scroll] is among [stops] (see [reachableStops]), in stops: the index of one where the song rests on
 * it, and in between two by how far it has scrolled from the one to the other. The first stop is at the top of the song,
 * so nothing is above it.
 */
internal fun stopProgress(scroll: Int, stops: List<Int>): Float {
    if (stops.isEmpty() || scroll <= stops.first()) return 0f
    for (i in 1 until stops.size) {
        val start = stops[i - 1]
        val end = stops[i]
        if (scroll < end) return i - 1 + (scroll - start).toFloat() / (end - start)
    }
    return stops.lastIndex.toFloat()
}

/** How far apart two scroll positions may be and still count as one, since an animated scroll ends on a rounded pixel. */
internal const val POSITION_TOLERANCE = 1f
private const val READING_LINE_FRACTION = 3

/** The least a page step moves the song by, so that a viewport with no room left to read in still gets somewhere. */
private const val MIN_PAGE_HEIGHT = 8
