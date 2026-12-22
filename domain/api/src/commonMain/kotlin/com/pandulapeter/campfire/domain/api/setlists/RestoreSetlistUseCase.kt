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

import com.pandulapeter.campfire.data.model.setlist.Setlist

interface RestoreSetlistUseCase {

    /**
     * Undoes a deletion: the setlist [DeleteSetlistUseCase] returned is a file of the library again. Throws where it
     * could not be written.
     *
     * To the library it is a new file, as a song brought back is (`RestoreSongUseCase`): a setlist that took its name
     * meanwhile keeps it, this one coming back under a numbered one, and its shared link stays ended. It names the songs
     * it named, so one deleted meanwhile is shown as missing.
     */
    suspend operator fun invoke(setlist: Setlist)
}
