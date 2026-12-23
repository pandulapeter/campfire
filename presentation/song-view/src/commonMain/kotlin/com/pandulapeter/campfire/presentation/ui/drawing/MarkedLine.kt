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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.songView.chordAnchorOf
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A line of lyrics on the page as the strokes on it see it: where each character of its words starts, in the line's own
 * coordinates. Filled in as the line is laid out and read only by a drawing or a gesture, never in composition.
 */
internal class MarkedLine(private val density: Density, private val places: WordPlaces, private val layout: () -> TextLayoutResult?) : MarkedPlace {

    override var coordinates: LayoutCoordinates? = null

    /** The layout's own each time, since a line outlives a change of the text size. */
    override val fontSize get() = with(density) { checkNotNull(layout()).layoutInput.style.fontSize.toPx() }

    /** The room of the rows of the line, null before it is laid out. */
    override val bounds get() = layout()?.let { Rect(0f, 0f, it.size.width.toFloat(), it.size.height.toFloat()) }

    /** Where [mark] is drawn on the line, nowhere before it is laid out. */
    override fun piecesOf(mark: LyricMark): List<StrokePiece> {
        val layout = layout() ?: return emptyList()
        val rows = (0 until layout.lineCount).map { WordRow(left = layout.getLineLeft(it), right = layout.getLineRight(it), baseline = layout.getLineBaseline(it)) }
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
        val reach = reach()
        val position = reach?.first ?: layout.positionNear(bounds.center.x, row)
        val start = layout.startOf(position)
        val anchor = Offset(start.x, layout.getLineBaseline(start.row))
        return LyricMark(
            tool = tool,
            color = color,
            position = position,
            path = strokePathOf(points.map { (it - anchor) / fontSize * PATH_UNITS_PER_EM }),
            reach = reach?.second,
        )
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
    private val TextLayoutResult.mayMixDirections get() = isRightToLeft || layoutInput.text.any { it >= FIRST_RIGHT_TO_LEFT_LETTER }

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

    private companion object {
        const val FIRST_RIGHT_TO_LEFT_LETTER = '\u0590'

        /** How much a stroke along the words may rise and fall: a hand's wavering, less than two rows of words. */
        const val MAX_REACH_HEIGHT_IN_EM = 1.2f

        /** How much of its width its ends stand apart: a circle's are together, however flat it is. */
        const val MIN_REACH_PART = 0.8f
    }
}
