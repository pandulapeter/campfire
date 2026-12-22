/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.formats.zip.ByteArrayEntrySink
import com.pandulapeter.campfire.data.formats.zip.EntryPolicy
import com.pandulapeter.campfire.data.formats.zip.EntrySink
import com.pandulapeter.campfire.data.formats.zip.UnreadZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipException
import com.pandulapeter.campfire.data.formats.zip.ZipReader
import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.source.local.api.NewerSetlistException
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toSong
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import kotlinx.coroutines.yield
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * Reads the setlist and the songs of a shared copy, which an app packed flat: the setlist and its songs at the top under
 * the names the setlist gives them, and their pictures and attachments under `images/`.
 */
internal object FollowedCopyReader {

    /**
     * The content of the zip [source] reads, named for the link of [key]. [readsEverything] reads the pictures and
     * attachments through as well, holding none, so that a damaged copy is found before it replaces a good one.
     *
     * @param modifiedAt What the songs' `lastModified` says: when this device took the copy, which carries no dates.
     * @throws ZipException for an archive that cannot be opened.
     * @throws NewerSetlistException for a setlist in a later version's format.
     * @throws IllegalArgumentException for a damaged entry, and for a setlist that is none.
     */
    suspend fun read(source: FileSource, key: String, modifiedAt: Long, readsEverything: Boolean): FollowedBundle {
        val texts = mutableListOf<Pair<String, ByteArrayEntrySink>>()
        val walk = ZipReader.open(FileZipSource(source)).walk(
            maxTotalSize = ImportLimits.MAX_SHARED_COPY_SIZE + ImportLimits.MAX_SHARED_ATTACHMENTS_SIZE,
            limitOf = { name, _ ->
                when {
                    name.isTextOfCopy -> EntryPolicy.Read(ImportLimits.MAX_TEXT_FILE_SIZE)
                    readsEverything -> EntryPolicy.Read(ImportLimits.MAX_ATTACHMENT_FILE_SIZE)
                    else -> EntryPolicy.Skip
                }
            },
        ) { name, declaredSize -> if (name.isTextOfCopy) ByteArrayEntrySink(declaredSize).also { texts += name to it } else DiscardingEntrySink }
        walk.unread.firstOrNull { it.reason != UnreadZipEntry.Reason.NOT_WANTED }?.let { throw IllegalArgumentException("An entry of the shared copy is ${it.reason}.") }
        val songs = mutableListOf<Song>()
        var setlist: Setlist? = null
        // A zip may hold one name twice, and the lists key their rows by the name: the first is the one its text is read from.
        texts.distinctBy { (name, _) -> name }.forEach { (name, sink) ->
            yield()
            val bytes = sink.bytes()
            val text = bytes.decodeLibraryText()
            if (LibraryFiles.isSetlistFileName(name)) {
                if (setlist == null) setlist = SetlistDocumentFormat.decode(text)
                    .toModel(fileName = name, size = bytes.size.toLong(), undatedDay = Clock.System.todayIn(TimeZone.currentSystemDefault()))
                    .followed(key)
            } else {
                // Read under the file's own name, which titles a song that names no title.
                songs += StoredFileInfo(name = name, size = bytes.size.toLong(), lastModified = modifiedAt).toSong(ChordProParser.summarize(text), text).followed(key)
            }
        }
        return FollowedBundle(setlist = setlist, songs = songs)
    }

    private val String.isTextOfCopy get() = '/' !in this && (LibraryFiles.isSongFileName(this) || LibraryFiles.isSetlistFileName(this))

    /** The sender's archiving says nothing about this user's gigs, who would not find the setlist they just followed. */
    private fun Setlist.followed(key: String) = copy(
        fileName = FollowedName(key, fileName).toString(),
        isArchived = false,
        entries = entries.map { it.copy(songFileName = FollowedName(key, it.songFileName).toString()) },
    )

    private fun Song.followed(key: String): Song = copy(
        fileName = FollowedName(key, fileName).toString(),
        canUpdateFileName = false,
        instrumentReadings = instrumentReadings.mapValues { (_, reading) -> reading.followed(key) },
    )

    private object DiscardingEntrySink : EntrySink {
        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) = Unit
        override suspend fun close(sha256Hex: String) = Unit
        override suspend fun abandon() = Unit
    }
}
