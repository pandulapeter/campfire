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

interface StageFollowedCopyUseCase {

    /** The followed copy of [key] as a staged file for an import, or null where it is not on this device yet. */
    suspend operator fun invoke(key: String): StagedFile?
}
