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
 * Where a sync service's calls get their access token: [OAuthTokens] for a connection that holds a refresh token,
 * [PlatformTokens] for one the platform's own accounts hold. `SyncHttpTransport` asks before every call.
 */
internal fun interface AccessTokens {

    /**
     * The token to send, renewed first where it is about to expire, or where it is [refused]: the token the service
     * has just turned down, which is renewed only while it is still the current one, so that calls refused together
     * share one renewal. Throws `SyncAuthorizationException` where only connecting again can help, and
     * `SyncNetworkException` where the renewal could not be asked for now.
     */
    suspend fun accessToken(refused: String?): String
}
