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

import com.pandulapeter.campfire.presentation.ui.songView.model.isBlank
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.drawing.ChordNames
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.lyricMarks
import com.pandulapeter.campfire.presentation.ui.songLayout.ContinuationTextIndent
import com.pandulapeter.campfire.presentation.ui.songLayout.extraRoom
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.songLayout.widestLinePicture
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * The lyrics are laid out with a line height that leaves room for the chords above every (wrapped) row that holds one
 * ([ChordedText]), which are then drawn at the horizontal position of the character they are attached to.
 * Whenever a chord is wider than the piece of lyrics beneath it, that piece is padded with non-breaking spaces so
 * that consecutive chords never overlap and the line wraps before the chords would run off the edge.
 * The chords are kept apart in the direction the line runs: a line whose content is right to left is drawn from the
 * right edge leftwards. Each chord hangs from its character in the direction of the run it lands in ([chordLeft]), so in
 * a right-to-left line a chord hangs to the left of a Hebrew letter and to the right of a Latin one.
 *
 * With [LocalChordBackgrounds] each chord is drawn on a background, which hangs into the room around its name, so only chords
 * that nearly touch move their words further apart ([chordGapOf]).
 *
 * In a section sung over a grid ([sung] names the line) the chord the backing plays is lit behind its name, as a grid's
 * bar is ([rememberSungChordLight]), and the words sung to it are drawn in its colour over the same light ([rememberSungWordsLight]),
 * those already sung dimmed with their chords ([sungWordsPlayed]).
 * Where the line is edited in place ([placement], the editor's Visual pane), where its words and chords landed is
 * handed over as they are drawn, and a chord being dragged ([liftedChord]) is left out of the drawing. A line with no
 * chord keeps a chord row of [emptyChordRowHeight] over each row of its words there, and a line whose words are typed
 * into ([field]) is that field, drawn as the line is, its chords over it.
 */
@Composable
internal fun SongLineWithChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    sung: SungLine? = null,
    placement: LyricLinePlacement? = null,
    liftedChord: Int? = null,
    emptyChordRowHeight: Int = 0,
    field: LyricLineField? = null,
) {
    val density = LocalDensity.current
    val background = MaterialTheme.colorScheme.surface
    val chordPaint = rememberChordPaint(line)
    val light = rememberSungChordLight(sung)
    val wordsLight = rememberSungWordsLight(sung, SungText(line.text.length))
    val played = rememberSungLinePlayed(sung)
    val change = LocalSongChange.current
    val showsChangeLines = LocalChordChangeLines.current
    val chordLayouts = remember(line, textMeasurements) { line.chords.map(textMeasurements::chordLayout) }
    val paragraphDirection = if (lyricsStyle.textDirection == TextDirection.Rtl) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT
    val fontSize = with(density) { lyricsStyle.fontSize.toPx() }
    val rooms = rememberPictureRooms(line, fontSize, textMeasurements)
    val pictures = rememberLinePictures(rooms, textMeasurements)
    val padOf = rememberPadding(lyricsStyle, textMeasurements, chordPaint.hasBackgrounds, paragraphDirection)
    val paddedLine = remember(line, padOf) { padOf(line).padded }
    val chordLineHeight = chordLayouts.maxOfOrNull { it.size.height } ?: emptyChordRowHeight
    // A line being typed into keeps the room of its words even once they are all taken, so the caret has a row to stand in.
    val keepsWords = field != null || line.chords.isEmpty() || line.pictures.isNotEmpty()
    val lyricsLeading = (textMeasurements.lyricsLineHeight - textMeasurements.lyricsTextHeight).coerceAtLeast(0)
    val chordDistance = if (chordLineHeight == 0) 0f else fontSize * LocalChordDistance.current
    val distance = chordDistance + rooms.boxes.extraRoom(fontSize, textMeasurements.lyricsAscent, chordDistance, chordLineHeight.toFloat())
    // Words with no chord row over them have nothing to be lifted towards.
    val lift = remember(line.text, lyricsStyle, lyricsLeading, chordLineHeight, density) {
        if (chordLineHeight == 0) 0f else chordedLyricsLift(line.text, fontSize = fontSize, leading = lyricsLeading.toFloat())
    }
    val style = remember(line, lyricsStyle, textMeasurements, chordLineHeight, distance, lyricsLeading, lift, density, keepsWords) {
        chordedLyricsStyleOf(line, lyricsStyle, textMeasurements, chordLineHeight, distance, lyricsLeading, lift, density, keepsWords)
    }
    var lyricsLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // The chords are drawn rather than composed, so a screen reader would read the padded lyrics alone. It is given
    // the line the way ChordPro writes it instead, each chord in brackets where it falls.
    val description = remember(line) { line.withChordsInline() }
    // The words are placed by their chords as padded, since the padding moves every word after a wide chord.
    val positionOf = remember(rooms, paddedLine) { { place: SungWordPlace -> paddedLine.chords.getOrNull(place.chord)?.position ?: rooms.places?.drawnOf(place.position) ?: place.position } }
    val places = remember(rooms, paddedLine) { rooms.placesIn(WordPlaces(rooms.line.chords.map { it.position }, paddedLine.chords.map { it.position })) }
    val chordPositions = remember(paddedLine) { paddedLine.chords.map { it.position } }
    val modifier = Modifier
        .fillMaxWidth()
        .semantics { contentDescription = description }
        .lyricMarks(
            line = line,
            layout = { lyricsLayout },
            places = places,
            chords = remember(line, chordLayouts) { if (line.chords.isEmpty()) null else ChordNames.Above(line.chords.map { it.position }, chordLayouts) },
            isOpaque = chordPaint.hasBackgrounds,
        )
        .linePictures(pictures, positions = paddedLine.pictures.map { it.position }, color = lyricsColor(line), layout = { lyricsLayout })
        .sungWordsPlayed(played = played, layout = { lyricsLayout }, overhang = chordOverhang(lyricsStyle), positionOf = positionOf)
        .drawBehind {
            val layout = lyricsLayout ?: return@drawBehind
            // Read here rather than in composition, so that the chords fading with a change draw this line again
            // rather than compose it.
            val chordAlpha = change.chordAlpha()
            val chordBounds = drawChords(
                layout = layout,
                paddedLine = paddedLine,
                chordLayouts = chordLayouts,
                liftedChord = liftedChord,
                paint = chordPaint,
                litOf = { index -> light?.alphaOf(index) ?: 0f },
                alpha = chordAlpha,
                // The words have their leading and their lift under them, so a change line ends where they do.
                changeLinesBottomInset = if (showsChangeLines) lyricsLeading + lift else null,
            )
            if (placement != null) placement.chordBounds = chordBounds
        }
        .sungWords(
            light = wordsLight,
            sung = sung,
            layout = { lyricsLayout },
            colorOf = { it.colorOn(background, chordPaint.chordColor) },
            litColor = chordPaint.litColor,
            rowOf = { index ->
                if (hasChordRow(index, chordPositions)) sungWordsRow(
                    top = getLineTop(index),
                    bottom = getLineBottom(index),
                    chordLineHeight = chordLineHeight.toFloat(),
                    lyricsLineHeight = textMeasurements.lyricsLineHeight.toFloat(),
                    lyricsLeading = lyricsLeading.toFloat(),
                    lift = lift,
                ) else textMeasurements.lyricsRowAround(getLineBaseline(index))
            },
            positionOf = positionOf,
        )
    val onTextLayout: (TextLayoutResult) -> Unit = { layout ->
        lyricsLayout = layout
        placement?.placed(layout, rooms, paddedLine, chordRowHeight = chordLineHeight.toFloat(), wordsTop = chordLineHeight + distance - lift)
    }
    val color = lyricsColor(line)
    when {
        field != null -> LyricLineFieldWords(
            modifier = modifier,
            field = field,
            drawing = rememberPaddedWords(field, padOf, background),
            style = style.copy(color = color),
            cursorColor = chordPaint.chordColor,
            onTextLayout = onTextLayout,
        )
        // Every row keeps its chord row where chords are set, which is where they are dropped, and so does the hint of an
        // empty part, which has none yet and is to stand where the words typed in its place will.
        placement != null || line.chords.isEmpty() || LocalKeepsChordRows.current -> Text(modifier = modifier, text = rememberFormattedText(paddedLine), style = style, color = color, onTextLayout = onTextLayout)
        else -> ChordedText(modifier, paddedLine, chordPositions, rooms.boxes, style, color, textMeasurements, layout = { lyricsLayout }, onTextLayout = onTextLayout)
    }
}

