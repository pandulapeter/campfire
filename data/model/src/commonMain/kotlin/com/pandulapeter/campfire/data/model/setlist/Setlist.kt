/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.setlist

import kotlinx.datetime.LocalDate
import kotlin.time.Duration

/**
 * One `*.setlist.json` file in the library. The transposition of a song lives in the entry rather than in the user
 * preferences, so that it travels with the setlist when the library is exported.
 */
data class Setlist(
    /** The file name inside the setlists directory, extension included. Unique, and the identity of the setlist. */
    val fileName: String,
    val title: String,
    /**
     * What the setlist is for, in the user's own words: empty for most of them, and shown under the header of the
     * setlist wherever it is not. It lives in the file next to the title, so it travels through an export, an
     * import or a sync run the way the title does, and the setlists screen's search reads it.
     */
    val description: String,
    /**
     * The day the setlist is for - the gig, the rehearsal, the evening at the fire - which the setlists screen sorts by,
     * the latest on top. It starts as the day the setlist was created in this library and the user may move it. A day
     * rather than a moment, since that is what a setlist is planned for, and written in the file as an ISO date, so it
     * travels with the setlist. Every setlist has one: a file that names no day (or none that reads as one), written
     * before there were dates or by hand, is given the day it is first read or imported on.
     */
    val date: LocalDate,
    /**
     * Whether the setlist's header says how far away [date] is ("In 5 days", "Yesterday"), which is how the day can be
     * read on the setlists screen at all. Off unless the user asks for it, since plenty of setlists are dated only
     * because every setlist is. It lives in the file next to the date, so it travels with the setlist.
     */
    val isCountdownShown: Boolean = false,
    /**
     * Whether the setlist has been put away: it is left out of the setlists screen and of the picker that adds a
     * song to one, until the user asks for the archived ones as well. It lives in the file rather than in the
     * preferences, so that a setlist that was retired on one device is retired on every other one it syncs to.
     */
    val isArchived: Boolean,
    val entries: List<Entry>,
    /**
     * The bytes the file takes up, as the scan listed it or as the last write left it, which is what the library's
     * size on the settings screen adds up. 0 for a setlist that is not in the library yet: one parsed out of an import.
     */
    val size: Long,
    /**
     * The members of the file this version of the app does not know, as the text of a JSON object, or empty where
     * there are none. A later version may add a field to setlists while this one is still installed on another of
     * the user's devices: kept here, that field survives this version's next save of the setlist instead of being
     * dropped from the file and synced away from every device. Opaque to everything but the storage layer.
     */
    val unknownFields: String = "",
    /** The breaks after the last song, which have no song to be kept on; the rest are its [Entry.breaks]. See [items]. */
    val closingBreaks: List<Break> = emptyList(),
    /**
     * Whether the file says it holds something only a later version of the app knows, kept in [unknownFields]: the setlist is
     * whole but for that, which the user is told an update shows.
     */
    val needsNewerVersion: Boolean = false,
) {

    data class Entry(
        val songFileName: String,
        val transposition: Int = 0,
        /**
         * The beats per minute this setlist plays the song at, null for the song's own `{tempo}`. Kept in the entry
         * for the same reason as [transposition]: the band plays the song at it, so it travels with the setlist.
         */
        val tempo: Int? = null,
        /**
         * The fret this setlist capos the song at, null for the song's own `{capo}`. Kept in the entry for the same
         * reason as [tempo]: one set is played with a capo and the next one in another key without, and that is the
         * setlist's business rather than the file's. 0 is a capo taken off for this setlist, which is not the same
         * thing as null.
         */
        val capo: Int? = null,
        /** The same as [Setlist.unknownFields], for one entry. */
        val unknownFields: String = "",
        /**
         * What the player is to remember as the song comes up in this setlist ("Switch to sound 4"), in their own words and
         * empty for most. It belongs to the song's place here, not to the song.
         */
        val note: String = "",
        /**
         * The breaks right before the song, in their order. Kept on the song rather than in a list of their own, so that a
         * version of the app that knows nothing of them keeps each in its place whatever it does to the songs around it.
         */
        val breaks: List<Break> = emptyList(),
    )

    /** A named pause between two songs, or the start of a set: it parts the songs around it wherever they are listed. */
    data class Break(
        /** Empty where the user gave it no name, which is shown as a plain break. */
        val title: String = "",
        /** How long it lasts, null where nothing says. */
        val length: Duration? = null,
        /** The same as [Setlist.unknownFields], for one break. */
        val unknownFields: String = "",
    )
}
