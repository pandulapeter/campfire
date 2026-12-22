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

import com.pandulapeter.campfire.presentation.resources.share_status_up_to_date
import com.pandulapeter.campfire.presentation.resources.settings_sync_shared_links_failed
import com.pandulapeter.campfire.presentation.resources.share_status_open_settings
import com.pandulapeter.campfire.presentation.resources.share_status_attention
import com.pandulapeter.campfire.data.model.library.LibrarySyncSteps
import com.pandulapeter.campfire.data.model.sync.SyncSummary
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_format_pdf
import com.pandulapeter.campfire.presentation.resources.print_section_page
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_sharing_actions
import com.pandulapeter.campfire.presentation.resources.settings_group_shared_links
import com.pandulapeter.campfire.presentation.resources.settings_sharing_nothing_shared
import com.pandulapeter.campfire.presentation.resources.settings_sharing_orphaned
import com.pandulapeter.campfire.presentation.resources.settings_sharing_stop_all
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.share_copy
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.share_qr_code
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_share_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_stop_sharing
import com.pandulapeter.campfire.presentation.resources.settings_sync_move
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import com.pandulapeter.campfire.screenshots.connectedSyncFakesOffering
import com.pandulapeter.campfire.screenshots.disconnectedSyncFakesOfferingBoth
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class SharedLinksTest {

    @Test
    fun `without an account the library tab lists no shared links, only the invitation to connect each service`() = runAppTest(
        window = WIDE_WINDOW,
        isSyncConnected = false,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
        extraFakes = listOf(disconnectedSyncFakesOfferingBoth),
    ) {
        openLibraryTab()

        onNode(hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()).assertExists()
        onNode(hasText(string(Res.string.settings_sync_connect_google_drive)) and hasClickAction()).assertExists()
        onNodeWithText(string(Res.string.settings_group_shared_links)).assertDoesNotExist()
        onNodeWithText(RISING_SUN_TITLE).assertDoesNotExist()
    }

    @Test
    fun `the library tab lists what this device last read of the account's shares`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openLibraryTab()

        onNodeWithText(RISING_SUN_TITLE).assertExists()
        onNodeWithText(GONE_SETLIST_TITLE).assertExists()
        onNodeWithText(string(Res.string.settings_sharing_orphaned)).assertExists()
        onNodeWithText(string(Res.string.settings_sharing_nothing_shared)).assertDoesNotExist()
        onNode(hasText(string(Res.string.settings_sharing_stop_all)) and hasClickAction()).assertExists()
    }

    @Test
    fun `disconnecting while links are shared offers to stop sharing everything first, and a move where there are two services`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
        extraFakes = listOf(connectedSyncFakesOffering(bothSyncProviders)),
    ) {
        openLibraryTab()
        val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
        onNode(disconnect).performScrollTo()
        tap(disconnect)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty() }

        onNode(hasText(string(Res.string.settings_sync_disconnect_stop_sharing)) and hasAnyAncestor(isDialog())).assertExists()
        onNode(hasText(string(Res.string.settings_sync_move)) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun `the disconnect confirmation's offer to stop sharing first can be reached and checked at the largest text on a small phone`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.GERMAN, textScale = 2f),
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
        extraFakes = listOf(connectedSyncFakesOffering(bothSyncProviders)),
    ) {
        openSettingsTab(string(Res.string.settings_library))
        val disconnect = hasText(string(Res.string.settings_sync_disconnect)) and hasClickAction()
        onNode(disconnect).performScrollTo()
        tap(disconnect)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty() }

        // German's four sentences at twice the text size are taller than the dialog: the checkbox under them scrolls in.
        val stopSharing = hasText(string(Res.string.settings_sync_disconnect_stop_sharing)) and hasAnyAncestor(isDialog())
        onNode(stopSharing).performScrollTo()
        tap(stopSharing)
        onNode(stopSharing).assertIsOn()
    }

    @Test
    fun `a shared song's show qr code opens its export screen on the link`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openLibraryTab()

        // The row itself shows the code; its menu keeps copying the link.
        onAllNodes(hasContentDescription(string(Res.string.settings_sharing_actions)))[0].performTouchInput { click() }
        waitForIdle()
        onNode(hasText(string(Res.string.share_copy)) and hasClickAction()).assertExists()
        pressBack()
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())

        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasContentDescription(string(Res.string.share_qr_code))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a link that could not be brought up to date says so and leads to the library tab, which says it too`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
        extraFakes = listOf(connectedSyncFakesOffering(bothSyncProviders, SyncSummary(failedSteps = setOf(LibrarySyncSteps.SHARED_COPIES)))),
    ) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.share_status_attention))).fetchSemanticsNodes().isNotEmpty() }

        tap(hasText(string(Res.string.share_status_open_settings)) and hasClickAction())

        assertLibraryTabUncovered()
        onNodeWithText(string(Res.string.settings_sync_shared_links_failed), substring = true).assertExists()
    }

    @Test
    fun `a link the last run left current says it is up to date`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openQrCode()

        onNodeWithText(string(Res.string.share_status_up_to_date)).assertExists()
    }

    @Test
    fun `the qr code opens the export on the link for that opening only, the song's own export keeping the pdf`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        // The PDF picked on the song's own export first, since a link is what an export opens on until another is picked.
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.print_section_page))).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        pressBack()

        openQrCode()
        pressBack()
        assertLibraryTabUncovered()

        tap(hasText(string(Res.string.songs)) and hasClickAction())
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.print_section_page))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasContentDescription(string(Res.string.share_qr_code))).assertDoesNotExist()
    }

    @Test
    fun `a phone on its side shows the qr code whole, under the app bar and clear of copy link`() = runAppTest(
        window = TestWindow.PHONE_ON_ITS_SIDE,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openQrCode()
        waitForIdle()

        // Clipped to the scrolling column's viewport, so a code cut at its edge has bounds smaller than its size.
        val code = onNode(hasContentDescription(string(Res.string.share_qr_code))).fetchSemanticsNode()
        val shown = code.boundsInRoot
        assertTrue(code.size.width > 0)
        assertEquals(code.size.width.toFloat(), shown.width, absoluteTolerance = 1f)
        assertEquals(code.size.height.toFloat(), shown.height, absoluteTolerance = 1f)
        val title = onNodeWithText(string(Res.string.songs_share_song)).fetchSemanticsNode().boundsInRoot
        assertTrue(shown.top >= title.bottom)
        val copyLink = onNode(hasContentDescription(string(Res.string.share_copy))).fetchSemanticsNode().boundsInRoot
        assertFalse(shown.overlaps(copyLink))
    }

    @Test
    fun `a back over the qr code closes the export screen and leaves the library tab as it was`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openQrCode()

        pressBack()

        assertLibraryTabUncovered()
    }

    @Test
    fun `a back gesture over the qr code closes the export screen and leaves the library tab as it was`() = runAppTest(
        window = WIDE_WINDOW,
        preferenceFiles = mapOf("shared-links.json" to MIRROR),
    ) {
        openQrCode()

        swipeBack()

        assertLibraryTabUncovered()
    }

    private fun AppTestScope.openQrCode() {
        openLibraryTab()
        // Under the sync and import sections, which a short window leaves the list below.
        onNode(hasText(RISING_SUN_TITLE) and hasClickAction()).performScrollTo().performTouchInput { click() }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasContentDescription(string(Res.string.share_qr_code))).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.assertLibraryTabUncovered() {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasContentDescription(string(Res.string.share_qr_code))).fetchSemanticsNodes().isEmpty() }
        onNode(hasText(string(Res.string.settings_sharing_stop_all)) and hasClickAction()).assertExists()
    }

    private fun AppTestScope.openLibraryTab() {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        tap(hasText(string(Res.string.settings_library)) and hasClickAction())
    }

    private companion object {
        /** Wide enough for the settings screen's category pane, which shows only the page picked. */
        val WIDE_WINDOW = TestWindow(width = 1100.dp, height = 800.dp)

        const val GONE_SETLIST_TITLE = "A setlist deleted elsewhere"

        /** The shared links' mirror: a song the library holds, and a setlist it no longer does. */
        val MIRROR = """
            {
              "revision": "r1",
              "registry": {
                "version": 1,
                "links": [
                  {
                    "shareId": "aaaaaaaaaaaaaaaa", "kind": "song", "fileName": "$HOUSE_OF_THE_RISING_SUN",
                    "title": "$RISING_SUN_TITLE", "fileId": "file1", "rlkey": "key1", "sharedAt": "2026-10-20", "state": "ok"
                  },
                  {
                    "shareId": "bbbbbbbbbbbbbbbb", "kind": "setlist", "fileName": "gone.setlist.json",
                    "title": "$GONE_SETLIST_TITLE", "fileId": "file2", "rlkey": "key2", "sharedAt": "2026-10-01", "state": "orphaned"
                  }
                ]
              }
            }
        """.trimIndent()
    }
}
