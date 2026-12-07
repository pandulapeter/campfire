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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_days_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_hours_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_minutes_ago
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Leaving sync and coming back to it in Settings: how long ago the last run was, Disconnect's confirmation disconnecting
 * (not as a move), Connect waiting for the consent page, and Cancel giving up on it, leaving Connect to be pressed again.
 */
@OptIn(ExperimentalTestApi::class)
internal class SyncConnectionFlowTest {

    @Test
    fun `the last run is told in words, disconnecting offers Connect, and a connection waiting for consent is cancelled back to it`() {
        val repository = ConnectingSyncRepository(isConnected = true)
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsTab(string(Res.string.settings_library))
            // The last run is told in minutes, hours, and calendar days, whichever fits how long ago it finished.
            listOf(
                5.minutes to pluralString(Res.plurals.settings_sync_last_synced_minutes_ago, 5),
                3.hours to pluralString(Res.plurals.settings_sync_last_synced_hours_ago, 3),
                (3 * 24).hours to pluralString(Res.plurals.settings_sync_last_synced_days_ago, 3),
            ).forEach { (ago, text) ->
                repository.syncState.value = (repository.syncState.value as SyncState.Connected)
                    .copy(lastSyncedAt = (Clock.System.now() - ago).toEpochMilliseconds())
                waitUntilShown(hasText(text, substring = true))
            }

            val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
            onNode(disconnect).performScrollTo()
            tap(disconnect)
            waitUntilShown(disconnect and hasAnyAncestor(isDialog()))
            tap(disconnect and hasAnyAncestor(isDialog()))

            val connect = hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()
            waitUntilShown(connect)
            assertEquals(false, repository.disconnectedAsMove)
            onNode(disconnect).assertDoesNotExist()

            onNode(connect).performScrollTo()
            tap(connect)
            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))
            val cancel = hasText(string(Res.string.cancel)) and hasClickAction()
            onNode(cancel).performScrollTo()
            tap(cancel)

            waitUntilShown(connect)
            assertEquals(1, repository.cancelCount)
            onNode(hasText(string(Res.string.settings_sync_connecting))).assertDoesNotExist()
        }
    }

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}
