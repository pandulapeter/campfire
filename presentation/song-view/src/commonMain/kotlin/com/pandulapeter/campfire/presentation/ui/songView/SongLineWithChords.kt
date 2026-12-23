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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.lyricMarks
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The lyrics are laid out with a line height that leaves room above every (wrapped) line for the chords,
 * which are then drawn at the horizontal position of the character they are attached to.
 * Whenever a chord is wider than the piece of lyrics beneath it, that piece is padded with non-breaking spaces so
 * that consecutive chords never overlap and the line wraps before the chords would run off the edge.
 * The chords are kept apart in the direction the line runs: a line whose content is right to left is drawn from the
 * right edge leftwards. Each chord hangs from its character in the direction of the run it lands in ([chordLeft]), so in
 * a right-to-left line a chord hangs to the left of a Hebrew letter and to the right of a Latin one.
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
    val chordColor = LocalSecondAccentColor.current
    val annotationColor = MaterialTheme.colorScheme.onSurfaceVariant
    val background = MaterialTheme.colorScheme.surface
    val litColor = MaterialTheme.colorScheme.secondaryContainer
    val light = rememberSungChordLight(sung)
    val wordsLight = rememberSungWordsLight(sung, SungText(line.text.length))
    val played = rememberSungLinePlayed(sung)
    // A song's own `{chordcolour}` stands in for the accent, as far from the theme's background as it takes to read on it.
    val writtenChordColors = remember(line.chords, background) {
        line.chords.mapNotNull { it.color }.distinct().associateWith { writtenColorOn(background, it) }
    }
    val change = LocalSongChange.current
    val showsChangeLines = LocalChordChangeLines.current
    val chordLayouts = remember(line, textMeasurements) { line.chords.map(textMeasurements::chordLayout) }
    val paragraphDirection = if (lyricsStyle.textDirection == TextDirection.Rtl) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT
    val padOf = remember(textMeasurements, density, paragraphDirection) {
        { unpadded: ChordProLine.Lyrics ->
            if (unpadded.chords.isEmpty()) {
                unpadded
            } else {
                unpadded.padLyricsToFitChords(
                    chordWidths = unpadded.chords.map { textMeasurements.chordLayout(it).size.width.toFloat() },
                    gap = with(density) { CHORD_GAP.toPx() },
                    paddingWidth = textMeasurements.paddingWidth,
                    measureWidth = textMeasurements::fragmentWidth,
                    paragraphDirection = paragraphDirection,
                )
            }
        }
    }
    val paddedLine = remember(line, padOf) { padOf(line) }
    val chordLineHeight = chordLayouts.maxOfOrNull { it.size.height } ?: emptyChordRowHeight
    // A line being typed into keeps the room of its words even once they are all taken, so the caret has a row to stand in.
    val keepsWords = field != null || line.chords.isEmpty()
    val lyricsLeading = (textMeasurements.lyricsLineHeight - textMeasurements.lyricsTextHeight).coerceAtLeast(0)
    val distance = if (chordLineHeight == 0) 0f else with(density) { lyricsStyle.fontSize.toPx() } * LocalChordDistance.current
    // Words with no chord row over them have nothing to be lifted towards.
    val lift = remember(line.text, lyricsStyle, lyricsLeading, chordLineHeight, density) {
        if (chordLineHeight == 0) 0f else chordedLyricsLift(line.text, fontSize = with(density) { lyricsStyle.fontSize.toPx() }, leading = lyricsLeading.toFloat())
    }
    val style = remember(line, lyricsStyle, textMeasurements, chordLineHeight, distance, lyricsLeading, lift, density, keepsWords) {
        chordedLyricsStyleOf(line, lyricsStyle, textMeasurements, chordLineHeight, distance, lyricsLeading, lift, density, keepsWords)
    }
    var lyricsLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // The chords are drawn rather than composed, so a screen reader would read the padded lyrics alone. It is given
    // the line the way ChordPro writes it instead, each chord in brackets where it falls.
    val description = remember(line) { line.withChordsInline() }
    // The words are placed by their chords as padded, since the padding moves every word after a wide chord.
    val positionOf = remember(paddedLine) { { place: SungWordPlace -> paddedLine.chords.getOrNull(place.chord)?.position ?: place.position } }
    val modifier = Modifier
        .fillMaxWidth()
        .semantics { contentDescription = description }
        .lyricMarks(line = line, layout = { lyricsLayout }, places = remember(line, paddedLine) { WordPlaces(line.chords.map { it.position }, paddedLine.chords.map { it.position }) })
        .sungWordsPlayed(played = played, layout = { lyricsLayout }, positionOf = positionOf)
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
                colorOf = { chord -> if (chord.isAnnotation) annotationColor else chord.color?.let(writtenChordColors::get) ?: chordColor },
                lightOf = { index, topLeft, size -> drawChordLight(litColor, topLeft, size, (light?.alphaOf(index) ?: 0f) * chordAlpha) },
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
            colorOf = { it.colorOn(background, chordColor) },
            litColor = litColor,
            rowOf = { index ->
                sungWordsRow(
                    top = getLineTop(index),
                    bottom = getLineBottom(index),
                    chordLineHeight = chordLineHeight.toFloat(),
                    lyricsLineHeight = textMeasurements.lyricsLineHeight.toFloat(),
                    lyricsLeading = lyricsLeading.toFloat(),
                    lift = lift,
                )
            },
            positionOf = positionOf,
        )
    val onTextLayout: (TextLayoutResult) -> Unit = { layout ->
        lyricsLayout = layout
        placement?.placed(layout, line, paddedLine, chordRowHeight = chordLineHeight.toFloat(), wordsTop = chordLineHeight + distance - lift)
    }
    if (field == null) {
        Text(modifier = modifier, text = rememberFormattedText(paddedLine), style = style, color = lyricsColor(line), onTextLayout = onTextLayout)
    } else {
        LyricLineFieldWords(
            modifier = modifier,
            field = field,
            padOf = padOf,
            background = background,
            style = style.copy(color = lyricsColor(line)),
            cursorColor = chordColor,
            onTextLayout = onTextLayout,
        )
    }
}

