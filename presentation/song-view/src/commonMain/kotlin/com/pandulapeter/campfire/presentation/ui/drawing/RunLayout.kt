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
import com.pandulapeter.campfire.chordpro.edit.DrawnRunPlaces
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A row of music as it is laid out, from its [left] to its [right] edge: a system of a tab, a row of a grid's boxes, or one
 * staff of a system of notation, the [lane]-th of it. [top] and [bottom] are its outer strings', its boxes', or its outer lines'.
 */
internal class RunRow(val left: Float, val right: Float, val top: Float, val bottom: Float, val lane: Int = 0)

/** Where a stroke's path is counted from: the centre of a note or of a bar in [row], or the start of a written line, in none. */
internal class RunPlace(val x: Float, val y: Float, val row: RunRow? = null)

/** What strokes on a piece of a run hang from ([DrawnRunPlaces]), by its number in the piece: its notes or bars, and its written lines. */
internal class PiecePlaces(val music: Map<Int, RunPlace> = emptyMap(), val lines: Map<Int, RunPlace> = emptyMap())

/**
 * A run laid out at a width, on screen or on paper, in coordinates of its own: drawn as blocks (slots, or printed rows) that
 * columns and pages part, each as tall as [blockHeights] says under the one before it, holding the [rows] that what strokes on
 * its [pieces] hang from stands in.
 */
internal class RunLayout(blockHeights: List<Float>, rows: List<RunRow>, private val pieces: List<PiecePlaces>) {

    /** Where each block starts, and last where the run ends. */
    val tops = blockHeights.runningFold(0f, Float::plus)

    private val lanes = rows.groupBy { it.lane }
    private val indices = HashMap<RunRow, Int>().also { indices -> lanes.values.forEach { lane -> lane.forEachIndexed { index, row -> indices[row] = index } } }

    private fun blockAt(y: Float) = tops.binarySearch(y).let { if (it >= 0) it else -it - 2 }.coerceIn(0, maxOf(0, tops.lastIndex - 1))

    private val RunPlace.block get() = blockAt(row?.top ?: y)

    /** What the strokes drawn on the [piece]-th piece hang from: its notes or bars, or its lines where it has none. */
    private fun placesOn(piece: Int) = pieces[piece].let { it.music.ifEmpty { it.lines } }

    /** The blocks holding any of [placesOn] each piece, in order: asked by every slot at every step of the eraser. */
    private val ownBlocks by lazy(LazyThreadSafetyMode.NONE) { pieces.indices.map { piece -> placesOn(piece).values.mapTo(HashSet()) { it.block }.sorted() } }

    /** The blocks from the first to the last of the piece with something a stroke may hang from, among [blocks]; null for none. */
    fun blocksOf(piece: Int, blocks: IntRange): IntRange? {
        val own = ownBlocks[piece]
        val first = own.binarySearch(blocks.first).let { if (it >= 0) it else -it - 1 }
        val last = own.binarySearch(blocks.last).let { if (it >= 0) it else -it - 2 }
        return if (first > last) null else own[first]..own[last]
    }

    /** What of [mark], a stroke on [piece], the [index]-th of the run's, is drawn in which block; nothing where its note is not shown. */
    fun piecesOf(mark: LyricMark, index: Int, piece: RunPiece, fontSize: Float): List<StrokePiece> {
        val places = if (mark.anchor == LyricMark.Anchor.LINE) pieces[index].lines else pieces[index].music.takeIf { mark.anchor == DrawnRunPlaces.anchorOf(piece.run.kind) }.orEmpty()
        fun placeAt(number: Int) = piece.numbers.indexIn(piece.index, mark.anchor, number)?.let(places::get)
        val start = placeAt(mark.position) ?: return emptyList()
        val startRow = start.row ?: return listOf(StrokePiece(start.block, mark.pointsFrom(Offset(start.x, start.y), fontSize)))
        val lane = lanes.getValue(startRow.lane)
        val end = mark.reach?.let { placeAt(it.position) }?.takeIf { it.row?.lane == startRow.lane }
        val startIndex = indices.getValue(startRow)
        val endIndex = end?.row?.let(indices::getValue) ?: startIndex
        val shown = minOf(startIndex, endIndex)..maxOf(startIndex, endIndex)
        return mark.copy(reach = mark.reach.takeIf { end != null }).piecesOn(
            rows = lane.slice(shown).map { WordRow(left = it.left, right = it.right, baseline = it.top + start.y - startRow.top) },
            startOf = { position -> (if (position == mark.position || end == null) start else end).let { WordStart(row = indices.getValue(checkNotNull(it.row)) - shown.first, x = it.x) } },
            fontSize = fontSize,
            isRightToLeft = false,
        ).map { StrokePiece(row = blockAt(lane[shown.first + it.row].top), points = it.points, left = it.left, right = it.right) }
    }

    /**
     * The stroke through [points] as one of [piece], the [index]-th of the run's, hanging from what is nearest its middle in
     * [blocks]: from the first to the last of the notes or bars it was drawn over, so that it still is over them where they
     * stand further apart or in two rows. Null where nothing there holds one.
     */
    fun markOf(points: List<Offset>, index: Int, piece: RunPiece, blocks: IntRange, fontSize: Float, tool: LyricMark.Tool, color: LyricMark.Color): LyricMark? {
        val places = placesOn(index).entries.filter { it.value.block in blocks }
        val bounds = boundsOf(points)
        val middle = bounds.center
        fun distanceTo(place: RunPlace) = (place.row?.top ?: place.y).let { top -> abs(middle.y - middle.y.coerceIn(top, maxOf(top, place.row?.bottom ?: top))) }
        val nearest = places.minByOrNull { distanceTo(it.value) } ?: return null
        val row = nearest.value.row
        val inRow = if (row == null) listOf(nearest) else places.filter { it.value.row === row }
        val spanned = inRow.filter { it.value.x in bounds.left..bounds.right }
        val first = spanned.minByOrNull { it.value.x }
        val last = spanned.maxByOrNull { it.value.x }
        val isAlong = row != null && first != null && last != null && first.key < last.key
        val start = if (isAlong) checkNotNull(first) else inRow.minBy { abs(it.value.x - middle.x) + abs(it.value.y - middle.y) * HEIGHT_WEIGHT }
        val anchor = if (row == null) LyricMark.Anchor.LINE else DrawnRunPlaces.anchorOf(piece.run.kind)
        fun numberOf(place: Map.Entry<Int, RunPlace>) = piece.numbers.numberOf(piece.index, anchor, place.key)
        val distance = if (isAlong) ((checkNotNull(last).value.x - start.value.x) / fontSize * PATH_UNITS_PER_EM).roundToInt() else 0
        return LyricMark(
            tool = tool,
            color = color,
            position = numberOf(start),
            path = strokePathOf(points.map { (it - Offset(start.value.x, start.value.y)) / fontSize * PATH_UNITS_PER_EM }),
            reach = if (distance > 0) LyricMark.Reach(numberOf(checkNotNull(last)), distance) else null,
            anchor = anchor,
        )
    }

    private companion object {
        /** Between two notes at the same place of a staff, the nearer one; otherwise what the stroke is over. */
        const val HEIGHT_WEIGHT = 0.1f
    }
}