/** Makes room in a line for its pictures, then for its chords: for the line drawn, and for each state of one typed into. */
@Composable
private fun rememberPadding(
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    hasBackgrounds: Boolean,
    paragraphDirection: WritingDirection,
): (ChordProLine.Lyrics) -> PaddedLine {
    val density = LocalDensity.current
    val fontSize = with(density) { lyricsStyle.fontSize.toPx() }
    val gap = density.chordGapOf(fontSize, hasBackgrounds)
    val pictureWidth = LocalLinePictureWidth.current
    return remember(textMeasurements, fontSize, pictureWidth, gap, paragraphDirection) {
        { written ->
            val roomed = written.withPictureRooms(fontSize, textMeasurements.paddingWidth, pictureWidth).line
            val padded = if (roomed.chords.isEmpty()) {
                roomed
            } else {
                roomed.padLyricsToFitChords(
                    chordWidths = roomed.chords.map { textMeasurements.chordLayout(it).size.width.toFloat() },
                    gap = gap,
                    paddingWidth = textMeasurements.paddingWidth,
                    measureWidth = textMeasurements::fragmentWidth,
                    widestJoined = widestLinePicture(em = fontSize, columnWidth = pictureWidth),
                    paragraphDirection = paragraphDirection,
                )
            }
            PaddedLine(roomed = roomed, padded = padded)
        }
    }
}

