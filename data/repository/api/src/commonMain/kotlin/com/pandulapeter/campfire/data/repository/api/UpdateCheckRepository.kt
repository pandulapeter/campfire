/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform

/** The update check's request (`LatestVersionRemoteSource`): how often it is made is `CheckForUpdateUseCase`'s rule. */
interface UpdateCheckRepository {

    /**
     * The version [platform]'s channel serves now, [LatestVersionAnswer.NoVersion] for an answer naming none, and
     * [LatestVersionAnswer.Unreachable] when no answer arrived; only a cancellation is thrown.
     */
    suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): LatestVersionAnswer
}
