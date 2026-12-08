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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.settings_group_shared_links
import com.pandulapeter.campfire.presentation.resources.settings_sharing_nothing_shared
import com.pandulapeter.campfire.presentation.resources.settings_sharing_stale
import com.pandulapeter.campfire.presentation.resources.settings_sharing_stale_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sharing_stop_all
import com.pandulapeter.campfire.presentation.resources.settings_sharing_stop_all_confirmation
import com.pandulapeter.campfire.presentation.resources.share_authorization
import com.pandulapeter.campfire.presentation.resources.share_authorization_google_drive
import com.pandulapeter.campfire.presentation.resources.share_connect_again
import com.pandulapeter.campfire.presentation.resources.share_newer_version
import com.pandulapeter.campfire.presentation.resources.share_newer_version_google_drive
import com.pandulapeter.campfire.presentation.resources.share_scope_missing
import com.pandulapeter.campfire.presentation.resources.share_scope_missing_google_drive
import com.pandulapeter.campfire.presentation.resources.share_stop
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab
import com.pandulapeter.campfire.presentation.ui.platform.isCopyConfirmedBySystem
import com.pandulapeter.campfire.presentation.ui.platform.plainTextClipEntry
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.share.ShareLinkController
import com.pandulapeter.campfire.presentation.ui.share.StopSharingConfirmation
import com.pandulapeter.campfire.presentation.ui.share.exportDialogOf
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import com.pandulapeter.campfire.presentation.ui.sync.providerString
import com.pandulapeter.campfire.presentation.ui.sync.rememberAuthorizationCompletionPage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/**
 * The Library tab's shared links: everything shared as a link from the connected account, on any device, there only
 * while an account is connected, since the sync section at the tab's top is where one is. Its stages ([sharingStageOf]) crossfade,
 * each a user's tap or the connection's answer to one, except the list arriving over "Nothing shared yet", which is
 * data arriving and is simply there.
 *
 * The tab settling into view reads the account's list once per visit; until that lands, and where it cannot (offline),
 * the list this device last read is shown.
 */
