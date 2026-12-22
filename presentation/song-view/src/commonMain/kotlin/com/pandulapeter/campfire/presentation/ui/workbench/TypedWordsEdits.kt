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

/** What was first typed into the pending line at [place] written as its [lines], each as ChordPro: the index of the last one written, if any. */
internal fun LaneEdits.linesAdded(place: PendingLine, lines: List<String>, merge: Any?): Int? {
    var written: Int? = null
    changeLineMerged(merge) { current ->
        val edit = ChordProBlockLines.withLinesAdded(current, place.block, place.before, lines, isChordPro = true)
        written = edit?.lines?.lastOrNull()
        edit?.text ?: current
    }
    if (written != null) println("Visual line added")
    return written
}
