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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * The light on the words of the lyric line [sung] that are sung to the chord the song's backing plays ([SungWords]): the
 * stretch from that chord to the next one heard, which may begin on a line before this one. It holds only words that
 * touch this line, so a chord heard elsewhere redraws nothing here. Null where the line is sung over nothing, or nothing
 * plays this song's grids; none is lit in a section whose chords do not match its grid's.
 */
@Composable
internal fun rememberSungWordsLight(sung: SungLine?, line: ChordProLine.Lyrics): GridBarLight<SungWords>? {
    val backing = LocalGridBacking.current
    if (backing == null || sung == null) return null
    val length = line.text.length
    LocalBackingFollower.current?.let { follower -> return remember(follower, sung, length) { follower.sungWordsOf(sung, length) } }
    // The editor's Visual pane draws its lines outside a page that follows the backing, so each follows it by itself.
    val light = remember(backing, sung, length) { GridBarLight<SungWords>() }
    LaunchedEffect(light) {
        snapshotFlow {
            backing.heardSung()?.takeIf { it.sung == sung.ordinal }?.words?.takeIf { it.rangeOn(sung.line, length) != null }
        }.collect { light.moveTo(it) }
    }
    return light
}

/**
 * Draws over a lyrics line's text the words [light] holds of the line [sung] ([drawSungWords]), its text laid out as
 * [layout] answers once it is; nothing where either is null. Read only by the drawing, so a chord heard recomposes nothing.
 * The words are lit as their chord is, in [litColor] behind them, which reads on any theme: their chord's colour alone can
 * be too close to the lyrics' own to tell them apart. [rowOf] is where a line of the layout draws its words, top to bottom.
 */
internal fun Modifier.sungWords(
    light: GridBarLight<SungWords>?,
    sung: SungLine?,
    layout: () -> TextLayoutResult?,
    colorOf: (SungWords) -> Color,
    litColor: Color,
    rowOf: TextLayoutResult.(Int) -> ClosedFloatingPointRange<Float> = { getLineTop(it)..getLineBottom(it) },
    positionOf: (SungWordPlace) -> Int = SungWordPlace::position,
) = if (light == null || sung == null) {
    this
} else {
    drawWithContent {
        val laidOut = layout()
        laidOut?.let {
            drawSungWordsLight(light = light, layout = it, line = sung.line, color = litColor, rowOf = rowOf, positionOf = positionOf)
        }
        drawContent()
        laidOut?.let { drawSungWords(light = light, layout = it, line = sung.line, colorOf = colorOf, positionOf = positionOf) }
    }
}

/**
 * Draws the light behind the words [light] holds, a rounded box in [color] on each row of [layout] they reach ([rowOf]),
 * as lit as the light says, as a lit chord's is drawn.
 */
private fun DrawScope.drawSungWordsLight(
    light: GridBarLight<SungWords>,
    layout: TextLayoutResult,
    line: Int,
    color: Color,
    rowOf: TextLayoutResult.(Int) -> ClosedFloatingPointRange<Float>,
    positionOf: (SungWordPlace) -> Int,
) = light.forEachLit { words, alpha ->
    if (alpha <= 0f) return@forEachLit
    val range = words.rangeOn(line, layout.layoutInput.text.length, positionOf) ?: return@forEachLit
    val margin = LIT_MARGIN.toPx()
    for (row in layout.getLineForOffset(range.first)..layout.getLineForOffset(range.last)) {
        val start = maxOf(range.first, layout.getLineStart(row))
        val end = minOf(range.last + 1, layout.getLineEnd(row, visibleEnd = true))
        if (start >= end) continue
        val bounds = layout.getPathForRange(start, end).getBounds()
        val height = layout.rowOf(row)
        drawRoundRect(
            color = color,
            topLeft = Offset(bounds.left - margin, height.start),
            size = Size(bounds.width + 2 * margin, height.endInclusive - height.start),
            cornerRadius = CornerRadius(LIT_CORNER.toPx()),
            alpha = alpha,
        )
    }
}

/**
 * Draws the words [light] holds over the line's own, in the colour of their chord ([colorOf]), as lit as the light says:
 * the line's text again, clipped to the words' place in [layout]. [positionOf] places a chord in the text as drawn.
 */
private fun DrawScope.drawSungWords(
    light: GridBarLight<SungWords>,
    layout: TextLayoutResult,
    line: Int,
    colorOf: (SungWords) -> Color,
    positionOf: (SungWordPlace) -> Int,
) = light.forEachLit { words, alpha ->
    if (alpha <= 0f) return@forEachLit
    val range = words.rangeOn(line, layout.layoutInput.text.length, positionOf) ?: return@forEachLit
    clipPath(layout.getPathForRange(range.first, range.last + 1)) {
        drawText(textLayoutResult = layout, color = colorOf(words), alpha = alpha)
    }
}

/** The colour of the chord [this] is sung to: its `{chordcolour}`, readable on [background], else the page's [chordColor]. */
internal fun SungWords.colorOn(background: Color, chordColor: Color) = color?.let { writtenColorOn(background, it) } ?: chordColor
