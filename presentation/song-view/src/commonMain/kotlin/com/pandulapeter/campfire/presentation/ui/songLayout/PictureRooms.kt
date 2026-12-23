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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A line of lyrics with room in its text for the pictures among its words: [line] is [written] with padding where each of
 * them is, its chords and formatting moved with the words and each picture's position the start of its room, [boxes] what
 * is drawn there, and [places] where the characters of [written] are in the text of [line], null where the two are one.
 */
internal class LineWithPictureRooms(
    val written: ChordProLine.Lyrics,
    val line: ChordProLine.Lyrics,
    val boxes: List<InlinePictureBox>,
    val places: WordPlaces?,
) {
    /** Where the characters of [written] are in a text that [line]'s are placed in by [drawn]. */
    fun placesIn(drawn: WordPlaces) = places?.then(drawn) ?: drawn
}

/**
 * The line with room for its pictures, set [em] high in a column [columnWidth] wide, in padding [paddingWidth] wide. The room
 * is a run of no-break spaces closed in by a [PADDING_MARK]: it goes with the word the picture is written against, a row
 * neither starts nor ends inside it, and it is not trimmed at a row's end. Where [marksPadding] it is also opened by one, as
 * [padLyricsToFitChords] marks its own, and closed by two, since what follows may be such a run too.
 *
 * A row may end between two pictures side by side, and on either side of one more than half as wide as a picture can be,
 * which no row may have the room for together with its word.
 */
internal fun ChordProLine.Lyrics.withPictureRooms(
    em: Float,
    paddingWidth: Float,
    columnWidth: Float = Float.POSITIVE_INFINITY,
    marksPadding: Boolean = false,
): LineWithPictureRooms {
    val boxes = pictureBoxes(em, columnWidth)
    val widest = widestLinePicture(em, columnWidth)
    val counts = boxes.map { box -> if (paddingWidth > 0f) minOf(ceil(box.advance / paddingWidth), floor(columnWidth / paddingWidth)).toInt() else 0 }
    if (counts.all { it <= 0 }) return LineWithPictureRooms(written = this, line = this, boxes = boxes, places = null)
    val isWide = boxes.map { it.advance > widest / 2 }
    fun isBeside(index: Int, other: Int) = pictures.getOrNull(other)?.position == pictures[index].position && counts[other] > 0
    val leads = pictures.indices.map { index -> if (isWide[index] && !isBeside(index, index - 1) && text.isWordAt(pictures[index].position - 1)) BREAK_OPPORTUNITY.toString() else "" }
    val rooms = pictures.indices.map { index ->
        val padding = PADDING.toString().repeat(counts[index].coerceAtLeast(0))
        val end = if (isBeside(index, index + 1) || isWide[index] && text.isWordAt(pictures[index].position)) BREAK_OPPORTUNITY.toString() else ""
        when {
            padding.isEmpty() -> ""
            marksPadding -> PADDING_MARK + padding + PADDING_MARK + PADDING_MARK + end
            else -> padding + PADDING_MARK + end
        }
    }
    val starts = IntArray(pictures.size)
    val roomed = StringBuilder()
    var copied = 0
    pictures.forEachIndexed { index, picture ->
        roomed.append(text, copied, picture.position).append(leads[index])
        copied = picture.position
        starts[index] = roomed.length
        roomed.append(rooms[index])
    }
    roomed.append(text, copied, text.length)

    /** How far the rooms move [position], those written at it counting where [countsRoomAt] says so of the picture. */
    fun moved(position: Int, countsRoomAt: (picture: Int) -> Boolean) =
        position + pictures.indices.filter { pictures[it].position < position || pictures[it].position == position && countsRoomAt(it) }.sumOf { leads[it].length + rooms[it].length }
    return LineWithPictureRooms(
        written = this,
        line = copy(
            text = roomed.toString(),
            // One that stands over a picture goes to the next row with it.
            chords = chords.map { chord ->
                val lead = pictures.indices.firstOrNull { pictures[it].position == chord.position && !pictures[it].isBeforeChords }?.let { leads[it].length } ?: 0
                chord.copy(position = moved(chord.position) { pictures[it].isBeforeChords } + lead)
            },
            formatting = formatting.map { range -> range.copy(start = moved(range.start) { true }, end = moved(range.end) { false }) },
            pictures = pictures.mapIndexed { index, picture -> picture.copy(position = starts[index]) },
        ),
        boxes = boxes,
        places = WordPlaces(written = pictures.map { it.position }, drawn = pictures.indices.map { starts[it] + rooms[it].length }),
    )
}

/**
 * What this line, [written] with rooms for its pictures ([withPictureRooms]), has in its text besides its words, in
 * order, each with where it starts.
 */
internal fun ChordProLine.Lyrics.roomsAddedTo(written: ChordProLine.Lyrics): List<Pair<Int, String>> = buildList {
    // Where the words before each picture end in the line, which only a place to break the row at may keep from its room.
    val wordsEnds = pictures.indices.map { index ->
        val start = pictures[index].position
        val isLed = written.pictures[index].position.let { it > 0 && written.text[it - 1] != BREAK_OPPORTUNITY } && written.pictures.getOrNull(index - 1)?.position != written.pictures[index].position
        if (isLed && text[start - 1] == BREAK_OPPORTUNITY) start - 1 else start
    }
    pictures.indices.forEach { index ->
        val start = pictures[index].position
        if (wordsEnds[index] < start) add(wordsEnds[index] to text.substring(wordsEnds[index], start))
        val wordsAfter = (written.pictures.getOrNull(index + 1)?.position ?: written.text.length) - written.pictures[index].position
        val end = (wordsEnds.getOrNull(index + 1) ?: text.length) - wordsAfter
        if (end > start) add(start to text.substring(start, end))
    }
}

/**
 * Whether a row could not break beside the character at [index]: neither at a space nor where the song itself writes a
 * [BREAK_OPPORTUNITY].
 */
private fun String.isWordAt(index: Int) = getOrNull(index)?.let { !it.isWhitespace() && it != BREAK_OPPORTUNITY } == true
