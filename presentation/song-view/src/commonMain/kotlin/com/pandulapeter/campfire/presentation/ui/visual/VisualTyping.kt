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

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * What typing did to a line's words: the characters from [start] until [end] replaced by [words], standing after the chords
 * at [start] where [isAfterChords] (typed right after one), else before them.
 */
internal data class TypedEdit(val start: Int, val end: Int, val words: String, val isAfterChords: Boolean = false)

/**
 * What typing did to [old] to make it [new], the caret then standing at [caret]: the characters typed just before the
 * caret, or those taken from where it stands, where that explains the change, so that a letter typed into a run of the
 * same letter is placed where the caret says, not at the run's end; else the range between what both start and end with.
 */
internal fun typedEditOf(old: String, new: String, caret: Int): TypedEdit {
    val delta = new.length - old.length
    if (delta > 0 && caret in delta..new.length && new.regionMatches(0, old, 0, caret - delta) && new.regionMatches(caret, old, caret - delta, new.length - caret)) {
        return TypedEdit(caret - delta, caret - delta, new.substring(caret - delta, caret))
    }
    if (delta < 0 && caret in 0..new.length && new.regionMatches(0, old, 0, caret) && new.regionMatches(caret, old, caret - delta, new.length - caret)) {
        return TypedEdit(caret, caret - delta, "")
    }
    val prefix = old.commonPrefixWith(new).length
    var suffix = 0
    while (suffix < old.length - prefix && suffix < new.length - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
    return TypedEdit(prefix, old.length - suffix, new.substring(prefix, new.length - suffix))
}

/**
 * Whether [next] goes on the run of typing [previous] ended, as the editor's Text field groups its own: letters typed one
 * after another, or characters taken one after another in one direction. A replacement is a step of its own.
 */
internal fun continuesTyping(previous: TypedEdit, next: TypedEdit): Boolean = when {
    previous.start == previous.end && next.start == next.end -> next.start == previous.start + previous.words.length
    previous.words.isEmpty() && next.words.isEmpty() -> next.end == previous.start || next.start == previous.start
    else -> false
}

/**
 * A run of typing into one line of the Visual pane, which the editor's history takes as one undo step: what its edits
 * merge by, itself, so another run is never merged into it. A run ends where typing stops following on ([continuesTyping])
 * or past [TYPING_RUN_LENGTH] from its start, as the Text field's own runs do.
 */
internal class TypingRun private constructor(private var last: TypedEdit, private val started: TimeMark) {

    companion object {

        /** The run [edit] belongs to: [run] where it goes on it, else a new one. */
        fun of(run: TypingRun?, edit: TypedEdit): TypingRun {
            if (run != null && run.started.elapsedNow() < TYPING_RUN_LENGTH && continuesTyping(run.last, edit)) {
                run.last = edit
                return run
            }
            return TypingRun(edit, TimeSource.Monotonic.markNow())
        }

        /** How long a run of typing goes on at most, as long as the Text field's own. */
        private val TYPING_RUN_LENGTH = 5_000.milliseconds
    }
}
