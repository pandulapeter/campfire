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
 * The strokes read for what stands below them. Those of a line of lyrics wait through blank lines and other directives, but
 * never past a line of anything else or the end of the section they stand in, where the line they were drawn on is gone.
 * Those of a tab, a grid, or notation ([LyricMark.anchor]) are of the start line right below them alone, so that they
 * never fall to the next one where theirs is gone, or is left out for this reader.
 */
internal class PendingLyricMarks {

    private var marks = emptyList<LyricMark>()

    /** Those of the run of stroke lines read last that are drawn on no line of lyrics, and those of the environment started last. */
    private var aboveStart = emptyList<LyricMark>()
    private var ofRun = emptyList<LyricMark>()

    /** The first of the run of stroke lines read last, and the line right after it. */
    private var start = -1
    private var end = -1

    /** The stroke written from the line [line] until [lineEnd], null for one that cannot be read. */
    fun add(mark: LyricMark?, line: Int, lineEnd: Int) {
        if (end != line) {
            start = line
            aboveStart = emptyList()
        }
        end = lineEnd
        if (mark?.anchor == LyricMark.Anchor.CHARACTER) marks = marks + mark else if (mark != null) aboveStart = aboveStart + mark
    }

    /** Where the strokes standing right above the written line [line] start, [line] itself where there are none. */
    fun startAbove(line: Int) = if (end == line) start else line

    /** The strokes of the line being read, which no later line gets. */
    fun take() = marks.also { clear() }

    fun clear() {
        marks = emptyList()
    }

    /** A tab, a grid, or notation starts on the line [line]. */
    fun startRun(line: Int) {
        ofRun = if (end == line) aboveStart else emptyList()
    }

    /** The strokes of the tab, grid, or notation started last, for its first line: no later one gets them. */
    fun takeOfRun() = ofRun.also { ofRun = emptyList() }
}
