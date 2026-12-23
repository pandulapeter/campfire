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
 * The line with room for its pictures, set [em] high, in padding [paddingWidth] wide. The room is a run of no-break spaces
 * closed in by a [PADDING_MARK]: it goes with the word the picture is written against, a row neither starts nor ends
 * inside it, and it is not trimmed at a row's end. Where [marksPadding] it is also opened by one, as
 * [padLyricsToFitChords] marks its own, and closed by two, since what follows may be such a run too.
 */
internal fun ChordProLine.Lyrics.withPictureRooms(em: Float, paddingWidth: Float, marksPadding: Boolean = false): LineWithPictureRooms {
    val boxes = pictureBoxes(em)
    val rooms = boxes.map { box ->
        val count = if (paddingWidth > 0f) ceil(box.advance / paddingWidth).toInt() else 0
        when {
            count <= 0 -> ""
            marksPadding -> PADDING_MARK + PADDING.toString().repeat(count) + PADDING_MARK + PADDING_MARK
            else -> PADDING.toString().repeat(count) + PADDING_MARK
        }
    }
    if (rooms.all { it.isEmpty() }) return LineWithPictureRooms(written = this, line = this, boxes = boxes, places = null)
    val starts = IntArray(pictures.size)
    val roomed = StringBuilder()
    var copied = 0
    pictures.forEachIndexed { index, picture ->
        roomed.append(text, copied, picture.position)
        copied = picture.position
        starts[index] = roomed.length
        roomed.append(rooms[index])
    }
    roomed.append(text, copied, text.length)

    /** How far the rooms move [position], those written at it counting where [countsRoomAt] says so of the picture. */
    fun moved(position: Int, countsRoomAt: (picture: Int) -> Boolean) =
        position + pictures.indices.filter { pictures[it].position < position || pictures[it].position == position && countsRoomAt(it) }.sumOf { rooms[it].length }
    return LineWithPictureRooms(
        written = this,
        line = copy(
            text = roomed.toString(),
            chords = chords.map { chord -> chord.copy(position = moved(chord.position) { pictures[it].isBeforeChords }) },
            formatting = formatting.map { range -> range.copy(start = moved(range.start) { true }, end = moved(range.end) { false }) },
            pictures = pictures.mapIndexed { index, picture -> picture.copy(position = starts[index]) },
        ),
        boxes = boxes,
        places = WordPlaces(written = pictures.map { it.position }, drawn = pictures.indices.map { starts[it] + rooms[it].length }),
    )
}

/** The rooms this line, [written] with rooms for its pictures ([withPictureRooms]), has in its text, each with where it starts. */
internal fun ChordProLine.Lyrics.roomsAddedTo(written: ChordProLine.Lyrics): List<Pair<Int, String>> = pictures.indices.mapNotNull { index ->
    val start = pictures[index].position
    val wordsAfter = (written.pictures.getOrNull(index + 1)?.position ?: written.text.length) - written.pictures[index].position
    val end = (pictures.getOrNull(index + 1)?.position ?: text.length) - wordsAfter
    if (end > start) start to text.substring(start, end) else null
}
