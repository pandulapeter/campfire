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

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.presentation.ui.visual.TypedEdit

/** [edit] of the words of the line [line] written, one undo step with the edit before it naming the same [merge]. */
internal fun LaneEdits.wordsEdited(line: Int, edit: TypedEdit, merge: Any?) {
    if ('\n' in edit.words) println("Visual line split")
    changeLineMerged(merge) { current ->
        ChordProLyricWords.withWordsEdited(ChordProLyricWords.withLineUnbroken(current, line), line, edit.start, edit.end, edit.words, edit.isAfterChords)
    }
}

/**
 * The words of [letters] on the line [line] made the chord [name] standing where they started, one undo step with the edit
 * before it naming the same [merge]. The chord is written first, so that a line of nothing but its name is never blank.
 */
internal fun LaneEdits.chordTyped(line: Int, letters: TypedEdit, name: String, merge: Any?) {
    println("Visual chord added: typed into its line")
    changeLineMerged(merge) { current ->
        val withChord = ChordProLyricChords.withChordAdded(ChordProLyricWords.withLineUnbroken(current, line), line, letters.start, name)
        ChordProLyricWords.withWordsEdited(withChord, line, letters.start, letters.end, "")
    }
}
