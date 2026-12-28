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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Reads the sync index a first run cut short in Campfire 6.0.0 left behind (`resources/upgrade-6.0.0`, written by that
 * version's own code), from before the index remembered that the planted files go up.
 */
class SyncIndexUpgradeFrom600Test {

    private val fixture = File(requireNotNull(javaClass.getResource("/upgrade-6.0.0")).toURI())

    @Test
    fun `the index 6_0_0 left behind keeps every entry and has no decision about the planted files`() = runTest {
        val localSource = FakeSyncIndexLocalSource(index = File(fixture, "preferences/sync-index.json").readText())

        val document = SyncIndexStore(localSource, FakeCreatedFiles(), testEnvironment()).load()

        assertEquals("dropbox:dbid:1", document.accountId)
        assertEquals(0, document.lastSyncedAt)
        assertTrue(document.isRunInProgress)
        assertEquals(setOf("songs/song_1.cho", "songs/song_2.cho"), document.entries.keys)
        assertFalse(document.plantedFilesGoUp)
    }

    @Test
    fun `a decision written over the index 6_0_0 left behind keeps its entries`() = runTest {
        val localSource = FakeSyncIndexLocalSource(index = File(fixture, "preferences/sync-index.json").readText())
        val store = SyncIndexStore(localSource, FakeCreatedFiles(), testEnvironment())
        val before = store.load()

        store.save(before.copy(plantedFilesGoUp = true))

        assertEquals(before.copy(plantedFilesGoUp = true), store.load())
    }
}
