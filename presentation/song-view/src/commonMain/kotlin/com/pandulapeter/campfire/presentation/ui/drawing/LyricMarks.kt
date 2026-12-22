/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark

/** Whether the strokes drawn on songs are shown. */
val LocalAreDrawingsShown = staticCompositionLocalOf { true }

/** The song being drawn on, null wherever it is only read. */
val LocalSongDrawing = staticCompositionLocalOf<SongDrawing?> { null }

/** The written line of the song's text the line of lyrics being composed is, null where nobody draws on it. */
internal val LocalDrawnLine = staticCompositionLocalOf<Int?> { null }

/**
 * The strokes drawn on [line], laid out as [layout] with its words at [places]: a highlighter's behind the words and a
 * pen's over them, wherever they reach outside the line. While the song is drawn on, they are the drawing's, which changes
 * with every stroke without the song being read again, and the line tells it where its words are.
 */
@Composable
internal fun Modifier.lyricMarks(line: ChordProLine.Lyrics, layout: () -> TextLayoutResult?, places: WordPlaces): Modifier {
    if (!LocalAreDrawingsShown.current) return this
    val drawing = LocalSongDrawing.current
    val writtenLine = LocalDrawnLine.current
    if (line.marks.isEmpty() && (drawing == null || writtenLine == null)) return this
    val background = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current
    val placement = remember(line, places, density) { MarkedLine(density = density, places = places, layout = layout) }
    if (drawing != null && writtenLine != null) {
        DisposableEffect(drawing, writtenLine, placement) {
            drawing.lines.add(writtenLine, placement)
            onDispose { drawing.lines.remove(placement) }
        }
    }
    return onPlaced { placement.coordinates = it }.drawWithContent {
        val marks = if (drawing != null && writtenLine != null) drawing.marksOn(writtenLine) else line.marks
        fun draw(tool: LyricMark.Tool) = marks.forEach { mark ->
            if (mark.tool != tool) return@forEach
            val anchor = placement.anchorOf(mark.position) ?: return@forEach
            drawStroke(mark.pointsFrom(anchor, placement.fontSize), tool, mark.color.on(background, tool), placement.fontSize)
        }
        draw(LyricMark.Tool.HIGHLIGHTER)
        drawContent()
        draw(LyricMark.Tool.PEN)
    }
}
