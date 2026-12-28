/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.writtenLinesOf
import kotlin.math.abs
import kotlin.math.roundToInt

/** The strokes of the section being composed, null where none goes down over several lines and nobody draws on it. */
internal val LocalSectionStrokes = staticCompositionLocalOf<SectionStrokes?> { null }

/** The line of lyrics that is the [item]-th of the section of [strokes]. */
internal data class DrawnLine(val strokes: SectionStrokes, val item: Int) {

    /** The written line of the song's text it is, null where nobody draws on it. */
    val writtenLine get() = strokes.writtenLineOf(item)
}

/** A line of lyrics that is the [item]-th of its section, and the [blankLines] between it and the next one the same stroke is over. */
internal class CoveredLine(val item: Int, val blankLines: Int)

/** The stroke [mark] going down over [lines], from the one it hangs from. */
internal class TallStroke(val mark: LyricMark, val lines: List<CoveredLine>) {

    /** How far above what it is counted from on the first line it starts, and how far below that on the last it ends, in the path's unit. */
    val rise by lazy(LazyThreadSafetyMode.NONE) { -heights.min().coerceAtMost(0) }
    val drop by lazy(LazyThreadSafetyMode.NONE) { (heights.max() - (mark.fall?.distance ?: 0)).coerceAtLeast(0) }

    private val heights get() = mark.path.filterIndexed { index, _ -> index % 2 == 1 }
}

/**
 * The strokes of [section] that go down over several of its lines ([LyricMark.fall]), the ones [drawing] has while it is drawn on. Every
 * line draws the part level with it, for which it is told here how the others are laid out: a line drawing it all would
 * not be drawn again as another one moves, and could reach no other column. Read only by a drawing or a gesture.
 */
@Stable
internal class SectionStrokes(private val section: RenderSection.Lines, private val drawing: SongDrawing?, private val blankLineHeight: Int) {

    private val writtenLines by lazy(LazyThreadSafetyMode.NONE) { drawing?.writtenLinesOf(section).orEmpty() }
    private val lines = mutableStateMapOf<Int, MarkedLine>()

    /** By each line they are over. */
    private val strokes: Map<Int, List<TallStroke>> by derivedStateOf {
        val byItem = HashMap<Int, MutableList<TallStroke>>()
        section.sectionItems.forEachIndexed { item, sectionItem ->
            val marks = if (drawing == null) sectionItem.lyrics?.marks.orEmpty() else writtenLines[item]?.let(drawing::marksOn).orEmpty()
            marks.forEach { mark ->
                val covered = coveredBy(item, mark.fall ?: return@forEach)
                if (covered.size > 1) TallStroke(mark, covered).let { stroke -> covered.forEach { byItem.getOrPut(it.item) { mutableListOf() }.add(stroke) } }
            }
        }
        byItem
    }

    fun add(item: Int, line: MarkedLine) {
        lines[item] = line
    }

    fun remove(item: Int, line: MarkedLine) {
        if (lines[item] === line) lines.remove(item)
    }

    fun writtenLineOf(item: Int): Int? = writtenLines[item]

    /** Whether any stroke going down over several lines is over the [item]-th. */
    fun isCrossed(item: Int) = item in strokes

    /** [mark], hanging from the [item]-th line, as it goes down over others; null where there are none to stretch it to. */
    fun strokeOf(mark: LyricMark, item: Int): TallStroke? = strokes[item]?.firstOrNull { it.mark == mark && it.lines.first().item == item }

    /** The strokes hanging from lines above the [item]-th that go on over it. */
    fun passing(item: Int): List<TallStroke> = strokes[item]?.filter { it.lines.first().item != item }.orEmpty()

