/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.api.sync.model

/**
 * Where a provider's consent page sends the user back to, as the app registered it with that provider's service and
 * with the platforms: the custom scheme and host Android and iOS are called back on (`scheme://host`), and the loopback
 * port the desktop listens on. The web has no part in it, since its redirect is the page it is served from.
 *
 * It belongs to the provider ([com.pandulapeter.campfire.data.source.remote.api.sync.SyncConnection.redirect]) rather
 * than to the platform's authenticator, which is handed it for each authorization: each service has the redirects
 * registered with it, and they need not be another service's.
 *
 * @param desktopPort Fixed wherever the service matches redirect URIs character for character against the ones
 *   registered with it beforehand, as Dropbox does; 0 where any loopback port will do, which the operating system then
 *   picks, and the redirect URI names the port it picked.
 */
data class OAuthRedirectConfiguration(
    val scheme: String,
    val host: String,
    val desktopPort: Int,
) {

    /** The redirect URI of the platforms called back on the custom scheme. */
    val uri get() = "$scheme://$host"

    /** Whether [address] is a redirect meant for sign-in rather than, say, a file someone opened with the app. */
    fun isRedirect(address: String) = address.startsWith(uri)
}
