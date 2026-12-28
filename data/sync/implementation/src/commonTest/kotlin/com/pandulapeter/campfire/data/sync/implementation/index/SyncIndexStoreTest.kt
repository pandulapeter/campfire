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
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.sync.implementation.FakeCreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.song
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SyncIndexStoreTest {

    @Test
    fun `a document that does not decode loads as an empty index`() = runTest {
        val store = SyncIndexStore(FakeSyncIndexLocalSource(index = "not json"), FakeCreatedFiles(), testEnvironment())

        assertEquals(SyncIndexDocument(), store.load())
    }

    @Test
    fun `a storage that cannot be read makes load throw and loadOrNull answer null`() = runTest {
        val store = SyncIndexStore(FakeSyncIndexLocalSource(onLoadIndex = { throw LibraryStorageException("Locked") }), FakeCreatedFiles(), testEnvironment())

        assertFailsWith<LibraryStorageException> { store.load() }
        assertNull(store.loadOrNull())
    }

    @Test
    fun `a quiet save swallows a storage failure`() = runTest {
        val localSource = FakeSyncIndexLocalSource(index = "{}", onSaveIndex = { throw LibraryStorageException("Full") })
        val store = SyncIndexStore(localSource, FakeCreatedFiles(), testEnvironment())

        store.saveQuietly(SyncIndexDocument())

        assertEquals("{}", localSource.index)
    }

    @Test
    fun `the marks an index settled go once it is stored unless a later one replaced them`() = runTest {
        val createdFiles = FakeCreatedFiles()
        createdFiles.mark(song(1))
        createdFiles.mark(song(2))
        val settled = createdFiles.marks()
        createdFiles.mark(song(2))
        var isFull = true
        val localSource = FakeSyncIndexLocalSource(onSaveIndex = { if (isFull) throw LibraryStorageException("Full") })
        val store = SyncIndexStore(localSource, createdFiles, testEnvironment())

        assertFailsWith<LibraryStorageException> { store.save(SyncIndexDocument(settledMarks = settled)) }
        assertEquals(setOf(song(1), song(2)), createdFiles.marks().keys)

        isFull = false
        store.save(SyncIndexDocument(settledMarks = settled))
        assertEquals(setOf(song(2)), createdFiles.marks().keys)
    }

    @Test
    fun `an index forgotten takes every mark with it`() = runTest {
        val createdFiles = FakeCreatedFiles().apply { mark(song(1)) }

        SyncIndexStore(FakeSyncIndexLocalSource(index = "{}"), createdFiles, testEnvironment()).clear()

        assertEquals(emptyMap(), createdFiles.marks())
    }
}
