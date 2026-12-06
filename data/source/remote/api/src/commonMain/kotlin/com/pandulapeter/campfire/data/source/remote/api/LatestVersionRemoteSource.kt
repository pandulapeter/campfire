/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.api

import com.pandulapeter.campfire.data.model.update.UpdatePlatform

/**
 * The update check: asks the website which version [UpdatePlatform]'s channel serves now. The request is counted on the
 * website's side as one active device, so it carries the platform and the running version (both in its path) and
 * nothing else: no query, no header of its own, no identifier. How often it is made is the caller's rule.
 */
interface LatestVersionRemoteSource {

    /**
     * The version named in the answer, or null for no answer: a refusal (a version the website has no file for), a
     * failure, a timeout, or a body that does not parse. Never retried; only a cancellation is thrown.
     */
    suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): String?
}
