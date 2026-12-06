/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProviderToConnectTest {

    private val other = SyncProviderId("test-other")

    @Test
    fun `a failed connection is connected again through its own provider`() = assertEquals(
        expected = other,
        actual = SyncState.ConnectionFailed(other, SyncFailureReason.AUTHORIZATION).providerToConnect(SyncProviderId.DROPBOX),
    )

    @Test
    fun `without a connection the offered provider is connected`() =
        assertEquals(expected = SyncProviderId.DROPBOX, actual = SyncState.Disconnected.providerToConnect(SyncProviderId.DROPBOX))

    @Test
    fun `a build offering no provider connects nothing`() = assertNull(SyncState.Disconnected.providerToConnect(null))
}
