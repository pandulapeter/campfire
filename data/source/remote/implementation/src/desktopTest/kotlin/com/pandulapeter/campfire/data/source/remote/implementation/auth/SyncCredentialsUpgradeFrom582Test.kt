/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.auth

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.PendingAuthorization
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Reads the `sync-credentials.json` Campfire 5.8.2 left behind (`resources/upgrade-5.8.2`, written by that version's own
 * credentials store), the last one written before the document gained `extras`: one connected to Dropbox, and one
 * holding only an authorization the web build started before navigating away to ask for consent.
 */
class SyncCredentialsUpgradeFrom582Test {

    private val fixture = File(requireNotNull(javaClass.getResource("/upgrade-5.8.2")).toURI())

    private fun storedCredentialsOf(state: String) =
        StoredSyncCredentials(File(fixture, "$state/preferences/sync-credentials.json").readText())

    private val connected = SyncCredentialsDocument(
        providerId = "dropbox",
        accessToken = "sl.u.AFixtureAccessToken582",
        refreshToken = "FixtureRefreshToken582",
        expiresAt = 1797000000000,
        accountId = "dbid:AAFixtureAccount582",
        displayName = "Ada Lovelace",
        email = "ada@example.com",
    )

    @Test
    fun `the credentials 5_8_2 left connected keep every token and the account they belong to and no extras`() = runTest {
        val store = SyncCredentialsStore(storedCredentialsOf("connected"), Logger.Standard)

        assertEquals(connected, store.load())
        assertEquals(SyncProviderId.DROPBOX, store.storedProviderId())
        assertNull(PendingAuthorizationStoreImpl(store).loadPendingAuthorization())
    }

    @Test
    fun `the credentials 5_8_2 left connected keep their tokens once extras are written beside them`() = runTest {
        val storage = storedCredentialsOf("connected")
        SyncCredentialsStore(storage, Logger.Standard).update { it?.copy(extras = mapOf("key" to "value")) to Unit }

        assertEquals(connected.copy(extras = mapOf("key" to "value")), SyncCredentialsStore(storage, Logger.Standard).load())
    }

    @Test
    fun `the credentials 5_8_2 left mid-authorization keep the authorization and belong to no provider yet`() = runTest {
        val store = SyncCredentialsStore(storedCredentialsOf("pending"), Logger.Standard)

        assertEquals(
            PendingAuthorization(
                providerId = SyncProviderId.DROPBOX,
                state = "FixtureState582",
                verifier = "FixtureVerifier582",
                redirectUri = "https://campfire-songbook.com/app/",
                isReconnect = false,
            ),
            PendingAuthorizationStoreImpl(store).loadPendingAuthorization(),
        )
        assertNull(store.storedProviderId())
    }
}
