/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import android.content.Intent
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.source.remote.implementation.SyncRedirectScheme
import com.pandulapeter.campfire.data.source.remote.implementation.isSyncRedirect
import com.pandulapeter.campfire.shortcuts.isAppLink

/** What the address of an intent the activity was handed is, see [openedAddress]. */
internal sealed interface OpenedAddress {

    /** The answer to a sync authorization the app sent the user to the browser for. */
    data class SyncRedirect(val address: String) : OpenedAddress

    /** A shared song or setlist's link. */
    data class ShareLink(val link: SharedLink) : OpenedAddress

    /**
     * An address in a link's form that does not read as one (the landing page without a payload, a link cut short by a
     * messenger), which only brings the app to the front: it is no file, and handing it to the file import would report
     * an unreadable one.
     */
    data object UnreadableShareLink : OpenedAddress

    /** One of the app's own links, which the launcher shortcuts are. */
    data class AppLink(val address: String) : OpenedAddress

    /** No address of the app's: a file to open, or what a share carries. */
    data object Content : OpenedAddress
}

/**
 * Tells apart what the system can hand the activity by [address], the data of an intent of [action], as text, so that it
 * is read as the browser wrote it (Facebook's adds `?fbclid=…` to a link). The order matters: the sign-in redirect and
 * the shared links are on the scheme of the app's own links, which would take them for one.
 */
internal fun openedAddress(action: String?, address: String?, redirectScheme: SyncRedirectScheme): OpenedAddress = when {
    address == null || action != Intent.ACTION_VIEW -> OpenedAddress.Content
    isSyncRedirect(address, redirectScheme) -> OpenedAddress.SyncRedirect(address)
    ShareLinks.isLinkAddress(address) -> ShareLinks.parse(address)?.let(OpenedAddress::ShareLink) ?: OpenedAddress.UnreadableShareLink
    isAppLink(address) -> OpenedAddress.AppLink(address)
    else -> OpenedAddress.Content
}
