/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.deletion

import com.pandulapeter.campfire.data.model.setlist.Setlist as LibrarySetlist

/** One deletion this device made and can still undo, see `RecentlyDeletedRepository`. */
sealed interface RecentlyDeleted {

    /** The identity of the deletion, not of what was deleted: a song deleted, restored, and deleted again is another one. */
    val id: String

    /** Milliseconds since the epoch, by the device's clock. */
    val deletedAt: Long

    val title: String

    /** The bytes its record takes up on disk, without the pictures and attachments kept for it. */
    val size: Long

    /** False where no record could be written, so that only this process can bring it back, and no list shows it. */
    val isKept: Boolean

    /** @param artist Empty where the song names none. */
    data class Song(
        override val id: String,
        override val deletedAt: Long,
        override val title: String,
        val artist: String,
        override val size: Long,
        val song: DeletedSong,
        /** The pictures and attachments [song]'s text names, read from it once rather than by everyone asking. */
        val libraryFileNames: Set<String>,
        override val isKept: Boolean = true,
    ) : RecentlyDeleted

    data class Setlist(
        override val id: String,
        override val deletedAt: Long,
        override val size: Long,
        val setlist: LibrarySetlist,
        override val isKept: Boolean = true,
    ) : RecentlyDeleted {
        override val title get() = setlist.title
    }
}
