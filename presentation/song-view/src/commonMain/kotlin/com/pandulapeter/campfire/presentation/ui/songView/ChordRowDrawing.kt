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

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * Draws the chords of [paddedLine] over [layout], each at its row's top, inside the line's height, and gives back where
 * each landed. The clip only cuts what reaches past the end edge: a chord or an annotation wider than the line, which is
 * clipped rather than wrapped, since a second line of it would land on the lyrics under it. A lifted chord keeps its room
 * and its bounds, so nothing moves under the finger and the drop is read against the line as it stood; only its drawing
 * is left out, the dragged copy standing for it. With [changeLinesBottomInset] each chord played over words also marks its
 * change with a line from the top of its name down through the words ([drawChordChangeLine]), at the character it
 * changes on (from under the chord row where its name was pushed along), ending that far above the line's bottom.
 */
internal fun DrawScope.drawChords(
    layout: TextLayoutResult,
    paddedLine: ChordProLine.Lyrics,
    chordLayouts: List<TextLayoutResult>,
    liftedChord: Int?,
    paint: ChordPaint,
    litOf: (index: Int) -> Float,
    alpha: Float,
    changeLinesBottomInset: Float?,
): List<Rect> {
    val textLength = layout.layoutInput.text.length
    val fontSize = layout.layoutInput.style.fontSize.toPx()
    val gap = chordGapOf(fontSize, paint.hasBackgrounds)
    val chordBounds = Array(paddedLine.chords.size) { Rect.Zero }
    // A change line on a line's first character stands just outside the row, in the page's margin, and a background there hangs into it.
    val lineRoom = if (changeLinesBottomInset != null) CHANGE_LINE_WIDTH.toPx() else 0f
    val room = maxOf(lineRoom, if (paint.hasBackgrounds) chordBackgroundMargin(fontSize) else 0f)
    clipRect(left = -room, right = size.width + room) {
        val offsets = paddedLine.chords.map { it.position.coerceIn(0, textLength) }
        offsets.indices.groupBy { layout.getLineForOffset(offsets[it]) }.forEach { (lineIndex, chords) ->
            // A right to left paragraph is laid out from the right edge leftwards, so x falls as the offset grows and the
            // chords have to be kept apart the other way.
            val isRightToLeft = layout.getParagraphDirection(offsets[chords.first()]) == ResolvedTextDirection.Rtl
            val places = chords.map { index ->
                val offset = offsets[index]
                val isRunRightToLeft = if (offset < textLength) layout.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isRightToLeft
                ChordPlace(layout.chordAnchorOf(offset, isRunRightToLeft = isRunRightToLeft, isLineRightToLeft = isRightToLeft), isRunRightToLeft)
            }
            // The edge the next chord of this line must not cross: where it has to start on a line that runs to the right,
            // where it has to end on one that runs to the left. One variable rather than two, since there is one rule - a
            // chord never sits on the chord before it.
            var previousChordEdge = if (isRightToLeft) size.width else 0f
            chordPlacingOrder(places, isLineRightToLeft = isRightToLeft).forEach { inRow ->
                val index = chords[inRow]
                val chord = paddedLine.chords[index]
                val chordLayout = chordLayouts[index]
                val chordWidth = chordLayout.size.width
                val anchor = places[inRow].anchor
                val isRunRightToLeft = places[inRow].isRunRightToLeft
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
                    val color = paint.colorOf(chord)
                    val background = if (paint.hasBackgrounds && hasChordBackground(chord)) chordBackgroundBounds(chordLayout, topLeft) else null
                    if (background != null) {
                        drawChordOnBackground(chordLayout, topLeft, background, color = color, litColor = paint.litColor, lit = litOf(index), alpha = alpha)
                    } else {
                        drawChordLight(paint.litColor, topLeft, chordLayout.size, litOf(index) * alpha)
                        drawText(textLayoutResult = chordLayout, color = color, topLeft = topLeft, alpha = alpha)
                    }
                    if (changeLinesBottomInset != null && hasChordChangeLine(paddedLine, chord)) {
                        val wantedLeft = if (isRunRightToLeft) anchor - chordWidth else anchor
                        drawChordChangeLine(
                            anchor = anchor,
                            isRunRightToLeft = isRunRightToLeft,
                            // A background is of the line's own colour, so the line starts from under it.
                            isAtChange = background == null && chordStandsAtItsChange(x, wantedLeft),
                            capTop = topLeft.y + chordLayout.capTop(),
                            nameBottom = background?.bottom ?: (topLeft.y + chordLayout.size.height),
                            bottom = layout.getLineBottom(lineIndex) - changeLinesBottomInset,
                            color = color,
                            alpha = alpha,
                        )
                    }
                }
                previousChordEdge = if (isRightToLeft) x - gap else x + chordWidth + gap
                chordBounds[index] = Rect(topLeft, chordLayout.size.toSize())
            }
        }
    }
    return chordBounds.asList()
}

/** How far down the capitals of a chord's name start: a line's height also holds the leading over them. */
private fun TextLayoutResult.capTop() = firstBaseline - with(layoutInput.density) { layoutInput.style.fontSize.toPx() } * TabEngraving.CAP_HEIGHT_PER_EM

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

/** How far a lit chord's or lit words' light reaches past them on either side ([drawChordLight], [sungWords]). */
internal val LIT_MARGIN = 2.dp

/** The corner radius of a lit chord's or lit words' light. */
internal val LIT_CORNER = 4.dp
