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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.resources.share_authorization
import com.pandulapeter.campfire.presentation.resources.share_authorization_google_drive
import com.pandulapeter.campfire.presentation.resources.share_copy_missing
import com.pandulapeter.campfire.presentation.resources.share_copy_missing_google_drive
import com.pandulapeter.campfire.presentation.resources.share_creating
import com.pandulapeter.campfire.presentation.resources.share_failed
import com.pandulapeter.campfire.presentation.resources.share_missing
import com.pandulapeter.campfire.presentation.resources.share_network
import com.pandulapeter.campfire.presentation.resources.share_network_google_drive
import com.pandulapeter.campfire.presentation.resources.share_newer_version
import com.pandulapeter.campfire.presentation.resources.share_newer_version_google_drive
import com.pandulapeter.campfire.presentation.resources.share_not_connected
import com.pandulapeter.campfire.presentation.resources.share_not_connected_any
import com.pandulapeter.campfire.presentation.resources.share_not_connected_google_drive
import com.pandulapeter.campfire.presentation.resources.share_not_public
import com.pandulapeter.campfire.presentation.resources.share_not_public_google_drive
import com.pandulapeter.campfire.presentation.resources.share_not_shared_setlist
import com.pandulapeter.campfire.presentation.resources.share_not_shared_song
import com.pandulapeter.campfire.presentation.resources.share_qr_code
import com.pandulapeter.campfire.presentation.resources.share_remote_full
import com.pandulapeter.campfire.presentation.resources.share_remote_full_google_drive
import com.pandulapeter.campfire.presentation.resources.share_scope_missing
import com.pandulapeter.campfire.presentation.resources.share_scope_missing_google_drive
import com.pandulapeter.campfire.presentation.resources.share_stopping
import com.pandulapeter.campfire.presentation.resources.share_too_large
import com.pandulapeter.campfire.presentation.resources.share_too_large_to_update
import com.pandulapeter.campfire.presentation.ui.components.DelayedLoadingIndicator
import com.pandulapeter.campfire.presentation.ui.share.QrCode
import com.pandulapeter.campfire.presentation.ui.share.QrCodeImage
import com.pandulapeter.campfire.presentation.ui.share.leftOutAttachmentsText
import com.pandulapeter.campfire.presentation.ui.share.sharedOnText
import com.pandulapeter.campfire.presentation.ui.sync.ConnectSyncProviderButton
import com.pandulapeter.campfire.presentation.ui.sync.connectionFailedMessage
import com.pandulapeter.campfire.presentation.ui.sync.offeredProvidersString
import com.pandulapeter.campfire.presentation.ui.sync.providerString
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily

/**
 * The preview of the Link format: what sharing [kind] does and what it takes, or what went wrong, until it is shared,
 * then the link itself, as a QR code to be read off the screen and as text to be read or selected. States fade into one
 * another, each a user's tap or the connection's answer to one. Each state is padded by [contentPadding] for itself, so
 * that one fading out stays where it was while the next takes room of its own, and a padding that changes as the window
 * is resized is followed rather than jumped to.
 *
 * @param isInList Whether it is an item of the options' list, stacked under the format, rather than a pane of its own:
 *   there it is as tall as what it says, a message reading as the format's description does rather than centred in
 *   room it does not need, and the shared link scrolls with the list rather than on its own.
 * @param link Its state, the service its messages name ([LinkExport.provider]), and the Connect of each service a build
 *   offering two shows a button for while nothing is connected.
 */
