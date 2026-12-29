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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.api.RecentlyDeletedLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.mapper.respelled
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDeletedSetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toRecentlyDeleted
import com.pandulapeter.campfire.data.source.local.implementation.model.RecentlyDeletedDocument
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.BatchRead
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import kotlin.time.Clock

/** Records are encoded, decoded, and titled on [Dispatchers.Default], for the reason the songs are parsed there. */
@Single
internal class RecentlyDeletedLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : RecentlyDeletedLocalSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadRecords(): RecentlyDeletedLocalSource.Records = withContext(Dispatchers.Default) {
        val files = fileStorage.list(DIRECTORY).filter { it.name.endsWith(EXTENSION) }
        val readable = mutableListOf<RecentlyDeleted>()
        val unreadable = mutableMapOf<String, Long>()
        files.zip(fileStorage.readTexts(DIRECTORY, files.map { it.name })).forEach { (file, answer) ->
            val id = file.name.removeSuffix(EXTENSION)
            // Only the kind of failure is logged: a message may quote what it failed on, which here is somebody's song.
            logger.recovering(
                describe = { "Could not read what a deletion kept: ${it::class.simpleName}" },
                fallback = { unreadable[id] = file.lastModified },
            ) {
                when (answer) {
                    is BatchRead.Text -> try {
                        readable += recordOf(id = id, text = answer.text, size = file.size)
                    } catch (exception: SerializationException) {
                        if (answer.text.endsWith(END)) throw exception else deleteCutOff(id)
                    }
                    BatchRead.Missing -> Unit
                    is BatchRead.Failed -> throw answer.cause
                }
            }
        }
        RecentlyDeletedLocalSource.Records(readable = readable, unreadable = unreadable)
    }

    /**
     * For a record that does not parse and lacks its [END], as a page reloaded in the middle of its first write leaves it.
     * Nothing is lost with it, as the first write comes before the deletion, and a later one replaces the record in one
     * step. One that stays is tried again by the next load; it names nothing, so it is not among the unreadable ones.
     */
    private suspend fun deleteCutOff(id: String) =
        logger.recovering(describe = { "Could not delete a record that was cut off: ${it::class.simpleName}" }, fallback = {}) {
            deleteRecord(id)
            logger.log("Deleted the record of a deletion that was cut off.")
        }

    private fun recordOf(id: String, text: String, size: Long): RecentlyDeleted {
        val document = json.decodeFromString<RecentlyDeletedDocument>(text)
        require(document.version <= RecentlyDeletedDocument.FORMAT_VERSION) { "The record was written by a later version." }
        val setlist = document.setlist
        return if (setlist == null) {
            requireNotNull(document.song) { "The record holds nothing." }.toModel()
                .let { song ->
                    song.copy(
                        fileName = fileStorage.listedNameOf(song.fileName),
                        setlists = song.setlists.map { it.copy(entries = it.entries.respelled(fileStorage::listedNameOf)) },
                    )
                }
                .toRecentlyDeleted(id = id, deletedAt = document.deletedAt, size = size)
        } else {
            RecentlyDeleted.Setlist(
                id = id,
                deletedAt = document.deletedAt,
                size = size,
                setlist = setlist.toModel(undatedDay = Clock.System.todayIn(TimeZone.currentSystemDefault()))
                    .let { it.copy(fileName = fileStorage.listedNameOf(it.fileName), entries = it.entries.respelled(fileStorage::listedNameOf)) },
            )
        }
    }

    override suspend fun saveSong(id: String, deletedAt: Long, song: DeletedSong) = withContext(Dispatchers.Default) {
        song.toRecentlyDeleted(id = id, deletedAt = deletedAt, size = write(id, RecentlyDeletedDocument(deletedAt = deletedAt, song = song.toDocument())))
    }

    override suspend fun saveSetlist(id: String, deletedAt: Long, setlist: Setlist) = withContext(Dispatchers.Default) {
        RecentlyDeleted.Setlist(
            id = id,
            deletedAt = deletedAt,
            size = write(id, RecentlyDeletedDocument(deletedAt = deletedAt, setlist = setlist.toDeletedSetlistDocument())),
            setlist = setlist,
        )
    }

    /** Answers the size of the file, which is the text's: every platform writes it as UTF-8 with nothing before it. */
    private suspend fun write(id: String, document: RecentlyDeletedDocument): Long {
        val text = json.encodeToString(document) + END
        fileStorage.writeText(DIRECTORY, id + EXTENSION, text)
        return text.encodeToByteArray().size.toLong()
    }

    override suspend fun deleteRecord(id: String) = fileStorage.delete(DIRECTORY, id + EXTENSION)

    private companion object {
        val DIRECTORY = StorageDirectory.DELETED
        const val EXTENSION = ".json"

        /** Ends every record and is nowhere else in one, since JSON escapes it: a text without it may be cut off anywhere. */
        const val END = "\n"
    }
}
