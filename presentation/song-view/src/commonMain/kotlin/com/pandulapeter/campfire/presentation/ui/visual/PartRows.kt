/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine

/** A row of a lyric part of the Visual pane, in the order drawn ([partRowsOf]). */
internal sealed interface PartRow {

    /**
     * The part's line [at] (its index among the block's lines), or, where [isPending], a line not yet written before it
     * ([VisualLineEditing.pending]); [isTyped] where it is the line typed into.
     */
    @Immutable
    data class Line(val at: Int, val isPending: Boolean, val isTyped: Boolean) : PartRow

    /** A comment, or anything else the part holds but its lines. */
    @Immutable
    data class Content(val content: SongBlockContent) : PartRow
}

/**
 * The rows of a part holding [contents], its [lines] among them: each in order, the [pending] line before the written line it
 * goes before, or last where that is past them all, and the line of the text [typedLine] marked as typed into.
 */
internal fun partRowsOf(contents: List<SongBlockContent>, lines: List<SongBlockLine>, pending: PendingLine?, typedLine: Int?): List<PartRow> = buildList {
    val before = pending?.let { it.before ?: 0 }
    val row = before?.let { PartRow.Line(at = lines.count { line -> line.line < it }, isPending = true, isTyped = true) }
    val index = before?.let { contents.indexOfFirst { content -> content.line >= it } }
    contents.forEachIndexed { contentIndex, content ->
        if (row != null && contentIndex == index) add(row)
        if (content is SongBlockContent.Line) {
            add(PartRow.Line(at = content.index, isPending = false, isTyped = typedLine != null && lines.getOrNull(content.index)?.line == typedLine))
        } else {
            add(PartRow.Content(content))
        }
    }
    if (row != null && index == -1) add(row)
}

/**
 * What [block] holds in order ([SongBlock.contents], its lead drawn above its head by [PartLead] and the song's tail under
 * its Add line by [PartTail]): its lines, comments, and runs of what the pane does not edit, but its grids, drawn as the
 * chord lane's sections; its lines alone where it names no contents. Its first line is where the part starts, the
 * [pending] one included: a comment under a line whose words were all taken stays under it, as it stands once they are typed.
 */
internal fun partContentsOf(block: SongBlock, pending: PendingLine?): List<SongBlockContent> = block.contents.ifEmpty {
    block.lines.mapIndexed { index, line -> SongBlockContent.Line(index, line.line, line.lastLine) }
}.filter { it.line in firstLineOf(block, pending)..block.lastLine && !it.isGrid() }

/** What stands before [block]'s head: its contents before the first of [partContentsOf]. */
internal fun leadContentsOf(block: SongBlock, pending: PendingLine?): List<SongBlockContent> = block.contents.filter { it.lastLine < firstLineOf(block, pending) }

internal fun SongBlockContent.isGrid() = this is SongBlockContent.Other && kind == SongBlockContent.Kind.GRID

private fun firstLineOf(block: SongBlock, pending: PendingLine?) = minOf(block.firstLine, pending?.before ?: block.firstLine)
