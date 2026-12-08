/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_title
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.dsl.module
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message_any
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_folder_google_drive
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The onboarding's Sync page: Connect waits for the consent page and Cancel leaves it, and a build offering both services
 * names both and connects the one picked.
 */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingSyncFlowTest {

    @Test
    fun `the sync page connects and a connection waiting for consent is cancelled back to Connect`() {
        val repository = ConnectingSyncRepository(isConnected = false)
        runAppTest(isFirstRun = true, extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            val connect = hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()
            // The pager builds the next page ahead, so the Sync page's button exists a page before it is on screen.
            repeat(MAX_PAGES) {
                if (runCatching { onNode(connect).assertIsDisplayed() }.isSuccess) return@repeat
                tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
            }
            onNode(hasText(string(Res.string.onboarding_sync_title))).assertIsDisplayed()
            tap(connect)
            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))

            tap(hasText(string(Res.string.cancel)) and hasClickAction())
            waitUntilShown(connect)
            assertEquals(1, repository.cancelCount)
            onNode(hasText(string(Res.string.settings_sync_connecting))).assertDoesNotExist()
        }
    }

    @Test
    fun `a build offering both services names both on the sync page and connects the one picked`() {
        val repository = ConnectingSyncRepository(isConnected = false, availableProviders = bothSyncProviders)
        runAppTest(isFirstRun = true, extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            val connectDrive = hasText(string(Res.string.settings_sync_connect_google_drive)) and hasClickAction()
            repeat(MAX_PAGES) {
                if (runCatching { onNode(connectDrive).assertIsDisplayed() }.isSuccess) return@repeat
                tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
            }
            onNode(hasText(string(Res.string.onboarding_sync_message_any))).assertIsDisplayed()
            onNode(hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()).assertIsDisplayed()
            onNode(hasText(string(Res.string.settings_sync_folder_google_drive))).assertExists()
            tap(connectDrive)

            waitUntilShown(hasText(string(Res.string.settings_sync_connecting)))
            assertEquals(listOf(SyncProviderId.GOOGLE_DRIVE), repository.connectedProviders)
        }
    }

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val MAX_PAGES = 8
    }
}
