/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.setlists

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted

interface DeleteSetlistUseCase {

    /**
     * Deletes the file and stops sharing the setlist. Throws when the file could not be deleted, with nothing else touched.
     * What was deleted is kept on the device for `RecentlyDeletedRepository.KEPT_DAYS`, unless `RecentlyDeleted.isKept` says
     * that it could not be.
     *
     * @return What [RestoreSetlistUseCase] brings back, null where the file could not be read before it went.
     */
    suspend operator fun invoke(fileName: String): RecentlyDeleted.Setlist?
}
