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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.lyricMarks
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * A lyrics line with its chords written into it in brackets ([LocalChordsInline]), as tall as one with none. In a section
 * sung over a grid ([sung] names the line) the chord the backing plays is lit with the words sung to it, which it stands
 * at the head of, so it needs no light of its own ([rememberSungWordsLight]); those already sung are dimmed ([sungWordsPlayed]).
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
    val isRightToLeft = lyricsStyle.textDirection == TextDirection.Rtl
    val inline = remember(line, background, chordColor, annotationColor, isRightToLeft) {
        line.inlineChordText(background = background, isRightToLeft = isRightToLeft) { chord ->
            if (chord.isAnnotation) annotationColor else chord.color?.let { writtenColorOn(background, it) } ?: chordColor
        }
    }
    // Said apart from the drawn text, whose chords hold marks that keep them whole and in order, which a screen reader may read out.
    val description = remember(line) { line.withChordsInline() }
    val light = rememberSungWordsLight(sung, inline.sungText)
    val played = rememberSungLinePlayed(sung)
    val change = LocalSongChange.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
            .lyricMarks(line = line, layout = { layout }, places = remember(line, inline) { WordPlaces(line.chords.map { it.position }, inline.chordRanges.map { it.last + 1 }) })
            .inlineChordsFaded(change = change, chordRanges = inline.chordRanges, layout = { layout })
            .sungWordsPlayed(played = played, layout = { layout }, positionOf = inline.sungText::positionOf)
            .sungWords(
                light = light,
                sung = sung,
                layout = { layout },
                colorOf = { it.colorOn(background, chordColor) },
                litColor = MaterialTheme.colorScheme.secondaryContainer,
                positionOf = inline.sungText::positionOf,
            ),
        text = inline.text,
        style = lyricsStyle,
        color = lyricsColor(line),
        onTextLayout = { layout = it },
    )
}

/**
 * Draws the chords at [chordRanges] of the text as opaque as the [change] has the lyrics' chords, the words untouched. Read
 * only by the drawing, so the chords fading recompose nothing.
 */
private fun Modifier.inlineChordsFaded(change: SongChange, chordRanges: List<IntRange>, layout: () -> TextLayoutResult?) = drawWithContent {
    val fading = 1f - change.chordAlpha()
    val chords = if (fading > 0f) layout()?.let { laidOut -> chordRanges.flatMap(laidOut::rowBoxesOf) }.orEmpty() else emptyList()
    drawFading(bounds = Rect(-size.width, 0f, 2 * size.width, size.height), faded = chords.map { it to fading }) {
        this@drawWithContent.drawContent()
    }
}
