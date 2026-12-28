/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.library

import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.songOverridesOf
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.source.local.api.ImportStagingLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.source.NoDownloads
import com.pandulapeter.campfire.data.source.local.implementation.source.RecentlyDeletedLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.SetlistLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.SongLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.StyleLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.UserPreferencesLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.importGraph
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.domain.api.export.ExportLibraryUseCase
import com.pandulapeter.campfire.domain.api.images.HoldPickedAttachmentsUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import kotlinx.coroutines.flow.first
import org.koin.core.Koin
import org.koin.core.KoinApplication
import kotlin.test.assertEquals
import kotlin.test.fail

/** What a library holds, by file name: what the user would find missing or changed. Setlists carry no size here. */
internal data class LibraryContents(
    val songs: Map<String, String>,
    val setlists: Map<String, Setlist>,
    val styles: Map<String, String>,
    val overrides: Map<String, SongOverrides>,
)

/**
 * One process of the app over [disk], wired as the app wires it but for the network and the interface: a restart is
 * another one of these over the same disk.
 */
internal class SimulatedDevice(disk: InMemoryFileStorage) : AutoCloseable {

    val storage = FaultyFileStorage(disk)
    private val application: KoinApplication = importGraph(storage = storage, downloads = NoDownloads)
    val koin: Koin = application.koin
    val recentlyDeleted = koin.get<RecentlyDeletedRepository>()
    private val quiet = Logger { }

    /** What the app does as it opens: every list read, and the pictures of earlier sessions tidied. */
    suspend fun start() = apply {
        koin.get<ImportStagingLocalSource>().deleteOtherSessions()
        koin.get<LoadScreenDataUseCase>()(isRescan = false)
        recentlyDeleted.loadIfNeeded()
        koin.get<HoldPickedAttachmentsUseCase>()(emptySet())
    }

    /** The library as its files hold it, read without the app. */
    suspend fun contentsOnDisk() = LibraryContents(
        songs = SongLocalSourceImpl(storage, quiet).loadSongFileSizes().keys.associateWith { checkNotNull(storage.readText(StorageDirectory.SONGS, it)) },
        setlists = SetlistLocalSourceImpl(storage, quiet).loadSetlists().associate { it.setlist.fileName to it.setlist.copy(size = 0) },
        styles = StyleLocalSourceImpl(storage, quiet).loadStyles().associate { it.fileName to it.text },
        overrides = overridesIn(UserPreferencesLocalSourceImpl(storage, quiet).loadUserPreferences()),
    )

    /** What the open app plays its songs by, which a failed write leaves ahead of the disk until the next one. */
    suspend fun overridesShown() = overridesIn(checkNotNull(koin.get<UserPreferencesRepository>().userPreferences.first().data))

    private fun overridesIn(preferences: UserPreferences) = (preferences.transpositions.keys + preferences.tempos.keys + preferences.capos.keys)
        .associateWith { preferences.songOverridesOf(it) }

    /**
     * Fails where a list on screen, or a text about to be opened, is not what a fresh read of the files gives. What waits
     * to be restored is compared only where [areRecordsWritten]: a record that could not be written again, or
     * deleted, is right in memory alone until the process ends, by design.
     */
    suspend fun checkListsAgreeWithDisk(areRecordsWritten: Boolean) {
        val songs = koin.get<SongRepository>().songs.first().data.orEmpty()
        assertSameFiles(
            what = "songs",
            onDisk = SongLocalSourceImpl(storage, quiet).loadSongs { }.map { it.fileName to it.copy(lastModified = 0, instrumentReadings = emptyMap()) },
            listed = songs.map { it.fileName to it.copy(lastModified = 0, instrumentReadings = emptyMap()) },
        )
        assertSameFiles(
            what = "setlists",
            onDisk = SetlistLocalSourceImpl(storage, quiet).loadSetlists().map { it.setlist.fileName to it.setlist },
            listed = koin.get<SetlistRepository>().setlists.first().data.orEmpty().map { it.fileName to it },
        )
        assertSameFiles(
            what = "styles",
            onDisk = StyleLocalSourceImpl(storage, quiet).loadStyles().map { it.fileName to it },
            listed = koin.get<StyleRepository>().styles.first().data.orEmpty().map { it.fileName to it },
        )
        if (areRecordsWritten) {
            assertSameFiles(
                what = "recent deletions",
                onDisk = RecentlyDeletedLocalSourceImpl(storage, quiet).loadRecords().readable.map { it.id to it.comparable() },
                listed = recentlyDeleted.entries.value.orEmpty().map { it.id to it.comparable() },
            )
        }
        val contents = koin.get<SongContentRepository>()
        songs.forEach { song ->
            assertEquals(storage.readText(StorageDirectory.SONGS, song.fileName), contents.loadSongContent(song.fileName)?.text, "The text ${song.fileName} opens with")
        }
    }

    /**
     * Without the size of the setlist's file, which is no part of its record, a song it names twice, which it holds once,
     * and the order of a song's setlists, which means nothing.
     */
    private fun RecentlyDeleted.comparable() = when (this) {
        is RecentlyDeleted.Setlist -> copy(setlist = setlist.copy(size = 0, entries = setlist.entries.distinctBy { LibraryFiles.identityKey(it.songFileName) }))
        is RecentlyDeleted.Song -> copy(song = song.copy(setlists = song.setlists.sortedBy { it.toString() }))
    }

    private fun assertSameFiles(what: String, onDisk: List<Pair<String, Any>>, listed: List<Pair<String, Any>>) {
        assertEquals(listed.map { it.first }.distinct().size, listed.size, "The $what are listed twice: ${listed.map { it.first }}")
        assertEquals(onDisk.toMap(), listed.toMap(), "The listed $what are not those on the disk")
    }

    /** The whole library as the app exports it. */
    suspend fun exportLibrary(): ByteArray {
        val result = koin.get<ExportLibraryUseCase>()(leftOut = emptySet()) ?: fail("The library did not export")
        assertEquals(emptyList(), result.skippedFileNames, "The export left files out")
        return when (val content = result.file.content) {
            is ExportedContent.Bytes -> content.bytes
            is ExportedContent.TemporaryFile -> checkNotNull(storage.readBytes(StorageDirectory.EXPORTS, content.storedName))
        }
    }

    /** [archive] received as a picked archive is. */
    suspend fun staged(name: String, archive: ByteArray) = ImportedFile(
        name = name,
        bytes = ByteArray(0),
        staged = koin.get<ImportStagingLocalSource>().receiveArchive(announcedSize = archive.size.toLong()).run {
            write(archive, 0, archive.size)
            finish()
        },
    )

    override fun close() = application.close()
}
