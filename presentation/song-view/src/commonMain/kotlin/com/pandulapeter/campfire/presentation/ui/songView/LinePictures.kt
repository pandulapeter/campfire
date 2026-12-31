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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.songPictureRequest
import com.pandulapeter.campfire.presentation.ui.songLayout.CONTINUATION_INDENT
import com.pandulapeter.campfire.presentation.ui.songLayout.ContinuationTextIndent
import com.pandulapeter.campfire.presentation.ui.songLayout.InlinePictureBox
import com.pandulapeter.campfire.presentation.ui.songLayout.LineWithPictureRooms
import com.pandulapeter.campfire.presentation.ui.songLayout.extraRoom
import com.pandulapeter.campfire.presentation.ui.songLayout.widestLinePicture
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.svg.drawSvg
import com.pandulapeter.campfire.presentation.ui.svg.svgColorOf
import kotlin.math.ceil

/**
 * The width a line of lyrics has in pixels, as far as a picture among its words needs it ([linePictureWidthOf]); infinite
 * where nobody says.
 */
internal val LocalLinePictureWidth = compositionLocalOf { Float.POSITIVE_INFINITY }

/**
 * What [LocalLinePictureWidth] is of lines in [lyricsStyle] in a column [columnWidth] wide, on a row the line goes on in,
 * which is set in: the same in all that no picture can fill, so that no line is laid out again as they change.
 */
internal fun Density.linePictureWidthOf(lyricsStyle: TextStyle, columnWidth: Dp): Float {
    val em = lyricsStyle.fontSize.toPx()
    return widestLinePicture(em = em, columnWidth = if (columnWidth.isSpecified) columnWidth.toPx() - CONTINUATION_INDENT * em else Float.POSITIVE_INFINITY)
}

/** [line], its words set [fontSize] high, with room among them for its pictures, no wider than [LocalLinePictureWidth]. */
@Composable
internal fun rememberPictureRooms(line: ChordProLine.Lyrics, fontSize: Float, textMeasurements: SongTextMeasurements): LineWithPictureRooms {
    val pictureWidth = LocalLinePictureWidth.current
    return remember(line, fontSize, pictureWidth, textMeasurements) { line.withPictureRooms(fontSize, textMeasurements.paddingWidth, pictureWidth) }
}

/** A picture among the words of a line: the [box] it is drawn in, and what draws it in a size, in the color of the text. */
internal class LinePicture(val box: InlinePictureBox, val draw: DrawScope.(topLeft: Offset, size: Size, color: Color) -> Unit)

/** The pictures of the line in [rooms], in its order: a file's drawn once it is decoded, its room being there from the start. */
@Composable
internal fun rememberLinePictures(rooms: LineWithPictureRooms, textMeasurements: SongTextMeasurements): List<LinePicture> =
    if (rooms.boxes.isEmpty()) emptyList() else rooms.boxes.mapIndexed { index, box -> key(index) { rememberLinePicture(rooms.written.pictures[index], box, textMeasurements) } }

@Composable
private fun rememberLinePicture(picture: InlinePicture, box: InlinePictureBox, textMeasurements: SongTextMeasurements): LinePicture {
    val svg = picture.svg?.picture
    if (svg != null) {
        return remember(svg, box, textMeasurements) {
            LinePicture(box) { topLeft, size, color -> drawSvg(textMeasurements.svgPaint(svg), topLeft, size) { svgColorOf(it, text = color) } }
        }
    }
    val loader = LocalSongImageLoader.current
    val context = LocalPlatformContext.current
    val name = picture.src.orEmpty()
    val decodeSize = IntSize(width = decodedPixels(box.width), height = decodedPixels(box.height))
    val painter = rememberAsyncImagePainter(remember(loader, name, context, decodeSize) { songPictureRequest(context, loader, name, decodeSize) })
    return remember(painter, box) {
        LinePicture(box) { topLeft, size, _ -> translate(topLeft.x, topLeft.y) { with(painter) { draw(size) } } }
    }
}

/**
 * [lyricsStyle] for the line in [rooms] with no chord row over it, set [fontSize] high, the rows it goes on in set in: as
 * tall as it is, or as much taller as its pictures reach over its words, which then stand at its foot.
 */
internal fun unchordedLyricsStyleOf(rooms: LineWithPictureRooms, lyricsStyle: TextStyle, fontSize: Float, textMeasurements: SongTextMeasurements): TextStyle {
    val extra = rooms.boxes.extraRoom(fontSize, textMeasurements.lyricsAscent)
    if (extra == 0f) return lyricsStyle.copy(textIndent = ContinuationTextIndent)
    val leading = (textMeasurements.lyricsLineHeight - textMeasurements.lyricsTextHeight).coerceAtLeast(0)
    return lyricsStyle.copy(
        // A multiple of the font size, as a chorded line's is.
        lineHeight = ((extra + textMeasurements.lyricsLineHeight) / fontSize).em,
        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment(topRatio = extra / (extra + leading)), trim = LineHeightStyle.Trim.None),
        textIndent = ContinuationTextIndent,
    )
}

/** The pixels a picture [length] long is decoded at: a power of two, so that a pinch does not decode it again at every step. */
private fun decodedPixels(length: Float) = ceil(length).toInt().coerceAtLeast(1).let { if (it.countOneBits() == 1) it else it.takeHighestOneBit() * 2 }

/**
 * Draws [pictures] behind the words laid out as [layout], each from where its room starts in the laid out text
 * ([positions]), on the baseline of the row it landed on.
 */
internal fun Modifier.linePictures(pictures: List<LinePicture>, positions: List<Int>, color: Color, layout: () -> TextLayoutResult?): Modifier =
    if (pictures.isEmpty()) this else drawBehind {
        val laidOut = layout() ?: return@drawBehind
        val length = laidOut.layoutInput.text.length
        pictures.forEachIndexed { index, picture ->
            // A line typed into is laid out as its field has it, which may be a letter behind.
            val offset = positions[index].coerceIn(0, length)
            val isLineRightToLeft = laidOut.getParagraphDirection(offset) == ResolvedTextDirection.Rtl
            val isRunRightToLeft = if (offset < length) laidOut.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isLineRightToLeft
            val start = laidOut.chordAnchorOf(offset, isRunRightToLeft = isRunRightToLeft, isLineRightToLeft = isLineRightToLeft)
            val box = picture.box
            val top = laidOut.getLineBaseline(laidOut.getLineForOffset(offset)) - box.foot - box.height
            picture.draw(this, Offset(box.leftFrom(start, isRunRightToLeft), top), Size(box.width, box.height), color)
        }
    }
