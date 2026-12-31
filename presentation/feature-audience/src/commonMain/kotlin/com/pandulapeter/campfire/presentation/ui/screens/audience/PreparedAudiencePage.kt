/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText

/** A page of the song, set and placed, so that drawing it, and fading it, lays nothing out. */
internal class PreparedAudiencePage(
    val textSize: Float,
    private val width: Float,
    private val height: Float,
    val texts: List<PlacedText>,
    val highlight: AudienceHighlight,
    private val title: TextLayoutResult? = null,
) {

    /** @param section The index of the frame's section it is of, null for the title of a page with none. */
    class PlacedText(val layout: TextLayoutResult, val left: Float, val top: Float, val section: Int?)

    fun withTitle(title: TextLayoutResult) = PreparedAudiencePage(textSize = textSize, width = width, height = height, texts = texts, highlight = highlight, title = title)

    /** Whether [other] is the same picture now, its sections as bright, whatever the frames the two were made of say beside it. */
    fun looksLike(other: PreparedAudiencePage) = width == other.width && height == other.height && title?.layoutInput == other.title?.layoutInput &&
        texts.size == other.texts.size && texts.zip(other.texts).all { (one, two) ->
            one.left == two.left && one.top == two.top && one.layout.layoutInput == two.layout.layoutInput && highlight.alphaOf(one.section) == other.highlight.alphaOf(two.section)
        }

    /**
     * Drawn in the middle of the screen, the lines in it still beginning at one edge, which is where the eye looks for the
     * next. The song's title stays in the screen's corner, where it is found without being read.
     */
    fun DrawScope.draw(alpha: Float) {
        val margin = audienceMarginsOf(size)
        val titleHeight = title?.let { titleRoomOf(size) } ?: 0f
        val left = (size.width - width) / 2
        val top = titleHeight + (size.height - titleHeight - height) / 2
        texts.forEach { drawText(it.layout, topLeft = Offset(left + it.left, top + it.top), alpha = alpha * highlight.alphaOf(it.section)) }
        title?.let { drawText(it, topLeft = Offset((size.width - it.size.width) / 2, margin.height * TITLE_TOP), alpha = alpha) }
    }
}

/** What is left empty at each side: some projectors and most television sets cut the edges of the picture off. */
internal fun audienceMarginsOf(screen: Size) = Size(width = screen.width * 0.045f, height = screen.height * 0.05f)

/** The height the title over a song's first page takes from it, the margin above it included. */
internal fun titleRoomOf(screen: Size) = audienceMarginsOf(screen).height * TITLE_TOP + titleSizeOf(screen) * 1.7f

internal fun titleSizeOf(screen: Size) = minOf(screen.height / 26, screen.width / 30)

/** Where the title begins, in the margin over the page. */
private const val TITLE_TOP = 0.7f
