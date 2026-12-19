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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * The dimming of the lyric line [sung] as a whole ([SectionPlays.sungLineDimming]), which the words played within it are
 * dimmed against ([sungWordsPlayed]); null where the line is sung over nothing, or nothing plays this song's grids.
 */
@Composable
internal fun rememberSungLineDimming(sung: SungLine?): PlayedDimming? {
    val plays = LocalSectionPlays.current
    if (plays == null || sung == null) return null
    return remember(plays, sung) { plays.sungLineDimming(sung) }
}

/**
 * Dims what this draws of the line [sung] before the words [light] holds, the words already sung and the chords over
 * them, as a tab's bars before the one heard are ([playedWordSpansOf]): each row of [layout] from its start to where the
 * words lit begin, over its whole height. Once the [line] itself is played it takes the dimming over from them, so the
 * words stay dimmed while the rest of the line fades to them. Read only by the drawing, and in a layer only while
 * something is dimmed here, so a line that is not heard draws as it did.
 */
internal fun Modifier.sungWordsPlayed(
    light: GridBarLight<SungWords>?,
    sung: SungLine?,
    line: PlayedDimming?,
    layout: () -> TextLayoutResult?,
    positionOf: (SungWordPlace) -> Int = SungWordPlace::position,
) = if (light == null || sung == null) {
    this
} else {
    drawWithContent {
        val played = layout()?.let { playedWordBoxesOf(light, it, sung.line, line, positionOf) }.orEmpty()
        // A chord wider than the line's end and a change line in the margin are drawn past the line's own bounds.
        drawDimmingPlayed(bounds = Rect(-size.width, -size.height, 2 * size.width, 2 * size.height), played = played) {
            this@drawWithContent.drawContent()
        }
    }
}

private fun playedWordBoxesOf(
    light: GridBarLight<SungWords>,
    layout: TextLayoutResult,
    sungLine: Int,
    line: PlayedDimming?,
    positionOf: (SungWordPlace) -> Int,
): List<Pair<Rect, Float>> {
    val length = layout.layoutInput.text.length
    val lit = buildList { light.forEachLit { words, alpha -> words.rangeOn(sungLine, length, positionOf)?.let { add(it to alpha) } } }
    val isLinePlayed = line?.isPlayed == true
    if (lit.isEmpty() && !isLinePlayed) return emptyList()
    return playedWordSpansOf(length, lit, isLinePlayed, lineAlpha = line?.opacity ?: 1f).flatMap { (range, dimming) ->
        (layout.getLineForOffset(range.first)..layout.getLineForOffset(range.last)).mapNotNull { row ->
            val start = maxOf(range.first, layout.getLineStart(row))
            val end = minOf(range.last + 1, layout.getLineEnd(row))
            if (start >= end) return@mapNotNull null
            val bounds = layout.getPathForRange(start, end).getBounds()
            Rect(bounds.left, layout.getLineTop(row), bounds.right, layout.getLineBottom(row)) to dimming
        }
    }
}
