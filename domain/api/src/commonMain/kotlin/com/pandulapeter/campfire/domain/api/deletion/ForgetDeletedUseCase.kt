/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.deletion

interface ForgetDeletedUseCase {

    /**
     * Deletes for good what a deletion kept, [id] being `RecentlyDeleted.id`, or everything any did where it is null, with
     * the pictures and attachments nothing else names. Throws where something could not be deleted, which stays listed.
     */
    suspend operator fun invoke(id: String?)
}