/** The lyrics' style on a line with chords: as tall as its chords and words and the [distance] between them, the words [lift] nearer to the chords, and the rows it goes on in set in. */
internal fun chordedLyricsStyleOf(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    chordLineHeight: Int,
    distance: Float,
    lyricsLeading: Int,
    lift: Float,
    density: Density,
    keepsWords: Boolean,
): TextStyle {
    // Lines without any lyrics (e.g. an intro) only need to be as tall as the chords themselves. The height is in pixels
    // and is handed over as a multiple of the font size rather than in sp: under Android's non-linear font scaling a
    // line height in sp is scaled by the same factor as the font size rather than by its own, so a round trip from
    // pixels through sp comes back taller, and the lyrics, which sit at the bottom of the line, drift away from their
    // chords.
    val lineHeight = with(density) {
        (if (line.text.isBlank() && !keepsWords) chordLineHeight.toFloat() else chordLineHeight + distance + textMeasurements.lyricsLineHeight) / lyricsStyle.fontSize.toPx()
    }.em
    // The chords are drawn with the leading of their style above and below them. The lyrics start right under that and
    // the distance the reader set, less their lift, so their own leading goes below them instead. Sat on the very bottom
    // of the line, the lyrics would be closer to the chords of the next line than to their own.
    val lyricsAlignment = LineHeightStyle.Alignment(topRatio = ((chordLineHeight + distance - lift) / (chordLineHeight + distance + lyricsLeading)).coerceIn(0f, 1f))
    return lyricsStyle.copy(
        lineHeight = lineHeight,
        lineHeightStyle = LineHeightStyle(
            alignment = lyricsAlignment,
            trim = LineHeightStyle.Trim.None,
        ),
        textIndent = ContinuationTextIndent,
    )
}

/**
 * Where a chord hangs from the character at [offset]. Where the run reads the paragraph's way, the caret position is the
 * character's starting edge. Where it reads the other way, the caret at a run boundary stands with the run before, so the
 * character's own box says where it starts.
 */
internal fun TextLayoutResult.chordAnchorOf(offset: Int, isRunRightToLeft: Boolean, isLineRightToLeft: Boolean) = if (isRunRightToLeft == isLineRightToLeft) {
    getHorizontalPosition(offset, usePrimaryDirection = true)
} else {
    getBoundingBox(offset).let { if (isRunRightToLeft) it.right else it.left }
}
