/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.catalogue

import kotlinx.coroutines.flow.Flow

interface GetStoredCoverArtUseCase {

    /**
     * The device's own copy of the cover at [url], never downloaded for the asking: null where there is none, and then
     * the copy once there is one. See `CoverArtRepository.storedCoverArt`.
     */
    operator fun invoke(url: String): Flow<ByteArray?>
}
