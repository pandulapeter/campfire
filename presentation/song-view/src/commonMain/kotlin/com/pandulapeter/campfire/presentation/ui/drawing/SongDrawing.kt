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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * The song [text] while the reader draws on it, its lines named by [readerText], the same text as the page shows it (the
 * parts for other instruments blanked, every line where it was): every stroke on its lines, by written line, changed here at once and
 * written into the song's file only as [applyTo] says once the reader is done, so that no stroke waits for the song to be
 * read and laid out again.
 */
@Stable
class SongDrawing(private val text: String, readerText: String) {

    /** What a finger draws with: a tool of the file's, or the eraser. */
    enum class Tool { PEN, HIGHLIGHTER, ERASER }

    var tool by mutableStateOf(Tool.PEN)
    var color by mutableStateOf(LyricMark.Color.RED)

    private val lyricLines: Map<Int, List<SongBlockLine>> = ChordProLyricMarks.lyricLinesOf(readerText)
    private val original = lyricLines.values.flatten().associate { it.line to it.lyrics?.marks.orEmpty() }
    private var marks by mutableStateOf(original)
    private val undone = mutableStateListOf<Map<Int, List<LyricMark>>>()

    /** The text as [applyTo] last gave it, null before it is asked. */
    private var written by mutableStateOf<String?>(null)

    /** The stroke under the finger, in the coordinates it is drawn in. */
    internal val stroke = mutableStateListOf<Offset>()
    internal val lines = MarkedLines()

    val canUndo get() = undone.isNotEmpty()
    val isChanged get() = marks != original

    /** Whether the song has a line to draw on. */
    val canDraw get() = original.isNotEmpty()

    /** The lines of lyrics from the top-level block [block] on, as far as its section goes. */
    internal fun lyricLinesFrom(block: Int): List<SongBlockLine> = lyricLines[block].orEmpty()

    internal fun marksOn(line: Int) = marks[line].orEmpty()

    /** Ends the stroke under the finger, drawn over the page at [surface], as one of the line it is nearest. */
    internal fun endStroke(surface: LayoutCoordinates) {
        val points = stroke.toList()
        stroke.clear()
        val fileTool = when (tool) {
            Tool.PEN -> LyricMark.Tool.PEN
            Tool.HIGHLIGHTER -> LyricMark.Tool.HIGHLIGHTER
            Tool.ERASER -> return
        }
        val (line, mark) = lines.markOf(points, fileTool, color, surface) ?: return
        change(marks + (line to marksOn(line) + mark))
    }

    /** Takes out every stroke passing under [point] of the page at [surface]; one undo step for each touch that takes any. */
    internal fun eraseAt(point: Offset, surface: LayoutCoordinates, isSameTouch: Boolean): Boolean {
        val erased = lines.marksAt(point, surface, ::marksOn)
        if (erased.isEmpty()) return false
        val left = marks + erased.map { (line, taken) -> line to marksOn(line) - taken.toSet() }
        if (isSameTouch) marks = left else change(left)
        return true
    }

    fun undo() {
        marks = undone.removeLastOrNull() ?: return
    }

    /** [current], the song's text now, with the strokes as they are left here, on the lines they were drawn on where it has changed. */
    fun applyTo(current: String): String {
        val changed = marks.filter { (line, drawn) -> drawn != original[line] }
        return when {
            isOf(current) -> ChordProLyricMarks.withMarks(text, changed)
            else -> ChordProLyricMarks.withMarksMoved(text, current, changed)
        }.also { written = it }
    }

    /** Whether [current] is the text drawn on, or what the strokes were last written into: the one a page shows them over. */
    fun isOf(current: String?) = current == text || current == written

    private fun change(changed: Map<Int, List<LyricMark>>) {
        undone += marks
        marks = changed
    }
}
