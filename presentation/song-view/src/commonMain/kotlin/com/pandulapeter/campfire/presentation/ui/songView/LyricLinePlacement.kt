/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.songLayout.LineWithPictureRooms

/**
 * Where a drawn lyric line put its words and chords, for the gestures of the editor's Visual pane: filled in as the line
 * is laid out and drawn, read only by a gesture or a drawing, never in composition (which runs before it is filled, and
 * which nothing would run again once it is), so a line drawn again recomposes nothing.
 *
 * The words may be padded under a chord wider than they are ([SongLineWithChords]), so a place in the drawing is mapped
 * back to the line's own text by its chords: each chord's place in the padded text against its place in the written one,
 * the padding at a piece's end landing on the next chord's place ([writtenPositionOf]). A line drawn with its chords among its words
 * ([drawnInline]) is mapped the same way, each chord's own characters counting as such padding.
 */
internal class LyricLinePlacement {

    private var layout: TextLayoutResult? = null
    private var paddedPositions: List<Int> = emptyList()
    private var positions: List<Int> = emptyList()
    private var chordRowHeight = 0f
    private var wordsTop = 0f
    private var inline: InlineChordText? = null
    var chordBounds: List<Rect> = emptyList()
        get() = if (inline == null) field else inlineChordRows().map { it.first() }

    /** Whether the line's chords stand among its words, where it has no chord row to press. */
    val isInline get() = inline != null

    /** The index among the line's chords of the one drawn at [point], or null for none. */
    fun chordAt(point: Offset, slop: Float): Int? =
        chordRows().indexOfFirst { chord -> chord.any { it.inflate(slop).contains(point) } }.takeIf { it >= 0 }

    /** Where the chord [chord] is drawn, on its first row where it is an annotation broken over several, or null before the line is. */
    fun boundsOf(chord: Int): Rect? = chordBounds.getOrNull(chord)

    /** Where the chord [chord] is drawn, a box for each row it stands on, or none before the line is. */
    fun rowsOf(chord: Int): List<Rect> = chordRows().getOrNull(chord).orEmpty()

    private fun chordRows() = if (isInline) inlineChordRows() else chordBounds.map(::listOf)

    /**
     * The place in the line's own text nearest [point] (an offset into its words), where a chord set there would hang
     * from, or null before the line is laid out. Every height of a row counts as its words', its chord row included.
     */
    fun positionAt(point: Offset): Int? {
        val layout = layout ?: return null
        val row = layout.getLineForVerticalPosition(point.y)
        val padded = layout.getOffsetForPosition(Offset(point.x, layout.getLineBottom(row) - 1f))
        return writtenPositionOf(padded, paddedPositions, positions)
    }

    /**
     * Whether [point] is over the line's words rather than the chord row over them, or, among the words, than a chord
     * [slop] around, or null before it is laid out.
     */
    fun isOverWords(point: Offset, slop: Float): Boolean? {
        val layout = layout ?: return null
        if (isInline) return chordAt(point, slop) == null
        return point.y >= layout.getLineTop(layout.getLineForVerticalPosition(point.y)) + wordsTop
    }

    /**
     * Where a chord set at [position] of the line's own text would be drawn: hanging from the character there as the
     * drawn chords do, over the chord row of the row of words holding it; null before the line is laid out.
     */
    fun anchorOf(position: Int): ChordAnchor? {
        val layout = layout ?: return null
        val textLength = layout.layoutInput.text.length
        val offset = paddedOffsetOf(position, textLength)
        val isLineRightToLeft = layout.getParagraphDirection(offset) == ResolvedTextDirection.Rtl
        val isRunRightToLeft = if (offset < textLength) layout.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isLineRightToLeft
        val row = layout.getLineForOffset(offset)
        return ChordAnchor(
            x = layout.chordAnchorOf(offset, isRunRightToLeft = isRunRightToLeft, isLineRightToLeft = isLineRightToLeft),
            top = layout.getLineTop(row),
            height = if (isInline) layout.getLineBottom(row) - layout.getLineTop(row) else chordRowHeight,
            isAmongWords = isInline,
            isRightToLeft = isRunRightToLeft,
        )
    }

    /**
     * Whether [position] of the line's own text stands on the first row of its words ([isLast] false) or the last, where
     * Up or Down leaves the line; null before the line is laid out.
     */
    fun isOnEdgeRow(position: Int, isLast: Boolean): Boolean? {
        val layout = layout ?: return null
        val row = layout.getLineForOffset(paddedOffsetOf(position, layout.layoutInput.text.length))
        return if (isLast) row == layout.lineCount - 1 else row == 0
    }

    /** The line is drawn as [inline], its chords among its words, its layout handed over by [placedInline]. */
    fun drawnInline(inline: InlineChordText, rooms: LineWithPictureRooms) {
        this.inline = inline
        placedBy(rooms.placesIn(WordPlaces(inline.pieces.drop(1).map { it.from }, inline.pieces.drop(1).map { it.start })))
    }

    fun placedInline(layout: TextLayoutResult) {
        this.layout = layout
    }

    /**
     * Where the chords among the words are, a box for each row one stands on, since an annotation is broken as words are;
     * worked out as they are asked for, and none in the frame a field typed into is a letter ahead of its line.
     */
    private fun inlineChordRows(): List<List<Rect>> {
        val layout = layout ?: return emptyList()
        val inline = inline?.takeIf { it.text.text == layout.layoutInput.text.text } ?: return emptyList()
        return inline.chordRanges.map(layout::rowBoxesOf)
    }

    private fun paddedOffsetOf(position: Int, textLength: Int): Int {
        val piece = positions.indexOfLast { it <= position }
        val padded = if (piece < 0) position else paddedPositions[piece] + position - positions[piece]
        return padded.coerceIn(0, textLength)
    }

    /**
     * Records the layout of the line of [rooms], drawn as [paddedLine] (that line itself where nothing pads it) under
     * chord rows [chordRowHeight] tall, the words of each starting [wordsTop] under its row's top.
     */
    fun placed(layout: TextLayoutResult, rooms: LineWithPictureRooms, paddedLine: ChordProLine.Lyrics, chordRowHeight: Float, wordsTop: Float) {
        inline = null
        this.layout = layout
        this.wordsTop = wordsTop
        this.chordRowHeight = chordRowHeight
        placedBy(rooms.placesIn(WordPlaces(rooms.line.chords.map { it.position }, paddedLine.chords.map { it.position })))
    }

    private fun placedBy(places: WordPlaces) {
        positions = places.written
        paddedPositions = places.drawn
    }
}

/**
 * Where a chord hangs from ([x]), the chord row's [top] and [height], or those of the row of words it would stand among
 * ([isAmongWords]), and whether its name reads leftwards from [x].
 */
internal data class ChordAnchor(val x: Float, val top: Float, val height: Float, val isRightToLeft: Boolean, val isAmongWords: Boolean = false)

/**
 * The place in a line's written text of [padded], a place in the text as drawn, whose chords stand at [paddedPositions]
 * there and at [positions] in the written text: an offset inside a piece keeps its distance from the piece's chord, the
 * padding closing the piece landing on the next chord's place.
 */
internal fun writtenPositionOf(padded: Int, paddedPositions: List<Int>, positions: List<Int>): Int {
    val piece = paddedPositions.indexOfLast { it <= padded }
    if (piece < 0) return positions.firstOrNull()?.let { padded.coerceAtMost(it) } ?: padded
    val end = positions.getOrNull(piece + 1) ?: Int.MAX_VALUE
    return (positions[piece] + padded - paddedPositions[piece]).coerceAtMost(end)
}
