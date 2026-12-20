/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.HERE
import com.pandulapeter.campfire.data.sync.implementation.ORIGINAL
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.THERE
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.indexOf
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A device that runs out of room while a run brings files down: what is still fetched, what still goes up, and what is said. */
class SyncEngineFullDeviceTest {

    private val local = FakeLibraryFileLocalSource()
    private val cloud = FakeSyncProvider()

    @Test
    fun `after a write refused for space the run fetches nothing as large and the edits still go up`() = runTest {
        local.files[song("edited")] = HERE
        cloud.files[song("edited")] = ORIGINAL to "r0"
        cloud.files[song("small")] = THERE to "r0"
        // The larger ones move one at a time, so the second is asked about only once the first was refused.
        val attachments = listOf(attachment(1), attachment(2)).onEach { (key, bytes) -> cloud.files[key] = bytes to "r0" }
        local.maxWrittenSize = ROOM

        val first = run(indexOf(song("edited") to ORIGINAL))

        assertEquals(1, attachments.sumOf { (key, _) -> cloud.downloadCounts[key] ?: 0 })
        assertEquals(attachments.map { it.first.name }.toSet(), first.summary.failed.toSet())
        assertTrue(first.summary.isLocalStorageFull)
        assertContentEquals(THERE, local.files[song("small")])
        assertContentEquals(HERE, cloud.files.getValue(song("edited")).first)

        local.maxWrittenSize = null
        val second = run(first.index)

        assertEquals(emptyList(), second.summary.failed)
        assertFalse(second.summary.isLocalStorageFull)
        attachments.forEach { (key, bytes) -> assertContentEquals(bytes, local.files[key]) }
    }

    @Test
    fun `a refused write keeps smaller files coming`() = runTest {
        val (large, bytes) = attachment(1)
        cloud.files[large] = bytes to "r0"
        val songs = (1..40).map(::song).onEach { cloud.files[it] = THERE to "r0" }
        local.maxWrittenSize = ROOM

        val completed = run(SyncIndexDocument())

        assertEquals(listOf(large.name), completed.summary.failed)
        assertTrue(local.files.keys.containsAll(songs))
    }

    @Test
    fun `of several writes refused at once the smallest decides what is skipped`() = runTest {
        // Twelve downloads go at once, all in hand before the first is refused. The last one asked for lets the rest go and
        // so is refused first: the larger refusals come after the smallest one and may not raise what it set.
        val refused = (1..12).associate { number -> song(number) to ByteArray(if (number == 12) 300 else 300 + number) { number.toByte() } }
        val asLarge = (20..40).map(::song)
        refused.forEach { (key, bytes) -> cloud.files[key] = bytes to "r0" }
        asLarge.forEach { key -> cloud.files[key] = ByteArray(300) to "r0" }
        cloud.files[song(50)] = THERE to "r0"
        val allAsked = CompletableDeferred<Unit>()
        cloud.onDownload = { key ->
            if (key in refused) {
                if (cloud.downloadCounts.keys.containsAll(refused.keys)) allAsked.complete(Unit)
                allAsked.await()
            }
        }
        local.maxWrittenSize = 200

        val completed = run(SyncIndexDocument())

        assertEquals(refused.keys + song(50), cloud.downloadCounts.keys.toSet())
        assertEquals(setOf(song(50)), local.files.keys.toSet())
        assertEquals(refused.size + asLarge.size, completed.summary.failed.size)
        assertTrue(completed.summary.isLocalStorageFull)
    }

    @Test
    fun `a run refused nothing skips nothing and says nothing`() = runTest {
        val attachments = (1..3).map(::attachment).onEach { (key, bytes) -> cloud.files[key] = bytes to "r0" }
        (1..20).forEach { cloud.files[song(it)] = THERE to "r0" }

        val completed = run(SyncIndexDocument())

        assertEquals(attachments.size + 20, completed.summary.downloaded)
        assertEquals(emptyList(), completed.summary.failed)
        assertFalse(completed.summary.isLocalStorageFull)
    }

    @Test
    fun `a write refused for another reason fails its file alone`() = runTest {
        val attachments = listOf(attachment(1), attachment(2)).onEach { (key, bytes) -> cloud.files[key] = bytes to "r0" }
        local.onWrite = { throw IllegalStateException("Permission denied") }

        val completed = run(SyncIndexDocument())

        attachments.forEach { (key, _) -> assertEquals(1, cloud.downloadCounts[key]) }
        assertFalse(completed.summary.isLocalStorageFull)
    }

    @Test
    fun `a conflict whose copy has no room loses neither version and skips no smaller file`() = runTest {
        // Met for the first time, so the copy refused is this device's own version, which the listing says nothing about.
        val here = ByteArray(2 * ROOM) { 1 }
        local.files[song(1)] = here
        cloud.files[song(1)] = THERE to "r0"
        cloud.files[song(2)] = ByteArray(THERE.size + 1) { 2 } to "r0"
        local.maxWrittenSize = ROOM

        val completed = run(SyncIndexDocument())

        assertEquals(listOf(song(1).name), completed.summary.failed)
        assertTrue(completed.summary.isLocalStorageFull)
        assertContentEquals(here, local.files[song(1)])
        assertContentEquals(THERE, cloud.files.getValue(song(1)).first)
        assertTrue(song(2) in local.files)
    }

    private suspend fun run(index: SyncIndexDocument) =
        assertIs<SyncEngine.Result.Completed>(synchronize(local, cloud, index))

    /** Over the large file threshold, as the attachments that fill a phone are. */
    private fun attachment(number: Int): Pair<SyncKey, ByteArray> {
        val bytes = ByteArray(LibraryCollections.LARGE_FILE_THRESHOLD.toInt() + number)
        return SyncKey(kind = LibraryCollections.FILES, name = "${Sha256.hashToHex(bytes).take(16)}.pdf") to bytes
    }

    private companion object {
        const val ROOM = 1_000
    }
}
