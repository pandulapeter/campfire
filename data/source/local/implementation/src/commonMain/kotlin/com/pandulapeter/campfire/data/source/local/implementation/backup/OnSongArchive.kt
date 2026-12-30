/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.data.formats.plist.KeyedArchive
import com.pandulapeter.campfire.data.formats.plist.PropertyListException
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlinx.datetime.TimeZone

/**
 * Reads the set OnSong shares with another OnSong as one file, its "OnSong Archive" (an `.archive` or `.onsongarchive`,
 * https://onsongapp.com/docs/features/formats/onsong-archive/): the `SongSet` it keeps, with its `SongSetItem`s and
 * each one's whole `Song`, as `NSKeyedArchiver` writes them. The objects' fields are the columns of its database
 * ([OnSongDatabase]) by the same names, so they are read, and played, as a library's are.
 *
 * Known from files of 2025 and 2026 that each hold one set. One holding anything else is not read.
 */
internal object OnSongArchive {

    /** The songs of the set [bytes] hold, then its setlist, within [maxSize] of text, or null where they are no such set. An item without its song is reported. */
    suspend fun files(bytes: ByteArray, maxSize: Long, timeZone: TimeZone): List<ImportedFile>? {
        val songless: List<ImportedFile>
        val library = try {
            val set = KeyedArchive.read(bytes)?.root?.takeIf { it.className == "SongSet" } ?: return null
            val items = set.node("songs")?.nodes("collection").orEmpty()
            songless = items.withIndex().filter { (_, item) -> item.node("song") == null }.map { (index) ->
                ImportedFile.unread("#${index + 1}${LibraryFiles.SONG_EXTENSION}", ImportedFile.UnreadReason.COULD_NOT_READ)
            }
            OnSongDatabase.ofSet(
                set = NodeFields(set),
                entries = items.mapNotNull { item -> item.node("song")?.let { NodeFields(item) to NodeFields(it) } },
                maxSize = maxSize,
            )
        } catch (_: PropertyListException) {
            return null
        } catch (_: DamagedLibraryException) {
            return null
        }
        val files = OnSongBackup(library = library, entryNames = emptyList(), timeZone = timeZone).files(entries = emptyMap(), tooLarge = emptySet())
        return (files + songless).ifEmpty { null }
    }

    private class NodeFields(private val node: KeyedArchive.Node) : OnSongDatabase.Fields {

        override fun text(name: String) = node.text(name)

        override fun long(name: String) = node.long(name)

        override val notes get() = OnSongNotes.of(node.textByKey("notes"))
    }
}
