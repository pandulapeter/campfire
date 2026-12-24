/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.domain.api.sync.ConnectSyncProviderUseCase
import com.pandulapeter.campfire.domain.api.sync.RestoreSyncUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SyncControllerConnectTest {

    private var offers = 0

    @Test
    fun `connecting an account offers to share the preferences`() = runTest {
        connect(from = SyncState.Disconnected)

        assertEquals(1, offers)
    }

    @Test
    fun `connecting a working account again does not`() = runTest {
        connect(from = connected)

        assertEquals(0, offers)
    }

    @Test
    fun `a device that shares its preferences already is not asked`() = runTest {
        connect(from = SyncState.Disconnected, preferenceSync = PreferenceSync(isEnabled = true))

        assertEquals(0, offers)
    }

    @Test
    fun `a start up answering a consent page offers it once connected`() = runTest {
        restore(isConsentAnswered = true, state = connected)

        assertEquals(1, offers)
    }

    @Test
    fun `a start up whose consent failed or that finds the account connected does not`() = runTest {
        restore(isConsentAnswered = true, state = SyncState.Disconnected)
        restore(isConsentAnswered = false, state = connected)

        assertEquals(0, offers)
    }

    private fun TestScope.connect(from: SyncState, preferenceSync: PreferenceSync = PreferenceSync()) {
        val controller = syncController(
            syncState = flowOf(from),
            connectSyncProvider = object : ConnectSyncProviderUseCase {
                override suspend fun invoke(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = true
            },
            userPreferences = flowOf(testPreferences().copy(preferenceSync = preferenceSync)),
            offerPreferenceSync = { offers++ },
        )
        controller.connectSyncProvider(SyncProviderId.DROPBOX, AuthorizationCompletionPage(title = "", message = ""))
        runCurrent()
    }

    private fun TestScope.restore(isConsentAnswered: Boolean, state: SyncState) {
        val controller = syncController(
            syncState = flowOf(state),
            restoreSync = object : RestoreSyncUseCase {
                override suspend fun invoke(onReturnedFromAuthorization: () -> Unit) {
                    if (isConsentAnswered) onReturnedFromAuthorization()
                }
            },
            userPreferences = flowOf(testPreferences()),
            offerPreferenceSync = { offers++ },
        )
        controller.startRestoring(isFirstLaunch = CompletableDeferred(false), onConsentAnswered = {})
        runCurrent()
    }

    private companion object {
        val connected = SyncState.Connected(
            account = SyncAccount(providerId = SyncProviderId.DROPBOX, id = "test", displayName = "Someone", email = null),
            progress = null,
            lastSyncedAt = null,
            lastOutcome = null,
        )
    }
}
