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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_connection_failed_authorization_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_google_drive_folder
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Settings' Connect in a build offering one service and in one offering both: a row each, Drive's saying its folder is
 * Campfire's own, and a failed connection offering only its own service and Disconnect, which brings both back.
 */
@OptIn(ExperimentalTestApi::class)
internal class SyncProviderPickerTest {

    @Test
    fun `a build offering both services connects either and says what Drive’s folder is`() {
        val repository = ConnectingSyncRepository(isConnected = false, availableProviders = bothSyncProviders)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsTab(string(Res.string.settings_library))

            onNode(connect(Res.string.settings_sync_connect_dropbox)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_google_drive_folder), substring = true)).assertExists()
            onNode(connect(Res.string.settings_sync_connect_google_drive)).performScrollTo()
            tap(connect(Res.string.settings_sync_connect_google_drive))

            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))
            assertEquals(listOf(SyncProviderId.GOOGLE_DRIVE), repository.connectedProviders)
        }
    }

    @Test
    fun `a build offering one service offers it alone`() {
        val repository = ConnectingSyncRepository(isConnected = false)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsTab(string(Res.string.settings_library))

            onNode(connect(Res.string.settings_sync_connect_dropbox)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_google_drive))).assertDoesNotExist()
            onNode(hasText(string(Res.string.settings_sync_google_drive_folder), substring = true)).assertDoesNotExist()
        }
    }

    @Test
    fun `a failed connection offers only its own service and Disconnect, which brings both back`() {
        val repository = ConnectingSyncRepository(
            isConnected = false,
            availableProviders = bothSyncProviders,
            initialState = SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.AUTHORIZATION),
        )
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsTab(string(Res.string.settings_library))

            onNode(connect(Res.string.settings_sync_connect_google_drive)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connection_failed_authorization_google_drive))).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox))).assertDoesNotExist()
            val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
            onNode(disconnect).performScrollTo()
            tap(disconnect)

            waitUntilShown(connect(Res.string.settings_sync_connect_dropbox))
            onNode(connect(Res.string.settings_sync_connect_google_drive)).assertExists()
            assertEquals(false, repository.disconnectedAsMove)
        }
    }

    private fun AppTestScope.connect(label: StringResource) = hasText(string(label)) and hasClickAction()

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}