    /** Whether the part of [stroke] level with the [item]-th line may come within [reach] of the height [y] on it, told without working out where it is. */
    fun isNear(stroke: TallStroke, item: Int, y: Float, reach: Float): Boolean {
        val line = lines[item] ?: return false
        val covered = stroke.lines.first { it.item == item }
        val unit = line.fontSize / PATH_UNITS_PER_EM
        val top = if (covered === stroke.lines.first()) (line.firstBaselineOf(stroke.mark) ?: return false) - stroke.rise * unit else 0f
        val bottom = if (covered === stroke.lines.last()) {
            ((stroke.mark.fall?.position?.let(line::baselineAt) ?: line.lastBaseline) ?: return false) + stroke.drop * unit
        } else {
            ((line.size ?: return false).height + covered.blankLines * blankLineHeight).toFloat()
        }
        return y in top - reach..bottom + reach
    }

    /** The part of [stroke] level with the [item]-th line, null before all of its lines are laid out. */
    fun pieceOf(stroke: TallStroke, item: Int): StrokePiece? {
        val mark = stroke.mark
        val first = lines[stroke.lines.first().item] ?: return null
        val last = lines[stroke.lines.last().item] ?: return null
        val end = mark.fall?.position
        val stacked = stroke.lines.map { covered ->
            val size = lines[covered.item]?.size ?: return null
            StackedLine(height = (size.height + covered.blankLines * blankLineHeight).toFloat(), width = size.width.toFloat())
        }
        val stack = StrokeStack(
            lines = stacked,
            firstBaseline = first.firstBaselineOf(mark) ?: return null,
            lastBaseline = stacked.heightAbove(stacked.lastIndex) + ((if (end == null) last.lastBaseline else last.baselineAt(end)) ?: return null),
        )
        return mark.sliceOn(
            stack = stack,
            index = stroke.lines.indexOfFirst { it.item == item },
            start = first.startOf(mark.position) ?: return null,
            fontSize = first.fontSize,
            isRightToLeft = first.isReadLeftwards,
        )
    }

    /**
     * The stroke through [points] of the [item]-th line's coordinates as one going down over several lines, and the written line
     * it stands above; null where it is to keep its height. It hangs from the first with words of the lines it is over, which
     * lyrics alone leave on the page, and goes down as far as nothing else stands between them in the column it is drawn in.
     *
     * Around words of the first and the last one, it holds on to the rows they are in. Any other, a bracket beside a verse, has
     * to be level with three whole lines: beside two, a letter written by hand looks the same, and has to stay as high as
     * the others of its word.
     */
    fun markOf(points: List<Offset>, item: Int, tool: LyricMark.Tool, color: LyricMark.Color): Pair<Int, LyricMark>? {
        val line = lines[item]?.takeIf { it.bounds != null } ?: return null
        // As wide as it is drawn: a highlighter runs along the middle of the words of its first and last line.
        val bounds = boundsOf(points).inflate(line.fontSize * tool.widthInEm / 2)
        if (line.rowsWithin(bounds).isEmpty()) return null
        val hasWords = { it: Held -> !section.sectionItems[it.item].lyrics?.text.isNullOrBlank() }
        val held = (heldBeside(item, line, bounds, step = -1).asReversed() + Held(item, line, 0f) + heldBeside(item, line, bounds, step = 1))
            .let { held -> held.drop(held.indexOfFirst(hasWords).coerceAtLeast(0)) }
        val firstRow = held.first().run { this.line.rowsAround(bounds.translate(0f, -top)) }.firstOrNull()
        val lastRow = held.last().run { this.line.rowsAround(bounds.translate(0f, -top)) }.lastOrNull()
        val isAroundWords = firstRow != null && lastRow != null
        val isWhole = { it: Held -> it.line.isWithin(bounds.translate(0f, -it.top)) }
        val covered = if (isAroundWords) held else held.dropWhile { !isWhole(it) || !hasWords(it) }.dropLastWhile { !isWhole(it) }
        if (covered.size < if (isAroundWords) 2 else 3) return null
        val first = covered.first()
        val last = covered.last()
        // A row found is one of the first line held, which a bracket beside a verse may not start at.
        val position = first.line.characterNear(bounds.center.x, firstRow?.takeIf { isAroundWords } ?: 0) ?: return null
        val end = if (isAroundWords) last.line.characterNear(bounds.center.x, lastRow) else null
        val firstBaseline = (if (end == null) first.line.firstBaseline else first.line.baselineAt(position)) ?: return null
        val lastBaseline = (if (end == null) last.line.lastBaseline else last.line.baselineAt(end)) ?: return null
        val writtenLine = writtenLines[first.item] ?: return null
        val lineCount = drawing?.linesBetween(writtenLine, writtenLines[last.item] ?: return null) ?: return null
        val distance = ((last.top + lastBaseline - first.top - firstBaseline) / line.fontSize * PATH_UNITS_PER_EM).roundToInt()
        if (lineCount > LyricMark.MAX_FALL_LINES || distance <= 0) return null
        val anchor = Offset(first.line.startOf(position) ?: return null, first.top + firstBaseline)
        return writtenLine to LyricMark(
            tool = tool,
            color = color,
            position = position,
            path = line.pathOf(points, anchor),
            fall = LyricMark.Fall(lines = lineCount, distance = distance, position = end),
        )
    }

