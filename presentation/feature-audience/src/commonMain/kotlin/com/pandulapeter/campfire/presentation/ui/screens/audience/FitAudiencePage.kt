/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import com.pandulapeter.campfire.presentation.ui.screens.audience.MeasuredPage.MeasuredLine
import com.pandulapeter.campfire.presentation.ui.songLayout.CONTINUATION_INDENT
import kotlin.math.max
import kotlin.math.min

/**
 * Lays [page] out in [width] x [height] pixels as large as it can be read well, in one column or several, or null where
 * there is no room for any text at all.
 *
 * The largest text that fits is not always the best: a page set larger by breaking half its lines, or by cutting a verse
 * between two columns, is harder to sing from than one a little smaller whose lines are the song's. So each arrangement
 * is rated by its size with something taken off for each of those, and the best rating wins; whatever happens, all of the
 * page is shown, however small, since what the performer has reached must be on the screen.
 *
 * @param largest The text size no page is set larger than, however little it holds.
 * @param previousSize The size the song's page before this one was set in, which is kept where it serves nearly as well:
 *   text that changes its size a little at each turn looks like a mistake.
 * @param breathe Called between the sizes tried, for whatever else the thread has to do. Inlined, so that it can suspend.
 */
internal inline fun fitAudiencePage(
    page: MeasuredPage,
    width: Float,
    height: Float,
    largest: Float,
    previousSize: Float? = null,
    breathe: () -> Unit = {},
): AudienceLayout? {
    var best: Arrangement? = null
    var size = largest
    while (size >= SMALLEST_SIZE && size > (best?.rating ?: 0f)) {
        arrange(page, size, width, height)?.let { arrangement -> if (arrangement.rating > (best?.rating ?: 0f)) best = arrangement }
        size *= SIZE_STEP
        breathe()
    }
    val found = best ?: return null
    val kept = previousSize?.takeIf { it in SMALLEST_SIZE..largest }?.let { arrange(page, it, width, height) }?.takeIf { it.rating >= found.rating * KEPT_SIZE_RATING }
    return layoutOf(page, kept ?: found)
}

/** One way to lay a page out: the units of it in each column, whose lines are broken at [lineLimit]. */
internal class Arrangement(
    val size: Float,
    val rating: Float,
    val lineLimit: Float,
    val columns: List<List<PageUnit>>,
)

/**
 * Lines of one section that are never parted by the end of a column, [first] to [last] of them, with its heading where
 * [startsSection]: the whole section, or where it is cut a line, or two at either end of it.
 */
internal class PageUnit(val section: Int, val first: Int, val last: Int, val startsSection: Boolean, val height: Float)

/** The best arrangement of [page] at [size], over every number of columns, or null where it does not fit. */
internal fun arrange(page: MeasuredPage, size: Float, width: Float, height: Float): Arrangement? {
    var best: Arrangement? = null
    val room = width / size
    val limit = height / size
    for (columnCount in 1..MAXIMUM_COLUMNS) {
        val evenWidth = (room - COLUMN_GAP * (columnCount - 1)) / columnCount
        if (evenWidth <= 0f) break
        // Unbroken lines in columns as wide as each needs first, since a page's long lines are often all in one of them.
        for (lineLimit in if (columnCount == 1) listOf(room) else listOf(room, evenWidth)) {
            val lineRows = page.sections.map { section -> section.lines.map { it.words.rowCount(lineLimit) ?: return@map null } }
            if (lineRows.any { null in it }) continue
            val lineCount = page.sections.sumOf { it.lines.size }
            val brokenLines = lineRows.sumOf { rows -> rows.count { it != 1 } }
            for (mayCut in listOf(false, true)) {
                val units = page.units(lineLimit, mayCut)
                val columns = units.inColumns(columnCount, limit) ?: continue
                val cuts = columns.count { !it.first().startsSection }
                val rating = size * (1f - min(MOST_BROKEN_LINES_COST, BROKEN_LINES_COST * brokenLines / max(1, lineCount))) * pow(CUT_RATING, cuts) * pow(COLUMN_RATING, columnCount - 1)
                if (rating <= (best?.rating ?: 0f)) continue
                val columnsWidth = columns.sumOf { column -> page.widthOf(column, lineLimit).toDouble() }.toFloat() + COLUMN_GAP * (columnCount - 1)
                if (columnsWidth <= room) best = Arrangement(size = size, rating = rating, lineLimit = lineLimit, columns = columns)
            }
        }
    }
    return best
}

private fun pow(base: Float, exponent: Int) = (1..exponent).fold(1f) { product, _ -> product * base }

private fun MeasuredPage.units(lineLimit: Float, mayCut: Boolean): List<PageUnit> = sections.flatMapIndexed { index, section ->
    val last = section.lines.lastIndex
    val firsts = if (mayCut && section.lines.size >= 2 * LINES_KEPT_TOGETHER) listOf(0) + (LINES_KEPT_TOGETHER..section.lines.size - LINES_KEPT_TOGETHER) else listOf(0)
    firsts.mapIndexed { position, first ->
        val end = firsts.getOrNull(position + 1)?.minus(1) ?: last
        val linesHeight = (first..end).sumOf { section.lines[it].heightIn(lineLimit).toDouble() }.toFloat()
        PageUnit(
            section = index,
            first = first,
            last = end,
            startsSection = first == 0,
            height = linesHeight + if (first == 0 && section.heading != null) section.heading.style.height else 0f,
        )
    }
}

