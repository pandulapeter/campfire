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

import org.koin.core.annotation.Single

/** No accounts of the platform's own hand out Google's tokens on the desktop: Google Drive signs in with a consent page here. */
@Single
internal class DesktopPlatformAuthorization : PlatformAuthorization {

    override val isAvailable = false

    override suspend fun token(scopes: List<String>, account: String): String? = null

    override suspend fun clearToken(token: String) = Unit
}
