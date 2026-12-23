/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind

/**
 * The shared copies of followed links, each kept as the zip it arrived as and read in place, by the link's key
 * (`FollowedName.keyOf`). Outside the library: no sync run, export, or backup sees them. A copy is replaced whole or not at
 * all, never while one of its files is being read.
 *
 * A copy may have a newer one waiting beside it, taken while the user was reading the one in place; [promote] puts it there.
 */
interface FollowedLocalSource {

    /** The content of [key]'s copy, null where there is none or it cannot be read. */
    suspend fun load(key: String): FollowedBundle?

    /** The text of the song [name], null where its copy holds none of that name. */
    suspend fun readSong(name: FollowedName): String?

    /** The document of the setlist [name] as its copy holds it, null where that holds none of that name. */
    suspend fun readSetlistDocument(name: FollowedName): String?

    /** The bytes of the picture or attachment whose library name is [fileName] in [key]'s copy, checked against that name, or null. */
    suspend fun readLibraryFile(key: String, fileName: String): ByteArray?

    /**
     * Reads the staged [file] through and keeps a copy of it as [key]'s, waiting where [isWaiting]; the staged one stays the
     * caller's. Nothing changes for any answer but [FollowedTake.Taken].
     */
    suspend fun take(key: String, kind: SharedLinkKind, file: StagedFile, isWaiting: Boolean): FollowedTake

    /** Puts the waiting copy of [key] in place; false where none waits. */
    suspend fun promote(key: String): Boolean

    /** The end of [key]'s newest copy, the waiting one included, or null where there is none. */
    suspend fun endOf(key: String): FollowedCopyEnd?

    /** Copies the zip of [key] in place into the staging folder, for an import of it; null where there is none. */
    suspend fun stage(key: String): StagedFile?

    /** Writes the zip of [key] in place into [sink], for an export of it; false, and nothing written, where there is none. */
    suspend fun write(key: String, sink: ExportSink): Boolean

    suspend fun delete(key: String)

    /** Deletes every copy but those of [keys]. */
    suspend fun deleteAllBut(keys: Set<String>)
}

/** What became of a downloaded copy, see [FollowedLocalSource.take]. */
sealed interface FollowedTake {

    data class Taken(val bundle: FollowedBundle) : FollowedTake

    /** Byte for byte the newest one kept already. */
    data object Same : FollowedTake

    /** Damaged, or without what its link says it holds. */
    data object Unreadable : FollowedTake

    /** Its setlist is in a format only a newer Campfire reads. */
    data object FromNewerVersion : FollowedTake
}

/** [size] is how much of the copy's end [version] was made of (`SharedCopyCheck.versionOf`): its whole directory. */
data class FollowedCopyEnd(
    val size: Int,
    val version: String,
)