/**
 * Draws the chords of [paddedLine] over [layout], each at its row's top, inside the line's height, and gives back where
 * each landed. The clip only cuts what reaches past the end edge: a chord or an annotation wider than the line, which is
 * clipped rather than wrapped, since a second line of it would land on the lyrics under it. A lifted chord keeps its room
 * and its bounds, so nothing moves under the finger and the drop is read against the line as it stood; only its drawing
 * is left out, the dragged copy standing for it. With [changeLinesBottomInset] each chord played over words also marks its
 * change with a line from the top of its name down through the words ([drawChordChangeLine]), at the character it
 * changes on (from under the chord row where its name was pushed along), ending that far above the line's bottom.
 */
private fun DrawScope.drawChords(
    layout: TextLayoutResult,
    paddedLine: ChordProLine.Lyrics,
    chordLayouts: List<TextLayoutResult>,
    liftedChord: Int?,
    colorOf: (ChordProLine.Lyrics.Chord) -> Color,
    lightOf: DrawScope.(index: Int, topLeft: Offset, size: IntSize) -> Unit,
    alpha: Float,
    changeLinesBottomInset: Float?,
): List<Rect> {
    val textLength = layout.layoutInput.text.length
    val gap = CHORD_GAP.toPx()
    val chordBounds = ArrayList<Rect>(paddedLine.chords.size)
    // A change line on a line's first character stands just outside the row, in the page's margin.
    val lineRoom = if (changeLinesBottomInset != null) CHANGE_LINE_WIDTH.toPx() else 0f
    clipRect(left = -lineRoom, right = size.width + lineRoom) {
        var previousLineIndex = -1
        // The edge the next chord of this line must not cross: where it has to start on a line that runs to the right,
        // where it has to end on one that runs to the left. One variable rather than two, since there is one rule - a
        // chord never sits on the chord before it.
        var previousChordEdge = 0f
        paddedLine.chords.forEachIndexed { index, chord ->
            val chordLayout = chordLayouts[index]
            val offset = chord.position.coerceIn(0, textLength)
            val lineIndex = layout.getLineForOffset(offset)
            // A right to left paragraph is laid out from the right edge leftwards, so x falls as the offset grows and the
            // chords have to be kept apart the other way.
            val isRightToLeft = layout.getParagraphDirection(offset) == ResolvedTextDirection.Rtl
            if (lineIndex != previousLineIndex) {
                previousLineIndex = lineIndex
                previousChordEdge = if (isRightToLeft) size.width else 0f
            }
            val chordWidth = chordLayout.size.width
            val isRunRightToLeft = if (offset < textLength) layout.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isRightToLeft
            val anchor = layout.chordAnchorOf(offset, isRunRightToLeft = isRunRightToLeft, isLineRightToLeft = isRightToLeft)
            val x = chordLeft(
                anchor = anchor,
                chordWidth = chordWidth.toFloat(),
                rowWidth = size.width,
                previousChordEdge = previousChordEdge,
                isRunRightToLeft = isRunRightToLeft,
                isLineRightToLeft = isRightToLeft,
            )
            val topLeft = Offset(x, layout.getLineTop(lineIndex))
            if (index != liftedChord) {
                lightOf(index, topLeft, chordLayout.size)
                drawText(textLayoutResult = chordLayout, color = colorOf(chord), topLeft = topLeft, alpha = alpha)
                if (changeLinesBottomInset != null && hasChordChangeLine(paddedLine, chord)) {
                    val wantedLeft = if (isRunRightToLeft) anchor - chordWidth else anchor
                    drawChordChangeLine(
                        anchor = anchor,
                        isRunRightToLeft = isRunRightToLeft,
                        isAtChange = chordStandsAtItsChange(x, wantedLeft),
                        capTop = topLeft.y + chordLayout.capTop(),
                        nameBottom = topLeft.y + chordLayout.size.height,
                        bottom = layout.getLineBottom(lineIndex) - changeLinesBottomInset,
                        color = colorOf(chord),
                        alpha = alpha,
                    )
                }
            }
            previousChordEdge = if (isRightToLeft) x - gap else x + chordWidth + gap
            chordBounds.add(Rect(topLeft, chordLayout.size.toSize()))
        }
    }
    return chordBounds
}

