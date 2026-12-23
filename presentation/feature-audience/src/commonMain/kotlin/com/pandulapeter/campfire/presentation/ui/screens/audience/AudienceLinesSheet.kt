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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.drawText
import androidx.compose.ui.util.lerp
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The whole song set in one column to be shown by the line, everything in pixels.
 *
 * @param texts Those of each of the [lines].
 */
internal class PreparedAudienceLines(
    val textSize: Float,
    val width: Float,
    val lines: List<AudienceLineSpan>,
    val texts: List<List<PreparedAudiencePage.PlacedText>>,
    height: Float,
    announced: Float,
) {
    val windows = AudienceLineWindows(lines, height, announced)
    val tallest = windows.tallest

    /** The line at [line] of the section of index [section], or the nearest before it. */
    fun indexOf(section: Int, line: Int) = lines.indexOfLast { it.section < section || it.section == section && it.line <= line }.coerceAtLeast(0)
}

/** The [song] at one line of it, which moves up as the next one is sung ([moveTo]). */
internal class AudienceLinesSheet(val song: PreparedAudienceLines, sung: Int) : AudienceSheet {

    override val textSize get() = song.textSize

    /** The line sung, which the song may still be moving to. */
    var sung = sung
        private set
    private val position = Animatable(sung.toFloat())

    /**
     * Whether the line of index [line] is come to by moving on. One that is not on the screen yet, or lies behind, is
     * another place of the song and no next line: it is turned to as another page is.
     */
    fun leadsTo(line: Int) = line in song.windows.shownWhile(sung)

    /** Moves on to [line] from wherever the song has got to, one movement whatever it interrupts. */
    suspend fun moveTo(line: Int) {
        sung = line
        position.animateTo(line.toFloat(), tween(MOVE_MILLISECONDS, easing = FastOutSlowInEasing))
    }

    override fun DrawScope.draw(alpha: Float) {
        val from = floor(position.value).toInt()
        val to = ceil(position.value).toInt()
        val progress = position.value - from
        val left = (size.width - song.width) / 2
        val top = (size.height - song.tallest) / 2 - lerp(song.lines[from].top, song.lines[to].top, progress)
        for (line in from..song.windows.shownWhile(to).last) {
            val lineAlpha = alpha * lerp(song.windows.alphaOf(line, sung = from), song.windows.alphaOf(line, sung = to), progress)
            if (lineAlpha > 0f) song.texts[line].forEach { drawText(it.layout, topLeft = Offset(left + it.left, top + it.top), alpha = lineAlpha) }
        }
    }

    private companion object {
        /** Quick enough to be over before the first word of the line it brings up is sung out. */
        const val MOVE_MILLISECONDS = 320
    }
}
