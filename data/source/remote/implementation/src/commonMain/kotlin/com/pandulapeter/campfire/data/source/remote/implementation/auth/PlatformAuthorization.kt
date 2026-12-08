/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.auth

/**
 * The platform's own accounts, where they hand out a service's tokens themselves: Google's Identity Services on Android,
 * since Google allows Android apps no redirect to a consent page of their own. Every other platform has none
 * ([isAvailable] false), and nothing else of it is asked there.
 */
internal interface PlatformAuthorization {

    /** Whether the platform's accounts answer at all (on Android, whether Google Play services are there and usable). */
    val isAvailable: Boolean

    /**
     * A token with [scopes] for [account] (an email address), asked silently, with that account pinned so that another
     * one signed in on the device is never used. Null where the grant is gone (removed in the Google account, or the
     * account removed from the device) and only a consent the user sees would give one. Throws
     * `SyncNetworkException` where the platform's service cannot answer right now (busy, updating, offline).
     */
    suspend fun token(scopes: List<String>, account: String): String?

    /**
     * Drops [token] from the platform's cache, so the next [token] is a fresh one. Never ends the grant: revoking would
     * end it for every device of the user. Never throws but cancellation.
     */
    suspend fun clearToken(token: String)
}
