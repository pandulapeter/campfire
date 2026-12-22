/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * The strokes read for the next line of lyrics. They wait through blank lines and other directives, but never past a line of
 * anything else or the end of the section they stand in, where the line they were drawn on is gone.
 */
internal class PendingLyricMarks {

    private var marks = emptyList<LyricMark>()

    /** The first of the run of stroke lines read last, and the line right after it. */
    private var start = -1
    private var end = -1

    /** The stroke written from the line [line] until [lineEnd], null for one that cannot be read. */
    fun add(mark: LyricMark?, line: Int, lineEnd: Int) {
        if (end != line) start = line
        end = lineEnd
        if (mark != null) marks = marks + mark
    }

    /** Where the strokes standing right above the written line [line] start, [line] itself where there are none. */
    fun startAbove(line: Int) = if (end == line) start else line

    /** The strokes of the line being read, which no later line gets. */
    fun take() = marks.also { clear() }

    fun clear() {
        marks = emptyList()
    }
}
