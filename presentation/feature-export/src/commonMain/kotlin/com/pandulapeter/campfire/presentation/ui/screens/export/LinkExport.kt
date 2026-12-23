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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.linkCopyMessageOf
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.copyText
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.print.qrCodeFileName
import com.pandulapeter.campfire.presentation.ui.share.QrCode
import com.pandulapeter.campfire.presentation.ui.share.ShareTarget
import com.pandulapeter.campfire.presentation.ui.print.qrCodePng
import com.pandulapeter.campfire.presentation.ui.share.shareOf
import com.pandulapeter.campfire.presentation.ui.share.shareTargetOf
import com.pandulapeter.campfire.presentation.ui.sync.rememberAuthorizationCompletionPage
import kotlinx.coroutines.launch

/**
 * The Link format of one song or setlist as the export screen draws it: its [state] and what each control does.
 * [status] is whether a shared link carries the latest changes, null while there is none, and [onOpenSettings] where the
 * user is sent when it cannot. [drawings] is whether the link carries what is drawn on its songs, null for somebody
 * else's. [isStopAsked] is the Stop sharing question, which the screen puts up itself. [provider] is the service its
 * sentences name and its Connect connects: the account's, a failed connection's, or the build's only one, null while the
 * build offers two to pick from ([onConnect]).
 */
internal class LinkExport(
    val state: LinkExportState,
    val kind: SharedLinkKind,
    val provider: SyncProviderId?,
    val status: LinkStatus?,
    val drawings: LinkDrawings?,
    isStopAsked: MutableState<Boolean>,
    val onAction: (LinkAction) -> Unit,
    val onConnect: (SyncProviderId) -> Unit,
    val onShare: () -> Unit,
    val onSaveQrCode: () -> Unit,
    val onStopSharing: () -> Unit,
    val onOpenSettings: () -> Unit,
) {
    var isStopAsked by isStopAsked

    val action get() = linkActionOf(state)

    val isShared get() = state is LinkExportState.Shared

    val hasLink get() = state is LinkExportState.Linked

    /** Whether an account of the user's is there to make the link in, so that what the link would carry is worth saying. */
    val isConnected get() = state !is LinkExportState.NotConnected && state != LinkExportState.Connecting && state !is LinkExportState.ConnectionFailed && state !is LinkExportState.Followed
}

/** The Link format of [dialog], null where it has none: the user's own share of it, or the link it is followed from ([followedLink]). */
@Composable
internal fun rememberLinkExport(
    holders: ExportHolders,
    dialog: DialogType.Export,
    followedLink: SharedLink.CloudCopy?,
    source: PrintSource?,
    isOpen: Boolean,
): LinkExport? {
    val title = dialog.setlist?.title ?: dialog.song?.title.orEmpty()
    if (followedLink != null) return rememberFollowedLinkExport(holders = holders, dialog = dialog, link = followedLink, title = title, source = source, isOpen = isOpen)
    val target = shareTargetOf(dialog) ?: return null
    return rememberSharedLinkExport(holders = holders, dialog = dialog, target = target, title = title, source = source, isOpen = isOpen)
}

/** The link [dialog]'s item is followed from, which is only ever passed on. */
@Composable
private fun rememberFollowedLinkExport(
    holders: ExportHolders,
    dialog: DialogType.Export,
    link: SharedLink.CloudCopy,
    title: String,
    source: PrintSource?,
    isOpen: Boolean,
): LinkExport {
    val state = LinkExportState.Followed(link)
    val handOver = rememberLinkHandOver(holders = holders, dialog = dialog, url = state.landingUrl, title = title, source = source, isOpen = isOpen)
    return LinkExport(
        state = state,
        kind = link.kind,
        provider = null,
        status = null,
        drawings = null,
        isStopAsked = remember { mutableStateOf(false) },
        onAction = { if (it == LinkAction.COPY) handOver.copy() },
        onConnect = {},
        onShare = handOver.share,
        onSaveQrCode = handOver.saveQrCode,
        onStopSharing = {},
        onOpenSettings = {},
    )
}

/** The ways a link leaves the screen, none of which does anything while there is no link or the screen is on its way out. */
private class LinkHandOver(
    val copy: () -> Unit,
    val share: () -> Unit,
    val saveQrCode: () -> Unit,
)

@Composable
private fun rememberLinkHandOver(
    holders: ExportHolders,
    dialog: DialogType.Export,
    url: String?,
    title: String,
    source: PrintSource?,
    isOpen: Boolean,
): LinkHandOver {
    val filePicker = LocalFilePicker.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val shownUrl by rememberUpdatedState(url.takeIf { isOpen })
    return LinkHandOver(
        copy = {
            shownUrl?.let {
                scope.launch {
                    linkCopyMessageOf(isCopied = clipboard.copyText(it))?.let(holders.messageSink::sendMessage)
                }
            }
        },
        share = { shownUrl?.let { holders.exportController.shareLink(filePicker, dialog, link = it, subject = title) } },
        saveQrCode = {
            val qrCode = shownUrl?.let { QrCode.encode(it) }
            if (qrCode != null && source != null) {
                holders.exportController.exportQrCode(filePicker, dialog, fileName = qrCodeFileName(source)) { qrCodePng(qrCode) }
            }
        },
    )
}

