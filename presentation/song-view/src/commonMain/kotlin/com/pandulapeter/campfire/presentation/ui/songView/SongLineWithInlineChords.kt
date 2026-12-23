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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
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
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * A lyrics line with its chords written into it in brackets ([LocalChordsInline]), as tall as one with none. In a section
 * sung over a grid ([sung] names the line) the chord the backing plays is lit with the words sung to it, which it stands
 * at the head of, so it needs no light of its own ([rememberSungWordsLight]); those already sung are dimmed ([sungWordsPlayed]).
 * With [LocalChordBackgrounds] a background stands in for a chord's brackets, no wider than they are.
 *
 * Where the line is edited in place (the editor's Visual pane), its [placement], the chord being dragged ([liftedChord]),
 * whose room among the words is left empty, and the [field] its words are typed into are as [SongLineWithChords] has them.
 */
@Composable
internal fun SongLineWithInlineChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    sung: SungLine?,
    placement: LyricLinePlacement? = null,
    liftedChord: Int? = null,
    field: LyricLineField? = null,
) {
    val chordPaint = rememberChordPaint(line)
    val background = MaterialTheme.colorScheme.surface
    val isRightToLeft = lyricsStyle.textDirection == TextDirection.Rtl
    val fontSize = with(LocalDensity.current) { lyricsStyle.fontSize.toPx() }
    val pictureWidth = LocalLinePictureWidth.current
    val rooms = remember(line, fontSize, pictureWidth, textMeasurements) { line.withPictureRooms(fontSize, textMeasurements.paddingWidth, pictureWidth) }
    val pictures = rememberLinePictures(rooms, textMeasurements)
    val style = remember(rooms, lyricsStyle, fontSize, textMeasurements) { lyricsStyleWithPictures(rooms, lyricsStyle, fontSize, textMeasurements) }
    val drawnOf = remember(background, chordPaint, isRightToLeft, fontSize, pictureWidth, textMeasurements) {
        { written: ChordProLine.Lyrics ->
            written.withPictureRooms(fontSize, textMeasurements.paddingWidth, pictureWidth).line.inlineChordText(background = background, isRightToLeft = isRightToLeft, hasBackgrounds = chordPaint.hasBackgrounds, colorOf = chordPaint::colorOf)
        }
    }
    val inline = remember(line, drawnOf) { drawnOf(line) }
    // Said apart from the drawn text, whose chords hold marks that keep them whole and in order, which a screen reader may read out.
    val description = remember(line) { line.withChordsInline() }
    val light = rememberSungWordsLight(sung, inline.sungText)
    val played = rememberSungLinePlayed(sung)
    val change = LocalSongChange.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    if (placement != null) SideEffect { placement.drawnInline(inline, rooms) }
    val onTextLayout: (TextLayoutResult) -> Unit = {
        layout = it
        placement?.placedInline(it)
    }
    // Where the words between the chords are in the text, by the line with room for its pictures.
    val words = remember(rooms, inline) { WordPlaces(rooms.line.chords.map { it.position }, inline.chordRanges.map { it.last + 1 }) }
    val modifier = Modifier
        .fillMaxWidth()
        .semantics { contentDescription = description }
        .lyricMarks(
            line = line,
            layout = { layout },
            places = remember(rooms, words) { rooms.placesIn(words) },
            chords = remember(line, inline) { if (line.chords.isEmpty()) null else ChordNames.Inline(line.chords.map { it.position }, inline.chordRanges) },
            isOpaque = chordPaint.hasBackgrounds,
        )
        .linePictures(pictures, positions = rooms.line.pictures.map { words.drawnOf(it.position) }, color = lyricsColor(line), layout = { layout })
        .inlineChordsFaded(change = change, chordRanges = inline.chordRanges, liftedChord = liftedChord, layout = { layout })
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
        )
    if (field == null) {
        Text(modifier = modifier, text = inline.text, style = style, color = lyricsColor(line), onTextLayout = onTextLayout)
    } else {
        LyricLineFieldWords(
            modifier = modifier,
            field = field,
            drawing = rememberInlineWords(field, drawnOf),
            style = style.copy(color = lyricsColor(line)),
            cursorColor = chordPaint.chordColor,
            onTextLayout = onTextLayout,
        )
    }
}

/**
 * Draws the chords at [chordRanges] of the text as opaque as the [change] has the lyrics' chords, and [liftedChord], which
 * is drawn where it is dragged, not at all, the words untouched. Read
 * only by the drawing, so the chords fading recompose nothing.
 */
private fun Modifier.inlineChordsFaded(change: SongChange, chordRanges: List<IntRange>, liftedChord: Int?, layout: () -> TextLayoutResult?) = drawWithContent {
    val fading = 1f - change.chordAlpha()
    val laidOut = layout()?.takeIf { it.holds(chordRanges) }
    val faded = chordRanges.flatMapIndexed { index, range ->
        val chordFading = if (index == liftedChord) 1f else fading
        if (chordFading > 0f && laidOut != null) laidOut.rowBoxesOf(range).map { it to chordFading } else emptyList()
    }
    drawFading(bounds = Rect(-size.width, 0f, 2 * size.width, size.height), faded = faded) {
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
    val laidOut = layout()?.takeIf { it.holds(chordRanges) } ?: return@drawBehind
    line.chords.forEachIndexed { index, chord ->
        if (!hasChordBackground(chord)) return@forEachIndexed
        val range = chordRanges[index]
        val room = laidOut.getPathForRange(range.first, range.last + 1).getBounds()
        val name = textMeasurements.chordLayout(chord)
        val topLeft = Offset(room.center.x - name.size.width / 2f, laidOut.getLineBaseline(laidOut.getLineForOffset(range.last)) - name.firstBaseline)
        drawChordOnBackground(name, topLeft, chordBackgroundBounds(name, topLeft), color = paint.colorOf(chord), litColor = paint.litColor, lit = litOf(index), alpha = 1f)
    }
}

/** Whether this is a layout of a text with chords at [chordRanges]: a field typed into may be a letter ahead of the line composed. */
private fun TextLayoutResult.holds(chordRanges: List<IntRange>) = chordRanges.all { it.last < layoutInput.text.length }

/** How lit the chord at [chord] of the line [sung] is: as the words sung to it are, which it stands at the head of. */
private fun GridBarLight<SungWords>.litChordOf(sung: SungLine?, chord: Int): Float {
    var lit = 0f
    forEachLit { words, alpha -> if (words.from.line == sung?.line && words.from.chord == chord) lit = alpha }
    return lit
}