private fun MeasuredLine.heightIn(limit: Float): Float = when (words.rowCount(limit)) {
    1 -> style.height + if (words.any { it.hasChord }) AudienceChordStyle.HEIGHT else 0f
    else -> rowsIn(limit).sumOf { (style.height + if (hasChordsIn(it)) AudienceChordStyle.HEIGHT else 0f).toDouble() }.toFloat()
}

/** Broken as evenly as it can be, or not at all where a word is too wide, which only a page that is not used has. */
private fun MeasuredLine.rowsIn(limit: Float) = words.balancedRows(limit) ?: listOf(words.indices)

private fun MeasuredLine.hasChordsIn(row: IntRange) = row.any { words[it].hasChord }

private fun MeasuredPage.widthOf(column: List<PageUnit>, lineLimit: Float): Float = column.maxOf { unit ->
    val section = sections[unit.section]
    val heading = section.heading?.takeIf { unit.startsSection }?.let { it.words.rowWidth(it.words.indices) } ?: 0f
    (unit.first..unit.last).fold(heading) { width, line ->
        section.lines[line].rowsIn(lineLimit).foldIndexed(width) { row, widest, words ->
            max(widest, section.lines[line].words.rowWidth(words) + if (row > 0) CONTINUATION_INDENT else 0f)
        }
    }
}

/**
 * These units in exactly [columnCount] columns no taller than [limit], as even as they come, or null where they need
 * more. Filled from the first, each as full as the evenest height allows, so a page never ends in a taller column than
 * it begins with but where a section would have to be cut for it.
 */
private fun List<PageUnit>.inColumns(columnCount: Int, limit: Float): List<List<PageUnit>>? {
    if (size < columnCount) return null
    var columns = filledTo(limit)?.takeIf { it.size <= columnCount } ?: return null
    var low = 0f
    var high = limit
    repeat(HEIGHT_SEARCH_STEPS) {
        val middle = (low + high) / 2
        val filled = filledTo(middle)?.takeIf { it.size <= columnCount }
        if (filled == null) {
            low = middle
        } else {
            columns = filled
            high = middle
        }
    }
    return columns.takeIf { it.size == columnCount }
}

private fun List<PageUnit>.filledTo(limit: Float): List<List<PageUnit>>? {
    val columns = mutableListOf<MutableList<PageUnit>>()
    var height = 0f
    forEach { unit ->
        if (unit.height > limit) return null
        val gap = if (unit.startsSection) SECTION_GAP else 0f
        if (columns.isEmpty() || height + gap + unit.height > limit) {
            columns += mutableListOf(unit)
            height = unit.height
        } else {
            columns.last() += unit
            height += gap + unit.height
        }
    }
    return columns
}

internal fun layoutOf(page: MeasuredPage, arrangement: Arrangement): AudienceLayout {
    var left = 0f
    var tallest = 0f
    val placed = arrangement.columns.map { units ->
        val rows = mutableListOf<AudienceLayout.Row>()
        var top = 0f
        units.forEachIndexed { index, unit ->
            val section = page.sections[unit.section]
            if (unit.startsSection && index > 0) top += SECTION_GAP
            section.heading?.takeIf { unit.startsSection }?.let { heading ->
                val words = heading.words.indices
                rows += AudienceLayout.Row(unit.section, line = null, words = words, left = 0f, top = top, width = heading.words.rowWidth(words), hasChords = false)
                top += heading.style.height
            }
            for (lineIndex in unit.first..unit.last) {
                val line = section.lines[lineIndex]
                line.rowsIn(arrangement.lineLimit).forEachIndexed { row, words ->
                    val hasChords = line.hasChordsIn(words)
                    rows += AudienceLayout.Row(
                        section = unit.section,
                        line = lineIndex,
                        words = words,
                        left = if (row > 0) CONTINUATION_INDENT else 0f,
                        top = top,
                        width = line.words.rowWidth(words),
                        hasChords = hasChords,
                    )
                    top += line.style.height + if (hasChords) AudienceChordStyle.HEIGHT else 0f
                }
            }
        }
        tallest = max(tallest, top)
        val width = page.widthOf(units, arrangement.lineLimit)
        AudienceLayout.Column(left = left, width = width, rows = rows).also { left += width + COLUMN_GAP }
    }
    return AudienceLayout(size = arrangement.size, width = left - COLUMN_GAP, height = tallest, columns = placed)
}

/** Wide enough that a line is never read on into the next column. */
private const val COLUMN_GAP = 1.6f
private const val SECTION_GAP = 0.75f
private const val MAXIMUM_COLUMNS = 4

/** The lines a section keeps together on either side of a cut, one alone being lost there. */
private const val LINES_KEPT_TOGETHER = 2

/**
 * How much smaller than it is a page is thought to be for each part of its lines that is broken, up to a point: a song
 * written in long paragraphs is still better broken than tiny.
 */
private const val BROKEN_LINES_COST = 0.6f
private const val MOST_BROKEN_LINES_COST = 0.35f
private const val CUT_RATING = 0.92f
private const val COLUMN_RATING = 0.96f

/** The part of the best rating that is good enough to keep the size of the page before. */
internal const val KEPT_SIZE_RATING = 0.88f
internal const val SIZE_STEP = 0.97f

/** In pixels, and too small to be read: a page this long in a window this small still shows where it is and that it turns. */
internal const val SMALLEST_SIZE = 0.5f
private const val HEIGHT_SEARCH_STEPS = 10
