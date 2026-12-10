/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.dsl.module
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_connection_failed_network
import com.pandulapeter.campfire.presentation.resources.share_not_connected_any
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The export screen's Link without an account: its Connect waits for the consent page, and Cancel gives up on it; a build
 * offering both services offers each in the preview instead, and again under why a connection failed.
 */
@OptIn(ExperimentalTestApi::class)
internal class LinkExportFlowTest {

    @Test
    fun `a link without an account connects, and the wait for consent is cancelled back to Connect`() {
        val repository = ConnectingSyncRepository(isConnected = false)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSong()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

            // The floating action button is found by the name it gives screen readers, which its label is not merged into.
            val connect = hasContentDescription(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()
            waitUntilShown(connect)
            tap(connect)
            val cancel = hasContentDescription(string(Res.string.cancel)) and hasClickAction()
            waitUntilShown(cancel)
            tap(cancel)

            waitUntilShown(connect)
            assertEquals(1, repository.cancelCount)
            onNode(cancel).assertDoesNotExist()
        }
    }

    @Test
    fun `a build offering both services offers each in the preview and no floating Connect`() {
        val repository = ConnectingSyncRepository(isConnected = false, availableProviders = bothSyncProviders)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSong()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

            val connectDrive = hasText(string(Res.string.settings_sync_connect_google_drive)) and hasClickAction()
            waitUntilShown(connectDrive)
            onNode(hasText(string(Res.string.share_not_connected_any), substring = true)).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()).assertExists()
            onNode(hasContentDescription(string(Res.string.settings_sync_connect_dropbox))).assertDoesNotExist()
            onNode(connectDrive).performScrollTo()
            tap(connectDrive)

            waitUntilShown(hasContentDescription(string(Res.string.cancel)) and hasClickAction())
            assertEquals(listOf(SyncProviderId.GOOGLE_DRIVE), repository.connectedProviders)

            // A connection that fails without being stored leaves the preview offering both services again, under why.
            repository.syncState.value = SyncState.ConnectionFailed(SyncProviderId.GOOGLE_DRIVE, SyncFailureReason.NETWORK, isStored = false)
            waitUntilShown(hasText(string(Res.string.settings_sync_connection_failed_network)))
            onNode(connectDrive).assertExists()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()).assertExists()
        }
    }

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}
