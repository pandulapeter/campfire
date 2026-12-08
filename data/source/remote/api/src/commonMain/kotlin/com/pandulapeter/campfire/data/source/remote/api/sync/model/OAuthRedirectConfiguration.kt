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
 * with the platforms: the custom scheme, host, and path Android and iOS are called back on (`scheme://host` and
 * `scheme:/path` alike, see [uri]), and the loopback port the desktop listens on. The web has no part in it, since its
 * redirect is the page it is served from.
 *
 * It belongs to the provider ([com.pandulapeter.campfire.data.source.remote.api.sync.SyncConnection.redirect]) rather
 * than to the platform's authenticator, which is handed it for each authorization: each service has the redirects
 * registered with it, and they need not be another service's.
 *
 * @param host Empty for a redirect with no authority, such as Google's for iOS clients: the reversed client id as the
 *   scheme and a path alone (`com.googleusercontent.apps.<id>:/oauth2redirect`), which Google's iOS clients take and no
 *   `scheme://host` form can say.
 * @param desktopPort Fixed wherever the service matches redirect URIs character for character against the ones
 *   registered with it beforehand, as Dropbox does; 0 where any loopback port will do, which the operating system then
 *   picks, and the redirect URI names the port it picked.
 * @param path Starts with `/` where there is one.
 */
data class OAuthRedirectConfiguration(
    val scheme: String,
    val host: String,
    val desktopPort: Int,
    val path: String = "",
) {

    /** The redirect URI of the platforms called back on the custom scheme: `scheme://host/path`, or `scheme:/path` without a host. */
    val uri get() = if (host.isEmpty()) "$scheme:$path" else "$scheme://$host$path"

    /** Whether [address] is a redirect meant for sign-in rather than, say, a file someone opened with the app. */
    fun isRedirect(address: String) = address.startsWith(uri)
}
