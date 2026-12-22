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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * A first-pass inline chord renderer: chords are written into the lyric line in ChordPro brackets instead of being drawn
 * above it. The inserted chord names are mapped around so the backing can still light the lyric words they belong to.
 */
@Composable
internal fun SongLineWithInlineChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    sung: SungLine?,
) {
    val chordColor = LocalSecondAccentColor.current
    val annotationColor = MaterialTheme.colorScheme.onSurfaceVariant
    val background = MaterialTheme.colorScheme.surface
    val litColor = MaterialTheme.colorScheme.secondaryContainer
    val writtenChordColors = remember(line.chords, background) {
        line.chords.mapNotNull { it.color }.distinct().associateWith { writtenColorOn(background, it) }
    }
    val inline = remember(line, background, chordColor, annotationColor, writtenChordColors) {
        line.withChordsInlineText(
            background = background,
            chordColor = chordColor,
            annotationColor = annotationColor,
            writtenChordColors = writtenChordColors,
        )
    }
    val light = rememberSungWordsLight(sung, line)
    val played = rememberSungLinePlayed(sung)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val positionOf = remember(inline) { { place: SungWordPlace -> inline.positionOf(place.position) } }
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .sungWordsPlayed(played = played, layout = { layout }, positionOf = positionOf)
            .sungWords(
                light = light,
                sung = sung,
                layout = { layout },
                colorOf = { it.colorOn(background, chordColor) },
                litColor = litColor,
                positionOf = positionOf,
            ),
        text = inline.text,
        style = lyricsStyle,
        color = lyricsColor(line),
        onTextLayout = { if (light != null || played != null) layout = it },
    )
}

internal class InlineChordText(
    val text: AnnotatedString,
    private val placeOffsets: IntArray,
) {

    fun positionOf(lyricOffset: Int) = placeOffsets[lyricOffset.coerceIn(placeOffsets.indices)].coerceAtLeast(0)
}

internal fun ChordProLine.Lyrics.withChordsInlineText(
    background: Color,
    chordColor: Color,
    annotationColor: Color,
    writtenChordColors: Map<Int, Color>,
): InlineChordText {
    val placeOffsets = IntArray(text.length + 1) { -1 }
    val lyricStarts = IntArray(text.length + 1) { -1 }
    val lyricEnds = IntArray(text.length + 1) { -1 }
    val builder = AnnotatedString.Builder()
    fun appendLyrics(from: Int, to: Int) {
        for (index in from until to) {
            if (placeOffsets[index] < 0) placeOffsets[index] = builder.length
            if (lyricStarts[index] < 0) lyricStarts[index] = builder.length
            builder.append(text[index])
            lyricEnds[index + 1] = builder.length
        }
        if (placeOffsets[to] < 0) placeOffsets[to] = builder.length
        if (lyricEnds[to] < 0) lyricEnds[to] = builder.length
    }
    var start = 0
    chords.sortedBy { it.position }.forEach { chord ->
        val position = chord.position.coerceIn(start, text.length)
        appendLyrics(start, position)
        if (placeOffsets[position] < 0) placeOffsets[position] = builder.length
        if (lyricEnds[position] < 0) lyricEnds[position] = builder.length
        val chordStart = builder.length
        if (chord.isMark) {
            builder.append(chord.name)
        } else {
            builder.append('[')
            builder.append(chord.name)
            builder.append(']')
        }
        if (lyricStarts[position] < 0) lyricStarts[position] = builder.length
        builder.addStyle(
            style = if (chord.isAnnotation) {
                SpanStyle(color = annotationColor, fontStyle = FontStyle.Italic)
            } else {
                SpanStyle(color = chord.color?.let(writtenChordColors::get) ?: chordColor, fontWeight = FontWeight.Bold)
            },
            start = chordStart,
            end = builder.length,
        )
        start = if (chord.isMark) minOf(position + chord.name.length, text.length) else position
    }
    appendLyrics(start, text.length)
    formattingSpans(formatting, background).forEach { span ->
        val start = lyricStarts[span.start.coerceIn(lyricStarts.indices)]
        val end = lyricEnds[span.end.coerceIn(lyricEnds.indices)]
        if (start in 0 until end) builder.addStyle(span.item, start, end)
    }
    return InlineChordText(builder.toAnnotatedString(), placeOffsets)
}
