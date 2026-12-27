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

import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.songLayout.LineWithPictureRooms
import com.pandulapeter.campfire.presentation.ui.songView.hasChordBackground
import com.pandulapeter.campfire.presentation.ui.songView.inlineChordText

/**
 * The line of [rooms] with its chords written into its words in brackets, as the screen writes them ([inlineChordText]): a
 * [line] of words alone, the chords' weight and slant part of its formatting, which is laid out as any line without chords.
 * The brackets stay in the text with a background under a name too, since an import tells the chords by them; they are only
 * left out of the drawing ([hiddenIn]).
 */
internal class PrintInlineChords(private val rooms: LineWithPictureRooms, isRightToLeft: Boolean) {

    private val chords = rooms.line.chords
    private val inline = rooms.line.inlineChordText(background = Color.White, isRightToLeft = isRightToLeft) { Color.Black }
    private val words = WordPlaces(chords.map { it.position }, inline.chordRanges.map { it.last + 1 })

    val line = ChordProLine.Lyrics(
        text = inline.text.text,
        chords = emptyList(),
        formatting = inline.pieces.flatMap { piece ->
            rooms.line.formatting.mapNotNull { range ->
                val start = maxOf(range.start, piece.from)
                val end = minOf(range.end, piece.until)
                if (start < end) range.copy(start = start - piece.from + piece.start, end = end - piece.from + piece.start) else null
            }
        } + chords.indices.mapNotNull { index ->
            val style = when {
                !chords[index].isAnnotation -> Formatting.Style.BOLD
                chords[index].isMark -> return@mapNotNull null
                else -> Formatting.Style.ITALIC
            }
            Formatting(start = inline.chordRanges[index].first, end = inline.chordRanges[index].last + 1, style = style)
        },
        color = rooms.line.color,
        pictures = rooms.line.pictures.map { it.copy(position = words.drawnOf(it.position)) },
    )

    /** Where the words of the line as the song writes it are in [line]. */
    val places = rooms.placesIn(words)

    /** Each chord in [line] with its brackets, which a row's end never cuts in two: an import would read neither half. */
    val chordRanges = inline.chordRanges

    /** Where each chord is written in [line], by its place in the words of the song's line. */
    val chordStarts = rooms.written.chords.indices.associate { rooms.written.chords[it].position to inline.chordRanges[it].first }

    /** The names, within their brackets, of the chords that stand on a background. */
    private val names = chords.indices.filter { hasChordBackground(chords[it]) }.map { index ->
        val range = inline.chordRanges[index]
        line.text.indexOf('[', range.first) + 1 until line.text.lastIndexOf(']', range.last)
    }

    /** The brackets a background stands in for in [fragment] of the text, as offsets into it. */
    fun hiddenIn(fragment: IntRange) = names.flatMap { listOf(it.first - 1, it.last + 1) }.filter { it in fragment }.map { it - fragment.first }

    /** The backgrounds of the names in [fragment], its words at [x], [y] in letters of [size], placed by [layoutOf] it. */
    fun backgroundsIn(fragment: IntRange, x: Float, y: Float, size: Float, layoutOf: (offsets: List<Int>) -> PrintLyricLayout) = names.mapNotNull { name ->
        val first = maxOf(name.first, fragment.first) - fragment.first
        val last = minOf(name.last, fragment.last) - fragment.first
        if (first > last) return@mapNotNull null
        // A chord always reads from the left, whatever its line does, so it ends where its closing bracket starts.
        val (start, end) = layoutOf(listOf(first, last + 1)).anchors
        printChordBackground(x = x + start.x, y = y, width = end.x - start.x, size = size)
    }
}
