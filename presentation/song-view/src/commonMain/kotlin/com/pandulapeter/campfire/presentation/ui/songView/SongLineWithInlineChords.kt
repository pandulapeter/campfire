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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import com.pandulapeter.campfire.presentation.ui.drawing.ChordNames
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.lyricMarks
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * A lyrics line with its chords written into it in brackets ([LocalChordsInline]), as tall as one with none. In a section
 * sung over a grid ([sung] names the line) the chord the backing plays is lit with the words sung to it, which it stands
 * at the head of, so it needs no light of its own ([rememberSungWordsLight]); those already sung are dimmed ([sungWordsPlayed]).
 * With [LocalChordBackgrounds] a background stands in for a chord's brackets, no wider than they are.
 */
@Composable
internal fun SongLineWithInlineChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    sung: SungLine?,
) {
    val chordPaint = rememberChordPaint(line)
    val background = MaterialTheme.colorScheme.surface
    val isRightToLeft = lyricsStyle.textDirection == TextDirection.Rtl
    val inline = remember(line, background, chordPaint, isRightToLeft) {
        line.inlineChordText(background = background, isRightToLeft = isRightToLeft, hasBackgrounds = chordPaint.hasBackgrounds, colorOf = chordPaint::colorOf)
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
            .lyricMarks(
                line = line,
                layout = { layout },
                places = remember(line, inline) { WordPlaces(line.chords.map { it.position }, inline.chordRanges.map { it.last + 1 }) },
                chords = remember(line, inline) { if (line.chords.isEmpty()) null else ChordNames.Inline(line.chords.map { it.position }, inline.chordRanges) },
                isOpaque = chordPaint.hasBackgrounds,
            )
            .inlineChordsFaded(change = change, chordRanges = inline.chordRanges, layout = { layout })
            .sungWordsPlayed(played = played, layout = { layout }, positionOf = inline.sungText::positionOf)
            .sungWords(
                light = light,
                sung = sung,
                layout = { layout },
                colorOf = { it.colorOn(background, chordPaint.chordColor) },
                litColor = chordPaint.litColor,
                positionOf = inline.sungText::positionOf,
            )
            .then(
                if (chordPaint.hasBackgrounds) {
                    Modifier.inlineChordBackgrounds(line, inline.chordRanges, chordPaint, textMeasurements, layout = { layout }, litOf = { chord -> light?.litChordOf(sung, chord) ?: 0f })
                } else {
                    Modifier
                },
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

/**
 * Draws the chords of [line] at [chordRanges] of the text over it, each on its background ([drawChordOnBackground]) in the
 * room the text leaves it, a sliver of the page between it and the words on either side.
 */
private fun Modifier.inlineChordBackgrounds(
    line: ChordProLine.Lyrics,
    chordRanges: List<IntRange>,
    paint: ChordPaint,
    textMeasurements: SongTextMeasurements,
    layout: () -> TextLayoutResult?,
    litOf: (chord: Int) -> Float,
) = drawBehind {
    val laidOut = layout() ?: return@drawBehind
    line.chords.forEachIndexed { index, chord ->
        if (!hasChordBackground(chord)) return@forEachIndexed
        val range = chordRanges[index]
        val room = laidOut.getPathForRange(range.first, range.last + 1).getBounds()
        val name = textMeasurements.chordLayout(chord)
        val topLeft = Offset(room.center.x - name.size.width / 2f, laidOut.getLineBaseline(laidOut.getLineForOffset(range.last)) - name.firstBaseline)
        drawChordOnBackground(name, topLeft, chordBackgroundBounds(name, topLeft), color = paint.colorOf(chord), litColor = paint.litColor, lit = litOf(index), alpha = 1f)
    }
}

/** How lit the chord at [chord] of the line [sung] is: as the words sung to it are, which it stands at the head of. */
private fun GridBarLight<SungWords>.litChordOf(sung: SungLine?, chord: Int): Float {
    var lit = 0f
    forEachLit { words, alpha -> if (words.from.line == sung?.line && words.from.chord == chord) lit = alpha }
    return lit
}
