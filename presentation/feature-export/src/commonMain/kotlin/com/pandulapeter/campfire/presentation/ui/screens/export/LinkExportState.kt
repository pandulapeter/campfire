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

import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.ui.share.ShareCreation
import com.pandulapeter.campfire.presentation.ui.share.ShareTarget
import com.pandulapeter.campfire.presentation.ui.share.shareOf

/** What the Link format shows for one song or setlist, see [linkExportStateOf]. */
internal sealed interface LinkExportState {

    /**
     * No account is connected: connecting one of the [providers] the build offers is offered, and said to sync the whole
     * library, with why the last attempt failed ([failure]) where a first connection failed and stored nothing.
     */
    data class NotConnected(
        val providers: List<SyncProviderId>,
        val failure: ConnectionFailed? = null,
    ) : LinkExportState

    data object Connecting : LinkExportState

    /**
     * The last attempt to connect [providerId] failed, for [reason], as the Settings screen says it, and its credentials
     * are still stored, so Connect again is the way on.
     */
    data class ConnectionFailed(val providerId: SyncProviderId, val reason: SyncFailureReason) : LinkExportState

    /** Connected, and the item is not shared yet. */
    data object NotShared : LinkExportState

    /** The item's share lost its copy: its link opens nothing, and Create link makes a new one. */
    data object CopyMissing : LinkExportState

    /** The share is being made. */
    data object Creating : LinkExportState

    /** The share is being stopped. */
    data object Stopping : LinkExportState

    /** There is a link to pass on, at [landingUrl]. */
    sealed interface Linked : LinkExportState {
        val landingUrl: String
    }

    /** The item is shared as [share]; whether its copy still follows the item is [linkStatusOf]'s to say. */
    data class Shared(val share: Share) : Linked {
        override val landingUrl get() = share.link.landingUrl
    }

    /** The item is followed from [link], somebody else's, which is passed on as it is and needs no account. */
    data class Followed(val link: SharedLink.CloudCopy) : Linked {
        override val landingUrl get() = link.landingUrl
    }

    /** The last attempt to share the item failed, for [problem]. */
    data class Failed(val problem: LinkProblem) : LinkExportState
}

/** Why a share could not be made, as the screen tells the reasons apart: by what can be done about each. */
internal enum class LinkProblem {

    /** The connection predates the permission to make links: connecting again grants it. */
    SCOPE_MISSING,

    /** The service no longer accepts the connection: connecting again is the way out. */
    AUTHORIZATION,

    /** Over what the person opening the link could import. */
    TOO_LARGE,

    /** The account makes no public links. */
    NOT_PUBLIC,

    /** The service could not be reached. */
    NETWORK,

    /** The cloud folder is full. */
    REMOTE_STORAGE_FULL,

    /** The account's list of shares was written by a newer version of Campfire. */
    NEWER_VERSION,

    /** The item is no longer in the library. */
    MISSING,

    /** Anything else: the service refused the link, or something unforeseen went wrong. */
    OTHER,
}

/** The floating action button of the Link format, see [linkActionOf]. */
internal enum class LinkAction { CONNECT, CONNECT_AGAIN, CANCEL, CREATE, TRY_AGAIN, COPY }

/**
 * What the Link format shows for [target]: the connection decides first, since a share needs one, then one still being made
 * here, then a share the account already lists (made here or on another device), then how the last attempt to make one
 * here went ([creation]).
 */
