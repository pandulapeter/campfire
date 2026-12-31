/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * Where a row of [line], padded to fit its chords, may end: after a word, and between two chords at a word boundary, but
 * never before a mark, which says what is before it is repeated or ends.
 *
 * Two of these places would part a chord from what it stands over, so they are left out:
 * - under a chord's name, whose rest would be past the column's edge, cut off (the `C#m` of a `C#m7`) or pushed back off
 *   its syllable;
 * - before a chord without words of its own (`play [D7]`), which would stand over an empty row, away from the word it is
 *   played after.
 *
 * Each only while what then stays together, from the last place a row may end to the next one, padding and all, is no wider
 * than [widest], which every column has room for: what is wider than its column is broken inside a word.
 *
 * A name whose room is wider than [widest] by itself (a long annotation) has a column's room or not whatever is broken under it,
 * so only the words under it are counted, not their padding, and no chord is kept beside it: those of the pieces [isWide] names.
 *
 * [chordWidths] are those of the names, [pieceWidths] those of the lyrics under each chord with the padding that counts, [isPadded]
 * whether a piece has any, and [widthOfExtraPadding] that of what else is added between two offsets of the text.
 */
internal class RowBreaks(
    private val line: ChordProLine.Lyrics,
    private val chordWidths: List<Float>,
    private val pieceWidths: FloatArray,
    private val isPadded: (piece: Int) -> Boolean,
    private val isWide: (piece: Int) -> Boolean,
    private val widthOfExtraPadding: (from: Int, until: Int) -> Float,
    private val widest: Float,
    private val measureWidth: (String) -> Float,
    paragraphDirection: WritingDirection?,
) {
    private val text = line.text
    private val lastPiece = line.chords.lastIndex
    private val isKeptSpace = BooleanArray(text.length)
    private val isBrokenAfterPiece = BooleanArray(line.chords.size)

    /** Whether the end of a piece is drawn, padding or the spaces a name reaches over, rather than left out at a row's end. */
    private val isEndDrawn = BooleanArray(line.chords.size, isPadded)
    private val canReorderNumbers = paragraphDirection == WritingDirection.RIGHT_TO_LEFT || text.any { isStrongRtl(it.code) }

    // The last piece whose name was found to end over the words before a place, so that no more of it is measured.
    private var lastCovered = -1

    init {
        val places = places()
        var runStart: Place? = null
        // That of what is kept together so far, from [runStart] on; it is only measured where a break may be left out.
        var runWidth = 0f
        var isRunMeasured = false
        places.forEachIndexed { index, place ->
            if ((isUnderName(place) || isBeforeWordlessChord(place)) && !isBetweenNumbers(place.offset)) {
                if (!isRunMeasured) runWidth = widthBetween(runStart, place)
                isRunMeasured = true
                val next = places.getOrNull(index + 1) ?: Place(lastPiece, text.length)
                if (runWidth + widthBetween(place, next, isTrimmed = true) <= widest) {
                    runWidth += widthBetween(place, next)
                    keepSpacesBefore(place.offset, from = startOf(place.piece))
                    if (isPieceEnd(place)) isBrokenAfterPiece[place.piece] = false
                    return@forEachIndexed
                }
            }
            runStart = place
            isRunMeasured = false
        }
    }

    /** Whether the space at [offset] of the text is one no row ends at. */
    fun isKept(offset: Int) = isKeptSpace[offset]

    /** Whether a row may end after the lyrics under the chord at [piece], whatever they end in. */
    fun isBrokenAfter(piece: Int) = isBrokenAfterPiece[piece]

    /** Where a row may end: before [offset] of the text, in the lyrics under the chord at [piece], or before the first (-1). */
    private class Place(val piece: Int, val offset: Int)

    private fun startOf(piece: Int) = if (piece < 0) 0 else line.chords[piece].position

    private fun endOf(piece: Int) = line.chords.getOrNull(piece + 1)?.position ?: text.length

    private fun isPieceEnd(place: Place) = place.piece in 0 until lastPiece && place.offset == endOf(place.piece)

    // The name of a chord may reach past its words over the space after them, which a row's end would leave out otherwise.
    private fun reachesOverLastSpaces(piece: Int, firstWord: Int): Boolean {
        val end = endOf(piece)
        if (isPadded(piece) || firstWord == end || !isSpace(end - 1) || isBetweenNumbers(end)) return false
        return pieceWidths[piece] - measureWidth(text.substring(startOf(piece), end).takeLastWhile(Char::isWhitespace)) < chordWidths[piece]
    }

    private fun isSpace(offset: Int) = text.getOrNull(offset)?.isWhitespace() == true

    private fun places() = buildList {
        for (piece in -1..lastPiece) {
            val start = startOf(piece)
            val end = endOf(piece)
            if (piece >= 0 && line.chords.getOrNull(piece + 1)?.isMark == true) {
                for (offset in start until end) isKeptSpace[offset] = isSpace(offset)
                continue
            }
            var firstWord = start
            while (firstWord < end && isSpace(firstWord)) firstWord++
            val isPadded = piece >= 0 && isPadded(piece)
            if (isPadded) {
                for (offset in start until firstWord) isKeptSpace[offset] = true
                keepSpacesBefore(end, from = firstWord)
            } else if (piece >= 0 && reachesOverLastSpaces(piece, firstWord)) {
                keepSpacesBefore(end, from = firstWord)
                isEndDrawn[piece] = true
            }
            for (offset in (if (isPadded) firstWord else start) + 1 until end) if (isSpace(offset - 1) && !isSpace(offset)) add(Place(piece, offset))
            if (piece == lastPiece) continue
            if (piece < 0) {
                if (isSpace(end - 1)) add(Place(piece, end))
            } else if (end == 0 || isSpace(end - 1) || isSpace(end)) {
                isBrokenAfterPiece[piece] = true
                add(Place(piece, end))
            }
        }
    }

    private fun isUnderName(place: Place): Boolean {
        val piece = place.piece
        if (piece < 0 || piece == lastCovered || place.offset == endOf(piece)) return false
        return (measureWidth(text.substring(startOf(piece), place.offset).trimEnd()) < chordWidths[piece]).also { if (!it) lastCovered = piece }
    }

    private fun isBeforeWordlessChord(place: Place) = place.piece < lastPiece && place.offset == endOf(place.piece) &&
        !isWide(place.piece + 1) && (place.piece < 0 || !isWide(place.piece)) &&
        text.substring(place.offset, endOf(place.piece + 1)).isBlank() && !text.substring(startOf(place.piece), place.offset).isBlank()

    // A no-break space between two numbers makes one of them, which is read left to right in a line of any direction.
    private fun isBetweenNumbers(end: Int) = canReorderNumbers && text.getOrNull(end - 2)?.isDigit() == true && text.getOrNull(end)?.isDigit() == true

    private fun keepSpacesBefore(end: Int, from: Int) {
        var offset = end - 1
        while (offset >= from && isSpace(offset)) isKeptSpace[offset--] = true
    }

    /** The width of what is between two places, from the line's start where [from] is null, less the spaces at its end where [isTrimmed]. */
    private fun widthBetween(from: Place?, until: Place, isTrimmed: Boolean = false): Float {
        val first = if (from == null) -1 else if (from.offset == endOf(from.piece)) from.piece + 1 else from.piece
        var width = 0f
        for (piece in first..until.piece) {
            val start = if (piece == from?.piece) from.offset else startOf(piece)
            val end = if (piece == until.piece) until.offset else endOf(piece)
            width += widthOfExtraPadding(start, end) + widthOf(piece, start, end, isTrimmed = isTrimmed && piece == until.piece)
        }
        return width
    }

    // The end of a piece is what is left of the whole of it, its padding with it.
    private fun widthOf(piece: Int, start: Int, end: Int, isTrimmed: Boolean): Float = when {
        piece >= 0 && end == endOf(piece) && (!isTrimmed || isEndDrawn[piece]) ->
            pieceWidths[piece] - if (start == startOf(piece)) 0f else measureWidth(text.substring(startOf(piece), start))
        isTrimmed -> measureWidth(text.substring(start, end).trimEnd())
        else -> measureWidth(text.substring(start, end))
    }
}
