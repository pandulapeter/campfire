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

    fun add(mark: LyricMark) {
        marks = marks + mark
    }

    /** The strokes of the line being read, which no later line gets. */
    fun take() = marks.also { clear() }

    fun clear() {
        marks = emptyList()
    }
}