internal fun linkExportStateOf(
    syncState: SyncState,
    syncProviders: List<SyncProviderId>,
    target: ShareTarget,
    shares: List<Share>,
    creation: ShareCreation?,
    stoppingShareIds: Set<String>,
): LinkExportState {
    when (syncState) {
        SyncState.Disconnected -> return LinkExportState.NotConnected(syncProviders)
        is SyncState.Connecting -> return LinkExportState.Connecting
        is SyncState.ConnectionFailed -> return LinkExportState.ConnectionFailed(syncState.providerId, syncState.reason).let { failure ->
            if (syncState.isStored) failure else LinkExportState.NotConnected(syncProviders, failure)
        }
        is SyncState.Connected -> Unit
    }
    val ownCreation = creation?.takeIf { it.target == target }
    val share = shareOf(shares, target)
    // A share whose copy is gone counts as none for making one: its link opens nothing, and the new share replaces it.
    val isDead = share?.state == ShareState.COPY_MISSING
    return when {
        share != null && share.shareId in stoppingShareIds -> LinkExportState.Stopping
        // One another device made may be listed before it is as asked for here, its drawings left out.
        share != null && !isDead -> if (ownCreation != null && ownCreation.result == null) LinkExportState.Creating else LinkExportState.Shared(share)
        ownCreation == null -> if (isDead) LinkExportState.CopyMissing else LinkExportState.NotShared
        else -> when (val result = ownCreation.result) {
            null -> LinkExportState.Creating
            // The account's list is updated as the share is made, but the two arrive separately: this is the moment
            // between, and stopping the share forgets it.
            is CreateShareResult.Shared -> if (result.share.shareId in stoppingShareIds) LinkExportState.Stopping else LinkExportState.Shared(result.share)
            CreateShareResult.TooLarge -> LinkExportState.Failed(LinkProblem.TOO_LARGE)
            CreateShareResult.Missing -> LinkExportState.Failed(LinkProblem.MISSING)
            is CreateShareResult.Failed -> LinkExportState.Failed(result.reason.toLinkProblem())
        }
    }
}

private fun SharingFailure.toLinkProblem() = when (this) {
    SharingFailure.SCOPE_MISSING -> LinkProblem.SCOPE_MISSING
    SharingFailure.AUTHORIZATION -> LinkProblem.AUTHORIZATION
    SharingFailure.NOT_PUBLIC -> LinkProblem.NOT_PUBLIC
    SharingFailure.TOO_LARGE -> LinkProblem.TOO_LARGE
    SharingFailure.NETWORK -> LinkProblem.NETWORK
    SharingFailure.REMOTE_STORAGE_FULL -> LinkProblem.REMOTE_STORAGE_FULL
    SharingFailure.NEWER_VERSION -> LinkProblem.NEWER_VERSION
    SharingFailure.NOT_CONNECTED,
    SharingFailure.REFUSED,
    SharingFailure.UNKNOWN -> LinkProblem.OTHER
}

/**
 * The floating action button's action in [state], null where there is none: nothing the screen could do would change
 * the answer (a size, an account's policy, a full folder, a newer version), or nothing is to be done while it works. A
 * build offering two services offers them as buttons of equal weight in the preview instead, so that no button in the
 * corner reads as the way to share.
 */
internal fun linkActionOf(state: LinkExportState) = when (state) {
    is LinkExportState.NotConnected -> LinkAction.CONNECT.takeIf { state.providers.size == 1 }
    LinkExportState.Connecting -> LinkAction.CANCEL
    is LinkExportState.ConnectionFailed -> LinkAction.CONNECT_AGAIN
    LinkExportState.NotShared, LinkExportState.CopyMissing -> LinkAction.CREATE
    LinkExportState.Creating, LinkExportState.Stopping -> null
    is LinkExportState.Linked -> LinkAction.COPY
    is LinkExportState.Failed -> when (state.problem) {
        LinkProblem.SCOPE_MISSING, LinkProblem.AUTHORIZATION -> LinkAction.CONNECT_AGAIN
        LinkProblem.NETWORK, LinkProblem.OTHER -> LinkAction.TRY_AGAIN
        LinkProblem.TOO_LARGE, LinkProblem.NOT_PUBLIC, LinkProblem.REMOTE_STORAGE_FULL, LinkProblem.NEWER_VERSION, LinkProblem.MISSING -> null
    }
}
