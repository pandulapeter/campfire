/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ImageAlignment
import com.pandulapeter.campfire.chordpro.model.InlineLength
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import kotlin.math.min

/**
 * Where a picture among the words is drawn, in the units of the text: [width] by [height] large, its left edge [left] from
 * that of the room it takes in the line, which is [advance] wide, and its foot [foot] above the baseline. The line has to
 * reach [rise] above its baseline for it.
 */
internal data class InlinePictureBox(
    val left: Float,
    val width: Float,
    val height: Float,
    val foot: Float,
    val advance: Float,
    val rise: Float,
) {
    /** Whether it stands in the row of the words rather than over them, where a chord would be drawn on top of it. */
    fun isAmongWords(em: Float) = foot < em * WORDS_HEIGHT_EMS

    /** Where the left edge is drawn of a picture whose room starts at [start], the whole of it mirrored in words read from the right. */
    fun leftFrom(start: Float, isRightToLeft: Boolean) = if (isRightToLeft) start - left - width else start + left
}

/**
 * The boxes of the line's pictures, in order, in text set [em] high. A point is a twelfth of that, as ChordPro's text is 12
 * points, so a sign placed over a word stands over it at every text size. A picture is never larger than
 * [MAX_WIDTH_EMS] by [MAX_HEIGHT_EMS], nor wider than its column ([widestLinePicture]), as nothing bounds what a file may
 * ask for and a line cannot scroll; one that asks for more keeps its proportions.
 */
internal fun ChordProLine.Lyrics.pictureBoxes(em: Float, columnWidth: Float = Float.POSITIVE_INFINITY): List<InlinePictureBox> = widestLinePicture(em, columnWidth).let { widest -> pictures.map { it.boxIn(em, widest) } }

/** How wide a picture among words set [em] high may be, and its room with it, in a column [columnWidth] wide. */
internal fun widestLinePicture(em: Float, columnWidth: Float) = columnWidth.coerceIn(0f, MAX_WIDTH_EMS * em)

private fun InlinePicture.boxIn(em: Float, widest: Float): InlinePictureBox {
    val size = size ?: return InlinePictureBox(0f, 0f, 0f, 0f, 0f, 0f)
    val point = em / POINTS_PER_EM
    fun InlineLength.inUnits(max: Float) = when (this) {
        is InlineLength.Points -> points.toFloat() * point
        is InlineLength.Ems -> ems.toFloat() * em
    }.coerceIn(-max * em, max * em)

    val ownWidth = size.width * point
    val ownHeight = size.height * point
    val wantedWidth = width?.inUnits(MAX_ASKED_EMS)
    val askedWidth = (wantedWidth ?: ownWidth) * scaleX.coerceAtMost(MAX_SCALE).toFloat()
    // A width alone keeps the proportions, a height alone stretches: ChordPro's own reading of the two.
    val askedHeight = (height?.inUnits(MAX_ASKED_EMS) ?: if (wantedWidth == null) ownHeight else ownHeight * wantedWidth / ownWidth) * scaleY.coerceAtMost(MAX_SCALE).toFloat()
    val fit = min(1f, min(widest / askedWidth, MAX_HEIGHT_EMS * em / askedHeight))
    val drawnWidth = askedWidth * fit
    val drawnHeight = askedHeight * fit
    val shift = dx?.inUnits(MAX_WIDTH_EMS) ?: 0f
    val foot = dy?.inUnits(MAX_HEIGHT_EMS) ?: 0f
    val room = (advance?.inUnits(MAX_WIDTH_EMS) ?: (drawnWidth + shift)).coerceIn(0f, widest)
    return InlinePictureBox(
        left = shift + when (alignment) {
            ImageAlignment.LEFT, null -> 0f
            ImageAlignment.CENTER -> (room - drawnWidth) / 2
            ImageAlignment.RIGHT -> room - drawnWidth
        },
        width = drawnWidth,
        height = drawnHeight,
        foot = foot,
        advance = room,
        rise = lineHeight?.inUnits(MAX_HEIGHT_EMS) ?: (foot + drawnHeight),
    )
}

/**
 * How much further than [distance] the words of a line stand under its chord row for its pictures, whose words reach [ascent]
 * above the baseline: a picture in the words' row pushes the chords up off it, and one over the words, which stands among
 * the chords as it does in ChordPro, only what it reaches past them. A line with no [chordRow] is only as much taller.
 */
internal fun List<InlinePictureBox>.extraRoom(em: Float, ascent: Float, distance: Float = 0f, chordRow: Float = 0f): Float =
    maxOfOrNull { it.rise - ascent - distance - if (it.isAmongWords(em)) 0f else chordRow }?.coerceAtLeast(0f) ?: 0f

private const val POINTS_PER_EM = 12f

/** Past this a length is no size of anything on a page, and squaring it would lose the proportions. */
private const val MAX_ASKED_EMS = 10_000f
private const val MAX_SCALE = 10_000.0
private const val MAX_WIDTH_EMS = 12f
private const val MAX_HEIGHT_EMS = 8f

/** How far up from the baseline a picture's foot is still among the words: the height of a small letter, roughly. */
private const val WORDS_HEIGHT_EMS = 0.5f
