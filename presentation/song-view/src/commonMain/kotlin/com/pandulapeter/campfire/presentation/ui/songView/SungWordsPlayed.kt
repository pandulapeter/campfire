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
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * What the words of the lyric line [sung] already sung are dimmed by ([sungWordsPlayed]): the place the play has reached
 * on the line ([SectionPlays.sungPlaceLight]) and the line's own dimming as a whole ([SectionPlays.sungLineDimming]);
 * null where the line is sung over nothing, or nothing plays this song's grids.
 */
internal class SungLinePlayed(val place: GridBarLight<SungWordPlace>, val line: PlayedDimming)

@Composable
internal fun rememberSungLinePlayed(sung: SungLine?): SungLinePlayed? {
    val plays = LocalSectionPlays.current
    if (plays == null || sung == null) return null
    return remember(plays, sung) { SungLinePlayed(plays.sungPlaceLight(sung), plays.sungLineDimming(sung)) }
}

/**
 * Dims what this draws of a line sung before the place its play has reached ([played]), the words already sung and the
 * chords over them, as a tab's bars before the one heard are ([playedWordSpansOf]): each row of [layout] from its start
 * to that place, over its whole height. Once the line itself is played it takes the dimming over from them, so the
 * words stay dimmed while the rest of the line fades to them. Read only by the drawing, and in a layer only while
 * something is dimmed here, so a line that is not heard draws as it did. The chords draw [overhang] past
 * their names. [positionOf] places a chord in the text as drawn.
 */
internal fun Modifier.sungWordsPlayed(
    played: SungLinePlayed?,
    layout: () -> TextLayoutResult?,
    overhang: Dp = 0.dp,
    positionOf: (SungWordPlace) -> Int = SungWordPlace::position,
) = if (played == null) {
    this
} else {
    drawWithContent {
        val boxes = layout()?.let { playedWordBoxesOf(played, it, overhang.toPx(), positionOf) }.orEmpty()
        // A chord wider than the line's end and a change line in the margin are drawn past the line's own bounds.
        drawDimmingPlayed(bounds = Rect(-size.width, -size.height, 2 * size.width, 2 * size.height), played = boxes) {
            this@drawWithContent.drawContent()
        }
    }
}

private fun playedWordBoxesOf(played: SungLinePlayed, layout: TextLayoutResult, overhang: Float, positionOf: (SungWordPlace) -> Int): List<Pair<Rect, Float>> {
    val lit = buildList { played.place.forEachLit { place, alpha -> add(positionOf(place) to alpha) } }
    val isLinePlayed = played.line.isPlayed
    if (lit.isEmpty() && !isLinePlayed) return emptyList()
    val length = layout.layoutInput.text.length
    return playedWordSpansOf(length, lit, isLinePlayed, lineAlpha = played.line.opacity).flatMap { (range, dimming) ->
        val boxes = layout.rowBoxesOf(range)
        if (overhang == 0f) return@flatMap boxes.map { it to dimming }
        val isRightToLeft = layout.getParagraphDirection(range.first) == ResolvedTextDirection.Rtl
        boxes.mapIndexed { index, box ->
            box.withChordOverhang(overhang, isRightToLeft = isRightToLeft, isBeforeChord = index == boxes.lastIndex && range.last < length - 1) to dimming
        }
    }
}

/**
 * This box of a row of words with the backgrounds hanging [overhang] past the chords over them: those of its own chords, on
 * every side of it, but not the start of the next chord's where one follows it on the row ([isBeforeChord]).
 */
internal fun Rect.withChordOverhang(overhang: Float, isRightToLeft: Boolean, isBeforeChord: Boolean): Rect {
    val end = if (isBeforeChord) -overhang else overhang
    return if (isRightToLeft) copy(left = left - end, right = right + overhang) else copy(left = left - overhang, right = right + end)
}

/** Where the characters of [range] are drawn, those past the text laid out left out: a box on each row they reach, as tall as the row. */
internal fun TextLayoutResult.rowBoxesOf(range: IntRange) = (getLineForOffset(range.first)..getLineForOffset(range.last)).mapNotNull { row ->
    val start = maxOf(range.first, getLineStart(row))
    val end = minOf(range.last + 1, getLineEnd(row))
    if (start >= end) return@mapNotNull null
    val bounds = getPathForRange(start, end).getBounds()
    Rect(bounds.left, getLineTop(row), bounds.right, getLineBottom(row))
}
