/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.GoogleDriveConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.googleDriveSyncProvider
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.httpClient
import com.pandulapeter.campfire.data.sync.implementation.DataSyncModule
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.TimeSource

/**
 * The list of shares on a Google Drive that holds two library folders, each written by devices that see only their own
 * (a search missing the other one's), through the real provider and its merge of the two lists.
 */
class SharedLinksDriveMergeTest {

    private val drive = FakeDrive()

    @Test
    fun `two libraries’ lists of shares become one holding both`() = runTest {
        twoLibraries(first = "aaaaaaaaaaaaaaaa", second = "bbbbbbbbbbbbbbbb")

        val device = drive.provider().also { repeat(2) { _ -> it.list() } }

        assertEquals(setOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb"), read(device).links.map { it.shareId }.toSet())
        assertEquals(1, drive.allFiles().count { it.name == SharedLinksFormat.NAME && !it.trashed })
    }

    @Test
    fun `a share stopped while the other library’s list still names it does not come back`() = runTest {
        twoLibraries(first = "aaaaaaaaaaaaaaaa", second = "bbbbbbbbbbbbbbbb")
        val device = drive.provider().also { it.list() }

        edit(device) { list -> list.copy(links = list.links.filterNot { it.shareId == "bbbbbbbbbbbbbbbb" }) }
        repeat(2) { device.list() }

        assertEquals(listOf("aaaaaaaaaaaaaaaa"), read(drive.provider()).links.map { it.shareId })
        assertEquals(1, drive.allFiles().count { it.name == SharedLinksFormat.NAME && !it.trashed })
    }

    @Test
    fun `a library restored from the trash brings its shares back beside the ones made since`() = runTest {
        val device = drive.provider().also { it.list() }
        edit(device) { it.copy(links = it.links + entry("aaaaaaaaaaaaaaaa")) }
        val restored = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(restored.id, trashed = true)
        device.list()
        edit(device) { it.copy(links = it.links + entry("bbbbbbbbbbbbbbbb")) }
        drive.update(restored.id, trashed = false)
        repeat(2) { device.list() }

        assertEquals(listOf("bbbbbbbbbbbbbbbb", "aaaaaaaaaaaaaaaa"), read(drive.provider()).links.map { it.shareId })
    }

    /** A list of shares in each of two library folders, one share each, written by devices that see one folder each. */
    private suspend fun TestScope.twoLibraries(first: String, second: String) {
        val firstDevice = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val secondDevice = drive.provider().also { it.list() }
        edit(firstDevice) { it.copy(links = it.links + entry(first)) }
        edit(secondDevice) { it.copy(links = it.links + entry(second)) }
        drive.missedBySearch.clear()
    }

    private suspend fun TestScope.edit(device: SyncProvider, change: (SharedLinksDocument) -> SharedLinksDocument) {
        val registry = SharedLinksRegistry(SharedLinksMirror(FakeSharedLinksLocalSource(), testEnvironment()), testEnvironment())
        assertIs<SharedLinksRegistry.Edit.Done<Unit>>(registry.edit(device) { SharedLinksRegistry.Change(document = change(it), result = Unit) })
    }

    private suspend fun read(device: SyncProvider) = assertIs<SharedLinksFormat.Decoded.Readable>(
        SharedLinksFormat.decode(device.downloadDocument(SharedLinksFormat.NAME)!!.bytes.decodeToString()),
    ).document

    private fun entry(shareId: String) = SharedLinksEntry(shareId = shareId, kind = "song", fileName = "$shareId.cho")

    private fun FakeDrive.provider() = googleDriveSyncProvider(
        configuration = GoogleDriveConfiguration(
            clientId = "test-client",
            clientSecret = null,
            apiKey = "test-key",
            redirect = OAuthRedirectConfiguration(scheme = "campfire", host = "oauth", desktopPort = 53682),
            collections = LibraryCollections.all,
            maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
            documentMerges = DataSyncModule.folderDocumentMerges(),
        ),
        credentials = FakeDriveCredentials(),
        logger = Logger.Standard,
        dispatcher = Dispatchers.Default,
        timeSource = TimeSource.Monotonic,
        createHttpClient = { httpClient() },
    )
}
