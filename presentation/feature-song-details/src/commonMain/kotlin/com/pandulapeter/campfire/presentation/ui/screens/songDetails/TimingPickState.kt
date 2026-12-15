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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The change of tempo or time signature the click follows on a song's page ([followed], -1 its opening, null before
 * the screen is first read): the one the song's backing plays while it is heard ([hear]), else the one the screen
 * reads ([read]) unless the reader picked another with a timing line's button ([pick]), which holds only for the
 * screen it was picked on. A [TimingReading]'s anchor says which screen that is: in pages where the song rests, so
 * the pick ends once the song settles anywhere else and is not carried to a page with no line to undo it on; in one
 * column the change at the reading line, so it ends when that line comes under another.
 */
internal class TimingPickState {
    val followed get() = heard ?: chosen

    /** Whether the song's backing says what is followed, which leaves nothing to pick. */
    val isHeard get() = heard != null
    private var heard by mutableStateOf<Int?>(null)

    /** What is followed while no backing is heard: the pick, else what the screen reads. */
    private var chosen by mutableStateOf<Int?>(null)

    /** Whether a pick holds, which is when a screen of a song read in pages needs its anchor. */
    var isPicked by mutableStateOf(false)
        private set
    private var reading: TimingReading? = null
    private var picked: TimingReading? = null

    /** What the screen reads now; the same anchor again (a new layout of the same screen) keeps a pick. */
    fun read(reading: TimingReading) {
        this.reading = reading
        if (picked?.anchor != reading.anchor) picked = null
        isPicked = picked != null
        chosen = picked?.index ?: reading.index
    }

    /** The change of [index] the song's backing is heard in, null once none is heard, which hands back to the screen. */
    fun hear(index: Int?) {
        heard = index
    }

    /**
     * The change of [index] picked on the screen at [anchor], or on the screen read last where that is null; nothing
     * before the song has been read.
     */
    fun pick(index: Int, anchor: Int? = null) {
        val at = anchor ?: reading?.anchor ?: return
        picked = TimingReading(index = index, anchor = at)
        isPicked = true
        chosen = index
    }
}

/** The change of [index] a screen of the song at [anchor] reads (see [TimingPickState]). */
internal data class TimingReading(val index: Int, val anchor: Int)