@Composable
internal fun SharingSections(
    controller: ShareLinkController,
    syncController: SyncController,
    libraryState: LibraryState,
    showDialog: (DialogType) -> Unit,
    sendMessage: (Message) -> Unit,
    selectedTab: () -> SettingsTab,
    onConnectSyncProvider: (SyncProviderId, AuthorizationCompletionPage) -> Unit,
) {
    val syncState = syncController.syncState.collectAsStateWithLifecycle()
    val shares by controller.shares.collectAsStateWithLifecycle()
    val stoppingShareIds by controller.stoppingShareIds.collectAsStateWithLifecycle()
    val isStoppingEverything by controller.isStoppingEverything.collectAsStateWithLifecycle()
    var refreshFailure by remember { mutableStateOf<SharingFailure?>(null) }
    // Derived, so that a run reporting every file it moves recomposes none of this.
    val isConnected by remember(syncState) { derivedStateOf { syncState.value is SyncState.Connected } }
    val provider by remember(syncState) { derivedStateOf { (syncState.value as? SyncState.Connected)?.account?.providerId } }
    val stage by remember(syncState) { derivedStateOf { sharingStageOf(syncState.value, refreshFailure, shares) } }
    // The pager composes every tab with the screen, so the tab being composed is no sign of anybody looking at it.
    val isShown = selectedTab() == SettingsTab.LIBRARY
    LaunchedEffect(isShown, isConnected) {
        if (!isConnected) refreshFailure = null else if (isShown) refreshFailure = controller.refresh()
    }
    // Saved, so that a confirmation outlives the process being stopped behind it; by id, since a share is no saveable value.
    var shareIdAskedToStop by rememberSaveable { mutableStateOf<String?>(null) }
    var isStopEverythingAsked by rememberSaveable { mutableStateOf(false) }
    val completionPage = rememberAuthorizationCompletionPage()
    // The stage the section leaves in, drawn while it shrinks away as the account is disconnected.
    val lastStage = remember { LastSharingStage(stage) }
    stage?.let { lastStage.value = it }
    AnimatedVisibility(
        visible = stage != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        AnimatedContent(
            targetState = stage ?: lastStage.value,
            transitionSpec = {
                if (initialState == SharingStage.NOTHING_SHARED && targetState == SharingStage.SHARED) {
                    EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) { _, _ -> snap() }
                } else {
                    fadeIn() togetherWith fadeOut() using SizeTransform(clip = false)
                }
            },
        ) { shown ->
            SettingsSection(title = stringResource(Res.string.settings_group_shared_links)) {
                when (shown) {
                    null -> Unit
                    SharingStage.CONNECT_AGAIN -> {
                        SettingsMessage(
                            text = stringResource(
                                if (refreshFailure == SharingFailure.AUTHORIZATION) {
                                    providerString(provider, Res.string.share_authorization, Res.string.share_authorization_google_drive)
                                } else {
                                    providerString(provider, Res.string.share_scope_missing, Res.string.share_scope_missing_google_drive)
                                },
                            ),
                        )
                        ActionListItem(
                            title = stringResource(Res.string.share_connect_again),
                            icon = painterResource(Res.drawable.ic_cloud),
                            onClick = {
                                (syncState.value as? SyncState.Connected)?.let { onConnectSyncProvider(it.account.providerId, completionPage) }
                            },
                        )
                    }
                    SharingStage.NOTHING_SHARED -> SettingsMessage(text = stringResource(Res.string.settings_sharing_nothing_shared))
                    SharingStage.SHARED -> SharedLinks(
                        libraryState = libraryState,
                        showDialog = showDialog,
                        sendMessage = sendMessage,
                        shares = shares,
                        busyShareIds = if (isStoppingEverything) shares.mapTo(mutableSetOf()) { it.shareId } else stoppingShareIds,
                        onStop = { shareIdAskedToStop = it.shareId },
                    )
                }
                // A newer version's list is neither shown afresh nor changed; the one last read here still is.
                AnimatedSettingsRow(isVisible = isConnected && refreshFailure == SharingFailure.NEWER_VERSION) {
                    SettingsMessage(text = stringResource(providerString(provider, Res.string.share_newer_version, Res.string.share_newer_version_google_drive)))
                }
                AnimatedSettingsRow(isVisible = isConnected && isStaleSharingList(refreshFailure)) {
                    SettingsMessage(text = stringResource(providerString(provider, Res.string.settings_sharing_stale, Res.string.settings_sharing_stale_google_drive)))
                }
                // The section's last row, under every link it stops, as the tab keeps the rows that cannot be undone at
                // the ends of their sections (and the library's own at its end, On this device following this section).
                if (shown == SharingStage.SHARED) {
                    ActionListItem(
                        title = stringResource(Res.string.settings_sharing_stop_all),
                        icon = painterResource(Res.drawable.ic_delete),
                        isEnabled = !isStoppingEverything,
                        isEmphasized = false,
                        onClick = { isStopEverythingAsked = true },
                    )
                }
            }
        }
    }
    shares.firstOrNull { it.shareId == shareIdAskedToStop }?.let { share ->
        StopSharingConfirmation(
            title = share.title,
            onDismiss = { shareIdAskedToStop = null },
            onConfirm = {
                shareIdAskedToStop = null
                controller.stop(share)
            },
        )
    }
    if (isStopEverythingAsked && shares.isNotEmpty()) {
        ConfirmationDialog(
            title = stringResource(Res.string.settings_sharing_stop_all),
            text = pluralTextResource(Res.plurals.settings_sharing_stop_all_confirmation, shares.size, shares.size.toString()),
            confirmLabel = stringResource(Res.string.share_stop),
            onDismiss = { isStopEverythingAsked = false },
            onConfirm = {
                isStopEverythingAsked = false
                controller.stopEverything()
            },
        )
    }
}

/** What [SharingSections] draws while it leaves. Not a state, since nothing is ever redrawn because of it. */
private class LastSharingStage(var value: SharingStage?)

/**
 * The list of shares, with what its menus do: Copy link as the export screen copies it, and Show QR code opening the
 * export screen of the item on the Link format, which draws the code and offers to save it.
 */
@Composable
private fun ColumnScope.SharedLinks(
    libraryState: LibraryState,
    showDialog: (DialogType) -> Unit,
    sendMessage: (Message) -> Unit,
    shares: List<Share>,
    busyShareIds: Set<String>,
    onStop: (Share) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    SharedLinkList(
        shares = shares,
        busyShareIds = busyShareIds,
        canShowQrCode = { exportDialogOf(it, libraryState.songsByFileName.value, libraryState.setlists.value) != null },
        onCopy = { share ->
            scope.launch {
                clipboard.setClipEntry(plainTextClipEntry(share.link.landingUrl))
                if (!isCopyConfirmedBySystem) sendMessage(Message.LinkCopied)
            }
        },
        onShowQrCode = { share -> exportDialogOf(share, libraryState.songsByFileName.value, libraryState.setlists.value)?.let(showDialog) },
        onStop = onStop,
    )
}
