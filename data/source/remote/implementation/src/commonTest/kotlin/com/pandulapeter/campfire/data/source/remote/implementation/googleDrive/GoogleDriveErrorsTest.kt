/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

class GoogleDriveErrorsTest {

    private val drive = FakeDrive()

    @Test
    fun `a rate limit is waited out rather than failing the run`() = runTest {
        val device = drive.provider().also { it.list() }
        var refusals = 0
        drive.answerInstead = { request -> FakeDriveError(403, "userRateLimitExceeded").takeIf { request.path.startsWith("/upload") && refusals++ < 3 } }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = 4, actual = refusals)
    }

    @Test
    fun `a domain that blocks the app ends the run as a refusal`() = runTest {
        drive.answerInstead = { FakeDriveError(403, "domainPolicy") }
        assertFailsWith<SyncAuthorizationException> { drive.provider().list() }
    }

    @Test
    fun `a full account ends the run from an upload`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.answerInstead = { request -> FakeDriveError(403, "storageQuotaExceeded").takeIf { request.path.startsWith("/upload") } }
        assertFailsWith<SyncRemoteStorageFullException> { device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null) }
    }

    @Test
    fun `a file Drive will not let the app touch fails that file alone`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.answerInstead = { request -> FakeDriveError(403, "appNotAuthorizedToFile").takeIf { request.path.startsWith("/upload") } }
        assertFailsWith<DriveApiException> { device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null) }
    }

    private companion object {
        val SONGS = LibraryCollections.SONGS
    }
}
