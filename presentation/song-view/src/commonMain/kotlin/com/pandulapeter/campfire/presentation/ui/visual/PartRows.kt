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
 * The rows of a part holding [contents], its [lines] among them: each in order, a pending line before its line
 * [pendingAt], or last where that is past its lines, and the line of the text [typedLine] marked as typed into.
 */
internal fun partRowsOf(contents: List<SongBlockContent>, lines: List<SongBlockLine>, pendingAt: Int?, typedLine: Int?): List<PartRow> = buildList {
    contents.forEach { content ->
        if (content is SongBlockContent.Line) {
            if (content.index == pendingAt) add(PartRow.Line(at = content.index, isPending = true, isTyped = true))
            add(PartRow.Line(at = content.index, isPending = false, isTyped = typedLine != null && lines.getOrNull(content.index)?.line == typedLine))
        } else {
            add(PartRow.Content(content))
        }
    }
    if (pendingAt == lines.size) add(PartRow.Line(at = pendingAt, isPending = true, isTyped = true))
}
