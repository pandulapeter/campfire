/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.WordRow
import com.pandulapeter.campfire.presentation.ui.drawing.WordSpan
import com.pandulapeter.campfire.presentation.ui.drawing.WordStart
import com.pandulapeter.campfire.presentation.ui.drawing.piecesOn
import com.pandulapeter.campfire.presentation.ui.drawing.piecesOver

/**
 * The strokes [marks] of a line of lyrics as its printed rows hold them, set as on screen: gathered from the fragments the line
 * is wrapped into as each is laid out ([addFragment]) and given its row ([placeFragment]), since a stroke along the words may
 * run over several of them. [places] says where the line's words are in the padded text the fragments are cut from.
 */
internal class PrintLyricMarks(
    private val marks: List<LyricMark>,
    private val style: PrintStyle,
    private val places: WordPlaces,
    private val measureLyric: PrintLyricMeasure?,
    private val measure: (String, PrintStyle) -> Float,
) {
    private class Fragment(val text: String, val start: Int, val formatting: List<Formatting>, val x: Float, val y: Float) {
        var row = 0
        var top = 0f
    }

    private val fragments = mutableListOf<Fragment>()

    /** Adds [text], the line's padded text from [start] on, drawn at [x], [y] of the row it is about to be placed in. */
    fun addFragment(text: String, start: Int, formatting: List<Formatting>, x: Float, y: Float) {
        if (marks.isNotEmpty()) fragments += Fragment(text, start, formatting, x, y)
    }

    /** Says that the fragment added last is in the line's row number [row], which starts [top] below where it was laid out from. */
    fun placeFragment(row: Int, top: Float) {
        val fragment = fragments.lastOrNull() ?: return
        fragment.row = row
        fragment.top = top
    }

    /** What to draw on each of the line's rows, by its number. */
    fun byRow(): Map<Int, List<PrintMark>> {
        if (fragments.isEmpty()) return emptyMap()
        val rows = fragments.map { fragment ->
            val layout = layoutOf(fragment, emptyList())
            WordRow(left = fragment.x, right = fragment.x + layout.width, baseline = fragment.y - fragment.top + layout.baseline)
        }
        fun startOf(position: Int): WordStart {
            val offset = places.drawnOf(position)
            val index = fragments.indexOfLast { it.start <= offset }.coerceAtLeast(0)
            val fragment = fragments[index]
            return WordStart(row = index, x = fragment.x + layoutOf(fragment, listOf((offset - fragment.start).coerceIn(0, fragment.text.length))).anchors.single().x)
        }
        return marks.flatMap { mark ->
            val spans = mark.reach?.let { mixedSpansOf(minOf(mark.position, it.position), maxOf(mark.position, it.position)) }
            val pieces = if (spans == null) {
                mark.piecesOn(rows = rows, startOf = ::startOf, fontSize = style.size, isRightToLeft = style.isRightToLeft)
            } else {
                mark.piecesOver(spans = spans, start = startOf(mark.position), rows = rows, fontSize = style.size, isRightToLeft = style.isRightToLeft)
            }
            pieces.map { piece ->
                fragments[piece.row].row to PrintMark(mark.tool, mark.color, piece.points, style.size, piece.left, piece.right)
            }
        }.groupBy({ it.first }, { it.second })
    }

    /** Where the words from [from] until [to] stand in each fragment; null where all of them read as their line does. */
    private fun mixedSpansOf(from: Int, to: Int): List<WordSpan>? {
        val drawn = places.drawnOf(from) until places.drawnOf(to)
        val anchors = fragments.map { fragment ->
            layoutOf(fragment, fragment.text.indices.filter { fragment.start + it in drawn && !fragment.text[it].isWhitespace() }).anchors
        }
        if (anchors.all { inFragment -> inFragment.all { it.isRightToLeft == style.isRightToLeft } }) return null
        return anchors.mapIndexedNotNull { index, inFragment ->
            if (inFragment.isEmpty()) null else WordSpan(
                row = index,
                left = fragments[index].x + inFragment.minOf { minOf(it.x, it.end) },
                right = fragments[index].x + inFragment.maxOf { maxOf(it.x, it.end) },
            )
        }
    }

    private fun layoutOf(fragment: Fragment, offsets: List<Int>) = measureLyric?.invoke(fragment.text, style, fragment.formatting, offsets)
        ?: arithmeticLyricLayout(styledPieces(fragment.formatting, 0, fragment.text, style), fragment.text.length, offsets, style.isRightToLeft, measure)
}
