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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.LibraryMovedNotice
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_move_hint
import com.pandulapeter.campfire.presentation.resources.settings_sync_library_moved
import com.pandulapeter.campfire.presentation.resources.settings_sync_library_moved_keep
import com.pandulapeter.campfire.presentation.resources.settings_sync_move
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Moving the library to another service, as Settings offers it: the Disconnect confirmation's Move where the build offers
 * a second service, and the notice a device still syncing with the old folder shows.
 */
@OptIn(ExperimentalTestApi::class)
internal class LibraryMovedTest {

    @Test
    fun `the sync section says another device moved the library, and keeping syncing here takes the notice away`() {
        val repository = TwoProviderSyncRepository(notice = LibraryMovedNotice(id = "moved", movedAt = 1_760_000_000_000))
        runAppTest(window = WIDE_WINDOW, extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSyncCategory()
            val notice = hasText(movedNoticeStart(), substring = true)
            onNode(notice).assertExists()

            tap(hasText(string(Res.string.settings_sync_library_moved_keep)) and hasClickAction())

            waitUntil(timeoutMillis = 10_000) { onAllNodes(notice).fetchSemanticsNodes().isEmpty() }
            assertTrue(repository.isDismissed)
        }
    }

    @Test
    fun `with a second service the disconnect confirmation explains and offers moving, which disconnects to move`() {
        val repository = TwoProviderSyncRepository(notice = null)
        runAppTest(window = WIDE_WINDOW, extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSyncCategory()
            onNode(hasText(movedNoticeStart(), substring = true)).assertDoesNotExist()
            openDisconnectConfirmation()
            onNode(hasText(string(Res.string.settings_sync_disconnect_move_hint), substring = true)).assertExists()

            tap(hasText(string(Res.string.settings_sync_move)) and hasClickAction())

            waitUntil(timeoutMillis = 10_000) { repository.disconnectedAsMove != null }
            assertEquals(true, repository.disconnectedAsMove)
        }
    }

    @Test
    fun `on a narrow window the disconnect confirmation wraps its buttons rather than squeezing Cancel beside Move`() {
        val repository = TwoProviderSyncRepository(notice = null)
        runAppTest(window = NARROW_WINDOW, extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            openSettingsCategory(string(Res.string.settings_group_sync))
            openDisconnectConfirmation()
            onNode(hasText(string(Res.string.settings_sync_move)) and hasClickAction()).assertExists()

            // Cancel is measured rather than looked for: squeezed beside Move it stays in the tree, only with no width.
            val cancel = onNode(hasText(string(Res.string.cancel)) and hasClickAction()).fetchSemanticsNode()
            assertTrue(cancel.boundsInRoot.width >= MIN_BUTTON_WIDTH, "Cancel is ${cancel.boundsInRoot.width} wide")

            tap(hasText(string(Res.string.cancel)) and hasClickAction())
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.settings_sync_move))).fetchSemanticsNodes().isEmpty() }
            assertEquals(null, repository.disconnectedAsMove)
        }
    }

    @Test
    fun `with one service the disconnect confirmation stays as it was, with no move`() = runAppTest(window = WIDE_WINDOW) {
        openSyncCategory()
        openDisconnectConfirmation()

        onNode(hasText(string(Res.string.cancel)) and hasClickAction()).assertExists()
        onNode(hasText(string(Res.string.settings_sync_move))).assertDoesNotExist()
        onNode(hasText(string(Res.string.settings_sync_disconnect_move_hint), substring = true)).assertDoesNotExist()
    }

    private fun AppTestScope.openSyncCategory() {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        tap(hasText(string(Res.string.settings_group_sync)) and hasClickAction())
    }

    private fun AppTestScope.openDisconnectConfirmation() {
        val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
        onNode(disconnect).performScrollTo()
        tap(disconnect)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.cancel)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** The notice up to its date, which the app writes in the language's own way. */
    private fun AppTestScope.movedNoticeStart() = string(Res.string.settings_sync_library_moved, DATE_MARK).substringBefore(DATE_MARK)

    /**
     * Sync as a build with two services shows it, connected all along, with [notice] from another device's move. It records
     * what it is asked to disconnect and dismiss, and connects or runs nothing.
     */
    private class TwoProviderSyncRepository(notice: LibraryMovedNotice?) : SyncRepository {

        override val syncState = MutableStateFlow<SyncState>(
            SyncState.Connected(
                account = SyncAccount(providerId = SyncProviderId.DROPBOX, id = "test", displayName = "Someone", email = null),
                progress = null,
                lastSyncedAt = null,
                lastOutcome = null,
                libraryMovedNotice = notice,
            ),
        )

        override val availableProviders = listOf(SyncProviderId.DROPBOX, SyncProviderId("other"))

        var isDismissed = false

        /** Null until a disconnect, then whether it was one to move. */
        @Volatile
        var disconnectedAsMove: Boolean? = null

        override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit) =
            SyncRepository.RestoreResult(isConnected = true, wasInterrupted = false)

        override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = false

        override suspend fun cancelConnection() = Unit

        override suspend fun disconnect(isMoving: Boolean): Boolean {
            disconnectedAsMove = isMoving
            syncState.value = SyncState.Disconnected
            return true
        }

        override suspend fun dismissLibraryMovedNotice() {
            isDismissed = true
            syncState.value = (syncState.value as SyncState.Connected).copy(libraryMovedNotice = null)
        }

        override suspend fun forgetStoredConnection() = Unit

        override fun synchronize(deletionPolicy: SyncDeletionPolicy) = false

        override fun scheduleSynchronization() = Unit

        override fun synchronizeOnReturn() = Unit

        override suspend fun watchRemoteChanges() = Unit

        override fun startScheduledSynchronization(): SyncProgress? = null

        override fun cancelSynchronization() = Unit

        override fun cancelSynchronizationBySystem() = Unit
    }

    private companion object {
        /** Wide enough for the settings screen's category pane, which shows only the page picked. */
        val WIDE_WINDOW = TestWindow(width = 1100.dp, height = 800.dp)

        /** Narrower than any phone: a desktop window dragged narrow, where the dialog keeps its least width. */
        val NARROW_WINDOW = TestWindow(width = 280.dp, height = 640.dp)

        const val DATE_MARK = "\u0001"

        /** The narrowest a text button with a word on it is drawn, in the test's pixels (a density of one). */
        const val MIN_BUTTON_WIDTH = 48f
    }
}
