/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.deletion

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository

/**
 * Takes the record [kept] of a deletion of [fileName] that failed back, but only where [libraryFileNames] still has the file: one
 * that failed after the file went, or that nothing can tell of, leaves the record as all there is.
 */
internal suspend fun RecentlyDeletedRepository.withdrawFailed(kept: RecentlyDeleted?, fileName: String, libraryFileNames: suspend () -> Set<String>) {
    if (kept == null) return
    val isThere = try {
        fileName in libraryFileNames()
    } catch (_: Exception) {
        false
    }
    if (isThere) withdraw(kept.id)
}