@Composable
internal fun LinkPreview(
    modifier: Modifier,
    link: LinkExport,
    kind: SharedLinkKind,
    isInList: Boolean,
    contentPadding: (LinkExportState) -> PaddingValues,
) = AnimatedContent(
    targetState = link.state,
    modifier = modifier,
    contentKey = { it::class },
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) { shown ->
    val padding = contentPadding(shown)
    val layoutDirection = LocalLayoutDirection.current
    val end by animateDpAsState(padding.calculateEndPadding(layoutDirection))
    val bottom by animateDpAsState(padding.calculateBottomPadding())
    val isProgress = shown == LinkExportState.Creating || shown == LinkExportState.Stopping
    Box(
        modifier = when {
            !isInList -> Modifier.fillMaxSize().padding(end = end, bottom = bottom)
            // A progress indicator keeps more room from the cards above it than a message does, and the room it takes
            // once it shows itself, a moment later, is kept from the start, so that the options under it move once.
            isProgress -> Modifier.fillMaxWidth().padding(top = LIST_PREVIEW_TOP_PADDING + 16.dp, bottom = 16.dp).heightIn(min = LIST_PROGRESS_HEIGHT)
            else -> Modifier.fillMaxWidth()
        },
        contentAlignment = if (isInList && !isProgress) Alignment.TopStart else Alignment.Center,
    ) {
        when (shown) {
            LinkExportState.Creating -> DelayedLoadingIndicator(label = stringResource(Res.string.share_creating))
            LinkExportState.Stopping -> DelayedLoadingIndicator(label = stringResource(Res.string.share_stopping))
            is LinkExportState.Shared -> SharedLink(state = shown, isInList = isInList)
            is LinkExportState.NotConnected -> NotConnected(state = shown, isInList = isInList, onConnect = link.onConnect)
            else -> LinkMessage(text = linkMessageOf(shown, kind, link.provider), isInList = isInList)
        }
    }
}

@Composable
private fun linkMessageOf(state: LinkExportState, kind: SharedLinkKind, provider: SyncProviderId?) = when (state) {
    is LinkExportState.NotConnected -> stringResource(notConnectedMessageOf(state.providers))
    LinkExportState.Connecting -> stringResource(Res.string.settings_sync_connecting)
    is LinkExportState.ConnectionFailed -> stringResource(state.reason.connectionFailedMessage(state.providerId))
    LinkExportState.NotShared -> stringResource(if (kind == SharedLinkKind.SETLIST) Res.string.share_not_shared_setlist else Res.string.share_not_shared_song)
    LinkExportState.CopyMissing -> stringResource(providerString(provider, Res.string.share_copy_missing, Res.string.share_copy_missing_google_drive))
    is LinkExportState.Failed -> when (state.problem) {
        LinkProblem.SCOPE_MISSING -> stringResource(providerString(provider, Res.string.share_scope_missing, Res.string.share_scope_missing_google_drive))
        LinkProblem.AUTHORIZATION -> stringResource(providerString(provider, Res.string.share_authorization, Res.string.share_authorization_google_drive))
        LinkProblem.TOO_LARGE -> stringResource(Res.string.share_too_large, (ImportLimits.MAX_SHARED_COPY_SIZE shr 20).toInt())
        LinkProblem.NOT_PUBLIC -> stringResource(providerString(provider, Res.string.share_not_public, Res.string.share_not_public_google_drive))
        LinkProblem.NETWORK -> stringResource(providerString(provider, Res.string.share_network, Res.string.share_network_google_drive))
        LinkProblem.REMOTE_STORAGE_FULL -> stringResource(providerString(provider, Res.string.share_remote_full, Res.string.share_remote_full_google_drive))
        LinkProblem.NEWER_VERSION -> stringResource(providerString(provider, Res.string.share_newer_version, Res.string.share_newer_version_google_drive))
        LinkProblem.MISSING -> stringResource(Res.string.share_missing)
        LinkProblem.OTHER -> stringResource(Res.string.share_failed)
    }
    LinkExportState.Creating, LinkExportState.Stopping, is LinkExportState.Shared -> ""
}

/** What a shared link needs, naming every service the build offers, so that none reads as the way to share. */
internal fun notConnectedMessageOf(providers: List<SyncProviderId>) = offeredProvidersString(
    providers = providers,
    dropbox = Res.string.share_not_connected,
    googleDrive = Res.string.share_not_connected_google_drive,
    any = Res.string.share_not_connected_any,
)

