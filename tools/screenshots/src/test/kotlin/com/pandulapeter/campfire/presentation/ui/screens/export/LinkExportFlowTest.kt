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

import com.pandulapeter.campfire.presentation.resources.retry
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.resources.share_plays_differently
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import java.io.File
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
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
import com.pandulapeter.campfire.presentation.resources.share_copy
import com.pandulapeter.campfire.presentation.resources.share_create
import com.pandulapeter.campfire.presentation.resources.share_drawings
import com.pandulapeter.campfire.presentation.resources.share_not_connected_any
import com.pandulapeter.campfire.presentation.resources.share_qr_code_saved
import com.pandulapeter.campfire.presentation.resources.share_save_qr_code
import com.pandulapeter.campfire.screenshots.bothSyncProviders
import javax.imageio.ImageIO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The export screen's Link without an account: its Connect waits for the consent page, and Cancel gives up on it; a build
 * offering both services offers each in the preview instead, and again under why a connection failed. With an account,
 * Create link that fails offers Try again, which makes the link and offers to copy it or to save its QR code.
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
            scrollTo(connectDrive)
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

    @Test
    fun `a link that fails to be made is tried again and then offered to copy`() {
        val repository = OnceFailingSharedLinksRepository()
        runAppTest(extraFakes = listOf(module { single<SharedLinksRepository> { repository } })) {
            openSong()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

            val create = hasContentDescription(string(Res.string.share_create)) and hasClickAction()
            waitUntilShown(create)
            tap(create)
            val tryAgain = hasContentDescription(string(Res.string.retry)) and hasClickAction()
            waitUntilShown(tryAgain)
            tap(tryAgain)
            waitUntilShown(hasContentDescription(string(Res.string.share_copy)) and hasClickAction())

            // The link's QR code is saved as a picture, the screen left open on the link.
            val saveQrCode = hasText(string(Res.string.share_save_qr_code)) and hasClickAction()
            waitUntilShown(saveQrCode)
            scrollTo(saveQrCode)
            tap(saveQrCode)
            waitUntil(timeoutMillis = 10_000) { savedFiles.keys.any { it.endsWith(".png") } }
            waitUntilShown(hasText(string(Res.string.share_qr_code_saved)))
            val png = savedFiles.entries.single { it.key.endsWith(".png") }.value
            assertTrue(ImageIO.read(png.inputStream()).width > 0)
            onNode(hasContentDescription(string(Res.string.share_copy)) and hasClickAction()).assertExists()
        }
    }

    @Test
    fun `a song drawn on is shared without its drawings and shows the choice of its link as it is changed`() {
        val repository = OnceFailingSharedLinksRepository(isFailing = false)
        runAppTest(
            libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to DRAWN_SONG.encodeToByteArray()),
            extraFakes = listOf(module { single<SharedLinksRepository> { repository } }),
        ) {
            openSong()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

            val drawings = hasText(string(Res.string.share_drawings))
            waitUntilShown(drawings)
            scrollTo(drawings)
            onNode(drawings).assertIsOn()
            tap(drawings)
            onNode(drawings).assertIsOff()
            tap(hasContentDescription(string(Res.string.share_create)) and hasClickAction())
            waitUntilShown(hasContentDescription(string(Res.string.share_copy)) and hasClickAction())
            assertEquals(listOf(false), repository.shares.value.map { it.includesDrawings })

            scrollTo(drawings)
            onNode(drawings).assertIsOff()
            tap(drawings)
            waitUntil(timeoutMillis = 10_000) { repository.shares.value.single().includesDrawings }
            onNode(drawings).assertIsOn()
        }
    }

    @Test
    fun `a song played in another key says its link does not carry it until the key is moved into its file`() = runAppTest {
        openSong()
        openPlayingSheet()
        tap(hasContentDescription(string(Res.string.song_details_transpose_up)))
        pressBack()
        val before = File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())

        val note = hasText(string(Res.string.share_plays_differently))
        waitUntilShown(note)
        assertEquals(before, File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText())
        scrollTo(note)
        tap(hasText(string(Res.string.song_details_overrides_move)) and hasClickAction())

        waitForLibrary { File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText() != before }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(note).fetchSemanticsNodes().isEmpty() }
    }

    /** Scrolls the options to [matcher], which the preview growing above it may have pushed out of the list meanwhile. */
    private fun AppTestScope.scrollTo(matcher: SemanticsMatcher) = onNode(hasScrollToNodeAction()).performScrollToNode(matcher)

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

private const val DRAWN_SONG = "{title: House of the Rising Sun}\n{artist: Traditional}\n\n" +
    "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 -20 300 0\"}\n[Am]There is a [C]house in [D]New Or[F]leans\n"

/**
 * The account's shared links, kept in memory: where [isFailing], the first link asked for fails as a dropped connection
 * would, and the next is made.
 */
private class OnceFailingSharedLinksRepository(private var isFailing: Boolean = true) : SharedLinksRepository {

    override val shares = MutableStateFlow(emptyList<Share>())

    override val hasPendingStops = flowOf(false)

    override suspend fun refresh(): SharingFailure? = null

    override suspend fun share(kind: SharedLinkKind, fileName: String, title: String, includesDrawings: Boolean): CreateShareResult {
        if (isFailing) {
            isFailing = false
            return CreateShareResult.Failed(SharingFailure.NETWORK)
        }
        val link = checkNotNull(
            ShareLinks.create(
                provider = SyncProviderId.DROPBOX,
                kind = kind,
                shareId = "k3jq7abcdz2m5x6y",
                parts = listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"),
                title = title,
            ),
        )
        val share = Share(shareId = link.shareId, kind = kind, fileName = fileName, title = title, link = link, sharedAt = null, state = ShareState.OK, includesDrawings = includesDrawings)
        shares.value += share
        return CreateShareResult.Shared(share)
    }

    override suspend fun setDrawingsIncluded(shareId: String, isIncluded: Boolean): SharingFailure? {
        shares.value = shares.value.map { if (it.shareId == shareId) it.copy(includesDrawings = isIncluded) else it }
        return null
    }

    override suspend fun stopSharing(shareId: String): SharingFailure? = null

    override suspend fun followRename(kind: SharedLinkKind, fileName: String, newFileName: String) = Unit

    override suspend fun stopSharingDeleted(kind: SharedLinkKind, fileName: String) = Unit

    override suspend fun stopSharingEverything() = Unit

    override suspend fun stopSharingEverythingNow(): SharingFailure? = null
}
