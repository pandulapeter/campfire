/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.InlinePictureBox
import com.pandulapeter.campfire.presentation.ui.songLayout.extraRoom
import com.pandulapeter.campfire.presentation.ui.songView.TabEngraving

/**
 * The pictures among the words of one fragment of a printed line, as the screen draws them: those of [line], as it is laid
 * out, that stand in [fragment], or at the end of the line where it [isLast], each in its place of [boxes].
 */
internal class PrintLinePictures(
    private val line: ChordProLine.Lyrics,
    private val boxes: List<InlinePictureBox>,
    private val fragment: IntRange,
    isLast: Boolean,
    private val style: PrintStyle,
) {
    private val shown = line.pictures.indices.filter { line.pictures[it].position.let { position -> position in fragment || isLast && position > fragment.last } }

    /** Where in the fragment each stands, which its layout is asked for. */
    val offsets = shown.map { line.pictures[it].position - fragment.first }

    fun extraRoom(distance: Float = 0f, chordRow: Float = 0f) =
        shown.map(boxes::get).extraRoom(em = style.size, ascent = style.size * TabEngraving.ASCENT_PER_EM, distance = distance, chordRow = chordRow)

    /** The pictures of the fragment laid out as [layout], its words at [lyricX], [lyricY], their anchors those from [anchorsFrom] on. */
    fun images(layout: PrintLyricLayout, anchorsFrom: Int, lyricX: Float, lyricY: Float) = shown.mapIndexed { index, picture ->
        val anchor = layout.anchors[anchorsFrom + index]
        val box = boxes[picture]
        PrintImage(
            name = line.pictures[picture].src.orEmpty(),
            x = lyricX + box.leftFrom(anchor.x, anchor.isRightToLeft),
            y = lyricY + layout.baseline - box.foot - box.height,
            width = box.width,
            height = box.height,
            drawing = line.pictures[picture].svg?.picture,
        )
    }
}
