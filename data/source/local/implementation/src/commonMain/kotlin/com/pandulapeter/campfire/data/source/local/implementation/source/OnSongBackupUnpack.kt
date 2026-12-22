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

import com.pandulapeter.campfire.data.formats.sqlite.SqliteDatabase
import com.pandulapeter.campfire.data.formats.zip.ByteArrayEntrySink
import com.pandulapeter.campfire.data.formats.zip.EntryPolicy
import com.pandulapeter.campfire.data.formats.zip.UnreadZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipDirectory
import com.pandulapeter.campfire.data.formats.zip.ZipSource
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.backup.DamagedLibraryException
import com.pandulapeter.campfire.data.source.local.implementation.backup.OnSongBackup
import com.pandulapeter.campfire.data.source.local.implementation.backup.OnSongDatabase
import com.pandulapeter.campfire.data.source.local.implementation.source.ArchiveEntryPolicy.fileName
import com.pandulapeter.campfire.data.source.local.implementation.source.ArchiveEntryPolicy.isHidden
import com.pandulapeter.campfire.data.source.local.implementation.staging.ImportStaging
import com.pandulapeter.campfire.data.source.local.implementation.staging.StagingEntrySink
import com.pandulapeter.campfire.data.source.local.implementation.staging.StagingRequest
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone

/**
 * The part of an unpack that reads an archive holding OnSong's library ([OnSongBackup]) for what its database says rather
 * than entry by entry. The database is staged, and read from there a page at a time, since a library's may be larger than
 * a phone's memory; it is gone from the staging folder once this returns or fails.
 */
internal class OnSongBackupUnpack(
    private val fileStorage: FileStorage,
    private val staging: ImportStaging,
    private val logger: Logger,
    private val request: StagingRequest,
) {
    /** @param textSize What the songs count against the import's budget. */
    class Unpacked(val files: List<ImportedFile>, val textSize: Long)

    /** The library in [directory] within [maxSize] of songs, or null where it holds none, for its entries to be read as the files they are. */
    suspend fun unpack(directory: ZipDirectory, maxSize: Long): Unpacked? {
        val databaseName = (0 until directory.entryCount).asSequence().map(directory::nameOf)
            .filter { OnSongBackup.isDatabaseName(it.fileName) && !it.isHidden }
            .minByOrNull { it.length } ?: return null
        val names = (0 until directory.entryCount).map(directory::nameOf)
        val database = readDatabase(directory, databaseName, maxSize)
        val backup = OnSongBackup(library = database, entryNames = names.filterNot { it.isHidden }, timeZone = TimeZone.currentSystemDefault())
        val wanted = backup.entriesToRead
        val sinks = mutableMapOf<String, ByteArrayEntrySink>()
        var size = database.textSize
        val unread = if (wanted.isEmpty()) emptyList() else directory.walk(
            maxTotalSize = Long.MAX_VALUE,
            limitOf = { name, _ -> if (name in wanted) EntryPolicy.Read(minOf(ImportLimits.maxSizeOf(name.fileName), maxSize - size)) else EntryPolicy.Skip },
            onCharged = { _, declaredSize -> size += declaredSize },
            sinkOf = { name, declaredSize -> ByteArrayEntrySink(declaredSize).also { sinks[name] = it } },
        ).unread.filter { it.name in wanted }
        logger.log("Read an OnSong library: ${database.songs.size} songs, ${database.sets.size} sets, ${wanted.size} of the archive's ${names.size} entries.")
        return Unpacked(
            files = backup.files(
                entries = sinks.filterValues { it.isClosed }.mapValues { it.value.bytes() },
                tooLarge = unread.filter { it.reason == UnreadZipEntry.Reason.TOO_LARGE }.mapTo(mutableSetOf()) { it.name },
            ),
            textSize = size,
        )
    }

    private suspend fun readDatabase(directory: ZipDirectory, databaseName: String, maxSize: Long): OnSongDatabase {
        val logName = databaseName + WRITE_AHEAD_LOG_SUFFIX
        val staged = mutableListOf<Pair<String, StagedFile>>()
        try {
            val unread = directory.walk(
                maxTotalSize = Long.MAX_VALUE,
                limitOf = { name, _ -> if (name == databaseName || name == logName) EntryPolicy.Read(ImportLimits.MAX_STAGED_ARCHIVE_SIZE) else EntryPolicy.Skip },
                sinkOf = { name, declaredSize ->
                    StagingEntrySink(staging, staging.openArchive(request, announcedSize = declaredSize)) { staged += name to it }
                },
            ).unread.filter { it.name == databaseName || it.name == logName }
            if (unread.any { it.reason == UnreadZipEntry.Reason.ENCRYPTED }) throw ProtectedArchiveException()
            // Without its log a database is one of an earlier day, which would pass for the library.
            if (unread.isNotEmpty()) throw DamagedLibraryException("The library's database could not be read out of the archive.")
            // Of two entries of one name the last is the archive's, as an unzip program leaves it.
            val files = staged.toMap()
            return withSource(files.getValue(databaseName)) { database ->
                val log = files[logName]?.takeIf { it.size > 0 }
                if (log == null) read(database, null, maxSize) else withSource(log) { read(database, it, maxSize) }
            }
        } finally {
            withContext(NonCancellable) { staged.forEach { (_, file) -> staging.deleteFile(request, file) } }
        }
    }

    private suspend fun read(database: ZipSource, log: ZipSource?, maxSize: Long) = OnSongDatabase.read(SqliteDatabase.open(database, log), maxSize)

    private suspend fun <T> withSource(file: StagedFile, block: suspend (ZipSource) -> T): T {
        val source = fileStorage.openSource(StorageDirectory.IMPORTS, file.name) ?: throw LibraryStorageException("The staged database is gone.")
        return try {
            block(FileZipSource(source))
        } finally {
            withContext(NonCancellable) { source.close() }
        }
    }

    private companion object {
        const val WRITE_AHEAD_LOG_SUFFIX = "-wal"
    }
}
