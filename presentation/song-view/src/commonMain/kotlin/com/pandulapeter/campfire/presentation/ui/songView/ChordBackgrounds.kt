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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.components.isDarkerMoreLegible

/**
 * Whether each chord of a song is drawn on a rounded background of its colour, over the words and among them, in grids
 * and tablature, and over sheet music alike, the reader's Background behind chords
 * (`UserPreferences.areChordBackgroundsShown`). Provided by song details, each page holding what its chords had until
 * they faded out of it ([SongChange]), the song editor's Visual pane, and the onboarding's preview; the PDF has
 * settings of its own.
 */
val LocalChordBackgrounds = staticCompositionLocalOf { false }

/**
 * Whether [chord] stands on a background: whatever is drawn in the chords' colour, a bracketed `N.C.` too, which is a change like
 * any other to who plays it. An annotation, a chord row's mark (`x4`, `|`) among them, is a word beside the chords.
 */
internal fun hasChordBackground(chord: ChordProLine.Lyrics.Chord) = !chord.isAnnotation

/** The colour of a chord's name on a background of [fill]: black or white, whichever contrasts with it more, always enough to be read. */
internal fun chordNameColorOn(fill: Color) = if (isDarkerMoreLegible(fill)) Color.Black else Color.White

/** How far a background reaches past its chord's name on either side, in lyrics of [fontSize] pixels. */
internal fun chordBackgroundMargin(fontSize: Float) = fontSize * MARGIN_PER_EM

/** How round a background's corners are, in lyrics of [fontSize] pixels. */
internal fun chordBackgroundCorner(fontSize: Float) = fontSize * CORNER_PER_EM

/**
 * The least room between the names of two chords of a row, in lyrics of [fontSize] pixels. Backgrounds hang into the room
 * around a name rather than move it, so that a chord stays over its syllable and a line's first one on the page's
 * keyline; only where two would touch are their words parted further, by what keeps a sliver of the page between them.
 * Names without them stand about a space apart at any size, so that large ones do not read as one ("G Em" as "GEm").
 */
internal fun Density.chordGapOf(fontSize: Float, hasBackgrounds: Boolean) =
    if (hasBackgrounds) 2 * chordBackgroundMargin(fontSize) + BACKGROUND_GAP.toPx() else maxOf(CHORD_GAP.toPx(), fontSize * CHORD_GAP_PER_EM)

/** How far past a line in [lyricsStyle] its chords draw on either side with their backgrounds. */
@Composable
internal fun chordOverhang(lyricsStyle: TextStyle): Dp =
    if (LocalChordBackgrounds.current) with(LocalDensity.current) { chordBackgroundMargin(lyricsStyle.fontSize.toPx()).toDp() } else 0.dp

/** Where the background of [name] drawn at [topLeft] is. */
internal fun Density.chordBackgroundBounds(name: TextLayoutResult, topLeft: Offset) = chordBackgroundBounds(
    left = topLeft.x,
    width = name.size.width.toFloat(),
    baseline = topLeft.y + name.firstBaseline,
    fontSize = name.layoutInput.style.fontSize.toPx(),
)

/**
 * The background of a name [width] wide from [left], in letters of [fontSize] standing on [baseline]: as far above their
 * capitals as below their feet, so a name looks centered in it. That is less than a chord's row is tall, so backgrounds
 * take no height of the page.
 */
internal fun chordBackgroundBounds(left: Float, width: Float, baseline: Float, fontSize: Float): Rect {
    val margin = chordBackgroundMargin(fontSize)
    return Rect(left = left - margin, top = baseline - fontSize * TabEngraving.CAP_HEIGHT_PER_EM - margin, right = left + width + margin, bottom = baseline + margin)
}

/**
 * Draws [name] at [topLeft] on its background, [bounds], in [color]. The chord a backing plays ([lit], from 0 to 1) is
 * turned inside out: its name in the colour on the light [litColor] the words sung to it stand on, outlined, so that it is
 * told from every solid one whatever the colours are.
 */
internal fun DrawScope.drawChordOnBackground(name: TextLayoutResult, topLeft: Offset, bounds: Rect, color: Color, litColor: Color, lit: Float, alpha: Float) {
    val corner = CornerRadius(chordBackgroundCorner(name.layoutInput.style.fontSize.toPx()))
    drawRoundRect(color = if (lit > 0f) lerp(color, litColor, lit) else color, topLeft = bounds.topLeft, size = bounds.size, cornerRadius = corner, alpha = alpha)
    if (lit > 0f) {
        val stroke = LIT_OUTLINE.toPx()
        val outline = bounds.deflate(stroke / 2)
        drawRoundRect(color = color, topLeft = outline.topLeft, size = outline.size, cornerRadius = corner, alpha = alpha * lit, style = Stroke(stroke))
    }
    val nameColor = chordNameColorOn(color)
    drawText(textLayoutResult = name, color = if (lit > 0f) lerp(nameColor, color, lit) else nameColor, topLeft = topLeft, alpha = alpha)
}

/** Draws [name] at [topLeft] on its background in [color], for a chord no light turns inside out: one of a grid, a tab, or a tune. */
internal fun DrawScope.drawChordOnBackground(name: TextLayoutResult, topLeft: Offset, color: Color, alpha: Float) =
    drawChordOnBackground(name = name, topLeft = topLeft, bounds = chordBackgroundBounds(name, topLeft), color = color, litColor = color, lit = 0f, alpha = alpha)

private const val MARGIN_PER_EM = 0.2f
private const val CORNER_PER_EM = 0.3f
private const val CHORD_GAP_PER_EM = 0.25f
private val CHORD_GAP = 4.dp
private val BACKGROUND_GAP = 2.dp
private val LIT_OUTLINE = 1.5.dp
