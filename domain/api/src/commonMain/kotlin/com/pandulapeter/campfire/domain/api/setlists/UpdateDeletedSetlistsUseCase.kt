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
import com.pandulapeter.campfire.data.model.setlist.Setlist

interface UpdateDeletedSetlistsUseCase {

    /**
     * [UpdateSetlistUseCase] for how the setlists that wait to be restored play the library's song [songFileName]: a change
     * of its file that every setlist's entry has to go with goes with theirs too. [transform] is given the song's entry in
     * each of them, or in those of the deletions [ids] alone. Never throws for the storage.
     *
     * @return The deletions changed, as they are left.
     */
    suspend operator fun invoke(songFileName: String, ids: Set<String>? = null, transform: (Setlist.Entry) -> Setlist.Entry): List<RecentlyDeleted.Setlist>
}
