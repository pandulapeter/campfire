/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.index

import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `sync-index.json` as devices already have it on disk. The store reads it leniently, so a field renamed in
 * [SyncIndexDocument] would not fail to decode: it would read as its default, an empty index, and the next run would
 * bring back every file deleted since the last one. These documents are written out by hand for that reason, rather
 * than by the class they test.
 */
class SyncIndexDocumentTest {

    @Test
    fun `an index in the current format is read with every field`() = runTest {
        val document = load(
            """
            {
                "providerId": "dropbox",
                "accountId": "dropbox:dbid:1",
                "lastSyncedAt": 1760000000000,
                "isRunInProgress": true,
                "isAutomaticRunInProgress": true,
                "entries": {
                    "songs/song_1.cho": {
                        "localHash": "hash1",
                        "remoteRevision": "r1"
                    },
                    "setlists/Summer tour.setlist.json": {
                        "localHash": "hash2",
                        "remoteRevision": "r2"
                    }
                },
                "syncedPreferences": {
                    "version": 1
                },
                "syncedPreferencesFields": ["capo", "tags"],
                "syncedPreferencesRevision": "r3",
                "dismissedLibraryMovedNote": "moved"
            }
            """.trimIndent(),
        )

        assertEquals(
            SyncIndexDocument(
                providerId = "dropbox",
                accountId = "dropbox:dbid:1",
                lastSyncedAt = 1_760_000_000_000,
                isRunInProgress = true,
                isAutomaticRunInProgress = true,
                entries = mapOf(
                    "songs/song_1.cho" to SyncIndexDocument.Entry(localHash = "hash1", remoteRevision = "r1"),
                    "setlists/Summer tour.setlist.json" to SyncIndexDocument.Entry(localHash = "hash2", remoteRevision = "r2"),
                ),
                syncedPreferences = JsonObject(mapOf("version" to JsonPrimitive(1))),
                syncedPreferencesFields = setOf("capo", "tags"),
                syncedPreferencesRevision = "r3",
                dismissedLibraryMovedNote = "moved",
            ),
            document,
        )
        assertEquals(
            mapOf(
                song(1) to SyncIndexEntry(localHash = "hash1", remoteRevision = "r1"),
                SyncKey(LibraryCollections.SETLISTS, "Summer tour.setlist.json") to SyncIndexEntry(localHash = "hash2", remoteRevision = "r2"),
            ),
            document.toIndex(LibraryCollections.all),
        )
    }

    /** As the versions before automatic runs were marked and before the per-song preferences were synced wrote it. */
    @Test
    fun `an index written before the newer fields existed is read whole`() = runTest {
        val document = load(
            """
            {
                "providerId": "dropbox",
                "accountId": "dropbox:dbid:1",
                "lastSyncedAt": 42,
                "isRunInProgress": false,
                "entries": {
                    "songs/song_1.cho": {
                        "localHash": "hash1",
                        "remoteRevision": "r1"
                    }
                }
            }
            """.trimIndent(),
        )

        assertEquals(
            SyncIndexDocument(
                providerId = "dropbox",
                accountId = "dropbox:dbid:1",
                lastSyncedAt = 42,
                entries = mapOf("songs/song_1.cho" to SyncIndexDocument.Entry(localHash = "hash1", remoteRevision = "r1")),
            ),
            document,
        )
    }

    @Test
    fun `an index the store wrote is read back unchanged`() = runTest {
        val localSource = FakeSyncIndexLocalSource()
        val store = SyncIndexStore(localSource, testEnvironment())
        val document = SyncIndexDocument(
            providerId = "dropbox",
            accountId = "dropbox:dbid:1",
            lastSyncedAt = 42,
            isRunInProgress = true,
            isAutomaticRunInProgress = true,
            entries = mapOf("songs/song_1.cho" to SyncIndexDocument.Entry(localHash = "hash1", remoteRevision = "r1")),
            syncedPreferences = JsonObject(mapOf("version" to JsonPrimitive(1))),
        )

        store.save(document)

        assertEquals(document, store.load())
    }

    /** Only where it says something: the index has an entry per library file, and is written whole every few seconds. */
    @Test
    fun `an entry says that its deletion was sent only once it was`() = runTest {
        val localSource = FakeSyncIndexLocalSource()
        val store = SyncIndexStore(localSource, testEnvironment())
        val kept = SyncIndexEntry(localHash = "hash1", remoteRevision = "r1")
        val index = mapOf(song(1) to kept, song(2) to kept.copy(isDeletionSent = true))

        store.save(SyncIndexDocument.of("dropbox", "dropbox:dbid:1", lastSyncedAt = 1, index, syncedPreferences = null, syncedPreferencesFields = emptySet()))

        val entries = Json.parseToJsonElement(localSource.index!!).jsonObject.getValue("entries").jsonObject
        assertEquals(listOf(false, true), listOf(song(1), song(2)).map { "isDeletionSent" in entries.getValue(it.path).jsonObject })
        assertEquals(index, store.load().toIndex(LibraryCollections.all))
    }

    /** The index is keyed by a path, and a key has to survive the round trip through it unchanged. */
    @Test
    fun `a key survives being written to the index and read back`() {
        val key = SyncKey(LibraryCollections.SETLISTS, "Summer tour.setlist.json")
        assertEquals(expected = key, actual = SyncKey.fromPath(key.path, LibraryCollections.all))
    }

    @Test
    fun `a key with a slash in the name is not read back as something else`() =
        assertEquals(expected = null, actual = SyncKey.fromPath("nonsense", LibraryCollections.all))

    private suspend fun TestScope.load(text: String) =
        SyncIndexStore(FakeSyncIndexLocalSource(index = text), testEnvironment()).load()
}
