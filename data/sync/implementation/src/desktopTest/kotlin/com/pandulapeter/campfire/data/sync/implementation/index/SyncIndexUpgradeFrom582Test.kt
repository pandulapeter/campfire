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

import com.pandulapeter.campfire.data.sync.implementation.FakeCreatedFiles
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Reads the sync index Campfire 5.8.2 left behind (`resources/upgrade-5.8.2`, written by that version's own run), from
 * before the index remembered a dismissed moved library note.
 */
class SyncIndexUpgradeFrom582Test {

    private val fixture = File(requireNotNull(javaClass.getResource("/upgrade-5.8.2")).toURI())

    @Test
    fun `the index 5_8_2 left behind keeps every entry and has no dismissed moved note`() = runTest {
        val localSource = FakeSyncIndexLocalSource(index = File(fixture, "preferences/sync-index.json").readText())

        val document = SyncIndexStore(localSource, FakeCreatedFiles(), testEnvironment()).load()

        assertEquals("dropbox:dbid:1", document.accountId)
        assertEquals(setOf("songs/song_1.cho", "songs/song_2.cho", "songs/song_3.cho"), document.entries.keys)
        assertEquals("r3", document.syncedPreferencesRevision)
        assertNull(document.dismissedLibraryMovedNote)
    }

    @Test
    fun `a dismissal written over the index 5_8_2 left behind keeps its entries`() = runTest {
        val localSource = FakeSyncIndexLocalSource(index = File(fixture, "preferences/sync-index.json").readText())
        val store = SyncIndexStore(localSource, FakeCreatedFiles(), testEnvironment())
        val before = store.load()

        store.save(before.copy(dismissedLibraryMovedNote = "moved"))

        assertEquals(before.copy(dismissedLibraryMovedNote = "moved"), store.load())
    }
}
