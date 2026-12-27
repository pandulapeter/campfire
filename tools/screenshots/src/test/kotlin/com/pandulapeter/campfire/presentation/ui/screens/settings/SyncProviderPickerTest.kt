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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_connected_as_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_connection_failed_authorization_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation_failed_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_move
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Settings' Connect in a build offering one service and in one offering both: a row each, a failed connection offering
 * only its own service and Disconnect, which asks first and then brings both back, and the connected account named with its service.
 */
@OptIn(ExperimentalTestApi::class)
internal class SyncProviderPickerTest {

    @Test
    fun `a build offering both services connects either`() {
        val repository = ConnectingSyncRepository(isConnected = false, availableProviders = bothSyncProviders)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))

            onNode(connect(Res.string.settings_sync_connect_dropbox)).assertExists()
            onNode(connect(Res.string.settings_sync_connect_google_drive)).performScrollTo()
            tap(connect(Res.string.settings_sync_connect_google_drive))

            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))
            assertEquals(listOf(SyncProviderId.GOOGLE_DRIVE), repository.connectedProviders)
        }
    }

    @Test
    fun `a double click on the second service's Connect lands on nothing that cancels the connection`() {
        val repository = ConnectingSyncRepository(isConnected = false, availableProviders = bothSyncProviders)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))
            onNode(connect(Res.string.settings_sync_connect_google_drive)).performScrollTo()
            val position = onNode(connect(Res.string.settings_sync_connect_google_drive)).fetchSemanticsNode().boundsInRoot.center

            repeat(2) {
                onRoot().performTouchInput { click(position) }
                waitForIdle()
            }

            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))
            assertEquals(0, repository.cancelCount)
            assertEquals(listOf(SyncProviderId.GOOGLE_DRIVE), repository.connectedProviders)
        }
    }

    @Test
    fun `a build offering one service offers it alone`() {
        val repository = ConnectingSyncRepository(isConnected = false)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))

            onNode(connect(Res.string.settings_sync_connect_dropbox)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_google_drive))).assertDoesNotExist()
        }
    }

    @Test
    fun `a failed connection with stored credentials offers only its own service and Disconnect, which asks first and then brings both back`() {
        val repository = ConnectingSyncRepository(
            isConnected = false,
            availableProviders = bothSyncProviders,
            initialState = SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.AUTHORIZATION, isStored = true),
        )
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))

            onNode(connect(Res.string.settings_sync_connect_google_drive)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connection_failed_authorization_google_drive))).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox))).assertDoesNotExist()
            val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
            onNode(disconnect).performScrollTo()
            tap(disconnect)

            // Asked first, as the connected Disconnect is: forgetting the credentials also forgets the shares' mirror.
            waitUntilShown(hasText(string(Res.string.settings_sync_disconnect_confirmation_failed_google_drive), substring = true))
            assertEquals(null, repository.disconnectedAsMove)
            // A move's note would go up with the refused credentials, so it is not offered.
            onNode(hasText(string(Res.string.settings_sync_move)) and hasAnyAncestor(isDialog())).assertDoesNotExist()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox))).assertDoesNotExist()
            tap(disconnect and hasAnyAncestor(isDialog()))

            waitUntilShown(connect(Res.string.settings_sync_connect_dropbox))
            onNode(connect(Res.string.settings_sync_connect_google_drive)).assertExists()
            assertEquals(false, repository.disconnectedAsMove)
        }
    }

    @Test
    fun `a connected account is named with its service in the section and in the Disconnect confirmation`() {
        val repository = ConnectingSyncRepository(
            isConnected = true,
            availableProviders = bothSyncProviders,
            initialState = SyncState.Connected(
                account = SyncAccount(providerId = SyncProviderId.GOOGLE_DRIVE, id = "test", displayName = "Someone", email = null),
                progress = null,
                lastSyncedAt = null,
                lastOutcome = null,
            ),
        )
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))

            onNode(hasText(text(Res.string.settings_sync_connected_as_google_drive, "Someone"))).assertExists()
            val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
            onNode(disconnect).performScrollTo()
            tap(disconnect)

            val confirmation = text(Res.string.settings_sync_disconnect_confirmation_google_drive, "Someone")
            waitUntilShown(hasText(confirmation, substring = true))
        }
    }

    private fun AppTestScope.connect(label: StringResource) = hasText(string(label)) and hasClickAction()

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}
