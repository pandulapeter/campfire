/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.blob
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.checklist
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.clip
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.engine
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.note
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.synchronize
import com.pandulapeter.campfire.data.sync.implementation.run.OtherAppLibrary.syncedIndexOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What another app's documents name, read by its own [SyncReferences], is kept and restored by a whole run. */
class SyncEngineReferencesTest {

    @Test
    fun `a file a note names goes back up when another device deleted it from the folder`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(NOTE to NAMING, BLOB to BLOB_BYTES))
        val cloud = FakeSyncProvider(mapOf(NOTE to NAMING))

        synchronize(local, cloud, syncedIndexOf(NOTE to NAMING, BLOB to BLOB_BYTES))

        assertContentEquals(BLOB_BYTES, local.files[BLOB])
        assertContentEquals(BLOB_BYTES, cloud.files[BLOB]?.first)
    }

    @Test
    fun `a file no note names is deleted here when another device deleted it from the folder`() = runTest {
        val plain = "Groceries".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(mapOf(NOTE to plain, BLOB to BLOB_BYTES))
        val cloud = FakeSyncProvider(mapOf(NOTE to plain))

        synchronize(local, cloud, syncedIndexOf(NOTE to plain, BLOB to BLOB_BYTES))

        assertNull(local.files[BLOB])
        assertNull(cloud.files[BLOB])
    }

    @Test
    fun `a file a note names that no side holds is asked back from its collection’s history`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(NOTE to NAMING))
        val cloud = FakeSyncProvider(mapOf(NOTE to NAMING))
        cloud.deletedFiles[BLOB] = BLOB_BYTES

        val first = synchronize(local, cloud, syncedIndexOf(NOTE to NAMING))
        synchronize(local, cloud, first.index)

        assertTrue(first.asksForFollowUp)
        assertEquals(listOf(BLOB), cloud.restoreRequests)
        assertContentEquals(BLOB_BYTES, local.files[BLOB])
    }

    @Test
    fun `a file is asked back only from the history of the collection its document names files of`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(CHECKLIST to NAMING))
        val cloud = FakeSyncProvider(mapOf(CHECKLIST to NAMING))
        cloud.deletedFiles[BLOB] = BLOB_BYTES

        synchronize(local, cloud, syncedIndexOf(CHECKLIST to NAMING))

        assertEquals(listOf(CLIP), cloud.restoreRequests)
        assertEquals(setOf(BLOB), cloud.deletedFiles.keys)
    }

    @Test
    fun `a file another collection holds under its name is asked back all the same`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(NOTE to NAMING, CHECKLIST to NAMING, BLOB to BLOB_BYTES))
        val cloud = FakeSyncProvider(mapOf(NOTE to NAMING, CHECKLIST to NAMING, BLOB to BLOB_BYTES))
        cloud.deletedFiles[CLIP] = BLOB_BYTES

        val first = synchronize(local, cloud, syncedIndexOf(NOTE to NAMING, CHECKLIST to NAMING, BLOB to BLOB_BYTES))
        synchronize(local, cloud, first.index)

        assertContentEquals(BLOB_BYTES, local.files[CLIP])
        assertContentEquals(BLOB_BYTES, local.files[BLOB])
    }

    @Test
    fun `a file is deleted here although another collection’s file of its name is named`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(CHECKLIST to NAMING, BLOB to BLOB_BYTES, CLIP to BLOB_BYTES))
        val cloud = FakeSyncProvider(mapOf(CHECKLIST to NAMING, CLIP to BLOB_BYTES))

        synchronize(local, cloud, syncedIndexOf(CHECKLIST to NAMING, BLOB to BLOB_BYTES, CLIP to BLOB_BYTES))

        assertNull(local.files[BLOB])
        assertContentEquals(BLOB_BYTES, local.files[CLIP])
        assertNull(cloud.files[BLOB])
    }

    @Test
    fun `what the app holds of one collection keeps no file of another`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(BLOB to BLOB_BYTES, CLIP to BLOB_BYTES))
        val gates = mapOf<SyncCollection, ContentWritesGate>(CLIP.kind to { it(HeldContentFiles(named = setOf(CLIP.name))) })

        synchronize(local, FakeSyncProvider(), syncedIndexOf(BLOB to BLOB_BYTES, CLIP to BLOB_BYTES), engine(local, gates))

        assertEquals(setOf(CLIP), local.files.keys)
    }

    @Test
    fun `an unreadable document keeps no file of a collection its kind names nothing of`() = runTest {
        val local = FakeLibraryFileLocalSource(
            files = mapOf(CHECKLIST to NAMING, BLOB to BLOB_BYTES, CLIP to BLOB_BYTES),
            onRead = { if (it == CHECKLIST) throw IllegalStateException("unreadable") },
        )
        val cloud = FakeSyncProvider(mapOf(CHECKLIST to NAMING))

        synchronize(local, cloud, syncedIndexOf(CHECKLIST to NAMING, BLOB to BLOB_BYTES, CLIP to BLOB_BYTES))

        assertEquals(setOf(CHECKLIST, CLIP), local.files.keys)
    }

    @Test
    fun `a damaged copy in one collection is fetched once and keeps no intact one of its name in another from coming down`() = runTest {
        val local = FakeLibraryFileLocalSource(mapOf(CHECKLIST to NAMING))
        val cloud = FakeSyncProvider(mapOf(CHECKLIST to NAMING))
        cloud.files[BLOB] = DAMAGED to "r1"
        val engine = engine(local)
        val first = synchronize(local, cloud, syncedIndexOf(CHECKLIST to NAMING), engine)
        cloud.files[CLIP] = BLOB_BYTES to "r1"
        val second = synchronize(local, cloud, first.index, engine)
        synchronize(local, cloud, second.index, engine)

        assertEquals(emptyList(), first.summary.failed)
        assertEquals(1, cloud.downloadCounts[BLOB])
        assertContentEquals(BLOB_BYTES, local.files[CLIP])
    }

    private companion object {
        val DAMAGED = "not the photo".encodeToByteArray()
        val BLOB_BYTES = "a photo".encodeToByteArray()
        val BLOB = blob(BLOB_BYTES)
        val CLIP = clip(BLOB_BYTES)
        val CHECKLIST = checklist("packing")
        val NOTE = note("groceries")
        val NAMING = "Groceries;see:${BLOB.name};".encodeToByteArray()
    }
}
