/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockEdit
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine

/**
 * [edit] of the line [line] written, one undo step with the edit before it naming the same [merge]: the index of the last line
 * it is then written on, null where nothing was written.
 */
internal fun LaneEdits.wordsEdited(line: Int, edit: ChordProLyricEdit, merge: Any?): Int? {
    var last: Int? = null
    if ('\n' in edit.words) println("Visual line split")
    if (edit.chords.isNotEmpty()) println("Visual chord added: typed into its line")
    changeLineMerged(merge) { current ->
        ChordProLyricWords.wordsEdited(ChordProLyricWords.withLineUnbroken(current, line), line, edit).also { last = it.lines.lastOrNull() }.text
    }
    return last
}

/**
 * [text] with [lines] added at [place] (`ChordProBlockLines.withLinesAdded`), or in a verse of their own after its block, the
 * song's last where that is gone, where the text no longer has that place: words typed or pasted are never dropped. Null where
 * they are all blank.
 */
internal fun withWordsAdded(text: String, place: PendingLine, lines: List<String>, isChordPro: Boolean): SongBlockEdit? {
    if (lines.all { it.isBlank() }) return null
    ChordProBlockLines.withLinesAdded(text, place.block, place.before, lines, isChordPro)?.let { return it }
    println("Visual line given a verse of its own: its place is gone")
    val edit = ChordProBlockSections.withVersesAdded(text, blockNearest(text, place.block), listOf(lines), isChordPro) ?: return null
    val verse = edit.blocks.firstOrNull()?.let(ChordProSongBlocks.blocksOf(edit.text)::getOrNull)
    return edit.copy(lines = verse?.lines.orEmpty().filter { it.lyrics != null }.map { it.line })
}

/** [block], or the last block of [text] where it holds fewer; null where it holds none. */
internal fun blockNearest(text: String, block: Int): Int? = ChordProSongBlocks.blocksOf(text).lastIndex.takeIf { it >= 0 }?.let(block::coerceAtMost)

/** What was first typed into the pending line at [place] written as its [lines], each as ChordPro: the index of the last one written, if any. */
internal fun LaneEdits.linesAdded(place: PendingLine, lines: List<String>, merge: Any?): Int? {
    var written: Int? = null
    changeLineMerged(merge) { current ->
        val edit = withWordsAdded(current, place, lines, isChordPro = true)
        written = edit?.lines?.lastOrNull()
        edit?.text ?: current
    }
    if (written != null) println("Visual line added")
    return written
}
