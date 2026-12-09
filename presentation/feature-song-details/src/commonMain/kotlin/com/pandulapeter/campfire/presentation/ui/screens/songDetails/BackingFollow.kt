/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

/**
 * Whether a song's page follows the grid line its backing plays ([BackingFollowEffect]): it does, unless the reader moved
 * the song themselves while the section of index [suspendedIn] was heard (a drag, a fling, a wheel, a pedal or a key's
 * step), to look ahead or back; following then waits for the backing to be heard in another section, and goes back to the
 * line played from there. A reader is never fought for the scroll, and never left behind for longer than a section.
 */
internal data class BackingFollow(val suspendedIn: Int? = null) {

    val isSuspended get() = suspendedIn != null

    /**
     * The reader moved the song while the section [heard] was played: following waits for another one. Nothing while no
     * section is heard yet (the wait for the first beat, the count-in), when there is no line to fall behind.
     */
    fun movedByReader(heard: Int?) = if (heard == null) this else BackingFollow(suspendedIn = heard)

    /** The section [heard] is played: following resumes where it is another than the one it was suspended in. */
    fun heard(heard: Int) = if (suspendedIn != null && suspendedIn != heard) BackingFollow() else this
}