    private class Held(val item: Int, val line: MarkedLine, val top: Float)

    /** The lines one after the other from [nearest], the [item]-th, on that [bounds] is level with, each with how far below its top theirs is. */
    private fun heldBeside(item: Int, nearest: MarkedLine, bounds: Rect, step: Int): List<Held> = buildList {
        var at = Held(item, nearest, 0f)
        while (true) {
            val (nextItem, blankLines) = nextLine(at.item, step) ?: return@buildList
            val next = lines[nextItem] ?: return@buildList
            val upper = if (step > 0) at.line else next
            val top = at.top + step * ((upper.bounds ?: return@buildList).height + blankLines * blankLineHeight)
            // Where another column, a page, or a card's edge parts them, the page does not show what the stack would.
            val shown = nearest.coordinates?.localPositionOf(next.coordinates?.takeIf { it.isAttached } ?: return@buildList, Offset.Zero) ?: return@buildList
            if (abs(shown.x) > PLACED_APART || abs(shown.y - top) > PLACED_APART || next.rowsWithin(bounds.translate(0f, -top)).isEmpty()) return@buildList
            at = Held(nextItem, next, top)
            add(at)
        }
    }

    /** The lines [fall] goes down over from the [item]-th, as far as nothing but blank lines stands between them. */
    private fun coveredBy(item: Int, fall: LyricMark.Fall): List<CoveredLine> {
        val lastWritten = if (drawing == null) null else drawing.lineBelow(writtenLines[item] ?: return emptyList(), fall.lines)
        return buildList {
            var at = item
            while (true) {
                val next = nextLine(at, step = 1)?.takeIf { (nextItem, _) -> if (lastWritten == null) size < fall.lines else (writtenLines[nextItem] ?: Int.MAX_VALUE) <= lastWritten }
                add(CoveredLine(at, blankLines = next?.second ?: 0))
                at = next?.first ?: return@buildList
            }
        }
    }

    /** The line of lyrics next to the [item]-th one way or the other, and how many blank ones are between them; null past anything else. */
    private fun nextLine(item: Int, step: Int): Pair<Int, Int>? {
        var next = item + step
        while ((section.sectionItems.getOrNull(next) as? SectionItem.Line)?.line == ChordProLine.Blank) next += step
        return if (section.sectionItems.getOrNull(next)?.lyrics == null) null else next to abs(next - item) - 1
    }

    private val SectionItem.lyrics get() = (this as? SectionItem.Line)?.line as? ChordProLine.Lyrics

    companion object {
        /** How far, in pixels, a line may stand from where the ones above it end and still be the next in their column. */
        private const val PLACED_APART = 1f

        /** Whether any stroke of [section] goes down over several lines. */
        fun isNeededFor(section: RenderSection.Lines) = section.lines.any { line -> line is ChordProLine.Lyrics && line.marks.any { it.fall != null } }
    }
}
