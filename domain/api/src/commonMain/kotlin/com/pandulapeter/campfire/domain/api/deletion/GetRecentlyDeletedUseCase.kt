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

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import kotlinx.coroutines.flow.Flow

interface GetRecentlyDeletedUseCase {

    /** The songs and setlists deleted on this device that can still be restored, empty until they have been read. */
    operator fun invoke(): Flow<RecentlyDeletedItems>
}

/**
 * @param entries The latest deletion first.
 * @param size The bytes deleting them all would free: the records, and the pictures and attachments no song of the library
 *   names as well.
 */
data class RecentlyDeletedItems(
    val entries: List<RecentlyDeleted> = emptyList(),
    val size: Long = 0,
)
