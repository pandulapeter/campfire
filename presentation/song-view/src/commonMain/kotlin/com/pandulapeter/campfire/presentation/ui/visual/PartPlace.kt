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

import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/**
 * Where the part at [block] stands in the text now. A part of the Visual pane is drawn with its lines counted from its own
 * first written one ([inOwnLines]), so that a line added above it, which moves every line after it, changes nothing it is
 * drawn from; a line it is typed into, or names to its host, is turned into the text's here, by the parts as last read
 * ([readParts]), so that no second record of where it stands can go stale.
 */
@Stable
internal class PartPlace(val block: Int, private val readParts: () -> List<SongPart>) {

    private val songBlock get() = readParts().getOrNull(block)?.songBlock

    private val firstLine get() = songBlock?.leadLine ?: 0

    /** Whether the text's line [line] is one of the part's, its lead and the song's tail under it included. */
    fun holds(line: Int) = songBlock?.holds(line) == true

    /** The text's line [line] among the part's own. */
    fun ownLineOf(line: Int) = line - firstLine

    /** The part's own line [line] in the text. */
    fun textLineOf(line: Int) = line + firstLine

    fun ownOf(pending: PendingLine) = pending.copy(before = pending.before?.let(::ownLineOf))

    fun textOf(pending: PendingLine) = pending.copy(before = pending.before?.let(::textLineOf))

    fun textOf(lines: IntRange) = textLineOf(lines.first)..textLineOf(lines.last)

    fun textOf(chord: LyricChordPlace) = if (chord.pending == null) chord.copy(line = textLineOf(chord.line)) else chord.copy(pending = textOf(chord.pending))

    fun textOf(content: SongBlockContent) = content.movedBy(firstLine)
}

/** Whether the text's line [line] is one of this block's, its lead and the song's tail under it included. */
internal fun SongBlock.holds(line: Int) = line in leadLine..pictureLineAfter(this)

/** This block with its lines counted from its own first written one ([SongBlock.leadLine]), see [PartPlace]. */
internal fun SongBlock.inOwnLines() = copy(
    leadLine = 0,
    firstLine = firstLine - leadLine,
    startLine = startLine - leadLine,
    lastLine = lastLine - leadLine,
    lines = lines.map { it.copy(line = it.line - leadLine, lastLine = it.lastLine - leadLine, firstLine = it.firstLine - leadLine) },
    contents = contents.map { it.movedBy(-leadLine) },
)

private fun SongBlockContent.movedBy(lines: Int): SongBlockContent = when (this) {
    is SongBlockContent.Line -> copy(line = line + lines, lastLine = lastLine + lines)
    is SongBlockContent.Comment -> copy(line = line + lines, lastLine = lastLine + lines)
    is SongBlockContent.Change -> copy(line = line + lines, lastLine = lastLine + lines)
    is SongBlockContent.Other -> copy(line = line + lines, lastLine = lastLine + lines)
}
