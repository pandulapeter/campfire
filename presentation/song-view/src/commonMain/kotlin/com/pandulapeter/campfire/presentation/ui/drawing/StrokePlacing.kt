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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.math.abs

/** A row a line's words are laid out in, from its [left] to its [right] edge, its words standing on [baseline]. */
internal class WordRow(val left: Float, val right: Float, val baseline: Float)

/** Where a character of a line's words starts: at [x] of the row [row]. */
internal class WordStart(val row: Int, val x: Float)

/** What of the words a stroke covers stands on the row [row], from its [left] to its [right] edge. */
internal class WordSpan(val row: Int, val left: Float, val right: Float)

/** What of a stroke is drawn on the row [row]: [points] in the line's coordinates, seen from [left] to [right] and from [top] to [bottom] alone. */
internal class StrokePiece(
    val row: Int,
    val points: List<Offset>,
    val left: Float = Float.NEGATIVE_INFINITY,
    val right: Float = Float.POSITIVE_INFINITY,
    val top: Float = Float.NEGATIVE_INFINITY,
    val bottom: Float = Float.POSITIVE_INFINITY,
) {
    val isWhole get() = left.isInfinite() && right.isInfinite() && top.isInfinite() && bottom.isInfinite()
}

/**
 * The stroke as it stands on a line laid out in [rows], whose characters start where [startOf] says, in lyrics of [fontSize]:
 * as it was drawn, hanging from its character, or, drawn along the words ([LyricMark.reach]), from the one to the other
 * wherever they are now. Words that a wider chord moved apart stretch it, and words wrapped over several rows cut it into a
 * piece on each, what reached past its two ends kept past them. The rows read rightwards, or leftwards where [isRightToLeft].
 */
internal fun LyricMark.piecesOn(rows: List<WordRow>, startOf: (Int) -> WordStart, fontSize: Float, isRightToLeft: Boolean): List<StrokePiece> {
    val unit = fontSize / PATH_UNITS_PER_EM
    val start = startOf(position)
    return reach?.let { reach ->
        val end = startOf(reach.position)
        if (position < reach.position) {
            piecesBetween(first = start, last = end, rows = rows, unit = unit, span = reach.distance * unit, isRightToLeft = isRightToLeft, isDrawnForward = true)
        } else {
            piecesBetween(first = end, last = start, rows = rows, unit = unit, span = -reach.distance * unit, isRightToLeft = isRightToLeft, isDrawnForward = false)
        }
    } ?: listOf(StrokePiece(start.row, pointsFrom(Offset(start.x, rows[start.row].baseline), fontSize)))
}

/**
 * The pieces of a stroke drawn along the words from [first] to [last], which stood [span] apart as it was drawn, or null where
 * the two no longer follow one another as they did, as a changed line or one mixing directions may have it.
 */
private fun LyricMark.piecesBetween(
    first: WordStart,
    last: WordStart,
    rows: List<WordRow>,
    unit: Float,
    span: Float,
    isRightToLeft: Boolean,
    isDrawnForward: Boolean,
): List<StrokePiece>? {
    val direction = if (isRightToLeft) -1f else 1f
    val drawnLength = span * direction
    if (drawnLength <= 0f || first.row > last.row) return null
    val edges = (first.row..last.row).map { index ->
        val row = rows[index]
        val from = if (index == first.row) first.x else if (isRightToLeft) row.right else row.left
        val to = if (index == last.row) last.x else if (isRightToLeft) row.left else row.right
        from to to
    }
    val length = edges.sumOf { (from, to) -> ((to - from) * direction).toDouble() }.toFloat()
    if (length <= 0f) return null
    // How far along the words, laid out in one row, each point is from the first of the two characters.
    val along = path.chunked(2) { (x, y) ->
        val drawn = x * unit * direction + if (isDrawnForward) 0f else drawnLength
        Offset(x = if (drawn < 0f) drawn else if (drawn > drawnLength) length + drawn - drawnLength else drawn / drawnLength * length, y = y * unit)
    }
    var before = 0f
    return edges.mapIndexedNotNull { index, (from, to) ->
        val rowLength = (to - from) * direction
        if (rowLength <= 0f) return@mapIndexedNotNull null
        val row = first.row + index
        val startLimit = if (index == 0) -direction * Float.POSITIVE_INFINITY else from
        val endLimit = if (index == edges.lastIndex) direction * Float.POSITIVE_INFINITY else to
        StrokePiece(
            row = row,
            points = along.map { Offset(x = from + (it.x - before) * direction, y = rows[row].baseline + it.y) },
            left = minOf(startLimit, endLimit),
            right = maxOf(startLimit, endLimit),
        ).also { before += rowLength }
    }
}

/**
 * The stroke, drawn along words that mix directions, over the ones it covers, which stand at [spans] now, their first
 * character starting at [start]. Such words jump about in their row as they wrap, so that no way along them is the way it was
 * drawn: where they still stand together as wide as they were ([LyricMark.Reach.distance]) it is as it was drawn, and
 * elsewhere it is laid over all of them, row after row.
 */
internal fun LyricMark.piecesOver(spans: List<WordSpan>, start: WordStart, rows: List<WordRow>, fontSize: Float, isRightToLeft: Boolean): List<StrokePiece> {
    val unit = fontSize / PATH_UNITS_PER_EM
    val drawnFrom = path.indices.step(2).minOf { path[it] } * unit
    val drawnTo = path.indices.step(2).maxOf { path[it] } * unit
    val length = spans.sumOf { (it.right - it.left).toDouble() }.toFloat()
    val isAsDrawn = spans.size == 1 && abs(length - abs((reach?.distance ?: 0) * unit)) <= ROUNDED_AWAY * unit
    if (isAsDrawn || drawnTo <= drawnFrom || length <= 0f) return listOf(StrokePiece(start.row, pointsFrom(Offset(start.x, rows[start.row].baseline), fontSize)))
    val direction = if (isRightToLeft) -1f else 1f
    val along = path.chunked(2) { (x, y) ->
        val fromStart = if (isRightToLeft) drawnTo - x * unit else x * unit - drawnFrom
        Offset(x = fromStart / (drawnTo - drawnFrom) * length, y = y * unit)
    }
    var before = 0f
    return spans.map { span ->
        val from = if (isRightToLeft) span.right else span.left
        StrokePiece(
            row = span.row,
            points = along.map { Offset(x = from + (it.x - before) * direction, y = rows[span.row].baseline + it.y) },
            left = span.left,
            right = span.right,
        ).also { before += span.right - span.left }
    }
}

/** By how many of the path's units a width written as whole ones may differ from the same width measured again. */
private const val ROUNDED_AWAY = 2f