/**
 * The Link format of [dialog], which shares [target] under [title]. Every control is checked against the screen still
 * being the dialog on screen ([isOpen]), as Save is: the screen stays drawn while it slides away.
 */
@Composable
private fun rememberSharedLinkExport(
    holders: ExportHolders,
    dialog: DialogType.Export,
    target: ShareTarget,
    title: String,
    source: PrintSource?,
    isOpen: Boolean,
): LinkExport {
    val controller = holders.shareLinkController
    val syncController = holders.syncController
    val syncState by syncController.syncState.collectAsStateWithLifecycle()
    val shares by controller.shares.collectAsStateWithLifecycle()
    val creations by controller.creations.collectAsStateWithLifecycle()
    val stoppingShareIds by controller.stoppingShareIds.collectAsStateWithLifecycle()
    val changingDrawings by controller.changingDrawings.collectAsStateWithLifecycle()
    val state = linkExportStateOf(
        syncState = syncState,
        syncProviders = syncController.syncProviders,
        target = target,
        shares = shares,
        creation = creations[target],
        stoppingShareIds = stoppingShareIds,
    )
    // Into the process log, so that a report says when an open screen followed a share made or stopped elsewhere.
    LaunchedEffect(state::class) { println("Share screen: link ${state::class.simpleName}") }
    val handOver = rememberLinkHandOver(holders = holders, dialog = dialog, url = (state as? LinkExportState.Linked)?.landingUrl, title = title, source = source, isOpen = isOpen)
    val isStopAsked = rememberSaveable(dialog) { mutableStateOf(false) }
    // A question restored after process death over a share stopped meanwhile is dropped, so it does not come back over
    // the next link made here.
    LaunchedEffect(state) {
        if (state == LinkExportState.NotShared) isStopAsked.value = false
    }
    // The choice for a link not made yet, which follows what an existing one is changed to and what it had as it is stopped, so
    // that the next one made here never brings back drawings that were left out.
    var pickedDrawings by rememberSaveable(dialog) { mutableStateOf<Boolean?>(null) }
    val changingDrawingsTo = (state as? LinkExportState.Shared)?.let { changingDrawings[it.share.shareId] }
    val includesDrawings = areDrawingsIncluded(state = state, changingTo = changingDrawingsTo, picked = pickedDrawings, lostChoice = shareOf(shares, target)?.includesDrawings)
    val hasDrawings = remember(source) { source != null && hasDrawings(source) }
    val completionPage = rememberAuthorizationCompletionPage()
    val isOpenNow by rememberUpdatedState(isOpen)
    val provider = when (val current = syncState) {
        is SyncState.Connected -> current.account.providerId
        is SyncState.ConnectionFailed -> current.providerId
        is SyncState.Connecting -> current.providerId
        SyncState.Disconnected -> syncController.syncProviders.singleOrNull()
    }
    val connect = { connected: SyncProviderId ->
        // A connection made again for the permission to make links is what the failure asked for, so it is not shown
        // again once the account is back. It is asked again of the account's own provider.
        controller.forgetCreation(target)
        holders.connectSyncProvider(connected, completionPage)
    }
    return LinkExport(
        state = state,
        kind = target.kind,
        provider = provider,
        status = (syncState as? SyncState.Connected)?.let { connected ->
            if (changingDrawingsTo != null) return@let LinkStatus.UPDATING
            (state as? LinkExportState.Shared)?.let { linkStatusOf(it.share, connected, fileNames = listOf(target.fileName) + dialog.setlist?.entries.orEmpty().map { entry -> entry.songFileName }) }
        },
        drawings = LinkDrawings(
            isOffered = hasDrawings,
            isIncluded = includesDrawings,
            isEnabled = canChangeDrawings(state = state, isChanging = changingDrawingsTo != null),
            onIncluded = { isIncluded ->
                if (isOpenNow) {
                    pickedDrawings = isIncluded
                    (state as? LinkExportState.Shared)?.let { controller.setDrawingsIncluded(it.share, isIncluded) }
                }
            },
        ),
        isStopAsked = isStopAsked,
        onConnect = { if (isOpenNow) connect(it) },
        onAction = { action ->
            if (isOpenNow) when (action) {
                LinkAction.CONNECT, LinkAction.CONNECT_AGAIN -> provider?.let(connect)
                LinkAction.CANCEL -> syncController.cancelSyncConnection()
                LinkAction.CREATE, LinkAction.TRY_AGAIN -> controller.create(target, title, includesDrawings)
                LinkAction.COPY -> handOver.copy()
            }
        },
        onShare = handOver.share,
        onSaveQrCode = handOver.saveQrCode,
        onStopSharing = {
            val share = (state as? LinkExportState.Shared)?.share
            isStopAsked.value = false
            if (isOpenNow && share != null) {
                pickedDrawings = includesDrawings
                controller.stop(share)
            }
        },
        onOpenSettings = {
            if (isOpenNow) {
                holders.dialogHost.dismissSheet(dialog)
                holders.openLibrarySettings()
            }
        },
    )
}