@Composable
private fun LinkMessage(
    text: String,
    isInList: Boolean,
) = if (isInList) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = LIST_PREVIEW_TOP_PADDING, bottom = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
} else {
    Text(
        text = text,
        modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH).padding(horizontal = 24.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/**
 * What a shared link needs and, where the build offers two services, a button for each, of equal weight and in the build's
 * order: the floating button would make one of them the way to share ([linkActionOf]). A first connection that failed
 * says why under them, as Settings does under its Connect rows.
 */
@Composable
private fun NotConnected(
    state: LinkExportState.NotConnected,
    isInList: Boolean,
    onConnect: (SyncProviderId) -> Unit,
) = Column(horizontalAlignment = if (isInList) Alignment.Start else Alignment.CenterHorizontally) {
    LinkMessage(text = stringResource(notConnectedMessageOf(state.providers)), isInList = isInList)
    if (state.providers.size > 1) {
        FlowRow(
            modifier = Modifier.padding(horizontal = if (isInList) 16.dp else 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (isInList) Alignment.Start else Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.providers.forEach { provider -> ConnectSyncProviderButton(provider = provider, onClick = { onConnect(provider) }) }
        }
    }
    state.failure?.let { failure -> ConnectionFailure(failure = failure, isInList = isInList) }
}

@Composable
private fun ConnectionFailure(
    failure: LinkExportState.ConnectionFailed,
    isInList: Boolean,
) = Text(
    text = stringResource(failure.reason.connectionFailedMessage(failure.providerId)),
    modifier = Modifier
        .widthIn(max = MAX_TEXT_WIDTH)
        .padding(horizontal = if (isInList) 16.dp else 24.dp, vertical = 8.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
    style = if (isInList) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = if (isInList) TextAlign.Start else TextAlign.Center,
)

/**
 * The QR code, the link under it in the monospace face, selectable since some will rather copy a part of it by hand,
 * and the day it was shared; scrolled where a short window has no room for all of it. The code is sized to the pane
 * outside the scrolling column ([qrCodeSizeFor]), so that it is shown whole where the pane allows, whatever comes under
 * it. The code is made from the state this is drawn for, not the screen's current one, so that a link fading out once
 * Stop sharing is pressed keeps it. In the options' list ([isInList]) the list is what scrolls, and the pane is as tall
 * as the largest code.
 */
@Composable
private fun SharedLink(
    state: LinkExportState.Shared,
    isInList: Boolean,
) = BoxWithConstraints {
    val qrCodeSize = qrCodeSizeFor(paneWidth = maxWidth, paneHeight = if (isInList) QR_CODE_WIDTH + SHARED_LINK_VERTICAL_PADDING * 2 else maxHeight)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isInList) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(
                start = SHARED_LINK_HORIZONTAL_PADDING,
                end = SHARED_LINK_HORIZONTAL_PADDING,
                top = if (isInList) LIST_PREVIEW_TOP_PADDING else SHARED_LINK_VERTICAL_PADDING,
                bottom = SHARED_LINK_VERTICAL_PADDING,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SharedLinkContent(state = state, qrCodeSize = qrCodeSize)
    }
}

@Composable
private fun SharedLinkContent(
    state: LinkExportState.Shared,
    qrCodeSize: Dp,
) {
    val qrCode = remember(state.share.link.landingUrl) { QrCode.encode(state.share.link.landingUrl) }
    if (qrCode != null) {
        QrCodeImage(
            modifier = Modifier.width(qrCodeSize),
            code = qrCode,
            contentDescription = stringResource(Res.string.share_qr_code),
        )
    }
    SelectionContainer {
        Text(
            text = state.share.link.landingUrl,
            modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = LocalMonospaceFontFamily.current),
            textAlign = TextAlign.Center,
        )
    }
    state.share.sharedAt?.let { day ->
        Text(
            text = sharedOnText(day),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    leftOutAttachmentsText(state.share)?.let { text ->
        Text(
            text = text,
            modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
    if (state.isTooLarge) {
        Text(
            text = stringResource(Res.string.share_too_large_to_update),
            modifier = Modifier.widthIn(max = MAX_TEXT_WIDTH),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
    }
}

private val MAX_TEXT_WIDTH = 480.dp

/** What a progress indicator with its label takes: the indicator, the gap under it, and a line. */
private val LIST_PROGRESS_HEIGHT = 88.dp
