/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

/**
 * One label the library uses, as the filter controls need it. Tags are not stored anywhere of their own: the set of
 * them is whatever the songs happen to carry, which is what makes them cost nothing until somebody uses them.
 */
data class Tag(
    /** The spelling the library shows, which is the one the first song that carries the tag wrote it in, or [NONE]. */
    val name: String,
    val songCount: Int,
) {

    /** Whether this stands for the songs that carry no tag, see [NONE]: nothing to show or write as a tag. */
    val isNone get() = name == NONE

    /** Whether this is a mark the app works out rather than a tag a file writes, see [FOLLOWED]. */
    val isMark get() = isMark(name)

    companion object {

        /**
         * The songs that carry no tag, which the filter offers as a value of its own - it is how the user finds what is
         * still to be tagged, as [SongLanguage.UNKNOWN] is for the languages. Neither `:libs:chordpro` nor the tag sheet
         * lets a blank tag exist, so no song can ever carry it and the two can never be confused.
         */
        const val NONE = ""

        /**
         * The songs of a link the user follows, and those of one that is no longer updated, which the filter offers beside
         * the tags. Never written in a song or read from one: a tag begins with no space, so no song can carry either.
         */
        const val FOLLOWED = " followed"
        const val NO_LONGER_UPDATED = " no longer updated"

        /** Whether [name] is one of the marks, [FOLLOWED] or [NO_LONGER_UPDATED]. */
        fun isMark(name: String) = name == FOLLOWED || name == NO_LONGER_UPDATED
    }
}
