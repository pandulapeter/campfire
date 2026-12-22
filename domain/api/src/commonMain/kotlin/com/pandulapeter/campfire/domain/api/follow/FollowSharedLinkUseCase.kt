/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.follow

import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.share.SharedLink

interface FollowSharedLinkUseCase {

    /** Follows [link], whose downloaded copy is [file], which stays the caller’s. False where it cannot be kept. */
    suspend operator fun invoke(link: SharedLink.CloudCopy, file: StagedFile): Boolean
}
