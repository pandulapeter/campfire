/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.edit.ChordProTypedWords
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * Lyric lines added to and removed from a song's blocks ([ChordProSongBlocks.blocksOf]), as the editor's Visual pane adds
 * and removes them: a block named by its place among the blocks, a line by its place among the block's [SongBlock.lines].
 * Every other line is kept; an edit naming no such block or line, or one that is no lyric section
 * ([SongBlock.isLyricSection]), gives null.
 */
public object ChordProBlockLines {

    /**
     * [text] with [lines] added to the block [block] before its line [at] (0 until its lines' count, which adds them after
     * the last): at 0 right after its start line or Campfire 3 heading, else before a paragraph's first line, otherwise
     * right after every written line of the line before. A line break in a line starts another, blank lines are kept
     * only between lines of an environment (a stanza gap; a paragraph would end there), one for a run, and never first or
     * last. [isChordPro] lines are ChordPro (a converted chord sheet): their brackets are chords, kept; any other is
     * plain words, written as typed words are ([ChordProTypedWords]). Either way each stays a lyric line. Lines added to
     * an environment with no line yet take the place of the blank lines it holds (a new song's verse is written with one
     * for the caret), which would otherwise end it in a stanza gap. The lines added are named in [SongBlockEdit.lines].
     */
    public fun withLinesAdded(text: String, block: Int, at: Int, lines: List<String>, isChordPro: Boolean): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        if (at !in 0..target.lines.size) return null
        val added = writtenLinesOf(lines, isChordPro, keepsGaps = target.environment != null).ifEmpty { return null }
        val written = ChordProLines.splitLines(text).let { if (text.isEmpty()) emptyList() else it }
        val before = if (at == 0) ChordProSongBlocks.openingLineOf(text, target) else target.lines[at - 1].lastLine + 1
        var after = before
        if (target.lines.isEmpty() && target.environment != null) {
            while (after < target.lastLine && written[after].isBlank()) after++
        }
        val result = written.subList(0, before) + added + written.subList(after, written.size)
        return SongBlockEdit(
            text = ChordProLines.joinLines(result, text),
            lines = added.indices.filter { added[it].isNotEmpty() }.map { before + it },
        )
    }

    /**
     * [text] without the line [line] of the block [block]: a lyric line with its chords and every written line of it, or
     * a blank line between stanzas with the blank lines beside it, joining the stanzas. A paragraph's or a Campfire 3
     * heading's only line takes the block with it ([ChordProSongBlocks.withBlockRemoved]), unless it is the song's last.
     */
    public fun withLineRemoved(text: String, block: Int, line: Int): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        val removed = target.lines.getOrNull(line) ?: return null
        if (target.environment == null && target.lines.size == 1) {
            ChordProSongBlocks.withBlockRemoved(text, block).takeIf { it != text }?.let { return SongBlockEdit(it) }
        }
        val written = ChordProLines.splitLines(text)
        var from = removed.line
        var to = removed.lastLine
        if (removed.lyrics == null) {
            while (from > target.firstLine && written[from - 1].isBlank()) from--
            while (to < target.lastLine && written[to + 1].isBlank()) to++
        }
        return SongBlockEdit(ChordProLines.joinLines(written.subList(0, from) + written.subList(to + 1, written.size), text))
    }

    /** [lines] as lyric lines of a block: split at their breaks, blank ones only between others where [keepsGaps], one for a run. */
    private fun writtenLinesOf(lines: List<String>, isChordPro: Boolean, keepsGaps: Boolean): List<String> {
        val written = mutableListOf<String>()
        lines.flatMap { it.replace("\r\n", "\n").replace('\r', '\n').split('\n') }.forEach { line ->
            val trimmed = line.trimEnd()
            if (trimmed.isBlank()) {
                if (keepsGaps && written.lastOrNull()?.isNotEmpty() == true) written += ""
            } else {
                written += ChordProTypedWords.keptLyric(if (isChordPro) trimmed else ChordProTypedWords.escaped(trimmed))
            }
        }
        return written.dropLastWhile { it.isEmpty() }
    }
}