/** How far down the capitals of a chord's name start: a line's height also holds the leading over them. */
private fun TextLayoutResult.capTop() = firstBaseline - with(layoutInput.density) { layoutInput.style.fontSize.toPx() } * TabEngraving.CAP_HEIGHT_PER_EM

/** The lyrics' style on a line with chords: as tall as its chords and words and the [distance] between them, the words [lift] nearer to the chords. */
private fun chordedLyricsStyleOf(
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

/** The light behind a chord drawn at [topLeft] in [size], as lit as [alpha] says (none at 0), as a grid's lit bar is. */
private fun DrawScope.drawChordLight(color: Color, topLeft: Offset, size: IntSize, alpha: Float) {
    if (alpha <= 0f) return
    val margin = LIT_MARGIN.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(topLeft.x - margin, topLeft.y),
        size = Size(size.width + 2 * margin, size.height.toFloat()),
        cornerRadius = CornerRadius(LIT_CORNER.toPx()),
        alpha = alpha,
    )
}

private val CHORD_GAP = 4.dp

/** How far a lit chord's or lit words' light reaches past them on either side ([drawChordLight], [sungWords]). */
internal val LIT_MARGIN = 2.dp

/** The corner radius of a lit chord's or lit words' light. */
internal val LIT_CORNER = 4.dp
