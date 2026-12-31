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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.songLayout.BREAK_OPPORTUNITY
import com.pandulapeter.campfire.presentation.ui.songLayout.CONTINUATION_INDENT
import com.pandulapeter.campfire.presentation.ui.songLayout.ContinuationTextIndent
import com.pandulapeter.campfire.presentation.ui.songView.chordAnchorOf
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A line of lyrics on the page as the strokes on it see it: where each character of its words starts, in the line's own
 * coordinates. Filled in as the line is laid out and read only by a drawing or a gesture, never in composition. [place] is where it
 * is in its section, which a stroke over several lines is drawn by, and [chords] the names drawn with it, null where there are none.
 */
internal class MarkedLine(
    private val density: Density,
    private val places: WordPlaces,
    private val layout: () -> TextLayoutResult?,
    private val place: DrawnLine? = null,
    private val chords: ChordNames? = null,
) : MarkedPlace {

    override var coordinates: LayoutCoordinates? = null

    /** The layout's own each time, since a line outlives a change of the text size. */
    override val fontSize get() = with(density) { checkNotNull(layout()).layoutInput.style.fontSize.toPx() }

    /** The room of the rows of the line, null before it is laid out. */
    override val bounds get() = layout()?.let { Rect(0f, 0f, it.size.width.toFloat(), it.size.height.toFloat()) }

    override val passing get() = place?.run { strokes.passing(item).mapNotNull { passingOf(it) } }.orEmpty()

    override val isCrossed get() = place?.run { strokes.isCrossed(item) } == true

    override fun strokesNear(y: Float, marks: List<LyricMark>, writtenLine: Int, reachOf: (LyricMark) -> Float): List<PassingStroke> {
        val near = place ?: return super.strokesNear(y, marks, writtenLine, reachOf)
        val isNear = { stroke: TallStroke -> near.strokes.isNear(stroke, near.item, y, reachOf(stroke.mark)) }
        val own = marks.filter { mark -> mark.fall == null || near.strokes.strokeOf(mark, near.item)?.let(isNear) != false }
        return super.strokesNear(y, own, writtenLine, reachOf) + near.strokes.passing(near.item).filter(isNear).mapNotNull { near.passingOf(it) }
    }

    private fun DrawnLine.passingOf(stroke: TallStroke) =
        strokes.pieceOf(stroke, item)?.let { PassingStroke(stroke.mark, strokes.writtenLineOf(stroke.lines.first().item), listOf(it)) }

    val isReadLeftwards get() = layout()?.isRightToLeft == true

    /** Where the character [position] of the words starts in its row, null before the line is laid out. */
    fun startOf(position: Int) = layout()?.startOf(position)?.x

    /** The height and the width of the line, null before it is laid out. */
    val size get() = layout()?.size

    /** What the row of the character [position] of the words stands on, null before the line is laid out. */
    fun baselineAt(position: Int) = layout()?.run { getLineBaseline(startOf(position).row) }

    /** What [mark], going down over several lines from this one, is counted from; null before the line is laid out. */
    fun firstBaselineOf(mark: LyricMark) = if (mark.fall?.position == null) firstBaseline else baselineAt(mark.position)

    val firstBaseline get() = layout()?.firstBaseline

    val lastBaseline get() = layout()?.lastBaseline

    /** The rows whose words a stroke as high as [bounds] is level with. */
    fun rowsWithin(bounds: Rect) = layout()?.run { (0 until lineCount).filter { wordsMiddleOf(it) in bounds.top..bounds.bottom } }.orEmpty()

    /** Whether [rowsWithin] are all of the rows. */
    fun isWithin(bounds: Rect) = rowsWithin(bounds).size == layout()?.lineCount

    /** The rows with a word whose middle is in [bounds]. */
    fun rowsAround(bounds: Rect) = layout()?.run { rowsWithin(bounds).filter { row -> wordsIn(row).any { middleOf(it) in bounds.left..bounds.right } } }.orEmpty()

    /** The character of the words nearest [x] in [row], null before the line is laid out. */
    fun characterNear(x: Float, row: Int) = layout()?.positionNear(x, row)

    /** Where [mark] is drawn on the line, nowhere before it is laid out. */
    override fun piecesOf(mark: LyricMark): List<StrokePiece> {
        val layout = layout() ?: return emptyList()
        if (mark.isOnChord) return listOfNotNull(layout.chordStartOf(mark.position)?.let { StrokePiece(0, mark.pointsFrom(it, fontSize)) })
        if (mark.fall != null) {
            val stroke = place?.run { strokes.strokeOf(mark, item) }
                ?: return listOf(StrokePiece(0, mark.pointsFrom(Offset(layout.startOf(mark.position).x, firstBaselineOf(mark) ?: return emptyList()), fontSize)))
            return listOfNotNull(place.strokes.pieceOf(stroke, place.item))
        }
        val rows = (0 until layout.lineCount).map { layout.wordRowOf(it) }
        mark.reach?.let { reach -> layout.mixedSpansOf(minOf(mark.position, reach.position), maxOf(mark.position, reach.position)) }?.let { spans ->
            return mark.piecesOver(spans = spans, start = layout.startOf(mark.position), rows = rows, fontSize = fontSize, isRightToLeft = layout.isRightToLeft)
        }
        return mark.piecesOn(rows = rows, startOf = { layout.startOf(it) }, fontSize = fontSize, isRightToLeft = layout.isRightToLeft)
    }

    /** The stroke through [points] of the line's own coordinates as one of the line's, null before it is laid out. */
    override fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color): LyricMark? {
        val layout = layout() ?: return null
        val bounds = boundsOf(points)
        val row = layout.getLineForVerticalPosition(bounds.center.y)
        layout.chordMarkedBy(bounds, halfWidth = fontSize * tool.widthInEm / 2)?.let { chord ->
            val anchor = layout.chordStartOf(chord) ?: return@let
            return LyricMark(tool = tool, color = color, position = chord, path = pathOf(points, anchor), isOnChord = true)
        }
        fun reach(): Pair<Int, LyricMark.Reach>? {
            val width = points.last().x - points.first().x
            val isAlongWords = bounds.height <= fontSize * MAX_REACH_HEIGHT_IN_EM && bounds.width >= fontSize && abs(width) >= bounds.width * MIN_REACH_PART
            if (!isAlongWords) return null
            layout.mixedReach(bounds, row)?.let { return it }
            val from = layout.positionNear(points.first().x, row)
            val to = layout.positionNear(points.last().x, row)
            val distance = hundredths(layout.startOf(to).x - layout.startOf(from).x)
            return if (from == to || distance == 0 || (distance > 0) != (width > 0)) null else from to LyricMark.Reach(to, distance)
        }
        val reach = reach() ?: layout.reachAround(bounds, row)
        val position = reach?.first ?: layout.positionNear(bounds.center.x, row)
        val start = layout.startOf(position)
        val anchor = Offset(start.x, layout.getLineBaseline(start.row))
        return LyricMark(tool = tool, color = color, position = position, path = pathOf(points, anchor), reach = reach?.second)
    }

    /**
     * The stroke through [points] and the written line it stands above, where it goes down over several lines of the section and
     * is to be stretched with them; null for any other ([SectionStrokes.markOf]).
     */
    fun tallMarkOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color): Pair<Int, LyricMark>? = place?.run { strokes.markOf(points, item, tool, color) }

    /** [points] as a stroke's path from [anchor]. */
    fun pathOf(points: List<Offset>, anchor: Offset) = strokePathOf(points.map { (it - anchor) / fontSize * PATH_UNITS_PER_EM })

    /** Halfway up the small letters of [row]. */
    private fun TextLayoutResult.wordsMiddleOf(row: Int) = getLineBaseline(row) - fontSize * WORDS_MIDDLE_IN_EM

    /** The words of [row], as the text is drawn: what stands between blanks and holds a letter or a digit. */
    private fun TextLayoutResult.wordsIn(row: Int): List<IntRange> {
        val text = layoutInput.text
        val words = mutableListOf<IntRange>()
        var start = -1
        for (offset in getLineStart(row)..getLineEnd(row)) {
            val isBlank = offset == getLineEnd(row) || text[offset].isWhitespace() || text[offset] == BREAK_OPPORTUNITY
            if (isBlank && start >= 0 && (start until offset).any { text[it].isLetterOrDigit() }) words += start until offset
            if (isBlank) start = -1 else if (start < 0) start = offset
        }
        return words
    }

    private fun TextLayoutResult.middleOf(word: IntRange) = (getBoundingBox(word.first).center.x + getBoundingBox(word.last).center.x) / 2

    /**
     * The start of the name of the chord at [position] of the words, on what it stands on; where that character is, for a
     * chord since taken away, and null where no chords are drawn.
     */
    private fun TextLayoutResult.chordStartOf(position: Int): Offset? = when (chords) {
        null -> null
        is ChordNames.Above -> chords.layouts.firstOrNull()?.let { name -> startOf(position).let { Offset(it.x, getLineTop(it.row) + name.firstBaseline) } }
        is ChordNames.Inline -> {
            val name = chords.positions.indexOf(position).takeIf { it >= 0 }?.let(chords.ranges::get)
            name?.let { nameBoundsOf(it) }?.let { Offset(it.left, getLineBaseline(getLineForOffset(name.first))) } ?: startOf(position).let { Offset(it.x, getLineBaseline(it.row)) }
        }
    }

    /**
     * Where in the words the chord is whose name is all that a stroke of [bounds], drawn [halfWidth] wide to either side, marks: it holds the middle of that
     * name alone and is at most [MAX_NAME_MARGIN_IN_EM] wider than it. A word written by hand near a chord is no such
     * stroke, and stays on the page once the chords are hidden; nor is one that any letter beside a name among the words is in.
     */
    private fun TextLayoutResult.chordMarkedBy(bounds: Rect, halfWidth: Float): Int? {
        val drawn = bounds.inflate(halfWidth)
        if (chords == null || chords is ChordNames.Above && rowsWithin(drawn).isNotEmpty()) return null
        val names = chords.positions.indices.mapNotNull { index ->
            val bounds = when (chords) {
                is ChordNames.Above -> {
                    val start = startOf(chords.positions[index])
                    val size = chords.layouts[index].size
                    val offset = places.drawnOf(chords.positions[index])
                    val isRunRightToLeft = if (offset < layoutInput.text.length) getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isRightToLeft
                    val left = if (isRunRightToLeft) start.x - size.width else start.x
                    getLineTop(start.row).let { top -> Rect(left, top, left + size.width, top + size.height) }
                }
                is ChordNames.Inline -> nameBoundsOf(chords.ranges[index])
            }
            bounds?.let { index to it }
        }
        val (index, name) = names.singleOrNull { (_, name) -> drawn.contains(name.center) } ?: return null
        if (chords is ChordNames.Inline && holdsLetterBeside(chords.ranges, row = getLineForOffset(chords.ranges[index].first), bounds)) return null
        return chords.positions[index].takeIf { bounds.width <= name.width + fontSize * MAX_NAME_MARGIN_IN_EM }
    }

    /** Whether the middle of any character in [row] but those of [names] is between the sides of [bounds]. */
    private fun TextLayoutResult.holdsLetterBeside(names: List<IntRange>, row: Int, bounds: Rect) = (getLineStart(row) until getLineEnd(row)).any { offset ->
        val letter = layoutInput.text[offset]
        !letter.isWhitespace() && letter != BREAK_OPPORTUNITY && names.none { offset in it } && getBoundingBox(offset).center.x in bounds.left..bounds.right
    }

    /**
     * The room of the characters at [range] of the text in the row of the first; null where the text laid out ends before the
     * last, as that of a field typed in may, a frame ahead of the line its chords were placed in.
     */
    private fun TextLayoutResult.nameBoundsOf(range: IntRange): Rect? {
        if (range.last >= layoutInput.text.length) return null
        val boxes = range.filter { getLineForOffset(it) == getLineForOffset(range.first) }.map(::getBoundingBox)
        return Rect(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom })
    }

    /**
     * The words a stroke of [bounds] is around (or through) that are several in [row] and in no other: from the start of the
     * first to the end of the last, so that it stays around them as they move apart or wrap. Null for one that is not, as a word
     * written above the lyrics is not.
     */
    private fun TextLayoutResult.reachAround(bounds: Rect, row: Int): Pair<Int, LyricMark.Reach>? {
        val baseline = getLineBaseline(row)
        if (rowsWithin(bounds) != listOf(row) || bounds.top < baseline - fontSize * MAX_RISE_IN_EM || bounds.bottom > baseline + fontSize * MAX_DROP_IN_EM) return null
        val words = wordsIn(row).filter { middleOf(it) in bounds.left..bounds.right }
        if (words.size < 2) return null
        mixedReach(bounds, row)?.let { return it }
        val from = places.writtenOf(words.first().first)
        // A row broken right after the last word has the character after it start the next one.
        val to = places.writtenOf(words.last().last + 1).takeIf { startOf(it).row == row } ?: places.writtenOf(words.last().last)
        val distance = hundredths(startOf(to).x - startOf(from).x)
        return if (distance == 0) null else from to LyricMark.Reach(to, distance)
    }

    /** The words in [row] a stroke of [bounds] covers, where they mix directions: from the first of their characters to after the last. */
    private fun TextLayoutResult.mixedReach(bounds: Rect, row: Int): Pair<Int, LyricMark.Reach>? {
        if (!mayMixDirections) return null
        val covered = (getLineStart(row) until getLineEnd(row)).filter { !layoutInput.text[it].isWhitespace() && getBoundingBox(it).center.x in bounds.left..bounds.right }
        if (covered.isEmpty()) return null
        val from = places.writtenOf(covered.first())
        val to = places.writtenOf(covered.last() + 1)
        val spans = mixedSpansOf(from, to) ?: return null
        return from to LyricMark.Reach(to, hundredths(spans.sumOf { (it.right - it.left).toDouble() }.toFloat()))
    }

    /** Where the words from [from] until [to] stand in each row; null where all of them read as their line does. */
    private fun TextLayoutResult.mixedSpansOf(from: Int, to: Int): List<WordSpan>? {
        if (!mayMixDirections) return null
        val text = layoutInput.text
        val offsets = (places.drawnOf(from).coerceIn(0, text.length) until places.drawnOf(to).coerceIn(0, text.length)).filter { !text[it].isWhitespace() }
        if (offsets.none { (getBidiRunDirection(it) == ResolvedTextDirection.Rtl) != isRightToLeft }) return null
        return offsets.groupBy(::getLineForOffset).map { (row, inRow) ->
            val boxes = inRow.map(::getBoundingBox)
            WordSpan(row = row, left = boxes.minOf { it.left }, right = boxes.maxOf { it.right })
        }
    }

    /** Nothing of a line without a letter read from the right does, which most songs' lines are. */
    private val TextLayoutResult.mayMixDirections get() = isRightToLeft || layoutInput.text.any { isStrongRtl(it.code) }

    private fun hundredths(pixels: Float) = (pixels / fontSize * PATH_UNITS_PER_EM).roundToInt()

    private val TextLayoutResult.isRightToLeft get() = getParagraphDirection(0) == ResolvedTextDirection.Rtl

    private fun TextLayoutResult.startOf(position: Int): WordStart {
        val offset = places.drawnOf(position).coerceIn(0, layoutInput.text.length)
        val isRunRightToLeft = if (offset < layoutInput.text.length) getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isRightToLeft
        return WordStart(row = getLineForOffset(offset), x = chordAnchorOf(offset, isRunRightToLeft = isRunRightToLeft, isLineRightToLeft = isRightToLeft))
    }

    /** The character of the words nearest [x] in [row]: never the one after its last, which stands at the start of the next. */
    private fun TextLayoutResult.positionNear(x: Float, row: Int): Int {
        val offset = getOffsetForPosition(Offset(x, (getLineTop(row) + getLineBottom(row)) / 2))
        val position = places.writtenOf(offset)
        return if (position > 0 && startOf(position).row > row) position - 1 else position
    }

    /**
     * The row [row] of the words. Android's text engine leaves how far a row is set in out of the edges it gives it, so the
     * one it is read from is taken no nearer to the line's than that.
     */
    private fun TextLayoutResult.wordRowOf(row: Int): WordRow {
        val indent = if (row > 0 && layoutInput.style.textIndent == ContinuationTextIndent) fontSize * CONTINUATION_INDENT else 0f
        return WordRow(
            left = if (isRightToLeft) getLineLeft(row) else getLineLeft(row).coerceAtLeast(indent),
            right = if (isRightToLeft) getLineRight(row).coerceAtMost(size.width - indent) else getLineRight(row),
            baseline = getLineBaseline(row),
        )
    }

    private companion object {
        /** How much a stroke along the words may rise and fall: a hand's wavering, less than two rows of words. */
        const val MAX_REACH_HEIGHT_IN_EM = 1.2f

        /** How much of its width its ends stand apart: a circle's are together, however flat it is. */
        const val MIN_REACH_PART = 0.8f

        const val WORDS_MIDDLE_IN_EM = 0.3f

        /** How much wider than a chord's name a stroke on it is: a circle by a loose hand goes some 0.8 em past it on either side. */
        const val MAX_NAME_MARGIN_IN_EM = 1.6f

        /** How far above and below what the words stand on a stroke around them goes: over their chords, not to other lines. */
        const val MAX_RISE_IN_EM = 2.4f
        const val MAX_DROP_IN_EM = 1f
    }
}
